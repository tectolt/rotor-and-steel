package com.rotorandsteel.client;

import com.rotorandsteel.client.ui.ClientUiConfig;
import com.rotorandsteel.client.ui.ControlsHelpScreen;
import com.rotorandsteel.client.ui.VehicleCrewScreen;
import com.rotorandsteel.client.ui.VehicleHangarScreen;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.network.VehicleActionPayload;
import com.rotorandsteel.network.VehicleControlPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class VehicleInputHandler {
    private VehicleInputHandler() {}

    public static void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) {
            return;
        }

        // Global Hangar & Pack Browser hotkey (works on foot or in vehicle)
        while (RotorAndSteelKeyBindings.KEY_HANGAR.consumeClick()) {
            mc.setScreen(new VehicleHangarScreen());
            return;
        }

        // Global Controls & Flight Guide hotkey (auto-selects current vehicle tab)
        while (RotorAndSteelKeyBindings.KEY_CONTROLS_HELP.consumeClick()) {
            mc.setScreen(new ControlsHelpScreen(null));
            return;
        }

        // Quick HUD theme switcher
        while (RotorAndSteelKeyBindings.KEY_HUD_THEME.consumeClick()) {
            ClientUiConfig.get().cycleTheme();
            player.displayClientMessage(
                    Component.literal("HUD Theme: " + ClientUiConfig.get().hudTheme.label)
                            .withStyle(ChatFormatting.GREEN), true);
        }

        if (!(player.getVehicle() instanceof VehicleEntity vehicle)) {
            return;
        }

        // Open In-Vehicle Crew & Avionics Console
        while (RotorAndSteelKeyBindings.KEY_CREW_CONSOLE.consumeClick()) {
            mc.setScreen(new VehicleCrewScreen(vehicle));
            return;
        }

        // Read continuous flight / drive controls
        float forward = 0.0f;
        if (mc.options.keyUp.isDown()) forward += 1.0f;
        if (mc.options.keyDown.isDown()) forward -= 1.0f;

        float strafe = 0.0f;
        if (mc.options.keyRight.isDown()) strafe += 1.0f;
        if (mc.options.keyLeft.isDown()) strafe -= 1.0f;

        float collective = 0.0f;
        if (mc.options.keyJump.isDown()) collective += 1.0f;
        if (RotorAndSteelKeyBindings.KEY_DESCEND.isDown()) collective -= 1.0f;

        boolean firing = RotorAndSteelKeyBindings.KEY_FIRE.isDown() || mc.options.keyAttack.isDown();

        ClientPlayNetworking.send(new VehicleControlPayload(
                vehicle.getId(),
                forward,
                strafe,
                collective,
                0.0f,
                player.getYRot(),
                player.getXRot(),
                firing
        ));

        // Discrete action key presses
        while (RotorAndSteelKeyBindings.KEY_CYCLE_WEAPON.consumeClick()) {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "cycle_weapon"));
        }
        while (RotorAndSteelKeyBindings.KEY_FLARES.consumeClick()) {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "flares"));
        }
        while (RotorAndSteelKeyBindings.KEY_HOVER_GEAR.consumeClick()) {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "toggle_hover"));
        }
        while (RotorAndSteelKeyBindings.KEY_SWITCH_SEAT.consumeClick()) {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "switch_seat"));
        }
        while (RotorAndSteelKeyBindings.KEY_RELOAD.consumeClick()) {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "reload"));
        }
        while (RotorAndSteelKeyBindings.KEY_ENGINE.consumeClick()) {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "toggle_engine"));
        }
    }
}
