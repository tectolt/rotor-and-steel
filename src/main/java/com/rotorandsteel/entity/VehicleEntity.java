package com.rotorandsteel.entity;

import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.SeatDefinition;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.data.WeaponDefinition;
import com.rotorandsteel.data.WeaponType;
import com.rotorandsteel.item.AmmoBoxItem;
import com.rotorandsteel.item.FuelCanItem;
import com.rotorandsteel.item.VehicleSpawnItem;
import com.rotorandsteel.item.WrenchItem;
import com.rotorandsteel.physics.HomingGuidance;
import com.rotorandsteel.physics.VehicleControlInput;
import com.rotorandsteel.physics.VehiclePhysicsEngine;
import com.rotorandsteel.physics.VehiclePhysicsState;
import com.rotorandsteel.physics.WeaponSlotState;
import com.rotorandsteel.registry.ModEntities;
import com.rotorandsteel.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Core data-driven MCHeli-style vehicle entity supporting helicopters, fixed-wing aircraft,
 * tanks, and static anti-air turrets with multi-seat crew, weapons, target lock-on,
 * flares, fuel consumption, and wrench repair/pack-up.
 */
public class VehicleEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_VEHICLE_ID =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_HEALTH =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_FUEL =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_THROTTLE =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROTOR_SPEED =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROLL =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TURRET_YAW =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TURRET_PITCH =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_HOVER_MODE =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LANDING_GEAR =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENGINE_ON =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_STALLING =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FLARES =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOCKED_TARGET =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_LOCK_PROGRESS =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> DATA_SEAT_MAP =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WEAPON_HUD =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.STRING);

    // Client interpolation angles
    public float prevPitchAngle;
    public float prevRollAngle;
    public float prevTurretYaw;
    public float prevTurretPitch;
    public float rotorAngle;
    public float prevRotorAngle;

    // Server simulation state
    private final VehiclePhysicsState physicsState = new VehiclePhysicsState();
    private final Map<UUID, VehicleControlInput> seatInputs = new HashMap<>();
    private final Map<Integer, Integer> seatEntityIds = new HashMap<>(); // seatIdx -> entityId
    private final Map<Integer, List<WeaponSlotState>> seatWeapons = new HashMap<>();
    private final Map<Integer, Integer> seatSelectedWeapon = new HashMap<>();

    private int flareCooldown = 0;
    private int lockCandidateId = -1;
    private int lockTicks = 0;
    private boolean initializedFromDef = false;
    private int soundTickCounter = 0;

    // Smooth remote client position interpolation
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private double lerpYRot;

    public VehicleEntity(EntityType<? extends VehicleEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public static VehicleEntity create(Level level, String vehicleId, double x, double y, double z, float yaw) {
        VehicleEntity entity = new VehicleEntity(ModEntities.VEHICLE, level);
        entity.setVehicleId(vehicleId);
        entity.setPos(x, y, z);
        entity.setYRot(yaw);
        entity.physicsState.yaw = yaw;
        entity.physicsState.turretYaw = yaw;
        entity.entityData.set(DATA_TURRET_YAW, yaw);
        return entity;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_VEHICLE_ID, "ah64_apache");
        builder.define(DATA_HEALTH, 200.0f);
        builder.define(DATA_FUEL, 1000.0f);
        builder.define(DATA_THROTTLE, 0.0f);
        builder.define(DATA_ROTOR_SPEED, 0.0f);
        builder.define(DATA_PITCH, 0.0f);
        builder.define(DATA_ROLL, 0.0f);
        builder.define(DATA_TURRET_YAW, 0.0f);
        builder.define(DATA_TURRET_PITCH, 0.0f);
        builder.define(DATA_HOVER_MODE, true);
        builder.define(DATA_LANDING_GEAR, true);
        builder.define(DATA_ENGINE_ON, true);
        builder.define(DATA_STALLING, false);
        builder.define(DATA_FLARES, 16);
        builder.define(DATA_LOCKED_TARGET, -1);
        builder.define(DATA_LOCK_PROGRESS, 0.0f);
        builder.define(DATA_SEAT_MAP, "");
        builder.define(DATA_WEAPON_HUD, "");
    }

    public String getVehicleId() {
        return this.entityData.get(DATA_VEHICLE_ID);
    }

    public void setVehicleId(String vehicleId) {
        this.entityData.set(DATA_VEHICLE_ID, vehicleId);
        VehicleDefinition def = getDefinition();
        this.entityData.set(DATA_HEALTH, def.maxHealth());
        this.entityData.set(DATA_FUEL, def.maxFuel());
        this.entityData.set(DATA_FLARES, def.maxFlares());
        this.entityData.set(DATA_HOVER_MODE, def.canHover());
        this.entityData.set(DATA_LANDING_GEAR, true);
        this.entityData.set(DATA_ENGINE_ON, true);
        this.physicsState.fuel = def.maxFuel();
        this.physicsState.hoverMode = def.canHover();
        this.physicsState.landingGear = true;
        this.physicsState.engineOn = true;
        initWeaponSlots(def);
        this.initializedFromDef = true;
        this.refreshDimensions();
    }

    public VehicleDefinition getDefinition() {
        return VehicleDataRegistry.getVehicleOrDefault(getVehicleId());
    }

    private void initWeaponSlots(VehicleDefinition def) {
        seatWeapons.clear();
        seatSelectedWeapon.clear();
        for (int i = 0; i < def.seats().size(); i++) {
            SeatDefinition seat = def.seats().get(i);
            List<WeaponSlotState> slots = new ArrayList<>();
            for (String wId : seat.weaponIds()) {
                VehicleDataRegistry.getWeapon(wId).ifPresent(wDef -> slots.add(new WeaponSlotState(wDef)));
            }
            seatWeapons.put(i, slots);
            seatSelectedWeapon.put(i, 0);
        }
    }

    // --- Accessors for Renderer & HUD ---
    public float getVehicleHealth() { return this.entityData.get(DATA_HEALTH); }
    public void setVehicleHealth(float hp) {
        this.entityData.set(DATA_HEALTH, Mth.clamp(hp, 0.0f, getDefinition().maxHealth()));
    }
    public float getFuel() { return this.entityData.get(DATA_FUEL); }
    public void setFuel(float fuel) {
        float clamped = Mth.clamp(fuel, 0.0f, getDefinition().maxFuel());
        this.entityData.set(DATA_FUEL, clamped);
        this.physicsState.fuel = clamped;
    }
    public float getThrottle() { return this.entityData.get(DATA_THROTTLE); }
    public float getRotorSpeed() { return this.entityData.get(DATA_ROTOR_SPEED); }
    public float getPitchAngle() { return this.entityData.get(DATA_PITCH); }
    public float getRollAngle() { return this.entityData.get(DATA_ROLL); }
    public float getTurretYaw() { return this.entityData.get(DATA_TURRET_YAW); }
    public float getTurretPitch() { return this.entityData.get(DATA_TURRET_PITCH); }
    public boolean isHoverMode() { return this.entityData.get(DATA_HOVER_MODE); }
    public boolean isLandingGearDown() { return this.entityData.get(DATA_LANDING_GEAR); }
    public boolean isEngineOn() { return this.entityData.get(DATA_ENGINE_ON); }
    public boolean isStalling() { return this.entityData.get(DATA_STALLING); }
    public int getFlaresRemaining() { return this.entityData.get(DATA_FLARES); }
    public int getLockedTargetId() { return this.entityData.get(DATA_LOCKED_TARGET); }
    public float getLockProgress() { return this.entityData.get(DATA_LOCK_PROGRESS); }
    public String getWeaponHudSerialized() { return this.entityData.get(DATA_WEAPON_HUD); }
    public String getSeatMapSerialized() { return this.entityData.get(DATA_SEAT_MAP); }

    @Nullable
    public Entity getPassengerInSeatClient(int seatIdx) {
        String map = this.entityData.get(DATA_SEAT_MAP);
        if (map != null && !map.isEmpty()) {
            for (String pair : map.split(",")) {
                String[] kv = pair.split(":");
                if (kv.length == 2) {
                    try {
                        if (Integer.parseInt(kv[0]) == seatIdx) {
                            int eid = Integer.parseInt(kv[1]);
                            for (Entity p : this.getPassengers()) {
                                if (p.getId() == eid) return p;
                            }
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        VehicleDefinition def = getDefinition();
        return EntityDimensions.scalable(def.hitboxWidth(), def.hitboxHeight());
    }

    @Override
    public float maxUpStep() {
        return getDefinition().stepHeight();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_VEHICLE_ID.equals(key)) {
            this.refreshDimensions();
        }
    }

    // --- Input Handling from Network Packets ---
    public void receiveControlInput(Player player, VehicleControlInput input) {
        if (!this.hasPassenger(player)) return;
        seatInputs.put(player.getUUID(), input);
    }

    public void handleAction(Player player, String action) {
        if (!this.hasPassenger(player)) return;
        int seatIdx = getSeatIndex(player);
        if (seatIdx < 0) return;

        VehicleDefinition def = getDefinition();
        switch (action) {
            case "cycle_weapon" -> {
                List<WeaponSlotState> slots = seatWeapons.getOrDefault(seatIdx, List.of());
                if (!slots.isEmpty()) {
                    int next = (seatSelectedWeapon.getOrDefault(seatIdx, 0) + 1) % slots.size();
                    seatSelectedWeapon.put(seatIdx, next);
                    lockCandidateId = -1;
                    lockTicks = 0;
                    this.entityData.set(DATA_LOCKED_TARGET, -1);
                    this.entityData.set(DATA_LOCK_PROGRESS, 0.0f);
                    VehicleDataRegistry.getWeapon(slots.get(next).getWeaponId()).ifPresent(w ->
                            player.displayClientMessage(Component.literal("Weapon: " + w.displayName())
                                    .withStyle(ChatFormatting.GREEN), true));
                }
            }
            case "reload" -> {
                WeaponSlotState slot = getActiveWeaponSlot(seatIdx);
                if (slot != null) {
                    VehicleDataRegistry.getWeapon(slot.getWeaponId()).ifPresent(w -> {
                        slot.startReload(w);
                        player.displayClientMessage(Component.literal("Reloading " + w.displayName() + "...")
                                .withStyle(ChatFormatting.YELLOW), true);
                    });
                }
            }
            case "flares" -> deployFlares(player);
            case "toggle_hover" -> {
                if (def.canHover()) {
                    boolean next = !isHoverMode();
                    this.entityData.set(DATA_HOVER_MODE, next);
                    this.physicsState.hoverMode = next;
                    player.displayClientMessage(Component.literal("Auto-Hover: " + (next ? "ON" : "OFF"))
                            .withStyle(next ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
                } else if (def.category() == VehicleCategory.PLANE) {
                    boolean next = !isLandingGearDown();
                    this.entityData.set(DATA_LANDING_GEAR, next);
                    this.physicsState.landingGear = next;
                    player.displayClientMessage(Component.literal("Landing Gear: " + (next ? "DOWN" : "UP"))
                            .withStyle(ChatFormatting.AQUA), true);
                }
            }
            case "toggle_engine" -> {
                if (seatIdx == 0) {
                    boolean next = !isEngineOn();
                    this.entityData.set(DATA_ENGINE_ON, next);
                    this.physicsState.engineOn = next;
                    player.displayClientMessage(Component.literal("Engine: " + (next ? "ONLINE" : "OFF"))
                            .withStyle(next ? ChatFormatting.GREEN : ChatFormatting.RED), true);
                }
            }
            case "switch_seat" -> switchSeat(player);
            default -> {
                if (action.startsWith("select_seat:")) {
                    try {
                        int targetSeat = Integer.parseInt(action.substring("select_seat:".length()));
                        selectSpecificSeat(player, targetSeat);
                    } catch (NumberFormatException ignored) {}
                } else if (action.startsWith("select_weapon:")) {
                    try {
                        int targetWpn = Integer.parseInt(action.substring("select_weapon:".length()));
                        List<WeaponSlotState> slots = seatWeapons.getOrDefault(seatIdx, List.of());
                        if (targetWpn >= 0 && targetWpn < slots.size()) {
                            seatSelectedWeapon.put(seatIdx, targetWpn);
                            lockCandidateId = -1;
                            lockTicks = 0;
                            this.entityData.set(DATA_LOCKED_TARGET, -1);
                            this.entityData.set(DATA_LOCK_PROGRESS, 0.0f);
                            VehicleDataRegistry.getWeapon(slots.get(targetWpn).getWeaponId()).ifPresent(w ->
                                    player.displayClientMessage(Component.literal("Weapon: " + w.displayName())
                                            .withStyle(ChatFormatting.GREEN), true));
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
    }

    private void selectSpecificSeat(Player player, int targetSeat) {
        int currentSeat = getSeatIndex(player);
        int maxSeats = getDefinition().getMaxPassengers();
        if (targetSeat < 0 || targetSeat >= maxSeats || targetSeat == currentSeat) return;
        if (seatEntityIds.containsKey(targetSeat)) {
            player.displayClientMessage(Component.literal("That seat is already occupied!").withStyle(ChatFormatting.RED), true);
            return;
        }
        seatEntityIds.remove(currentSeat);
        seatEntityIds.put(targetSeat, player.getId());
        reconcileSeatAssignments();
        SeatDefinition newSeat = getDefinition().getSeat(targetSeat);
        player.displayClientMessage(Component.literal("Moved to Seat " + (targetSeat + 1) + ": " + newSeat.name())
                .withStyle(ChatFormatting.AQUA), true);
    }

    private void deployFlares(Player player) {
        VehicleDefinition def = getDefinition();
        int flares = getFlaresRemaining();
        if (flares <= 0 || flareCooldown > 0) {
            if (flares <= 0) {
                player.displayClientMessage(Component.literal("NO FLARES REMAINING").withStyle(ChatFormatting.RED), true);
            }
            return;
        }
        this.entityData.set(DATA_FLARES, flares - 1);
        this.flareCooldown = def.flareCooldownTicks();

        // Eject pair of flares left & right downward
        double yawRad = Math.toRadians(this.getYRot());
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        Vec3 baseVel = this.getDeltaMovement().scale(0.5);

        for (int side : new int[]{-1, 1}) {
            Vec3 flareVel = baseVel.add(rightX * side * 0.45, -0.22, rightZ * side * 0.45);
            FlareEntity flare = new FlareEntity(this.level(),
                    this.getX() + rightX * side * 1.2,
                    this.getY() + 0.5,
                    this.getZ() + rightZ * side * 1.2,
                    flareVel);
            this.level().addFreshEntity(flare);
        }

        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 1.2f, 1.6f);
    }

    // --- Main Tick Loop ---
    @Override
    public void tick() {
        super.tick();

        if (!initializedFromDef && !this.level().isClientSide()) {
            initWeaponSlots(getDefinition());
            initializedFromDef = true;
        }

        // Save previous render angles for smooth partial-tick interpolation
        this.prevPitchAngle = getPitchAngle();
        this.prevRollAngle = getRollAngle();
        this.prevTurretYaw = getTurretYaw();
        this.prevTurretPitch = getTurretPitch();
        this.prevRotorAngle = this.rotorAngle;
        this.rotorAngle = (this.rotorAngle + getRotorSpeed() * 38.0f) % 360.0f;

        if (this.level().isClientSide()) {
            tickClient();
            return;
        }

        tickServer();
    }

    private void tickClient() {
        if (this.lerpSteps > 0) {
            double x = this.getX() + (this.lerpX - this.getX()) / this.lerpSteps;
            double y = this.getY() + (this.lerpY - this.getY()) / this.lerpSteps;
            double z = this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps;
            double dyaw = Mth.wrapDegrees(this.lerpYRot - this.getYRot());
            this.setYRot((float) (this.getYRot() + dyaw / this.lerpSteps));
            this.lerpSteps--;
            this.setPos(x, y, z);
        }

        // Damage smoke / fire effects
        VehicleDefinition def = getDefinition();
        float hpRatio = getVehicleHealth() / def.maxHealth();
        if (hpRatio < 0.5f && this.random.nextFloat() < 0.45f) {
            this.level().addParticle(ParticleTypes.LARGE_SMOKE,
                    this.getX() + (this.random.nextDouble() - 0.5) * 1.2,
                    this.getY() + def.hitboxHeight() * 0.7,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 1.2,
                    0.0, 0.06, 0.0);
        }
        if (hpRatio < 0.25f && this.random.nextFloat() < 0.5f) {
            this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.8,
                    this.getY() + def.hitboxHeight() * 0.6,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.8,
                    0.0, 0.04, 0.0);
        }

        // Jet afterburner & rotor downwash particles
        if (def.category() == VehicleCategory.PLANE && isEngineOn() && getThrottle() > 0.3f && getFuel() > 0) {
            double[] rear = VehiclePhysicsEngine.localToWorldOffset(getYRot(), getPitchAngle(), getRollAngle(), 0, 0.9, -4.2);
            this.level().addParticle(ParticleTypes.FLAME,
                    getX() + rear[0], getY() + rear[1], getZ() + rear[2],
                    0, 0, 0);
            if (getThrottle() > 0.7f) {
                this.level().addParticle(ParticleTypes.SMOKE,
                        getX() + rear[0], getY() + rear[1], getZ() + rear[2],
                        0, 0.02, 0);
            }
        } else if (def.category() == VehicleCategory.HELICOPTER && getRotorSpeed() > 0.5f && this.onGround()) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double r = 1.5 + this.random.nextDouble() * 2.5;
            this.level().addParticle(ParticleTypes.CLOUD,
                    getX() + Math.cos(angle) * r,
                    getY() + 0.15,
                    getZ() + Math.sin(angle) * r,
                    Math.cos(angle) * 0.12, 0.02, Math.sin(angle) * 0.12);
        }
    }

    private void tickServer() {
        VehicleDefinition def = getDefinition();
        reconcileSeatAssignments();

        if (flareCooldown > 0) flareCooldown--;

        // Gather pilot control input (seat 0)
        Entity pilotEntity = getEntityInSeat(0);
        boolean hasPilot = pilotEntity instanceof Player;
        VehicleControlInput pilotInput = hasPilot
                ? seatInputs.getOrDefault(pilotEntity.getUUID(), VehicleControlInput.IDLE)
                : VehicleControlInput.IDLE;

        // Sync physics state from entity before stepping
        Vec3 curVel = this.getDeltaMovement();
        physicsState.vx = curVel.x;
        physicsState.vy = curVel.y;
        physicsState.vz = curVel.z;
        physicsState.yaw = this.getYRot();
        physicsState.onGround = this.onGround();
        physicsState.fuel = getFuel();
        physicsState.hoverMode = isHoverMode();
        physicsState.landingGear = isLandingGearDown();
        physicsState.engineOn = isEngineOn();

        double preSpeed = curVel.length();
        VehiclePhysicsEngine.step(def, physicsState, pilotInput, hasPilot);

        // Apply movement
        Vec3 nextVel = new Vec3(physicsState.vx, physicsState.vy, physicsState.vz);
        this.setDeltaMovement(nextVel);
        this.setYRot(physicsState.yaw);
        this.move(MoverType.SELF, nextVel);

        // High-speed crash damage for aircraft
        if (def.category().isAircraft() && this.horizontalCollision && preSpeed > 0.85) {
            float crashDamage = (float) ((preSpeed - 0.75) * 45.0);
            this.hurt(this.damageSources().flyIntoWall(), crashDamage);
        }

        // Write updated physics state into SynchedEntityData
        this.entityData.set(DATA_FUEL, physicsState.fuel);
        this.entityData.set(DATA_THROTTLE, physicsState.throttle);
        this.entityData.set(DATA_ROTOR_SPEED, physicsState.rotorSpeed);
        this.entityData.set(DATA_PITCH, physicsState.pitch);
        this.entityData.set(DATA_ROLL, physicsState.roll);
        this.entityData.set(DATA_TURRET_YAW, physicsState.turretYaw);
        this.entityData.set(DATA_TURRET_PITCH, physicsState.turretPitch);
        this.entityData.set(DATA_STALLING, physicsState.stalling);

        // Tick weapons, lock-on targeting, and firing for every occupied seat
        tickWeaponsAndTargeting(def);

        // Ambient rotor / engine sound pulse (supports custom resource pack engineSound overrides)
        soundTickCounter++;
        if (isEngineOn() && getFuel() > 0) {
            SoundEvent customEngine = (def.engineSound() != null && !def.engineSound().isBlank())
                    ? BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.tryParse(def.engineSound())).orElse(null)
                    : null;
            if (def.category() == VehicleCategory.HELICOPTER && getRotorSpeed() > 0.3f && soundTickCounter % 8 == 0) {
                SoundEvent snd = customEngine != null ? customEngine : SoundEvents.ELYTRA_FLYING;
                this.level().playSound(null, getX(), getY(), getZ(),
                        snd, SoundSource.NEUTRAL, 0.35f * getRotorSpeed(), 0.55f + 0.3f * getRotorSpeed());
            } else if (def.category() == VehicleCategory.PLANE && getThrottle() > 0.25f && soundTickCounter % 12 == 0) {
                SoundEvent snd = customEngine != null ? customEngine : SoundEvents.FIREWORK_ROCKET_LAUNCH;
                this.level().playSound(null, getX(), getY(), getZ(),
                        snd, SoundSource.NEUTRAL, 0.2f * getThrottle(), 0.4f + 0.4f * getThrottle());
            } else if (customEngine != null && def.category() == VehicleCategory.TANK && getThrottle() > 0.1f && soundTickCounter % 12 == 0) {
                this.level().playSound(null, getX(), getY(), getZ(),
                        customEngine, SoundSource.NEUTRAL, 0.3f, 0.7f + 0.2f * getThrottle());
            }
        }
    }

    private void tickWeaponsAndTargeting(VehicleDefinition def) {
        // Tick all weapon slot cooldowns & reloads
        for (List<WeaponSlotState> slots : seatWeapons.values()) {
            for (WeaponSlotState slot : slots) {
                VehicleDataRegistry.getWeapon(slot.getWeaponId()).ifPresent(slot::tick);
            }
        }

        boolean anyLockScannerActive = false;

        for (int seatIdx = 0; seatIdx < def.seats().size(); seatIdx++) {
            Entity rider = getEntityInSeat(seatIdx);
            if (!(rider instanceof Player player)) continue;

            WeaponSlotState activeSlot = getActiveWeaponSlot(seatIdx);
            if (activeSlot == null) continue;
            Optional<WeaponDefinition> optWeapon = VehicleDataRegistry.getWeapon(activeSlot.getWeaponId());
            if (optWeapon.isEmpty()) continue;
            WeaponDefinition weapon = optWeapon.get();

            VehicleControlInput input = seatInputs.getOrDefault(player.getUUID(), VehicleControlInput.IDLE);
            SeatDefinition seat = def.seats().get(seatIdx);

            // Compute firing aim yaw/pitch
            float aimYaw;
            float aimPitch;
            if (seat.turretBound() || def.hasTurret()) {
                aimYaw = (seatIdx == 0) ? getTurretYaw() : input.aimYaw();
                aimPitch = (seatIdx == 0) ? getTurretPitch() : Mth.clamp(input.aimPitch(), -seat.maxPitch(), -seat.minPitch());
            } else {
                aimYaw = this.getYRot();
                aimPitch = getPitchAngle();
            }

            // Lock-on scanner for pilot or primary gunner using a lock-on missile
            if (weapon.requiresLockOn() && !anyLockScannerActive) {
                anyLockScannerActive = true;
                updateLockOnScanner(player, weapon, aimYaw, aimPitch);
            }

            // Fire weapon if holding fire
            if (input.firing() && activeSlot.canFire()) {
                if (weapon.requiresLockOn() && (getLockedTargetId() < 0 || getLockProgress() < 1.0f)) {
                    // Require full lock for lock-on missiles
                    continue;
                }
                if (activeSlot.consumeShot(weapon)) {
                    fireWeapon(player, weapon, seat, aimYaw, aimPitch, weapon.requiresLockOn() ? getLockedTargetId() : -1);
                }
            }
        }

        if (!anyLockScannerActive) {
            lockCandidateId = -1;
            lockTicks = 0;
            this.entityData.set(DATA_LOCKED_TARGET, -1);
            this.entityData.set(DATA_LOCK_PROGRESS, 0.0f);
        }

        syncWeaponHudData(def);
    }

    private void updateLockOnScanner(Player shooter, WeaponDefinition weapon, float aimYaw, float aimPitch) {
        double[] look = VehiclePhysicsEngine.forwardVector(aimYaw, aimPitch);
        Vec3 origin = this.getBoundingBox().getCenter();

        AABB box = this.getBoundingBox().inflate(weapon.lockRange());
        List<Entity> candidates = this.level().getEntities(this, box, e -> {
            if (!e.isAlive() || e.isSpectator() || !e.isPickable()) return false;
            if (e == shooter || this.hasPassenger(e)) return false;
            if (!(e instanceof LivingEntity || e instanceof VehicleEntity)) return false;
            boolean airborne = !e.onGround();
            if (airborne && !weapon.canLockAir()) return false;
            if (!airborne && !weapon.canLockGround()) return false;
            Vec3 toTarget = e.getBoundingBox().getCenter().subtract(origin);
            return HomingGuidance.isWithinLockCone(
                    look[0], look[1], look[2],
                    toTarget.x, toTarget.y, toTarget.z,
                    weapon.lockRange(), weapon.lockConeDegrees());
        });

        // Pick closest angular match to crosshair
        Entity best = null;
        double bestScore = -2.0;
        for (Entity c : candidates) {
            Vec3 to = c.getBoundingBox().getCenter().subtract(origin).normalize();
            double dot = look[0] * to.x + look[1] * to.y + look[2] * to.z;
            if (dot > bestScore) {
                bestScore = dot;
                best = c;
            }
        }

        if (best != null) {
            if (best.getId() == lockCandidateId) {
                lockTicks = Math.min(weapon.lockTimeTicks(), lockTicks + 1);
            } else {
                lockCandidateId = best.getId();
                lockTicks = 1;
            }
            float progress = (float) lockTicks / (float) weapon.lockTimeTicks();
            this.entityData.set(DATA_LOCKED_TARGET, lockCandidateId);
            this.entityData.set(DATA_LOCK_PROGRESS, progress);

            // Radar beep sound cues
            if (lockTicks == weapon.lockTimeTicks()) {
                this.level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.8f);
            } else if (lockTicks % 6 == 0) {
                this.level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.45f, 1.1f + progress * 0.7f);
            }
        } else {
            lockCandidateId = -1;
            lockTicks = 0;
            this.entityData.set(DATA_LOCKED_TARGET, -1);
            this.entityData.set(DATA_LOCK_PROGRESS, 0.0f);
        }
    }

    private void fireWeapon(Player shooter, WeaponDefinition weapon, SeatDefinition seat,
                            float aimYaw, float aimPitch, int targetEntityId) {
        double[] muzzleWorld;
        if (seat.turretBound() || getDefinition().hasTurret()) {
            muzzleWorld = VehiclePhysicsEngine.localToWorldOffset(
                    aimYaw, aimPitch, 0.0f,
                    weapon.muzzleOffsetX(), weapon.muzzleOffsetY(), weapon.muzzleOffsetZ());
        } else {
            muzzleWorld = VehiclePhysicsEngine.localToWorldOffset(
                    this.getYRot(), getPitchAngle(), getRollAngle(),
                    weapon.muzzleOffsetX(), weapon.muzzleOffsetY(), weapon.muzzleOffsetZ());
        }
        Vec3 spawnPos = this.position().add(muzzleWorld[0], muzzleWorld[1], muzzleWorld[2]);

        for (int b = 0; b < weapon.burstCount(); b++) {
            float spreadYaw = aimYaw + (float) ((this.random.nextDouble() - 0.5) * 2.0 * weapon.spread());
            float spreadPitch = aimPitch + (float) ((this.random.nextDouble() - 0.5) * 2.0 * weapon.spread());
            double[] dir = VehiclePhysicsEngine.forwardVector(spreadYaw, spreadPitch);

            Vec3 vel;
            if (weapon.type() == WeaponType.BOMB) {
                // Bombs inherit aircraft momentum and drop downward
                vel = this.getDeltaMovement().add(0.0, -0.1, 0.0);
            } else {
                vel = new Vec3(dir[0], dir[1], dir[2]).scale(weapon.projectileSpeed())
                        .add(this.getDeltaMovement().scale(0.35));
            }

            VehicleProjectileEntity proj = VehicleProjectileEntity.create(
                    this.level(), shooter, this, weapon, spawnPos, vel, targetEntityId);
            this.level().addFreshEntity(proj);
        }

        // Recoil kickback
        if (weapon.recoil() > 0.0) {
            double[] dir = VehiclePhysicsEngine.forwardVector(aimYaw, aimPitch);
            this.setDeltaMovement(this.getDeltaMovement().add(
                    -dir[0] * weapon.recoil(),
                    -dir[1] * weapon.recoil() * 0.3,
                    -dir[2] * weapon.recoil()));
        }

        // Muzzle flash particles
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.FLAME, spawnPos.x, spawnPos.y, spawnPos.z, 3, 0.1, 0.1, 0.1, 0.04);
            sl.sendParticles(ParticleTypes.SMOKE, spawnPos.x, spawnPos.y, spawnPos.z, 2, 0.1, 0.1, 0.1, 0.02);
        }

        // Play configured sound
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.tryParse(weapon.soundId()))
                .orElse(SoundEvents.FIREWORK_ROCKET_LAUNCH);
        float pitch = weapon.type() == WeaponType.CANNON ? 0.65f
                : weapon.type() == WeaponType.MACHINE_GUN ? 1.55f : 1.0f;
        this.level().playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, sound, SoundSource.PLAYERS, 1.3f, pitch);
    }

    private void syncWeaponHudData(VehicleDefinition def) {
        // Format: seatIdx|weaponId|ammo|maxAmmo|reloadProg;...
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s < def.seats().size(); s++) {
            WeaponSlotState slot = getActiveWeaponSlot(s);
            if (slot != null) {
                if (!sb.isEmpty()) sb.append(';');
                sb.append(s).append('|')
                        .append(slot.getWeaponId()).append('|')
                        .append(slot.getAmmo()).append('|')
                        .append(slot.getMaxAmmo()).append('|')
                        .append(String.format(java.util.Locale.ROOT, "%.2f", slot.getReloadProgress()));
            }
        }
        this.entityData.set(DATA_WEAPON_HUD, sb.toString());
    }

    @Nullable
    public WeaponSlotState getActiveWeaponSlot(int seatIdx) {
        List<WeaponSlotState> slots = seatWeapons.get(seatIdx);
        if (slots == null || slots.isEmpty()) return null;
        int idx = seatSelectedWeapon.getOrDefault(seatIdx, 0);
        if (idx < 0 || idx >= slots.size()) idx = 0;
        return slots.get(idx);
    }

    // --- Multi-Seat Passenger Management ---
    private void reconcileSeatAssignments() {
        List<Entity> passengers = this.getPassengers();
        // Remove stale entries
        seatEntityIds.entrySet().removeIf(e -> passengers.stream().noneMatch(p -> p.getId() == e.getValue()));
        // Assign any unassigned passenger to first free seat
        int maxSeats = getDefinition().getMaxPassengers();
        for (Entity p : passengers) {
            if (!seatEntityIds.containsValue(p.getId())) {
                for (int s = 0; s < maxSeats; s++) {
                    if (!seatEntityIds.containsKey(s)) {
                        seatEntityIds.put(s, p.getId());
                        break;
                    }
                }
            }
        }
        // Serialize seat map for client positioning & HUD: "0:12,1:45"
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, Integer> e : seatEntityIds.entrySet()) {
            if (!sb.isEmpty()) sb.append(',');
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        this.entityData.set(DATA_SEAT_MAP, sb.toString());
    }

    public int getSeatIndex(Entity passenger) {
        String map = this.entityData.get(DATA_SEAT_MAP);
        if (!map.isEmpty()) {
            for (String pair : map.split(",")) {
                String[] kv = pair.split(":");
                if (kv.length == 2) {
                    try {
                        int seat = Integer.parseInt(kv[0]);
                        int eid = Integer.parseInt(kv[1]);
                        if (eid == passenger.getId()) return seat;
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return this.getPassengers().indexOf(passenger);
    }

    @Nullable
    public Entity getEntityInSeat(int seatIdx) {
        Integer eid = seatEntityIds.get(seatIdx);
        if (eid == null) return null;
        for (Entity p : this.getPassengers()) {
            if (p.getId() == eid) return p;
        }
        return null;
    }

    public void switchSeat(Player player) {
        int currentSeat = getSeatIndex(player);
        int maxSeats = getDefinition().getMaxPassengers();
        if (maxSeats <= 1 || currentSeat < 0) return;

        for (int offset = 1; offset < maxSeats; offset++) {
            int candidate = (currentSeat + offset) % maxSeats;
            if (!seatEntityIds.containsKey(candidate)) {
                seatEntityIds.remove(currentSeat);
                seatEntityIds.put(candidate, player.getId());
                reconcileSeatAssignments();
                SeatDefinition newSeat = getDefinition().getSeat(candidate);
                player.displayClientMessage(Component.literal("Switched to Seat " + (candidate + 1) + ": " + newSeat.name())
                        .withStyle(ChatFormatting.AQUA), true);
                return;
            }
        }
        player.displayClientMessage(Component.literal("No other seats available!").withStyle(ChatFormatting.RED), true);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < getDefinition().getMaxPassengers();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        seatInputs.remove(passenger.getUUID());
        seatEntityIds.entrySet().removeIf(e -> e.getValue() == passenger.getId());
        if (!this.level().isClientSide()) {
            reconcileSeatAssignments();
        }
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        if (!this.hasPassenger(passenger)) return;
        int seatIdx = Math.max(0, getSeatIndex(passenger));
        VehicleDefinition def = getDefinition();
        SeatDefinition seat = def.getSeat(seatIdx);

        float useYaw = (seat.turretBound() && def.hasTurret()) ? getTurretYaw() : this.getYRot();
        float usePitch = (seat.turretBound() && def.hasTurret()) ? 0.0f : getPitchAngle();
        float useRoll = (seat.turretBound() && def.hasTurret()) ? 0.0f : getRollAngle();

        double[] offset = VehiclePhysicsEngine.localToWorldOffset(
                useYaw, usePitch, useRoll,
                seat.offsetX(), seat.offsetY(), seat.offsetZ());

        moveFunction.accept(passenger,
                this.getX() + offset[0],
                this.getY() + offset[1],
                this.getZ() + offset[2]);
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        Entity pilot = getEntityInSeat(0);
        if (pilot instanceof LivingEntity living) return living;
        Entity first = this.getFirstPassenger();
        return first instanceof LivingEntity living ? living : null;
    }

    // --- Interactions: Wrench, Fuel Can, Ammo Box, Boarding ---
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        VehicleDefinition def = getDefinition();

        // Wrench: Repair or Shift+Right-Click to pack up empty vehicle
        if (stack.getItem() instanceof WrenchItem) {
            if (!this.level().isClientSide()) {
                if (player.isSecondaryUseActive()) {
                    if (!this.getPassengers().isEmpty()) {
                        player.displayClientMessage(Component.literal("Empty the vehicle before packing it up!")
                                .withStyle(ChatFormatting.RED), true);
                        return InteractionResult.FAIL;
                    }
                    ItemStack packed = VehicleSpawnItem.createPackedStack(
                            ModItems.getVehicleSpawnItem(getVehicleId()),
                            getVehicleHealth(),
                            getFuel());
                    if (!player.getInventory().add(packed)) {
                        this.spawnAtLocation(packed);
                    }
                    this.level().playSound(null, getX(), getY(), getZ(),
                            SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 1.3f);
                    this.discard();
                    player.displayClientMessage(Component.literal("Packed " + def.displayName() + " into inventory!")
                            .withStyle(ChatFormatting.GREEN), true);
                    return InteractionResult.SUCCESS;
                } else {
                    float hp = getVehicleHealth();
                    if (hp >= def.maxHealth()) {
                        player.displayClientMessage(Component.literal(def.displayName() + " is already at full hull integrity.")
                                .withStyle(ChatFormatting.GREEN), true);
                        return InteractionResult.SUCCESS;
                    }
                    float repaired = Math.min(def.maxHealth(), hp + 35.0f);
                    setVehicleHealth(repaired);
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 1.2, getZ(), 12, 0.8, 0.5, 0.8, 0.05);
                    }
                    this.level().playSound(null, getX(), getY(), getZ(),
                            SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.7f, 1.2f);
                    player.displayClientMessage(Component.literal(String.format("Repaired %s (%.0f / %.0f HP)",
                            def.displayName(), repaired, def.maxHealth())).withStyle(ChatFormatting.GREEN), true);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }

        // Fuel Can: Refuel vehicle
        if (stack.getItem() instanceof FuelCanItem) {
            if (!this.level().isClientSide()) {
                float cur = getFuel();
                if (cur >= def.maxFuel()) {
                    player.displayClientMessage(Component.literal("Fuel tank is already full!")
                            .withStyle(ChatFormatting.YELLOW), true);
                    return InteractionResult.SUCCESS;
                }
                float added = Math.min(def.maxFuel() - cur, 350.0f);
                setFuel(cur + added);
                if (!player.getAbilities().instabuild) {
                    stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                }
                this.level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1.0f, 0.9f);
                player.displayClientMessage(Component.literal(String.format("Refueled %s (%.0f / %.0f)",
                        def.displayName(), getFuel(), def.maxFuel())).withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }

        // Ammo Box: Resupply weapons & flares
        if (stack.getItem() instanceof AmmoBoxItem) {
            if (!this.level().isClientSide()) {
                resupplyAllWeapons();
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
                player.displayClientMessage(Component.literal("Resupplied all weapons & flares for " + def.displayName() + "!")
                        .withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide());
        }

        // Otherwise mount the vehicle
        if (!this.level().isClientSide()) {
            if (player.startRiding(this)) {
                reconcileSeatAssignments();
                int seatIdx = getSeatIndex(player);
                SeatDefinition seat = def.getSeat(Math.max(0, seatIdx));
                player.displayClientMessage(Component.literal("Boarded " + def.displayName() + " [" + seat.name() + "]")
                        .withStyle(ChatFormatting.GREEN), true);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    public void resupplyAllWeapons() {
        VehicleDefinition def = getDefinition();
        for (List<WeaponSlotState> slots : seatWeapons.values()) {
            for (WeaponSlotState slot : slots) {
                VehicleDataRegistry.getWeapon(slot.getWeaponId()).ifPresent(slot::resupply);
            }
        }
        this.entityData.set(DATA_FLARES, def.maxFlares());
        syncWeaponHudData(def);
    }

    // --- Damage & Destruction ---
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source) || this.level().isClientSide() || this.isRemoved()) {
            return false;
        }
        // Prevent passengers from accidentally punching their own vehicle
        if (source.getEntity() != null && this.hasPassenger(source.getEntity()) && source.isDirect()) {
            return false;
        }

        VehicleDefinition def = getDefinition();
        float armorMitigation = 1.0f - (def.armor() / (def.armor() + 25.0f));
        float actualDamage = Math.max(1.0f, amount * armorMitigation);
        float newHp = getVehicleHealth() - actualDamage;
        setVehicleHealth(newHp);

        this.level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.IRON_GOLEM_HURT, SoundSource.NEUTRAL, 1.0f, 0.8f);

        if (newHp <= 0.0f) {
            destroyVehicle();
        }
        return true;
    }

    private void destroyVehicle() {
        this.ejectPassengers();
        this.level().explode(this, getX(), getY() + 1.0, getZ(), 3.8f, false, Level.ExplosionInteraction.NONE);
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = Math.max(steps, 2);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return distSq < 256.0 * 256.0;
    }

    // --- NBT Persistence ---
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("VehicleId")) {
            setVehicleId(tag.getString("VehicleId"));
        }
        if (tag.contains("Health")) {
            setVehicleHealth(tag.getFloat("Health"));
        }
        if (tag.contains("Fuel")) {
            setFuel(tag.getFloat("Fuel"));
        }
        if (tag.contains("Flares")) {
            this.entityData.set(DATA_FLARES, tag.getInt("Flares"));
        }
        if (tag.contains("HoverMode")) {
            boolean h = tag.getBoolean("HoverMode");
            this.entityData.set(DATA_HOVER_MODE, h);
            this.physicsState.hoverMode = h;
        }
        if (tag.contains("LandingGear")) {
            boolean g = tag.getBoolean("LandingGear");
            this.entityData.set(DATA_LANDING_GEAR, g);
            this.physicsState.landingGear = g;
        }
        if (tag.contains("EngineOn")) {
            boolean e = tag.getBoolean("EngineOn");
            this.entityData.set(DATA_ENGINE_ON, e);
            this.physicsState.engineOn = e;
        }
        this.physicsState.yaw = this.getYRot();
        this.physicsState.turretYaw = tag.contains("TurretYaw") ? tag.getFloat("TurretYaw") : this.getYRot();
        this.entityData.set(DATA_TURRET_YAW, this.physicsState.turretYaw);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("VehicleId", getVehicleId());
        tag.putFloat("Health", getVehicleHealth());
        tag.putFloat("Fuel", getFuel());
        tag.putInt("Flares", getFlaresRemaining());
        tag.putBoolean("HoverMode", isHoverMode());
        tag.putBoolean("LandingGear", isLandingGearDown());
        tag.putBoolean("EngineOn", isEngineOn());
        tag.putFloat("TurretYaw", getTurretYaw());
    }
}
