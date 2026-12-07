package com.rotorandsteel.client.sound;

import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * Smooth continuous looping 3D positional engine sound bound to a live VehicleEntity.
 * Dynamically scales pitch & volume from rotor RPM, jet throttle, and speed,
 * and stops cleanly when the engine shuts off, runs out of fuel, is destroyed, or goes out of range.
 */
public class VehicleEngineSoundInstance extends AbstractTickableSoundInstance {
    private final VehicleEntity vehicle;
    private float smoothVolume = 0.05f;
    private float smoothPitch = 0.7f;

    public VehicleEngineSoundInstance(VehicleEntity vehicle, SoundEvent soundEvent) {
        super(soundEvent, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.vehicle = vehicle;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.05f;
        this.pitch = 0.7f;
        this.x = vehicle.getX();
        this.y = vehicle.getY();
        this.z = vehicle.getZ();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (vehicle.isRemoved() || vehicle.isDestroyed() || mc.player == null) {
            this.stop();
            return;
        }

        double distSq = mc.player.distanceToSqr(vehicle);
        if (distSq > 72.0 * 72.0) {
            this.stop();
            return;
        }

        VehicleDefinition def = vehicle.getDefinition();
        boolean powered = vehicle.isEngineOn() && vehicle.getFuel() > 0.0f;
        float throttle = vehicle.getThrottle();
        float rpm = vehicle.getRotorSpeed();
        double speed = vehicle.getDeltaMovement().length();
        boolean occupied = !vehicle.getPassengers().isEmpty();

        if (!powered && rpm < 0.05f) {
            this.stop();
            return;
        }

        this.x = vehicle.getX();
        this.y = vehicle.getY();
        this.z = vehicle.getZ();

        float targetVol;
        float targetPitch;
        if (def.category() == VehicleCategory.HELICOPTER) {
            if (rpm < 0.04f && !occupied) {
                this.stop();
                return;
            }
            targetVol = Mth.clamp(0.10f + rpm * 0.65f, 0.0f, 0.78f);
            targetPitch = Mth.clamp(0.45f + rpm * 0.65f + (float) speed * 0.12f, 0.45f, 1.35f);
        } else if (def.category() == VehicleCategory.PLANE) {
            if (!occupied && throttle < 0.05f && speed < 0.04) {
                this.stop();
                return;
            }
            targetVol = Mth.clamp(0.14f + throttle * 0.68f, 0.0f, 0.85f);
            targetPitch = Mth.clamp(0.68f + throttle * 0.62f + (float) speed * 0.15f, 0.65f, 1.55f);
        } else {
            // Tank diesel/turbine
            if (!occupied && speed < 0.02) {
                this.stop();
                return;
            }
            targetVol = Mth.clamp(0.18f + throttle * 0.42f + (float) speed * 0.5f, 0.0f, 0.65f);
            targetPitch = Mth.clamp(0.75f + throttle * 0.38f + (float) speed * 0.45f, 0.72f, 1.30f);
        }

        // Slightly quieter inside the cockpit so weapons & comms stay crisp
        if (vehicle.hasPassenger(mc.player)) {
            targetVol *= 0.72f;
        }

        this.smoothVolume = Mth.lerp(0.18f, this.smoothVolume, targetVol);
        this.smoothPitch = Mth.lerp(0.15f, this.smoothPitch, targetPitch);
        this.volume = this.smoothVolume;
        this.pitch = this.smoothPitch;
    }
}
