package com.rotorandsteel.registry;

import com.rotorandsteel.RotorAndSteelMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * Registers all Rotor & Steel custom military engine, weapon, flare, and avionics SoundEvents.
 */
public final class ModSounds {
    private ModSounds() {}

    // Seamless looping engine tracks
    public static final SoundEvent ENGINE_HELI_ROTOR = register("engine.heli_rotor");
    public static final SoundEvent ENGINE_JET_TURBINE = register("engine.jet_turbine");
    public static final SoundEvent ENGINE_TANK_DIESEL = register("engine.tank_diesel");

    // Authentic weapon firing & ordnance effects
    public static final SoundEvent WEAPON_ROTARY_30MM = register("weapon.rotary_30mm");
    public static final SoundEvent WEAPON_ROTARY_20MM = register("weapon.rotary_20mm");
    public static final SoundEvent WEAPON_CHAINGUN_30MM = register("weapon.chaingun_30mm");
    public static final SoundEvent WEAPON_MINIGUN_762 = register("weapon.minigun_762");
    public static final SoundEvent WEAPON_HEAVY_MG_50CAL = register("weapon.heavy_mg_50cal");
    public static final SoundEvent WEAPON_CANNON_120MM = register("weapon.cannon_120mm");
    public static final SoundEvent WEAPON_ROCKET_LAUNCH = register("weapon.rocket_launch");
    public static final SoundEvent WEAPON_MISSILE_LAUNCH = register("weapon.missile_launch");
    public static final SoundEvent WEAPON_BOMB_RELEASE = register("weapon.bomb_release");
    public static final SoundEvent WEAPON_FLARE_POP = register("weapon.flare_pop");

    // Avionics / targeting cues
    public static final SoundEvent UI_LOCK_TONE = register("ui.lock_tone");

    private static SoundEvent register(String path) {
        ResourceLocation id = RotorAndSteelMod.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {
        // Static initialization registers all SoundEvents
    }
}
