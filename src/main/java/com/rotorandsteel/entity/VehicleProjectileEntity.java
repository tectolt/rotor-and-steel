package com.rotorandsteel.entity;

import com.rotorandsteel.data.WeaponDefinition;
import com.rotorandsteel.data.WeaponType;
import com.rotorandsteel.physics.HomingGuidance;
import com.rotorandsteel.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Unified munition entity for machine gun tracers, unguided rockets, lock-on homing missiles,
 * gravity bombs, and tank cannon shells.
 */
public class VehicleProjectileEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_WEAPON_TYPE =
            SynchedEntityData.defineId(VehicleProjectileEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_TRACER_COLOR =
            SynchedEntityData.defineId(VehicleProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TARGET_ID =
            SynchedEntityData.defineId(VehicleProjectileEntity.class, EntityDataSerializers.INT);

    private float damage = 8.0f;
    private float explosionPower = 0.0f;
    private boolean breakBlocks = false;
    private double gravity = 0.015;
    private double cruiseSpeed = 3.0;
    private float homingTurnRate = 10.0f;
    private int maxLifetime = 200;
    private int ageTicks = 0;

    @Nullable
    private UUID ownerUuid;
    private int sourceVehicleId = -1;

    public VehicleProjectileEntity(EntityType<? extends VehicleProjectileEntity> type, Level level) {
        super(type, level);
    }

    public static VehicleProjectileEntity create(
            Level level,
            @Nullable Entity shooter,
            @Nullable VehicleEntity sourceVehicle,
            WeaponDefinition weapon,
            Vec3 spawnPos,
            Vec3 velocity,
            int targetEntityId
    ) {
        VehicleProjectileEntity proj = new VehicleProjectileEntity(ModEntities.PROJECTILE, level);
        proj.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        proj.setDeltaMovement(velocity);
        proj.damage = weapon.damage();
        proj.explosionPower = weapon.explosionPower();
        proj.breakBlocks = weapon.breakBlocks();
        proj.gravity = weapon.gravity();
        proj.cruiseSpeed = Math.max(weapon.projectileSpeed(), velocity.length());
        proj.homingTurnRate = weapon.homingTurnRate();
        proj.maxLifetime = weapon.type() == WeaponType.MISSILE ? 240
                : weapon.type() == WeaponType.BOMB ? 300
                : weapon.type() == WeaponType.MACHINE_GUN ? 80 : 180;
        if (shooter != null) {
            proj.ownerUuid = shooter.getUUID();
        }
        if (sourceVehicle != null) {
            proj.sourceVehicleId = sourceVehicle.getId();
        }
        proj.entityData.set(DATA_WEAPON_TYPE, weapon.type().name());
        proj.entityData.set(DATA_TRACER_COLOR, weapon.tracerColor());
        proj.entityData.set(DATA_TARGET_ID, targetEntityId);
        proj.updateRotationFromVelocity(velocity);
        return proj;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_WEAPON_TYPE, WeaponType.MACHINE_GUN.name());
        builder.define(DATA_TRACER_COLOR, 0xFFCC33);
        builder.define(DATA_TARGET_ID, -1);
    }

    public WeaponType getWeaponType() {
        try {
            return WeaponType.valueOf(this.entityData.get(DATA_WEAPON_TYPE));
        } catch (IllegalArgumentException e) {
            return WeaponType.MACHINE_GUN;
        }
    }

    public int getTracerColor() {
        return this.entityData.get(DATA_TRACER_COLOR);
    }

    public int getTargetEntityId() {
        return this.entityData.get(DATA_TARGET_ID);
    }

    @Override
    public void tick() {
        super.tick();
        ageTicks++;
        if (ageTicks > maxLifetime) {
            this.discard();
            return;
        }

        WeaponType type = getWeaponType();
        Vec3 vel = this.getDeltaMovement();

        // Homing guidance for lock-on missiles (server-side)
        if (!this.level().isClientSide() && type == WeaponType.MISSILE && ageTicks > 2) {
            vel = applyMissileHoming(vel);
        }

        // Apply ballistic gravity
        if (gravity != 0.0) {
            vel = vel.add(0.0, -gravity, 0.0);
        }

        // Check collision along movement ray
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            onImpact(hit);
            return;
        }

        Vec3 nextPos = this.position().add(vel);
        this.setPos(nextPos.x, nextPos.y, nextPos.z);
        this.setDeltaMovement(vel);
        updateRotationFromVelocity(vel);

        if (this.level().isClientSide()) {
            spawnTrailParticles(type);
        }
    }

    private Vec3 applyMissileHoming(Vec3 currentVel) {
        // Check for nearby countermeasure flares that seduce the missile seeker
        AABB flareSearch = this.getBoundingBox().inflate(22.0);
        List<FlareEntity> flares = this.level().getEntitiesOfClass(FlareEntity.class, flareSearch);
        if (!flares.isEmpty()) {
            FlareEntity decoy = flares.stream()
                    .min(Comparator.comparingDouble(f -> f.distanceToSqr(this)))
                    .orElse(null);
            if (decoy != null) {
                this.entityData.set(DATA_TARGET_ID, decoy.getId());
            }
        }

        int targetId = getTargetEntityId();
        if (targetId < 0) return currentVel;

        Entity target = this.level().getEntity(targetId);
        if (target == null || !target.isAlive()) {
            this.entityData.set(DATA_TARGET_ID, -1);
            return currentVel;
        }

        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Vec3 delta = targetCenter.subtract(this.position());
        double[] steered = HomingGuidance.steerVelocity(
                currentVel.x, currentVel.y, currentVel.z,
                delta.x, delta.y, delta.z,
                this.cruiseSpeed,
                this.homingTurnRate
        );
        return new Vec3(steered[0], steered[1], steered[2]);
    }

    private boolean canHitEntity(Entity entity) {
        if (!entity.isAlive() || entity.isSpectator() || !entity.isPickable()) {
            return false;
        }
        if (entity.getId() == this.sourceVehicleId && ageTicks < 8) {
            return false;
        }
        if (this.ownerUuid != null && this.ownerUuid.equals(entity.getUUID()) && ageTicks < 8) {
            return false;
        }
        if (entity.getVehicle() != null && entity.getVehicle().getId() == this.sourceVehicleId && ageTicks < 8) {
            return false;
        }
        return true;
    }

    private void onImpact(HitResult hit) {
        if (!this.level().isClientSide()) {
            Entity owner = resolveOwner();
            DamageSource source = owner instanceof LivingEntity living
                    ? this.damageSources().mobProjectile(this, living)
                    : this.damageSources().generic();

            if (hit instanceof EntityHitResult entityHit) {
                Entity target = entityHit.getEntity();
                target.invulnerableTime = 0; // allow rapid autocannon hits
                target.hurt(source, this.damage);
            }

            Vec3 impactPos = hit.getLocation();
            if (this.explosionPower > 0.0f) {
                boolean allowBlockDamage = this.breakBlocks
                        && this.level().getGameRules().getBoolean(com.rotorandsteel.RotorAndSteelMod.RULE_EXPLOSION_BLOCK_DAMAGE);
                Level.ExplosionInteraction interaction = allowBlockDamage
                        ? Level.ExplosionInteraction.TNT
                        : Level.ExplosionInteraction.NONE;
                boolean igniteFire = allowBlockDamage && this.explosionPower >= 4.0f;
                this.level().explode(this, impactPos.x, impactPos.y, impactPos.z, this.explosionPower, igniteFire, interaction);
                if (this.level() instanceof ServerLevel sl && this.explosionPower >= 2.2f) {
                    int flameCount = (int) (this.explosionPower * 7.0f);
                    sl.sendParticles(ParticleTypes.FLAME, impactPos.x, impactPos.y + 0.3, impactPos.z,
                            flameCount, this.explosionPower * 0.25, this.explosionPower * 0.2, this.explosionPower * 0.25, 0.16);
                    sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, impactPos.x, impactPos.y + 0.5, impactPos.z,
                            Math.max(4, (int) (this.explosionPower * 2.5f)), this.explosionPower * 0.2, 0.3, this.explosionPower * 0.2, 0.05);
                }
            }

            if (hit instanceof BlockHitResult && this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SMOKE, impactPos.x, impactPos.y, impactPos.z, 4, 0.15, 0.15, 0.15, 0.02);
            }
            this.discard();
        }
    }

    @Nullable
    private Entity resolveOwner() {
        if (ownerUuid != null && this.level() instanceof ServerLevel sl) {
            return sl.getEntity(ownerUuid);
        }
        return null;
    }

    private void updateRotationFromVelocity(Vec3 vel) {
        double hDist = vel.horizontalDistance();
        if (vel.lengthSqr() > 1e-6) {
            float yaw = (float) (Mth.atan2(-vel.x, vel.z) * (180.0 / Math.PI));
            float pitch = (float) (Mth.atan2(-vel.y, hDist) * (180.0 / Math.PI));
            this.setYRot(yaw);
            this.setXRot(pitch);
            this.yRotO = yaw;
            this.xRotO = pitch;
        }
    }

    private void spawnTrailParticles(WeaponType type) {
        switch (type) {
            case MISSILE -> {
                this.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(), getZ(), 0, 0, 0);
                this.level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
            }
            case ROCKET -> {
                this.level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0.01, 0);
                this.level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
            }
            case CANNON -> {
                this.level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            }
            case BOMB -> {
                if (ageTicks % 2 == 0) {
                    this.level().addParticle(ParticleTypes.CLOUD, getX(), getY(), getZ(), 0, 0.01, 0);
                }
            }
            case MACHINE_GUN -> {
                if (ageTicks % 2 == 0) {
                    this.level().addParticle(ParticleTypes.CRIT, getX(), getY(), getZ(), 0, 0, 0);
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.damage = tag.getFloat("Damage");
        this.explosionPower = tag.getFloat("ExplosionPower");
        this.breakBlocks = tag.getBoolean("BreakBlocks");
        this.gravity = tag.getDouble("Gravity");
        this.cruiseSpeed = tag.getDouble("CruiseSpeed");
        this.homingTurnRate = tag.getFloat("HomingTurnRate");
        this.ageTicks = tag.getInt("Age");
        if (tag.contains("WeaponType")) {
            this.entityData.set(DATA_WEAPON_TYPE, tag.getString("WeaponType"));
        }
        if (tag.contains("TracerColor")) {
            this.entityData.set(DATA_TRACER_COLOR, tag.getInt("TracerColor"));
        }
        if (tag.hasUUID("Owner")) {
            this.ownerUuid = tag.getUUID("Owner");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Damage", this.damage);
        tag.putFloat("ExplosionPower", this.explosionPower);
        tag.putBoolean("BreakBlocks", this.breakBlocks);
        tag.putDouble("Gravity", this.gravity);
        tag.putDouble("CruiseSpeed", this.cruiseSpeed);
        tag.putFloat("HomingTurnRate", this.homingTurnRate);
        tag.putInt("Age", this.ageTicks);
        tag.putString("WeaponType", this.entityData.get(DATA_WEAPON_TYPE));
        tag.putInt("TracerColor", this.entityData.get(DATA_TRACER_COLOR));
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 256.0 * 256.0;
    }
}
