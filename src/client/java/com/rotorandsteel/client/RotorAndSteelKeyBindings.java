package com.rotorandsteel.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class RotorAndSteelKeyBindings {
    private static final String CATEGORY = "key.categories.rotorandsteel";

    public static KeyMapping KEY_FIRE;
    public static KeyMapping KEY_CYCLE_WEAPON;
    public static KeyMapping KEY_FLARES;
    public static KeyMapping KEY_HOVER_GEAR;
    public static KeyMapping KEY_SWITCH_SEAT;
    public static KeyMapping KEY_RELOAD;
    public static KeyMapping KEY_ENGINE;
    public static KeyMapping KEY_DESCEND;
    public static KeyMapping KEY_HANGAR;
    public static KeyMapping KEY_CREW_CONSOLE;
    public static KeyMapping KEY_HUD_THEME;
    public static KeyMapping KEY_CONTROLS_HELP;

    private RotorAndSteelKeyBindings() {}

    public static void register() {
        KEY_FIRE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.fire", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY));
        KEY_CYCLE_WEAPON = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.cycle_weapon", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
        KEY_FLARES = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.flares", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY));
        KEY_HOVER_GEAR = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.hover_gear", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY));
        KEY_SWITCH_SEAT = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.switch_seat", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY));
        KEY_RELOAD = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));
        KEY_ENGINE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.engine", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY));
        KEY_DESCEND = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.descend", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_CONTROL, CATEGORY));
        KEY_HANGAR = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.hangar", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY));
        KEY_CREW_CONSOLE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.crew_console", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, CATEGORY));
        KEY_HUD_THEME = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.hud_theme", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY));
        KEY_CONTROLS_HELP = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.rotorandsteel.controls_help", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY));
    }
}
