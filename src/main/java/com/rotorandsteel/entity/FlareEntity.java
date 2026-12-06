package com.rotorandsteel.entity;

import com.rotorandsteel.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Countermeasure thermal flare ejected by aircraft and armored vehicles.
 * Emits bright flame/smoke trails and attracts nearby homing missiles away from the vehicle.
 */
public class FlareEntity extends Entity {
    public static final int MAX_LIFETIME_TICKS = 90;
    private int ageTicks = 0;

    public FlareEntity(EntityType<? extends FlareEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    public FlareEntity(Level level, double x, double y, double z, Vec3 initialVelocity) {
        this(ModEntities.FLARE, level);
        this.setPos(x, y, z);
        this.setDeltaMovement(initialVelocity);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // No extra synched fields required
    }

    @Override
    public void tick() {
        super.tick();
        ageTicks++;
        if (ageTicks >= MAX_LIFETIME_TICKS) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        // Slow gravity + air drag so flares hang in the air as effective decoys
        vel = vel.multiply(0.95, 0.96, 0.95).add(0.0, -0.018, 0.0);
        this.setDeltaMovement(vel);
        this.move(MoverType.SELF, vel);

        if (this.level().isClientSide()) {
            this.level().addParticle(ParticleTypes.FLAME,
                    this.getX(), this.getY(), this.getZ(),
                    (this.random.nextDouble() - 0.5) * 0.04,
                    0.02,
                    (this.random.nextDouble() - 0.5) * 0.04);
            this.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    this.getX(), this.getY(), this.getZ(),
                    0.0, 0.03, 0.0);
            if (ageTicks % 2 == 0) {
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX(), this.getY(), this.getZ(),
                        0.0, 0.0, 0.0);
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.ageTicks = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.ageTicks);
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
