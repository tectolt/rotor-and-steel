package com.rotorandsteel.client.hud;

import com.rotorandsteel.client.RotorAndSteelKeyBindings;
import com.rotorandsteel.client.ui.ClientUiConfig;
import com.rotorandsteel.client.ui.HudTheme;
import com.rotorandsteel.data.SeatDefinition;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDataRegistry;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.data.WeaponDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import com.rotorandsteel.entity.VehicleProjectileEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

/**
 * Rotor & Steel multi-theme tactical cockpit HUD:
 *  - Scrolling heading compass tape
 *  - Graduated artificial horizon pitch ladder
 *  - True circular entity radar scope with zoom & incoming missile detection
 *  - 3D-projected target lock-on diamond over locked targets
 *  - Live context-sensitive on-screen Controls Helper card with active key highlights
 *  - Multi-weapon strip, vitals, and toggleable control hints
 */
public final class VehicleHudOverlay {
    private static final int ALERT_AMBER = 0xFFFFCC33;
    private static final int ALERT_RED = 0xFFFF3333;

    private VehicleHudOverlay() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;
        if (!(player.getVehicle() instanceof VehicleEntity vehicle)) return;

        ClientUiConfig cfg = ClientUiConfig.get();
        HudTheme theme = cfg.hudTheme;
        VehicleDefinition def = vehicle.getDefinition();
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        int cx = w / 2;
        int cy = h / 2;

        // 1. Center Tactical Reticle & Graduated Pitch Ladder
        drawReticleAndPitchLadder(g, font, cx, cy, vehicle, def, theme, cfg.showPitchLadder);

        // 2. Top Scrolling Heading Compass Tape
        drawScrollingCompass(g, font, cx, 6, vehicle, def, theme);

        // 3. Left Telemetry Panel (top-left — clear of hotbar & taskbar)
        drawLeftTelemetry(g, font, 10, 26, vehicle, def, theme);

        // 4. True Circular Entity Radar & Incoming Missile Detector (top-right)
        boolean incomingMissile = false;
        if (cfg.showRadar && def.radarEnabled() && def.radarRange() > 0) {
            incomingMissile = drawCircularRadar(g, font, w - 58, 54, 42, vehicle, def, theme, cfg.radarZoom);
        }

        // 5. Right Telemetry Panel (below radar — clear of bottom edge)
        int rightTelY = (cfg.showRadar && def.radarEnabled()) ? 112 : 26;
        drawRightTelemetry(g, font, w - 122, rightTelY, vehicle, def, theme);

        // 6. 3D-Projected Lock-On Target Diamond + Banner
        drawLockOnTarget(g, font, cx, cy, w, h, mc, vehicle, theme);

        // 7. Warning Banners (Missile Warning, Stall, Low Fuel, Critical HP)
        drawWarnings(g, font, cx, 36, vehicle, def, incomingMissile);

        // 8. Live Context-Sensitive On-Screen Controls Helper Card (left side below telemetry, always visible!)
        if (cfg.showControlHints) {
            int helperY = Math.min(140, Math.max(26, h - 156));
            drawControlsHelperCard(g, font, mc, 10, helperY, player, vehicle, def, theme);
        }

        // 9. Bottom Weapon Strip & Seat Badge (elevated safely above hotbar, hearts, XP bar & taskbar!)
        drawBottomWeaponPanel(g, font, cx, h - 88, player, vehicle, def, theme);
    }

    private static void drawReticleAndPitchLadder(GuiGraphics g, Font font, int cx, int cy,
                                                  VehicleEntity vehicle, VehicleDefinition def,
                                                  HudTheme theme, boolean showLadder) {
        int col = theme.primary;
        int dim = theme.dim;

        // Center bore-sight crosshair
        g.fill(cx - 12, cy, cx - 5, cy + 1, col);
        g.fill(cx + 6, cy, cx + 13, cy + 1, col);
        g.fill(cx, cy - 12, cx + 1, cy - 5, col);
        g.fill(cx, cy + 6, cx + 1, cy + 13, col);
        g.fill(cx, cy, cx + 1, cy + 1, ALERT_AMBER);

        // Outer tactical gun-sight brackets
        g.fill(cx - 30, cy - 12, cx - 28, cy + 13, dim);
        g.fill(cx - 30, cy - 12, cx - 24, cy - 11, dim);
        g.fill(cx - 30, cy + 12, cx - 24, cy + 13, dim);

        g.fill(cx + 29, cy - 12, cx + 31, cy + 13, dim);
        g.fill(cx + 25, cy - 12, cx + 31, cy - 11, dim);
        g.fill(cx + 25, cy + 12, cx + 31, cy + 13, dim);

        // Graduated artificial horizon pitch ladder for aircraft
        if (showLadder && def.category().isAircraft()) {
            float pitchDeg = -vehicle.getPitchAngle(); // positive = nose up
            float pxPerDeg = 1.6f;
            for (int deg = -30; deg <= 30; deg += 10) {
                int ry = cy - Math.round((deg - pitchDeg) * pxPerDeg);
                if (ry < cy - 52 || ry > cy + 52) continue;
                int halfSpan = (deg == 0) ? 58 : 42;
                int innerGap = 24;
                int rungColor = (deg == 0) ? col : dim;
                g.fill(cx - halfSpan, ry, cx - innerGap, ry + 1, rungColor);
                g.fill(cx + innerGap, ry, cx + halfSpan, ry + 1, rungColor);
                // Tick ends pointing toward horizon
                int tickDir = deg >= 0 ? 4 : -4;
                g.fill(cx - halfSpan, Math.min(ry, ry + tickDir), cx - halfSpan + 1, Math.max(ry, ry + tickDir), rungColor);
                g.fill(cx + halfSpan - 1, Math.min(ry, ry + tickDir), cx + halfSpan, Math.max(ry, ry + tickDir), rungColor);
                if (deg != 0) {
                    String lbl = String.format("%+d", deg);
                    g.drawString(font, lbl, cx + halfSpan + 4, ry - 3, dim, false);
                }
            }
        }
    }

    private static void drawScrollingCompass(GuiGraphics g, Font font, int cx, int y,
                                             VehicleEntity vehicle, VehicleDefinition def, HudTheme theme) {
        int tapeW = 200;
        int tapeH = 22;
        int left = cx - tapeW / 2;

        g.fill(left, y, left + tapeW, y + tapeH, theme.panelBg);
        g.renderOutline(left, y, tapeW, tapeH, theme.dim);

        float heading = (Mth.wrapDegrees(def.hasTurret() ? vehicle.getTurretYaw() : vehicle.getYRot()) + 360.0f) % 360.0f;
        // Minecraft yaw: 0=S, 90=W, 180=N, 270=E -> convert to compass bearing (0=N, 90=E, 180=S, 270=W)
        float bearing = (heading + 180.0f) % 360.0f;

        float pxPerDeg = 1.8f;
        int startDeg = ((int) Math.floor((bearing - 55) / 15.0)) * 15;
        for (int d = startDeg; d <= bearing + 60; d += 15) {
            float diff = d - bearing;
            int tx = cx + Math.round(diff * pxPerDeg);
            if (tx <= left + 4 || tx >= left + tapeW - 4) continue;
            int norm = ((d % 360) + 360) % 360;
            boolean major = (norm % 45 == 0);
            g.fill(tx, y + (major ? 12 : 16), tx + 1, y + tapeH - 1, major ? theme.primary : theme.dim);
            if (major) {
                String lbl = bearingToCardinal(norm);
                int lw = font.width(lbl);
                g.drawString(font, lbl, tx - lw / 2, y + 3, theme.primary, false);
            }
        }

        // Center digital heading readout badge
        String hdgStr = String.format("%03d", Math.round(bearing) % 360);
        int hw = font.width(hdgStr);
        g.fill(cx - hw / 2 - 4, y + tapeH - 2, cx + hw / 2 + 4, y + tapeH + 9, 0xEE040E08);
        g.renderOutline(cx - hw / 2 - 4, y + tapeH - 2, hw + 8, 11, theme.primary);
        g.drawString(font, hdgStr, cx - hw / 2, y + tapeH, theme.primary, false);
    }

    private static void drawLeftTelemetry(GuiGraphics g, Font font, int x, int y,
                                          VehicleEntity vehicle, VehicleDefinition def, HudTheme theme) {
        int panelW = 112;
        int panelH = 108;
        g.fill(x, y, x + panelW, y + panelH, theme.panelBg);
        g.renderOutline(x, y, panelW, panelH, theme.dim);

        double speedBps = vehicle.getDeltaMovement().length() * 20.0;
        double knots = speedBps * 1.94384;

        g.drawString(font, String.format("SPD: %3.0f kt", knots), x + 6, y + 6, theme.primary, false);
        g.drawString(font, String.format("     %3.1f m/s", speedBps), x + 6, y + 16, theme.dim, false);

        int thrPct = Math.round(vehicle.getThrottle() * 100.0f);
        String thrLabel = def.category() == VehicleCategory.HELICOPTER ? "COL" : "THR";
        g.drawString(font, String.format("%s: %3d%%", thrLabel, thrPct), x + 6, y + 30, theme.primary, false);

        drawBar(g, x + 6, y + 41, panelW - 12, 6, vehicle.getThrottle(), thrPct > 85 ? ALERT_AMBER : theme.primary);

        if (def.category() == VehicleCategory.HELICOPTER) {
            int rpm = Math.round(vehicle.getRotorSpeed() * 100.0f);
            g.drawString(font, "RPM: " + rpm + "%", x + 6, y + 54, rpm < 40 ? ALERT_AMBER : theme.primary, false);
            g.drawString(font, "HVR: " + (vehicle.isHoverMode() ? "ON" : "OFF"), x + 6, y + 66,
                    vehicle.isHoverMode() ? theme.accent : ALERT_AMBER, false);
        } else if (def.category() == VehicleCategory.PLANE) {
            g.drawString(font, String.format("PIT:%+3.0f ROL:%+3.0f", -vehicle.getPitchAngle(), vehicle.getRollAngle()),
                    x + 6, y + 54, theme.primary, false);
            g.drawString(font, "GEAR: " + (vehicle.isLandingGearDown() ? "DOWN" : "UP"), x + 6, y + 66,
                    vehicle.isLandingGearDown() ? theme.accent : theme.primary, false);
        } else {
            g.drawString(font, String.format("TUR: %03d deg", (int) ((vehicle.getTurretYaw() + 360) % 360)),
                    x + 6, y + 54, theme.primary, false);
            g.drawString(font, String.format("ELV: %+3.0f deg", -vehicle.getTurretPitch()),
                    x + 6, y + 66, theme.primary, false);
        }

        boolean eng = vehicle.isEngineOn() && vehicle.getFuel() > 0;
        g.drawString(font, "ENG: " + (eng ? "ONLINE" : "OFF"), x + 6, y + 82, eng ? theme.primary : ALERT_RED, false);
        g.drawString(font, def.displayName().length() > 16 ? def.displayName().substring(0, 16) : def.displayName(),
                x + 6, y + 95, theme.dim, false);
    }

    private static void drawRightTelemetry(GuiGraphics g, Font font, int x, int y,
                                           VehicleEntity vehicle, VehicleDefinition def, HudTheme theme) {
        int panelW = 112;
        int panelH = 108;
        g.fill(x, y, x + panelW, y + panelH, theme.panelBg);
        g.renderOutline(x, y, panelW, panelH, theme.dim);

        int alt = (int) Math.round(vehicle.getY());
        g.drawString(font, String.format("ALT: %4d m", alt), x + 6, y + 6, theme.primary, false);

        float hp = vehicle.getVehicleHealth();
        float maxHp = def.maxHealth();
        float hpRatio = Mth.clamp(hp / Math.max(1.0f, maxHp), 0.0f, 1.0f);
        int hpColor = hpRatio < 0.25f ? ALERT_RED : hpRatio < 0.5f ? ALERT_AMBER : theme.primary;
        g.drawString(font, String.format("HULL: %.0f/%.0f", hp, maxHp), x + 6, y + 22, hpColor, false);
        drawBar(g, x + 6, y + 33, panelW - 12, 6, hpRatio, hpColor);

        float fuel = vehicle.getFuel();
        float maxFuel = def.maxFuel();
        float fuelRatio = Mth.clamp(fuel / Math.max(1.0f, maxFuel), 0.0f, 1.0f);
        int fuelColor = fuelRatio < 0.15f ? ALERT_RED : fuelRatio < 0.35f ? ALERT_AMBER : theme.primary;
        g.drawString(font, String.format("FUEL: %3.0f%%", fuelRatio * 100.0f), x + 6, y + 46, fuelColor, false);
        drawBar(g, x + 6, y + 57, panelW - 12, 6, fuelRatio, fuelColor);

        int flares = vehicle.getFlaresRemaining();
        g.drawString(font, "FLARES: " + flares + " / " + def.maxFlares(), x + 6, y + 72,
                flares > 0 ? theme.accent : ALERT_RED, false);
        g.drawString(font, "CREW: " + vehicle.getPassengers().size() + " / " + def.getMaxPassengers(),
                x + 6, y + 86, theme.dim, false);
        g.drawString(font, "[U] Console  [V] Hangar", x + 6, y + 97, theme.dim, false);
    }

    private static boolean drawCircularRadar(GuiGraphics g, Font font, int cx, int cy, int radius,
                                             VehicleEntity vehicle, VehicleDefinition def,
                                             HudTheme theme, float radarZoom) {
        // Draw filled dark circular scope
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt(radius * radius - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, 0xBB040F08);
        }

        // Outer circle + inner 50% range ring
        drawCircleRing(g, cx, cy, radius, theme.primary);
        drawCircleRing(g, cx, cy, radius / 2, 0x4433FF66);

        // Crosshair axes
        g.fill(cx - radius + 2, cy, cx + radius - 2, cy + 1, 0x4433FF66);
        g.fill(cx, cy - radius + 2, cx + 1, cy + radius - 2, 0x4433FF66);

        // Rotating sweep beam
        double sweepAngle = ((System.currentTimeMillis() % 2200L) / 2200.0) * Math.PI * 2.0;
        for (int step = 3; step < radius - 1; step += 2) {
            int sx = cx + (int) (Math.sin(sweepAngle) * step);
            int sy = cy - (int) (Math.cos(sweepAngle) * step);
            g.fill(sx, sy, sx + 1, sy + 1, theme.primary);
        }

        // Center chevron
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, theme.accent);

        boolean incomingMissile = false;
        double effectiveRange = Math.max(25.0, def.radarRange() / Math.max(0.4f, radarZoom));
        double yawRad = Math.toRadians(def.hasTurret() ? vehicle.getTurretYaw() : vehicle.getYRot());
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);

        AABB box = vehicle.getBoundingBox().inflate(effectiveRange);
        List<Entity> nearby = vehicle.level().getEntities(vehicle, box, e -> e.isAlive() && !vehicle.hasPassenger(e));

        for (Entity e : nearby) {
            int blipColor;
            int size = 1;
            if (e instanceof VehicleProjectileEntity proj && proj.getTargetEntityId() == vehicle.getId()) {
                incomingMissile = true;
                blipColor = ((System.currentTimeMillis() / 140L) % 2 == 0) ? 0xFFFF22FF : ALERT_RED;
                size = 2;
            } else if (e instanceof VehicleEntity) {
                blipColor = ALERT_AMBER;
                size = 2;
            } else if (e instanceof Player) {
                blipColor = theme.primary;
                size = 1;
            } else if (e instanceof Enemy) {
                blipColor = ALERT_RED;
                size = 1;
            } else {
                continue;
            }

            double dx = e.getX() - vehicle.getX();
            double dz = e.getZ() - vehicle.getZ();
            double fwd = -dx * sinY + dz * cosY;
            double right = -dx * cosY - dz * sinY;

            double nx = right / effectiveRange;
            double ny = -fwd / effectiveRange;
            double distNorm = Math.hypot(nx, ny);
            if (distNorm > 0.94) {
                nx = (nx / distNorm) * 0.94;
                ny = (ny / distNorm) * 0.94;
            }

            int bx = cx + (int) (nx * (radius - 3));
            int by = cy + (int) (ny * (radius - 3));
            g.fill(bx - size, by - size, bx + size + 1, by + size + 1, blipColor);
        }

        String rdrLbl = String.format("%dm", (int) effectiveRange);
        int rw = font.width(rdrLbl);
        g.drawString(font, rdrLbl, cx - rw / 2, cy + radius + 3, theme.dim, false);
        return incomingMissile;
    }

    private static void drawCircleRing(GuiGraphics g, int cx, int cy, int r, int color) {
        int steps = Math.max(24, r * 4);
        for (int i = 0; i < steps; i++) {
            double a = (i / (double) steps) * Math.PI * 2.0;
            int px = cx + (int) Math.round(Math.cos(a) * r);
            int py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    private static void drawLockOnTarget(GuiGraphics g, Font font, int cx, int cy, int screenW, int screenH,
                                         Minecraft mc, VehicleEntity vehicle, HudTheme theme) {
        int targetId = vehicle.getLockedTargetId();
        float progress = vehicle.getLockProgress();
        if (targetId < 0 || progress <= 0.0f || mc.level == null) return;

        Entity target = mc.level.getEntity(targetId);
        if (target == null) return;

        double dist = target.position().distanceTo(vehicle.position());
        boolean locked = progress >= 0.99f;
        int color = locked ? ALERT_RED : ALERT_AMBER;

        // 3D-to-2D projection of target entity into screen space
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 camPos = cam.getPosition();
        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(camPos);

        // Camera basis vectors from camera yaw & pitch
        float camYaw = (float) Math.toRadians(cam.getYRot());
        float camPitch = (float) Math.toRadians(cam.getXRot());
        double cosP = Math.cos(camPitch);
        double sinP = Math.sin(camPitch);
        double cosY = Math.cos(camYaw);
        double sinY = Math.sin(camYaw);

        Vec3 fwd = new Vec3(-sinY * cosP, -sinP, cosY * cosP);
        Vec3 right = new Vec3(-cosY, 0.0, -sinY);
        Vec3 up = right.cross(fwd).normalize();

        double zDepth = toTarget.dot(fwd);
        if (zDepth > 0.5) {
            double xView = toTarget.dot(right);
            double yView = toTarget.dot(up);
            double fovRad = Math.toRadians(mc.options.fov().get());
            double tanHalfFov = Math.tan(fovRad * 0.5);
            double aspect = (double) screenW / Math.max(1.0, screenH);

            double ndcX = (xView / zDepth) / (tanHalfFov * aspect);
            double ndcY = (yView / zDepth) / tanHalfFov;

            int sx = (int) ((ndcX * 0.5 + 0.5) * screenW);
            int sy = (int) ((0.5 - ndcY * 0.5) * screenH);
            sx = Mth.clamp(sx, 24, screenW - 24);
            sy = Mth.clamp(sy, 24, screenH - 24);

            // Shrinking target lock box as lock progress approaches 100%
            int boxRadius = locked ? 14 : (int) (26 - progress * 12);
            g.renderOutline(sx - boxRadius, sy - boxRadius, boxRadius * 2, boxRadius * 2, color);
            if (locked) {
                // Inner diamond / corner ticks
                g.fill(sx - 4, sy, sx + 5, sy + 1, color);
                g.fill(sx, sy - 4, sx + 1, sy + 5, color);
            }
            String tag = String.format("%s [%.0fm]", locked ? "LOCK" : String.format("%d%%", (int) (progress * 100)), dist);
            g.drawString(font, tag, sx - font.width(tag) / 2, sy - boxRadius - 10, color, false);
        }

        // Center-top lock confirmation banner
        String label = locked
                ? String.format("<< LOCKED: %s [%.0fm] - FIRE >>", target.getDisplayName().getString(), dist)
                : String.format("ACQUIRING: %s (%d%%) [%.0fm]", target.getDisplayName().getString(), (int) (progress * 100), dist);
        int tw = font.width(label);
        int bannerY = cy - 66;
        g.fill(cx - tw / 2 - 5, bannerY - 3, cx + tw / 2 + 5, bannerY + 15, theme.panelBg);
        g.renderOutline(cx - tw / 2 - 5, bannerY - 3, tw + 10, 18, color);
        g.drawString(font, label, cx - tw / 2, bannerY, color, false);
        drawBar(g, cx - 50, bannerY + 10, 100, 3, progress, color);
    }

    private static void drawWarnings(GuiGraphics g, Font font, int cx, int y,
                                     VehicleEntity vehicle, VehicleDefinition def, boolean incomingMissile) {
        boolean blink = ((System.currentTimeMillis() / 240L) % 2) == 0;
        int curY = y;

        if (incomingMissile && blink) {
            drawAlertBanner(g, font, cx, curY, "! MISSILE WARNING - DEPLOY FLARES [X] !", ALERT_RED);
            curY += 15;
        }
        if (vehicle.isStalling() && blink) {
            drawAlertBanner(g, font, cx, curY, "! STALL WARNING - INCREASE THROTTLE !", ALERT_RED);
            curY += 15;
        }
        if (vehicle.getFuel() <= 0.01f) {
            drawAlertBanner(g, font, cx, curY, "OUT OF FUEL - REFUEL WITH FUEL CAN", ALERT_RED);
            curY += 15;
        } else if (vehicle.getFuel() / Math.max(1.0f, def.maxFuel()) < 0.15f && blink) {
            drawAlertBanner(g, font, cx, curY, "LOW FUEL WARNING", ALERT_AMBER);
            curY += 15;
        }
        if (vehicle.getVehicleHealth() / Math.max(1.0f, def.maxHealth()) < 0.25f && blink) {
            drawAlertBanner(g, font, cx, curY, "CRITICAL HULL DAMAGE - REPAIR WITH WRENCH", ALERT_RED);
        }
    }

    private static void drawAlertBanner(GuiGraphics g, Font font, int cx, int y, String msg, int color) {
        int tw = font.width(msg);
        g.fill(cx - tw / 2 - 6, y - 2, cx + tw / 2 + 6, y + 10, 0xCC220000);
        g.renderOutline(cx - tw / 2 - 6, y - 2, tw + 12, 12, color);
        g.drawString(font, msg, cx - tw / 2, y, color, false);
    }

    private static void drawControlsHelperCard(GuiGraphics g, Font font, Minecraft mc, int x, int y,
                                               LocalPlayer player, VehicleEntity vehicle,
                                               VehicleDefinition def, HudTheme theme) {
        int cardW = 164;
        int cardH = 92;
        g.fill(x, y, x + cardW, y + cardH, theme.panelBg);
        g.renderOutline(x, y, cardW, cardH, theme.dim);

        // Header + Guide hotkey badge
        String helpKey = shortKey(RotorAndSteelKeyBindings.KEY_CONTROLS_HELP);
        g.drawString(font, "CONTROLS", x + 5, y + 4, theme.accent, false);
        String guideTag = "[" + helpKey + "] Guide";
        g.drawString(font, guideTag, x + cardW - font.width(guideTag) - 5, y + 4, theme.primary, false);
        g.fill(x + 4, y + 14, x + cardW - 4, y + 15, theme.dim);

        boolean upDown = mc.options.keyUp.isDown() || mc.options.keyDown.isDown();
        boolean lrDown = mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
        boolean colDown = mc.options.keyJump.isDown() || RotorAndSteelKeyBindings.KEY_DESCEND.isDown();
        boolean fireDown = mc.options.keyAttack.isDown() || RotorAndSteelKeyBindings.KEY_FIRE.isDown();

        int ry = y + 18;
        switch (def.category()) {
            case HELICOPTER -> {
                drawHelperRow(g, font, x + 5, ry, "SPC/CTL", "Collective Up/Dn", colDown, theme);
                drawHelperRow(g, font, x + 5, ry + 12, "W/S A/D", "Pitch / Strafe", upDown || lrDown, theme);
                drawHelperRow(g, font, x + 5, ry + 24, shortKey(RotorAndSteelKeyBindings.KEY_HOVER_GEAR),
                        "Auto-Hover (" + (vehicle.isHoverMode() ? "ON" : "OFF") + ")", vehicle.isHoverMode(), theme);
            }
            case PLANE -> {
                drawHelperRow(g, font, x + 5, ry, "SPC/CTL", "Jet Throttle", colDown, theme);
                drawHelperRow(g, font, x + 5, ry + 12, "A/D+MSE", "Bank / Pitch", lrDown, theme);
                drawHelperRow(g, font, x + 5, ry + 24, shortKey(RotorAndSteelKeyBindings.KEY_HOVER_GEAR),
                        "Gear (" + (vehicle.isLandingGearDown() ? "DOWN" : "UP") + ")", !vehicle.isLandingGearDown(), theme);
            }
            case TANK -> {
                drawHelperRow(g, font, x + 5, ry, "W/S", "Drive Fwd / Rev", upDown, theme);
                drawHelperRow(g, font, x + 5, ry + 12, "A/D", "Pivot Steer Hull", lrDown, theme);
                drawHelperRow(g, font, x + 5, ry + 24, "MOUSE", "Aim 360° Turret", false, theme);
            }
            case TURRET -> {
                drawHelperRow(g, font, x + 5, ry, "MOUSE", "Aim 360° Sky/Gnd", false, theme);
                drawHelperRow(g, font, x + 5, ry + 12, shortKey(RotorAndSteelKeyBindings.KEY_CYCLE_WEAPON), "Vulcan / Stinger", false, theme);
                drawHelperRow(g, font, x + 5, ry + 24, shortKey(RotorAndSteelKeyBindings.KEY_CREW_CONSOLE), "Radar & Avionics", false, theme);
            }
        }

        // Common weapon + seat + flare row
        String wpnKeys = "LMB/" + shortKey(RotorAndSteelKeyBindings.KEY_CYCLE_WEAPON);
        drawHelperRow(g, font, x + 5, ry + 36, wpnKeys, "Fire / Switch Wpn", fireDown, theme);
        String utilKeys = shortKey(RotorAndSteelKeyBindings.KEY_FLARES) + "/" + shortKey(RotorAndSteelKeyBindings.KEY_SWITCH_SEAT) + "/" + shortKey(RotorAndSteelKeyBindings.KEY_CREW_CONSOLE);
        drawHelperRow(g, font, x + 5, ry + 48, utilKeys, "Flares / Seat / UI", false, theme);

        // Dynamic smart flight/combat tip bar at bottom of card
        String smartTip = computeSmartTip(vehicle, def);
        g.fill(x + 4, y + cardH - 13, x + cardW - 4, y + cardH - 2, 0x88102818);
        g.drawString(font, smartTip, x + 6, y + cardH - 11, ALERT_AMBER, false);
    }

    private static void drawHelperRow(GuiGraphics g, Font font, int x, int y, String keyText, String desc,
                                      boolean active, HudTheme theme) {
        int pillW = 46;
        g.fill(x, y, x + pillW, y + 10, active ? theme.primary : 0x88102418);
        g.renderOutline(x, y, pillW, 10, active ? theme.primary : theme.dim);
        int kw = font.width(keyText);
        g.drawString(font, keyText, x + Math.max(2, (pillW - kw) / 2), y + 1, active ? 0xFF041008 : theme.primary, false);
        g.drawString(font, desc, x + pillW + 4, y + 1, 0xFFDCEEE2, false);
    }

    private static String computeSmartTip(VehicleEntity vehicle, VehicleDefinition def) {
        if (!vehicle.isEngineOn()) {
            return "Press [" + shortKey(RotorAndSteelKeyBindings.KEY_ENGINE) + "] to start engine";
        }
        if (vehicle.getLockedTargetId() >= 0 && vehicle.getLockProgress() >= 0.99f) {
            return "LOCKED! Click LMB to fire!";
        }
        return switch (def.category()) {
            case HELICOPTER -> vehicle.getRotorSpeed() < 0.7f
                    ? "Hold SPACE to spool rotors"
                    : (vehicle.onGround() ? "Hold SPACE to lift off!" : "Shift = Dismount | [H] Hover");
            case PLANE -> vehicle.onGround()
                    ? "Hold SPACE + pull mouse up!"
                    : (vehicle.isLandingGearDown() ? "Press [H] to raise gear!" : "A/D to bank | Shift = Eject");
            case TANK -> "Mouse aims cannon | [G] MG";
            case TURRET -> "Aim at target for SAM lock";
        };
    }

    private static String shortKey(KeyMapping key) {
        if (key == null) return "?";
        String s = key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        if (s.equals("LEFT CONTROL")) return "CTL";
        if (s.equals("SPACE")) return "SPC";
        return s.length() > 4 ? s.substring(0, 4) : s;
    }

    private static void drawBottomWeaponPanel(GuiGraphics g, Font font, int cx, int y,
                                              LocalPlayer player, VehicleEntity vehicle,
                                              VehicleDefinition def, HudTheme theme) {
        int seatIdx = Math.max(0, vehicle.getSeatIndex(player));
        SeatDefinition seat = def.getSeat(seatIdx);

        String activeWeaponId = "";
        String weaponName = "NO WEAPON";
        int ammo = 0;
        int maxAmmo = 0;
        float reloadProg = 1.0f;

        String hudData = vehicle.getWeaponHudSerialized();
        if (hudData != null && !hudData.isEmpty()) {
            for (String entry : hudData.split(";")) {
                String[] parts = entry.split("\\|");
                if (parts.length == 5) {
                    try {
                        int sIdx = Integer.parseInt(parts[0]);
                        if (sIdx == seatIdx) {
                            activeWeaponId = parts[1];
                            weaponName = VehicleDataRegistry.getWeapon(activeWeaponId)
                                    .map(WeaponDefinition::displayName)
                                    .orElse(activeWeaponId);
                            ammo = Integer.parseInt(parts[2]);
                            maxAmmo = Integer.parseInt(parts[3]);
                            reloadProg = Float.parseFloat(parts[4]);
                            break;
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        int boxW = 256;
        int boxH = 36;
        int left = cx - boxW / 2;
        g.fill(left, y, left + boxW, y + boxH, theme.panelBg);
        g.renderOutline(left, y, boxW, boxH, theme.dim);

        String seatTag = String.format("[%d/%d %s]", seatIdx + 1, def.getMaxPassengers(), seat.name().toUpperCase());
        g.drawString(font, seatTag, left + 6, y + 4, theme.accent, false);

        // Mini weapon slot pills along top-right of weapon box
        int pillX = left + boxW - 6;
        List<String> seatWpns = seat.weaponIds();
        for (int i = seatWpns.size() - 1; i >= 0; i--) {
            boolean isActive = seatWpns.get(i).equals(activeWeaponId);
            String num = String.valueOf(i + 1);
            pillX -= 13;
            g.fill(pillX, y + 3, pillX + 11, y + 12, isActive ? theme.primary : 0x55102014);
            g.drawString(font, num, pillX + 3, y + 4, isActive ? 0xFF041008 : theme.dim, false);
        }

        int wpnColor = reloadProg < 0.99f ? ALERT_AMBER : theme.primary;
        g.drawString(font, weaponName, left + 6, y + 17, wpnColor, false);

        String ammoText = (maxAmmo > 0)
                ? (reloadProg < 0.99f ? String.format("RELOAD %d%%", (int) (reloadProg * 100)) : String.format("%d / %d", ammo, maxAmmo))
                : "---";
        int ammoW = font.width(ammoText);
        g.drawString(font, ammoText, left + boxW - ammoW - 6, y + 17, reloadProg < 0.99f ? ALERT_AMBER : theme.primary, false);

        if (reloadProg < 0.99f) {
            drawBar(g, left + 6, y + 30, boxW - 12, 3, reloadProg, ALERT_AMBER);
        } else if (maxAmmo > 0) {
            drawBar(g, left + 6, y + 30, boxW - 12, 3, (float) ammo / maxAmmo, theme.primary);
        }
    }

    private static void drawBar(GuiGraphics g, int x, int y, int w, int h, float ratio, int color) {
        g.fill(x, y, x + w, y + h, 0xFF0D1E14);
        int fill = (int) (w * Mth.clamp(ratio, 0.0f, 1.0f));
        g.fill(x, y, x + fill, y + h, color);
    }

    private static String bearingToCardinal(int deg) {
        return switch ((deg % 360) / 45) {
            case 0 -> "N";
            case 1 -> "NE";
            case 2 -> "E";
            case 3 -> "SE";
            case 4 -> "S";
            case 5 -> "SW";
            case 6 -> "W";
            case 7 -> "NW";
            default -> "N";
        };
    }
}
