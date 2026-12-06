package com.rotorandsteel.client.ui;

import com.rotorandsteel.client.RotorAndSteelKeyBindings;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Interactive tabbed Controls & Flight Manual UI for Rotor & Steel.
 * Auto-selects the tab matching the player's current vehicle, reads live keybindings,
 * draws visual keycap badges, and provides quick flight/combat/maintenance instructions.
 */
public class ControlsHelpScreen extends Screen {
    public enum HelpTab {
        HELICOPTER("HELI"),
        PLANE("PLANE"),
        TANK("TANK"),
        TURRET("AA"),
        WEAPONS("WEAPONS"),
        MAINTENANCE("TOOLS");

        final String label;
        HelpTab(String label) { this.label = label; }
    }

    private record ControlEntry(String keyBadge, String action, String detail) {}

    private HelpTab activeTab;
    @Nullable
    private final Screen parentScreen;
    private int boxX, boxY, boxW, boxH;

    public ControlsHelpScreen(@Nullable Screen parentScreen) {
        super(Component.literal("Rotor & Steel — Flight & Controls Guide"));
        this.parentScreen = parentScreen;
        this.activeTab = detectInitialTab();
    }

    private static HelpTab detectInitialTab() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof VehicleEntity v) {
            VehicleCategory cat = v.getDefinition().category();
            return switch (cat) {
                case HELICOPTER -> HelpTab.HELICOPTER;
                case PLANE -> HelpTab.PLANE;
                case TANK -> HelpTab.TANK;
                case TURRET -> HelpTab.TURRET;
            };
        }
        return HelpTab.HELICOPTER;
    }

    @Override
    protected void init() {
        super.init();
        this.boxW = Math.min(470, this.width - 28);
        this.boxH = Math.min(286, this.height - 28);
        this.boxX = (this.width - boxW) / 2;
        this.boxY = (this.height - boxH) / 2;
        rebuildButtons();
    }

    private void rebuildButtons() {
        this.clearWidgets();

        // Category tabs across the top
        int tx = boxX + 10;
        int ty = boxY + 26;
        int tabCount = HelpTab.values().length;
        int tabW = (boxW - 20 - (tabCount - 1) * 4) / tabCount;
        for (HelpTab tab : HelpTab.values()) {
            Button btn = Button.builder(Component.literal(tab.label), b -> {
                this.activeTab = tab;
                rebuildButtons();
            }).bounds(tx, ty, tabW, 18).build();
            btn.active = tab != this.activeTab;
            this.addRenderableWidget(btn);
            tx += tabW + 4;
        }

        // Bottom controls bar
        int by = boxY + boxH - 28;
        ClientUiConfig cfg = ClientUiConfig.get();
        this.addRenderableWidget(Button.builder(
                Component.literal("On-Screen Helper Card: " + (cfg.showControlHints ? "ON" : "OFF")),
                b -> {
                    cfg.toggleControlHints();
                    b.setMessage(Component.literal("On-Screen Helper Card: " + (cfg.showControlHints ? "ON" : "OFF")));
                }).bounds(boxX + 10, by, 168, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("HUD Theme: " + cfg.hudTheme.label),
                b -> {
                    cfg.cycleTheme();
                    b.setMessage(Component.literal("HUD Theme: " + cfg.hudTheme.label));
                }).bounds(boxX + 184, by, 134, 20).build());

        String backLabel = parentScreen != null ? "Back" : "Close";
        this.addRenderableWidget(Button.builder(Component.literal(backLabel), b -> this.onClose())
                .bounds(boxX + boxW - 72, by, 62, 20).build());
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && parentScreen != null) {
            this.minecraft.setScreen(parentScreen);
        } else {
            super.onClose();
        }
    }

    private static String keyName(KeyMapping key) {
        if (key == null) return "?";
        String s = key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        if (s.equals("LEFT CONTROL")) return "L-CTRL";
        if (s.equals("LEFT SHIFT")) return "L-SHIFT";
        if (s.equals("SPACE")) return "SPACE";
        return s.length() > 8 ? s.substring(0, 8) : s;
    }

    private List<ControlEntry> getEntriesForTab(HelpTab tab) {
        Minecraft mc = Minecraft.getInstance();
        String up = keyName(mc.options.keyUp);
        String down = keyName(mc.options.keyDown);
        String left = keyName(mc.options.keyLeft);
        String right = keyName(mc.options.keyRight);
        String climb = keyName(mc.options.keyJump);
        String desc = keyName(RotorAndSteelKeyBindings.KEY_DESCEND);
        String fire = keyName(RotorAndSteelKeyBindings.KEY_FIRE);
        String cycle = keyName(RotorAndSteelKeyBindings.KEY_CYCLE_WEAPON);
        String reload = keyName(RotorAndSteelKeyBindings.KEY_RELOAD);
        String flares = keyName(RotorAndSteelKeyBindings.KEY_FLARES);
        String hover = keyName(RotorAndSteelKeyBindings.KEY_HOVER_GEAR);
        String seat = keyName(RotorAndSteelKeyBindings.KEY_SWITCH_SEAT);
        String eng = keyName(RotorAndSteelKeyBindings.KEY_ENGINE);
        String console = keyName(RotorAndSteelKeyBindings.KEY_CREW_CONSOLE);
        String hangar = keyName(RotorAndSteelKeyBindings.KEY_HANGAR);
        String theme = keyName(RotorAndSteelKeyBindings.KEY_HUD_THEME);

        List<ControlEntry> list = new ArrayList<>();
        switch (tab) {
            case HELICOPTER -> {
                list.add(new ControlEntry(climb + " / " + desc, "Collective Up / Down", "Spools rotor RPM, climbs, and descends"));
                list.add(new ControlEntry(up + " / " + down, "Cyclic Pitch Forward / Back", "Tilts nose to accelerate forward or brake"));
                list.add(new ControlEntry(left + " / " + right, "Cyclic Roll / Strafe", "Banks and strafes laterally while airborne"));
                list.add(new ControlEntry("MOUSE", "Tail Rotor Yaw & Aim", "Smoothly turns heading toward your look direction"));
                list.add(new ControlEntry(hover, "Toggle Auto-Hover", "Stabilizes pitch, roll, and altitude automatically"));
                list.add(new ControlEntry(seat + " / " + console, "Switch Seat / Crew Console", "Swap between Pilot, Gunner & Door Gunner seats"));
                list.add(new ControlEntry(eng + " / SHIFT", "Engine Power / Dismount", "Cut engine or press Left Shift to exit helicopter"));
            }
            case PLANE -> {
                list.add(new ControlEntry(climb + " / " + desc, "Throttle Up / Down", "Adjusts jet afterburner thrust (0% to 100%)"));
                list.add(new ControlEntry(up + " / " + down, "Fine Throttle Control", "Also increases/decreases thrust during flight"));
                list.add(new ControlEntry(left + " / " + right, "Bank Roll / Ground Steer", "Banks to turn in flight; steers rudder on runway"));
                list.add(new ControlEntry("MOUSE", "Elevator Pitch & Aim", "Pull up to climb/takeoff; push down to dive"));
                list.add(new ControlEntry(hover, "Retract / Lower Landing Gear", "Retract gear after takeoff to reduce air drag"));
                list.add(new ControlEntry("STALL", "Stall Recovery", "Stay above stall speed! If stalling, boost throttle"));
                list.add(new ControlEntry(flares + " / " + eng, "Deploy Flares / Engine", "Break missile locks with flares or cut engine"));
            }
            case TANK -> {
                list.add(new ControlEntry(up + " / " + down, "Tracked Drive Forward / Reverse", "Climbs 1-block slopes and rough terrain easily"));
                list.add(new ControlEntry(left + " / " + right, "Hull Pivot Steering", "Rotates tank hull in place or while moving"));
                list.add(new ControlEntry("MOUSE", "Independent 360° Turret", "Slews armored turret & elevates 120mm cannon"));
                list.add(new ControlEntry("LMB / " + fire, "Fire Cannon / Machine Gun", "Fires main 120mm shell or coaxial/roof .50 cal"));
                list.add(new ControlEntry(cycle + " / " + reload, "Switch Weapon / Reload", "Swap between 120mm Cannon and M2HB .50 Cal"));
                list.add(new ControlEntry(seat + " / " + console, "Switch Crew Seat", "Jump between Driver/Gunner and Commander MG"));
                list.add(new ControlEntry(flares, "Smoke / Countermeasures", "Ejects thermal decoys against incoming ATGMs"));
            }
            case TURRET -> {
                list.add(new ControlEntry("MOUSE", "360° High-Angle Tracking", "Slews turret rapidly from -15° up to +82° skyward"));
                list.add(new ControlEntry("LMB / " + fire, "Fire Vulcan AA / Stinger SAM", "Shred aircraft with 20mm rotary cannon or SAMs"));
                list.add(new ControlEntry(cycle, "Switch AA Weapon", "Toggle M61 Vulcan 20mm & FIM-92 Stinger SAM"));
                list.add(new ControlEntry("LOCK-ON", "SAM Target Acquisition", "Keep crosshair on airborne/ground target until LOCKED"));
                list.add(new ControlEntry(reload, "Manual Reload", "Top off ammunition drum or Stinger tubes early"));
                list.add(new ControlEntry(console, "Avionics & Radar Console", "Adjust radar zoom (0.5x–1.5x) & HUD color theme"));
            }
            case WEAPONS -> {
                list.add(new ControlEntry("LMB / " + fire, "Fire Active Weapon", "Hold for full-auto autocannons & rocket pods"));
                list.add(new ControlEntry(cycle, "Cycle Seat Weapon", "Switch between Guns, Rockets, Missiles & Bombs"));
                list.add(new ControlEntry(reload, "Manual Reload", "Reload magazine before it runs empty"));
                list.add(new ControlEntry("LOCK-ON", "Homing Missiles (Hellfire/AIM-9)", "Keep enemy inside reticle until red << LOCKED >>"));
                list.add(new ControlEntry(flares, "Deploy Countermeasure Flares", "Lures incoming homing missiles off course!"));
                list.add(new ControlEntry(hangar + " / " + theme, "Hangar Browser / HUD Theme", "Browse all packs/weapons or swap HUD color"));
                list.add(new ControlEntry(console, "Crew & Avionics Console", "Direct click-to-equip weapons & seat switcher"));
            }
            case MAINTENANCE -> {
                list.add(new ControlEntry("R-CLICK", "Mechanic's Wrench (Repair)", "Restores +35 Hull HP with metallic sparks"));
                list.add(new ControlEntry("SHIFT+RC", "Wrench (Pack Up Vehicle)", "Packs an EMPTY vehicle into an item keeping HP & Fuel!"));
                list.add(new ControlEntry("R-CLICK", "Aviation Fuel Can", "Adds +350 fuel (4 uses per canister)"));
                list.add(new ControlEntry("R-CLICK", "Ammo & Flare Crate", "Fully resupplies every seat's weapons and flares"));
                list.add(new ControlEntry("R-CLICK", "Tactical Hangar Tablet", "Opens Hangar & Custom Resource Pack Browser (" + hangar + ")"));
                list.add(new ControlEntry("/rs", "Quick Admin Commands", "/rs list | spawn <id> | give <id> | repair | refuel"));
                list.add(new ControlEntry("F3 + T", "Hot-Reload Custom Packs", "Instantly refreshes custom .obj models & .png skins"));
            }
        }
        return list;
    }

    private String getQuickTip(HelpTab tab) {
        return switch (tab) {
            case HELICOPTER -> "TIP: Hold SPACE until rotor RPM hits 100%, leave Auto-Hover [H] ON for easy hovering, and tap W to glide forward.";
            case PLANE -> "TIP: Hold SPACE for 100% throttle on flat ground, gently pull mouse UP above 45 kt, then press H to raise landing gear!";
            case TANK -> "TIP: Your turret turns independently of the tank hull—circle enemies with WASD while keeping your cannon aimed on target.";
            case TURRET -> "TIP: Watch the top-right radar for incoming vehicles (yellow) or mobs (red), then lock on with Stinger SAMs [G].";
            case WEAPONS -> "TIP: If the red MISSILE WARNING flashes on your HUD, hit X immediately to launch flares and break the missile's lock!";
            case MAINTENANCE -> "TIP: Always pack empty vehicles with Shift + Right-Click Wrench before logging off or moving base!";
        };
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        HudTheme theme = ClientUiConfig.get().hudTheme;

        // Main military frame
        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xE607110B);
        g.renderOutline(boxX, boxY, boxW, boxH, theme.primary);

        // Title bar
        g.drawString(this.font, "ROTOR & STEEL // FLIGHT & CONTROLS GUIDE", boxX + 12, boxY + 9, theme.primary, false);
        String badge = "[" + activeTab.name() + "]";
        int bw = this.font.width(badge);
        g.drawString(this.font, badge, boxX + boxW - bw - 12, boxY + 9, theme.accent, false);

        // Entries table
        int listTop = boxY + 52;
        int rowH = 24;
        List<ControlEntry> entries = getEntriesForTab(activeTab);
        for (int i = 0; i < entries.size(); i++) {
            ControlEntry e = entries.get(i);
            int ry = listTop + i * rowH;
            int rowBg = (i % 2 == 0) ? 0x660C1F14 : 0x4408150D;
            g.fill(boxX + 10, ry, boxX + boxW - 10, ry + rowH - 2, rowBg);

            // Stylized keyboard keycap pill with generous width
            int keyW = Math.max(88, this.font.width(e.keyBadge) + 12);
            int kx = boxX + 14;
            int ky = ry + 3;
            g.fill(kx, ky, kx + keyW, ky + 15, 0xDD122B1C);
            g.renderOutline(kx, ky, keyW, 15, theme.primary);
            int kw = this.font.width(e.keyBadge);
            g.drawString(this.font, e.keyBadge, kx + (keyW - kw) / 2, ky + 4, theme.primary, false);

            // Action title & concise explanation
            int textX = Math.max(boxX + 114, kx + keyW + 10);
            g.drawString(this.font, e.action, textX, ry + 2, 0xFFEBF7EE, false);
            g.drawString(this.font, e.detail, textX, ry + 12, theme.dim, false);
        }

        // Bottom tactical tip callout box
        int tipY = boxY + boxH - 58;
        g.fill(boxX + 10, tipY, boxX + boxW - 10, tipY + 24, 0x99142818);
        g.renderOutline(boxX + 10, tipY, boxW - 20, 24, theme.accent);
        String tip = getQuickTip(activeTab);
        drawWrappedSingleOrTwoLine(g, tip, boxX + 16, tipY + 4, boxW - 32, theme.accent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawWrappedSingleOrTwoLine(GuiGraphics g, String text, int x, int y, int maxWidth, int color) {
        if (this.font.width(text) <= maxWidth) {
            g.drawString(this.font, text, x, y + 4, color, false);
            return;
        }
        String[] words = text.split(" ");
        StringBuilder line1 = new StringBuilder();
        StringBuilder line2 = new StringBuilder();
        boolean onFirst = true;
        for (String w : words) {
            if (onFirst) {
                String candidate = line1.isEmpty() ? w : line1 + " " + w;
                if (this.font.width(candidate) <= maxWidth) {
                    line1.setLength(0);
                    line1.append(candidate);
                } else {
                    onFirst = false;
                    line2.append(w);
                }
            } else {
                if (!line2.isEmpty()) line2.append(' ');
                line2.append(w);
            }
        }
        g.drawString(this.font, line1.toString(), x, y, color, false);
        g.drawString(this.font, line2.toString(), x, y + 10, color, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
