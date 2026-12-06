package com.rotorandsteel.client.ui;

import com.rotorandsteel.data.SeatDefinition;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.data.WeaponDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.network.VehicleActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

import java.util.List;

/**
 * Interactive In-Vehicle Crew, Weapon Loadout & Avionics Console (opened with 'U' while seated).
 * Lets players click any empty seat to transfer seats, pick specific weapons, toggle engine/hover/gear,
 * deploy flares, and tune HUD theme & radar zoom on the fly.
 */
public class VehicleCrewScreen extends Screen {
    private final VehicleEntity vehicle;
    private int boxX, boxY, boxW, boxH;

    public VehicleCrewScreen(VehicleEntity vehicle) {
        super(Component.literal("Vehicle Tactical Console"));
        this.vehicle = vehicle;
    }

    @Override
    protected void init() {
        super.init();
        this.boxW = 380;
        this.boxH = 240;
        this.boxX = (this.width - boxW) / 2;
        this.boxY = (this.height - boxH) / 2;
        rebuildControls();
    }

    private void rebuildControls() {
        this.clearWidgets();
        if (this.minecraft == null || this.minecraft.player == null || !vehicle.hasPassenger(this.minecraft.player)) {
            this.onClose();
            return;
        }

        VehicleDefinition def = vehicle.getDefinition();
        int mySeat = Math.max(0, vehicle.getSeatIndex(this.minecraft.player));

        // Left column: Crew Seats (click to jump into any unoccupied seat)
        int seatY = boxY + 42;
        for (int i = 0; i < def.seats().size(); i++) {
            final int seatIdx = i;
            SeatDefinition seat = def.seats().get(i);
            Entity occupant = vehicle.getPassengerInSeatClient(i);
            String occLabel = occupant == null ? "OPEN"
                    : (occupant == this.minecraft.player ? "YOU" : occupant.getName().getString());
            String label = String.format("S%d %s [%s]", i + 1, seat.name(), occLabel);
            Button btn = Button.builder(Component.literal(label), b -> {
                ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "select_seat:" + seatIdx));
                this.onClose();
            }).bounds(boxX + 12, seatY + i * 24, 170, 20).build();
            btn.active = occupant == null;
            this.addRenderableWidget(btn);
        }

        // Right column: Current Seat Weapons (click to equip directly)
        SeatDefinition activeSeat = def.getSeat(mySeat);
        List<String> weaponIds = activeSeat.weaponIds();
        int wpnY = boxY + 42;
        for (int i = 0; i < weaponIds.size(); i++) {
            final int wIdx = i;
            String wId = weaponIds.get(i);
            WeaponDefinition wDef = VehicleDataRegistry.getWeapon(wId).orElse(null);
            String name = wDef != null ? wDef.displayName() : wId;
            if (wDef != null && wDef.requiresLockOn()) name += " [LOCK]";
            this.addRenderableWidget(Button.builder(Component.literal(name), b -> {
                ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "select_weapon:" + wIdx));
                this.onClose();
            }).bounds(boxX + 196, wpnY + i * 24, 172, 20).build());
        }

        // Bottom Avionics & HUD Row
        int row1Y = boxY + boxH - 60;
        int row2Y = boxY + boxH - 34;

        this.addRenderableWidget(Button.builder(
                Component.literal("Engine: " + (vehicle.isEngineOn() ? "ON" : "OFF")), b -> {
                    ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "toggle_engine"));
                    this.onClose();
                }).bounds(boxX + 12, row1Y, 84, 20).build());

        String modeLabel = def.canHover()
                ? ("Hover: " + (vehicle.isHoverMode() ? "ON" : "OFF"))
                : (def.category() == VehicleCategory.PLANE ? ("Gear: " + (vehicle.isLandingGearDown() ? "DN" : "UP")) : "Mode: N/A");
        Button modeBtn = Button.builder(Component.literal(modeLabel), b -> {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "toggle_hover"));
            this.onClose();
        }).bounds(boxX + 100, row1Y, 86, 20).build();
        modeBtn.active = def.canHover() || def.category() == VehicleCategory.PLANE;
        this.addRenderableWidget(modeBtn);

        this.addRenderableWidget(Button.builder(Component.literal("Reload Wpn"), b -> {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "reload"));
            this.onClose();
        }).bounds(boxX + 190, row1Y, 84, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Flares (" + vehicle.getFlaresRemaining() + ")"), b -> {
            ClientPlayNetworking.send(new VehicleActionPayload(vehicle.getId(), "flares"));
            this.onClose();
        }).bounds(boxX + 278, row1Y, 90, 20).build());

        // Row 2: Client HUD, Radar & Controls Guide
        ClientUiConfig cfg = ClientUiConfig.get();
        this.addRenderableWidget(Button.builder(Component.literal("HUD: " + cfg.hudTheme.label), b -> {
            cfg.cycleTheme();
            b.setMessage(Component.literal("HUD: " + cfg.hudTheme.label));
        }).bounds(boxX + 12, row2Y, 102, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal(String.format("Rdr: %.1fx", cfg.radarZoom)), b -> {
            cfg.cycleRadarZoom();
            b.setMessage(Component.literal(String.format("Rdr: %.1fx", cfg.radarZoom)));
        }).bounds(boxX + 118, row2Y, 64, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Helper: " + (cfg.showControlHints ? "ON" : "OFF")), b -> {
            cfg.toggleControlHints();
            b.setMessage(Component.literal("Helper: " + (cfg.showControlHints ? "ON" : "OFF")));
        }).bounds(boxX + 186, row2Y, 72, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Guide ?"), b -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new ControlsHelpScreen(this));
            }
        }).bounds(boxX + 262, row2Y, 54, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
                .bounds(boxX + 320, row2Y, 48, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        HudTheme theme = ClientUiConfig.get().hudTheme;
        VehicleDefinition def = vehicle.getDefinition();

        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xE608100C);
        g.renderOutline(boxX, boxY, boxW, boxH, theme.primary);

        // Header
        g.drawString(this.font, def.displayName().toUpperCase() + " // CREW & AVIONICS",
                boxX + 12, boxY + 10, theme.primary, false);
        String vitals = String.format("HP %.0f/%.0f  |  FUEL %.0f%%",
                vehicle.getVehicleHealth(), def.maxHealth(),
                (vehicle.getFuel() / Math.max(1.0f, def.maxFuel())) * 100.0f);
        int vw = this.font.width(vitals);
        g.drawString(this.font, vitals, boxX + boxW - vw - 12, boxY + 10, theme.accent, false);

        g.fill(boxX + 10, boxY + 24, boxX + boxW - 10, boxY + 25, theme.dim);
        g.drawString(this.font, "CREW SEATS (CLICK TO MOVE)", boxX + 12, boxY + 30, theme.dim, false);
        g.drawString(this.font, "SEAT WEAPONS (CLICK TO EQUIP)", boxX + 196, boxY + 30, theme.dim, false);
        g.fill(boxX + 10, boxY + boxH - 68, boxX + boxW - 10, boxY + boxH - 67, theme.dim);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
