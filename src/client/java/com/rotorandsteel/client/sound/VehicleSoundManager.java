package com.rotorandsteel.client.sound;

import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Manages one continuous looping VehicleEngineSoundInstance per active nearby VehicleEntity
 * so engine audio never stacks, pops, or lags behind fast jets & helicopters.
 */
public final class VehicleSoundManager {
    private static final Map<Integer, VehicleEngineSoundInstance> ACTIVE_LOOPS = new HashMap<>();

    private VehicleSoundManager() {}

    public static void onClientTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            ACTIVE_LOOPS.clear();
            return;
        }

        // Prune finished sound instances
        Iterator<Map.Entry<Integer, VehicleEngineSoundInstance>> it = ACTIVE_LOOPS.entrySet().iterator();
        while (it.hasNext()) {
            VehicleEngineSoundInstance inst = it.next().getValue();
            if (inst.isStopped() || !mc.getSoundManager().isActive(inst)) {
                it.remove();
            }
        }

        // Start loops for any nearby active vehicle that doesn't already have one playing
        AABB range = mc.player.getBoundingBox().inflate(64.0);
        List<VehicleEntity> nearby = mc.level.getEntitiesOfClass(VehicleEntity.class, range);
        for (VehicleEntity vehicle : nearby) {
            if (vehicle.isDestroyed() || ACTIVE_LOOPS.containsKey(vehicle.getId())) continue;
            VehicleDefinition def = vehicle.getDefinition();
            if (def.category() == VehicleCategory.TURRET) continue;

            boolean powered = vehicle.isEngineOn() && vehicle.getFuel() > 0.0f;
            boolean occupied = !vehicle.getPassengers().isEmpty();
            boolean shouldPlay = switch (def.category()) {
                case HELICOPTER -> (powered && occupied) || vehicle.getRotorSpeed() > 0.08f;
                case PLANE -> powered && (occupied || vehicle.getThrottle() > 0.06f);
                case TANK -> powered && occupied;
                case TURRET -> false;
            };
            if (!shouldPlay) continue;

            SoundEvent engineEvent = resolveEngineSound(def);
            VehicleEngineSoundInstance loop = new VehicleEngineSoundInstance(vehicle, engineEvent);
            ACTIVE_LOOPS.put(vehicle.getId(), loop);
            mc.getSoundManager().play(loop);
        }
    }

    private static SoundEvent resolveEngineSound(VehicleDefinition def) {
        if (def.engineSound() != null && !def.engineSound().isBlank()) {
            ResourceLocation customId = ResourceLocation.tryParse(def.engineSound());
            if (customId != null) {
                SoundEvent custom = BuiltInRegistries.SOUND_EVENT.getOptional(customId).orElse(null);
                if (custom != null) return custom;
            }
        }
        return switch (def.category()) {
            case HELICOPTER -> ModSounds.ENGINE_HELI_ROTOR;
            case PLANE -> ModSounds.ENGINE_JET_TURBINE;
            case TANK, TURRET -> ModSounds.ENGINE_TANK_DIESEL;
        };
    }
}
