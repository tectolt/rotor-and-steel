package com.rotorandsteel.client.ui;

import com.rotorandsteel.client.render.ObjModelLoader;
import com.rotorandsteel.data.SeatDefinition;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.data.WeaponDefinition;
import com.rotorandsteel.network.HangarSpawnPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Interactive Rotor & Steel Tactical Hangar & Custom Pack Browser Screen.
 * Lets players filter all built-in and custom datapack/resourcepack vehicles,
 * inspect specs, weapons, seats, custom .obj/.png pack status, switch HUD color themes,
 * refresh resource pack models, and deploy vehicles (Creative / OP).
 */
public class VehicleHangarScreen extends Screen {
    private enum Filter {
        ALL("ALL"),
        HELICOPTER("HELI"),
        PLANE("PLANE"),
        TANK("TANK"),
        TURRET("AA"),
        CUSTOM("CUSTOM");

        final String label;
        Filter(String label) { this.label = label; }
    }

    private Filter activeFilter = Filter.ALL;
    private final List<VehicleDefinition> filteredVehicles = new ArrayList<>();
    private int selectedIndex = 0;
    private int scrollOffset = 0;
    private String statusBanner = "";
    private long statusExpiryMs = 0;

    // Layout metrics
    private int leftPanelX, leftPanelY, leftPanelW, leftPanelH;
    private int rightPanelX, rightPanelY, rightPanelW, rightPanelH;

    public VehicleHangarScreen() {
        super(Component.literal("Rotor & Steel — Tactical Hangar"));
    }

    @Override
    protected void init() {
        super.init();
        int margin = 18;
        int totalW = Math.min(540, this.width - margin * 2);
        int totalH = Math.min(310, this.height - margin * 2);
        int originX = (this.width - totalW) / 2;
        int originY = (this.height - totalH) / 2;

        this.leftPanelX = originX;
        this.leftPanelY = originY + 26;
        this.leftPanelW = 165;
        this.leftPanelH = totalH - 54;

        this.rightPanelX = leftPanelX + leftPanelW + 8;
        this.rightPanelY = leftPanelY;
        this.rightPanelW = totalW - leftPanelW - 8;
        this.rightPanelH = leftPanelH;

        rebuildFilterList();
        rebuildHangarWidgets();
    }

    private void rebuildFilterList() {
        filteredVehicles.clear();
        for (VehicleDefinition def : VehicleDataRegistry.allVehicles()) {
            boolean matches = switch (activeFilter) {
                case ALL -> true;
                case HELICOPTER -> def.category() == VehicleCategory.HELICOPTER;
                case PLANE -> def.category() == VehicleCategory.PLANE;
                case TANK -> def.category() == VehicleCategory.TANK;
                case TURRET -> def.category() == VehicleCategory.TURRET;
                case CUSTOM -> !def.isBuiltIn() || def.hasCustomObj() || def.hasCustomTexture();
            };
            if (matches) {
                filteredVehicles.add(def);
            }
        }
        if (selectedIndex >= filteredVehicles.size()) {
            selectedIndex = Math.max(0, filteredVehicles.size() - 1);
        }
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, filteredVehicles.size() - 8)));
    }

    private void rebuildHangarWidgets() {
        this.clearWidgets();

        // Filter bar buttons across top-left
        int fx = leftPanelX;
        int fy = leftPanelY - 22;
        for (Filter f : Filter.values()) {
            int bw = f == Filter.CUSTOM ? 48 : 34;
            this.addRenderableWidget(Button.builder(Component.literal(f.label), btn -> {
                this.activeFilter = f;
                this.selectedIndex = 0;
                this.scrollOffset = 0;
                rebuildFilterList();
            }).bounds(fx, fy, bw, 18).build());
            fx += bw + 3;
        }

        // Bottom tactical action bar
        int by = leftPanelY + leftPanelH + 6;
        int bx = leftPanelX;
        boolean canDeploy = this.minecraft != null && this.minecraft.player != null
                && (this.minecraft.player.getAbilities().instabuild || this.minecraft.player.hasPermissions(2));

        Button giveBtn = Button.builder(Component.literal("Give Blueprint"), btn -> {
            VehicleDefinition sel = getSelected();
            if (sel != null) {
                ClientPlayNetworking.send(new HangarSpawnPayload(sel.id(), false));
                showStatus("Requested blueprint: " + sel.displayName());
            }
        }).bounds(bx, by, 92, 20).build();
        giveBtn.active = canDeploy && getSelected() != null;
        this.addRenderableWidget(giveBtn);

        Button deployBtn = Button.builder(Component.literal("Deploy Ahead"), btn -> {
            VehicleDefinition sel = getSelected();
            if (sel != null) {
                ClientPlayNetworking.send(new HangarSpawnPayload(sel.id(), true));
                this.onClose();
            }
        }).bounds(bx + 96, by, 86, 20).build();
        deployBtn.active = canDeploy && getSelected() != null;
        this.addRenderableWidget(deployBtn);

        this.addRenderableWidget(Button.builder(
                Component.literal("HUD: " + ClientUiConfig.get().hudTheme.label), btn -> {
                    ClientUiConfig.get().cycleTheme();
                    btn.setMessage(Component.literal("HUD: " + ClientUiConfig.get().hudTheme.label));
                    showStatus("Switched HUD theme to " + ClientUiConfig.get().hudTheme.label);
                }).bounds(bx + 184, by, 108, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Reload"), btn -> {
            ObjModelLoader.clearCache();
            showStatus("Cleared OBJ & texture cache — custom resource packs refreshed!");
        }).bounds(bx + 296, by, 54, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Controls ?"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new ControlsHelpScreen(this));
            }
        }).bounds(bx + 354, by, 68, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Close"), btn -> this.onClose())
                .bounds(rightPanelX + rightPanelW - 46, by, 46, 20).build());
    }

    @Nullable
    private VehicleDefinition getSelected() {
        if (filteredVehicles.isEmpty() || selectedIndex < 0 || selectedIndex >= filteredVehicles.size()) {
            return null;
        }
        return filteredVehicles.get(selectedIndex);
    }

    private void showStatus(String msg) {
        this.statusBanner = msg;
        this.statusExpiryMs = System.currentTimeMillis() + 3500L;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Clickable vehicle list rows in left sidebar
        if (mouseX >= leftPanelX + 4 && mouseX <= leftPanelX + leftPanelW - 4
                && mouseY >= leftPanelY + 18 && mouseY <= leftPanelY + leftPanelH - 4) {
            int rowH = 24;
            int idx = scrollOffset + (int) ((mouseY - (leftPanelY + 18)) / rowH);
            if (idx >= 0 && idx < filteredVehicles.size()) {
                this.selectedIndex = idx;
                rebuildHangarWidgets();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (filteredVehicles.size() > 8) {
            scrollOffset = Math.max(0, Math.min(filteredVehicles.size() - 8, scrollOffset - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);

        HudTheme theme = ClientUiConfig.get().hudTheme;
        int outerX = leftPanelX - 6;
        int outerY = leftPanelY - 28;
        int outerW = (rightPanelX + rightPanelW) - leftPanelX + 12;
        int outerH = leftPanelH + 62;

        // Tactical dark military terminal backdrop
        g.fill(outerX, outerY, outerX + outerW, outerY + outerH, 0xE608100C);
        g.renderOutline(outerX, outerY, outerW, outerH, theme.primary);

        // Header title (top-right aligned next to filter buttons)
        String header = "ROTOR & STEEL // HANGAR";
        int hw = this.font.width(header);
        g.drawString(this.font, header, rightPanelX + rightPanelW - hw, leftPanelY - 17, theme.primary, false);

        // Left Sidebar: Vehicle Roster
        g.fill(leftPanelX, leftPanelY, leftPanelX + leftPanelW, leftPanelY + leftPanelH, theme.panelBg);
        g.renderOutline(leftPanelX, leftPanelY, leftPanelW, leftPanelH, theme.dim);
        g.drawString(this.font, String.format("VEHICLES (%d)", filteredVehicles.size()),
                leftPanelX + 6, leftPanelY + 5, theme.accent, false);

        int rowH = 24;
        int maxRows = (leftPanelH - 22) / rowH;
        for (int i = 0; i < maxRows && (scrollOffset + i) < filteredVehicles.size(); i++) {
            int idx = scrollOffset + i;
            VehicleDefinition def = filteredVehicles.get(idx);
            int ry = leftPanelY + 18 + i * rowH;
            boolean isSel = idx == selectedIndex;
            boolean hovered = mouseX >= leftPanelX + 4 && mouseX <= leftPanelX + leftPanelW - 4
                    && mouseY >= ry && mouseY < ry + rowH - 2;

            int rowBg = isSel ? 0xBB163A24 : (hovered ? 0x77122B1B : 0x5506100A);
            g.fill(leftPanelX + 4, ry, leftPanelX + leftPanelW - 4, ry + rowH - 2, rowBg);
            if (isSel) {
                g.renderOutline(leftPanelX + 4, ry, leftPanelW - 8, rowH - 2, theme.primary);
            }

            // Color swatch square
            g.fill(leftPanelX + 8, ry + 5, leftPanelX + 16, ry + 13, 0xFF000000 | def.primaryColor());
            g.drawString(this.font, trimText(def.displayName(), leftPanelW - 34),
                    leftPanelX + 20, ry + 3, isSel ? theme.primary : 0xFFE0ECE4, false);

            String sub = def.category().name() + (def.isBuiltIn() ? "" : " [CUSTOM]");
            g.drawString(this.font, sub, leftPanelX + 20, ry + 13,
                    def.isBuiltIn() ? theme.dim : 0xFFFFCC33, false);
        }

        if (filteredVehicles.isEmpty()) {
            g.drawString(this.font, "No vehicles in filter", leftPanelX + 14, leftPanelY + 34, 0xFFAAAAAA, false);
            g.drawString(this.font, "Drop JSON packs into", leftPanelX + 14, leftPanelY + 50, theme.dim, false);
            g.drawString(this.font, "data/<ns>/vehicles/", leftPanelX + 14, leftPanelY + 62, theme.dim, false);
        }

        // Right Panel: Vehicle Tactical Dossier & Custom Resource Pack Status
        g.fill(rightPanelX, rightPanelY, rightPanelX + rightPanelW, rightPanelY + rightPanelH, theme.panelBg);
        g.renderOutline(rightPanelX, rightPanelY, rightPanelW, rightPanelH, theme.dim);

        VehicleDefinition sel = getSelected();
        if (sel != null) {
            renderDossier(g, sel, theme);
        }

        // Transient status toast
        if (!statusBanner.isEmpty() && System.currentTimeMillis() < statusExpiryMs) {
            int sw = this.font.width(statusBanner);
            int sx = this.width / 2 - sw / 2;
            int sy = outerY - 14;
            g.fill(sx - 6, sy - 2, sx + sw + 6, sy + 10, 0xEE0A2012);
            g.renderOutline(sx - 6, sy - 2, sw + 12, 12, theme.primary);
            g.drawString(this.font, statusBanner, sx, sy, theme.primary, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderDossier(GuiGraphics g, VehicleDefinition def, HudTheme theme) {
        int x = rightPanelX + 10;
        int y = rightPanelY + 8;
        int w = rightPanelW - 20;

        // Title + Pack Badge
        g.drawString(this.font, def.displayName().toUpperCase(Locale.ROOT), x, y, theme.primary, false);
        String packBadge = "[" + def.packName() + " | " + def.id() + "]";
        g.drawString(this.font, packBadge, x, y + 11, theme.accent, false);

        // Tactical Blueprint Preview & Color Swatches Box (top-right)
        int pvW = 112;
        int pvH = 62;
        int pvX = rightPanelX + rightPanelW - pvW - 10;
        int pvY = y;
        g.fill(pvX, pvY, pvX + pvW, pvY + pvH, 0xCC040D08);
        g.renderOutline(pvX, pvY, pvW, pvH, theme.dim);
        drawSchematicSilhouette(g, pvX + pvW / 2, pvY + 28, def, theme);

        // Swatches at bottom of preview box
        g.fill(pvX + 6, pvY + pvH - 12, pvX + 20, pvY + pvH - 4, 0xFF000000 | def.primaryColor());
        g.fill(pvX + 24, pvY + pvH - 12, pvX + 38, pvY + pvH - 4, 0xFF000000 | def.secondaryColor());
        g.fill(pvX + 42, pvY + pvH - 12, pvX + 56, pvY + pvH - 4, 0xFF000000 | def.accentColor());
        g.drawString(this.font, def.category().name(), pvX + 62, pvY + pvH - 12, theme.dim, false);

        // Stat Bars (left column)
        int barW = w - pvW - 14;
        int sy = y + 26;
        drawStatBar(g, x, sy, barW, "HULL HP", String.format("%.0f", def.maxHealth()), def.maxHealth() / 450.0f, theme);
        drawStatBar(g, x, sy + 18, barW, "ARMOR", String.format("%.0f", def.armor()), def.armor() / 22.0f, theme);
        drawStatBar(g, x, sy + 36, barW, "MAX SPD", String.format("%.0f kt", def.maxSpeed() * 20.0 * 1.94384),
                (float) (def.maxSpeed() / 2.6), theme);

        // Secondary numeric specs line
        int infoY = y + 84;
        g.fill(x, infoY - 3, x + w, infoY - 2, theme.dim);
        g.drawString(this.font, String.format("FUEL: %.0f   FLARES: %d   RADAR: %.0fm   SEATS: %d",
                def.maxFuel(), def.maxFlares(), def.radarRange(), def.getMaxPassengers()), x, infoY + 2, 0xFFD8F0DF, false);

        // Custom Resource Pack Asset Inspector
        int rpY = infoY + 18;
        g.drawString(this.font, "RESOURCE PACK ASSETS:", x, rpY, theme.accent, false);
        String modelLabel;
        int modelColor = theme.primary;
        if (def.objParts() != null && def.objParts().hasBody()) {
            ResourceLocation loc = ResourceLocation.tryParse(def.objParts().body());
            boolean ok = loc != null && ObjModelLoader.resourceExists(loc);
            modelLabel = "Articulated OBJ (" + def.objParts().body() + ") " + (ok ? "[LOADED]" : "[NOT FOUND]");
            modelColor = ok ? theme.primary : 0xFFFF5555;
        } else if (def.objModel() != null && !def.objModel().isBlank()) {
            ResourceLocation loc = ResourceLocation.tryParse(def.objModel());
            boolean ok = loc != null && ObjModelLoader.resourceExists(loc);
            modelLabel = "Custom OBJ (" + def.objModel() + ") " + (ok ? "[LOADED]" : "[NOT FOUND]");
            modelColor = ok ? theme.primary : 0xFFFF5555;
        } else {
            modelLabel = "Built-in 3D Preset (" + def.modelPreset() + ")";
        }
        g.drawString(this.font, "  Model: " + trimText(modelLabel, w - 42), x, rpY + 11, modelColor, false);

        String texLabel;
        int texColor = theme.dim;
        if (def.hasCustomTexture()) {
            ResourceLocation loc = ResourceLocation.tryParse(def.texture());
            boolean ok = loc != null && ObjModelLoader.resourceExists(loc);
            texLabel = def.texture() + (ok ? " [LOADED]" : " [MISSING]");
            texColor = ok ? theme.primary : 0xFFFF5555;
        } else {
            texLabel = "Shaded Palette (Override via JSON \"texture\")";
        }
        g.drawString(this.font, "  Skin:  " + trimText(texLabel, w - 42), x, rpY + 22, texColor, false);

        // Crew & Armament Breakdown
        int seatY = rpY + 38;
        g.drawString(this.font, "CREW & WEAPON LOADOUT:", x, seatY, theme.accent, false);
        int curY = seatY + 12;
        for (int i = 0; i < def.seats().size() && curY < rightPanelY + rightPanelH - 12; i++) {
            SeatDefinition seat = def.seats().get(i);
            StringBuilder weaponsText = new StringBuilder();
            for (String wId : seat.weaponIds()) {
                if (!weaponsText.isEmpty()) weaponsText.append(", ");
                WeaponDefinition wd = VehicleDataRegistry.getWeapon(wId).orElse(null);
                if (wd != null) {
                    weaponsText.append(wd.displayName());
                    if (wd.requiresLockOn()) weaponsText.append(" [LOCK]");
                } else {
                    weaponsText.append(wId);
                }
            }
            if (weaponsText.isEmpty()) weaponsText.append("Unarmed");
            String line = String.format("  S%d %s: %s", i + 1, seat.name(), weaponsText);
            g.drawString(this.font, trimText(line, w - 4), x, curY, 0xFFE2F5E8, false);
            curY += 11;
        }
    }

    private void drawSchematicSilhouette(GuiGraphics g, int cx, int cy, VehicleDefinition def, HudTheme theme) {
        int c = theme.primary;
        int d = theme.dim;
        // Animated subtle scanline inside preview box
        int scanOffset = (int) ((System.currentTimeMillis() / 35L) % 44) - 22;
        g.fill(cx - 48, cy + scanOffset, cx + 48, cy + scanOffset + 1, 0x3333FF66);

        switch (def.category()) {
            case HELICOPTER -> {
                // Rotor mast + spinning blade oscillation
                int bladeSpan = 24 + (int) (Math.sin(System.currentTimeMillis() * 0.012) * 14);
                g.fill(cx - bladeSpan, cy - 12, cx + bladeSpan, cy - 10, c);
                g.fill(cx - 1, cy - 10, cx + 1, cy - 4, d);
                // Fuselage + tail boom + skids
                g.fill(cx - 14, cy - 4, cx + 18, cy + 6, c);
                g.fill(cx - 36, cy - 2, cx - 14, cy + 2, d);
                g.fill(cx - 38, cy - 9, cx - 34, cy + 3, c);
                g.fill(cx - 12, cy + 10, cx + 16, cy + 12, d);
            }
            case PLANE -> {
                // Top-down jet silhouette
                g.fill(cx - 3, cy - 20, cx + 3, cy + 18, c);
                g.fill(cx - 28, cy - 2, cx + 28, cy + 4, c);
                g.fill(cx - 12, cy + 12, cx + 12, cy + 16, d);
            }
            case TANK -> {
                // Tank hull + turret + long barrel
                g.fill(cx - 26, cy + 2, cx + 24, cy + 12, c);
                g.fill(cx - 28, cy + 10, cx + 26, cy + 16, d);
                g.fill(cx - 12, cy - 6, cx + 10, cy + 2, c);
                g.fill(cx + 10, cy - 4, cx + 36, cy - 1, theme.accent);
            }
            case TURRET -> {
                // Tripod + rotating AA housing + angled barrels
                g.fill(cx - 16, cy + 10, cx + 16, cy + 14, d);
                g.fill(cx - 10, cy - 4, cx + 10, cy + 10, c);
                for (int k = 0; k < 18; k++) {
                    g.fill(cx + 4 + k, cy - 2 - k / 2, cx + 7 + k, cy + 1 - k / 2, theme.accent);
                }
            }
        }
    }

    private void drawStatBar(GuiGraphics g, int x, int y, int w, String label, String value, float ratio, HudTheme theme) {
        float clamped = Math.max(0.0f, Math.min(1.0f, ratio));
        g.drawString(this.font, label, x, y, theme.dim, false);
        int vw = this.font.width(value);
        g.drawString(this.font, value, x + w - vw, y, theme.primary, false);
        g.fill(x, y + 10, x + w, y + 14, 0xFF0E2016);
        g.fill(x, y + 10, x + (int) (w * clamped), y + 14, theme.primary);
    }

    private String trimText(String s, int maxWidth) {
        if (this.font.width(s) <= maxWidth) return s;
        String ellipsis = "...";
        int ew = this.font.width(ellipsis);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            sb.append(s.charAt(i));
            if (this.font.width(sb.toString()) + ew > maxWidth) {
                sb.setLength(Math.max(0, sb.length() - 1));
                break;
            }
        }
        return sb + ellipsis;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
