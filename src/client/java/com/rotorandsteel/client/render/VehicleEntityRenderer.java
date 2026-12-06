package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Optional;

/**
 * Realistic articulated 3D renderer for Rotor & Steel vehicles & weapon systems.
 * Note on MC 1.21.1 MultiBufferSource: always fetch buffer.getBuffer(renderType) right before
 * emitting vertices for that material (never hold multiple VertexConsumers concurrently).
 */
public class VehicleEntityRenderer extends EntityRenderer<VehicleEntity> {
    public static final ResourceLocation WHITE_TEXTURE = RotorAndSteelMod.id("textures/entity/white.png");
    public static final ResourceLocation MILITARY_OLIVE = RotorAndSteelMod.id("textures/entity/military_olive.png");
    public static final ResourceLocation FIGHTER_GREY = RotorAndSteelMod.id("textures/entity/fighter_grey.png");
    public static final ResourceLocation DESERT_TAN = RotorAndSteelMod.id("textures/entity/desert_tan.png");
    public static final ResourceLocation GUNMETAL_TEXTURE = RotorAndSteelMod.id("textures/entity/gunmetal_dark.png");
    public static final ResourceLocation CANOPY_TEXTURE = RotorAndSteelMod.id("textures/entity/canopy_glass.png");
    public static final ResourceLocation WRECK_TEXTURE = RotorAndSteelMod.id("textures/entity/wreck_charred.png");

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int DARK_METAL = 0x262B31;
    private static final int GUN_METAL = 0x454D57;
    private static final int TIRE_BLACK = 0x1A1C20;
    private static final int NAV_RED = 0xFF2222;
    private static final int NAV_GREEN = 0x22FF44;
    private static final int NAV_WHITE = 0xFFFFFF;
    private static final int AFTERBURNER_OUTER = 0xFF6A14;
    private static final int AFTERBURNER_MID = 0xFFCC44;
    private static final int AFTERBURNER_CORE = 0x99EEFF;

    public VehicleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 2.4f;
    }

    @Override
    public ResourceLocation getTextureLocation(VehicleEntity entity) {
        return MILITARY_OLIVE;
    }

    private ResourceLocation selectBuiltInHullTexture(VehicleDefinition def) {
        return switch (def.category()) {
            case PLANE -> FIGHTER_GREY;
            case TANK -> DESERT_TAN;
            case HELICOPTER, TURRET -> MILITARY_OLIVE;
        };
    }

    private static int tintDarken(int rgb, float factor) {
        int r = Math.max(0, Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((rgb & 0xFF) * factor)));
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public void render(VehicleEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);

        VehicleDefinition def = entity.getDefinition();
        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.prevPitchAngle, entity.getPitchAngle());
        float roll = Mth.lerp(partialTick, entity.prevRollAngle, entity.getRollAngle());
        float turretYaw = Mth.rotLerp(partialTick, entity.prevTurretYaw, entity.getTurretYaw());
        float turretPitch = Mth.lerp(partialTick, entity.prevTurretPitch, entity.getTurretPitch());
        float barrelRecoil = Mth.lerp(partialTick, entity.prevBarrelRecoil, entity.getBarrelRecoil());
        float rotorAngle = Mth.lerp(partialTick, entity.prevRotorAngle, entity.rotorAngle);
        if (entity.rotorAngle < entity.prevRotorAngle) {
            rotorAngle = Mth.lerp(partialTick, entity.prevRotorAngle, entity.rotorAngle + 360.0f);
        }

        boolean destroyed = entity.isDestroyed();
        boolean muzzleFlash = entity.getMuzzleFlashTicks() > 0 && !destroyed;
        float hpRatio = Mth.clamp(entity.getVehicleHealth() / Math.max(1.0f, def.maxHealth()), 0.0f, 1.0f);
        float damageShade = destroyed ? 0.55f : (hpRatio < 0.45f ? 0.72f + hpRatio * 0.6f : 1.0f);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));

        float renderScale = def.renderScale();
        poseStack.scale(renderScale, renderScale, renderScale);

        // Select hull texture: Wreck > Custom Resource Pack Skin > Realistic Category Camo
        ResourceLocation activeTexture = destroyed ? WRECK_TEXTURE : selectBuiltInHullTexture(def);
        boolean hasCustomTexture = false;
        if (!destroyed && def.hasCustomTexture()) {
            ResourceLocation customTex = ResourceLocation.tryParse(def.texture());
            if (customTex != null && ObjModelLoader.resourceExists(customTex)) {
                activeTexture = customTex;
                hasCustomTexture = true;
            }
        }

        final float finalRotorAngle = rotorAngle;
        final boolean textured = hasCustomTexture || destroyed;
        final RenderType hullType = RenderType.entityTranslucent(activeTexture);
        final RenderType weaponType = RenderType.entityTranslucent(destroyed ? WRECK_TEXTURE : GUNMETAL_TEXTURE);
        final RenderType glassType = RenderType.entityTranslucent(destroyed ? WRECK_TEXTURE : CANOPY_TEXTURE);
        final RenderType glowType = RenderType.entityTranslucent(WHITE_TEXTURE);

        // 1. Articulated multi-part OBJ model from custom resource pack
        if (def.objParts() != null && def.objParts().hasBody()) {
            var parts = def.objParts();
            ResourceLocation bodyLoc = ResourceLocation.tryParse(parts.body());
            Optional<ObjModelLoader.ObjMesh> bodyMesh = bodyLoc != null ? ObjModelLoader.getOrLoad(bodyLoc) : Optional.empty();
            if (bodyMesh.isPresent()) {
                poseStack.pushPose();
                poseStack.translate(0.0f, parts.offsetY(), 0.0f);
                poseStack.scale(parts.scale(), parts.scale(), parts.scale());
                bodyMesh.get().render(poseStack, buffer.getBuffer(hullType), tintDarken(def.primaryColor(), damageShade), textured, packedLight);

                if (parts.hasMainRotor()) {
                    ResourceLocation rLoc = ResourceLocation.tryParse(parts.mainRotor());
                    if (rLoc != null) {
                        ObjModelLoader.getOrLoad(rLoc).ifPresent(rotorMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(0.0f, parts.rotorPivotY(), parts.rotorPivotZ());
                            poseStack.mulPose(Axis.YP.rotationDegrees(finalRotorAngle));
                            rotorMesh.render(poseStack, buffer.getBuffer(hullType), tintDarken(def.secondaryColor(), damageShade), textured, packedLight);
                            poseStack.popPose();
                        });
                    }
                }
                if (parts.hasTailRotor()) {
                    ResourceLocation trLoc = ResourceLocation.tryParse(parts.tailRotor());
                    if (trLoc != null) {
                        ObjModelLoader.getOrLoad(trLoc).ifPresent(tailMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(parts.tailRotorPivotX(), parts.tailRotorPivotY(), parts.tailRotorPivotZ());
                            poseStack.mulPose(Axis.XP.rotationDegrees(finalRotorAngle * 2.4f));
                            tailMesh.render(poseStack, buffer.getBuffer(hullType), tintDarken(def.secondaryColor(), damageShade), textured, packedLight);
                            poseStack.popPose();
                        });
                    }
                }
                if (parts.hasTurret()) {
                    ResourceLocation tLoc = ResourceLocation.tryParse(parts.turret());
                    if (tLoc != null) {
                        ObjModelLoader.getOrLoad(tLoc).ifPresent(turretMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(0.0f, parts.turretPivotY(), parts.turretPivotZ());
                            poseStack.mulPose(Axis.YP.rotationDegrees(-(turretYaw - yaw)));
                            turretMesh.render(poseStack, buffer.getBuffer(hullType), tintDarken(def.primaryColor(), damageShade), textured, packedLight);
                            if (parts.hasBarrel()) {
                                ResourceLocation bLoc = ResourceLocation.tryParse(parts.barrel());
                                if (bLoc != null) {
                                    ObjModelLoader.getOrLoad(bLoc).ifPresent(barrelMesh -> {
                                        poseStack.pushPose();
                                        poseStack.translate(0.0f, parts.barrelPivotY(), parts.barrelPivotZ());
                                        poseStack.mulPose(Axis.XP.rotationDegrees(turretPitch));
                                        barrelMesh.render(poseStack, buffer.getBuffer(hullType), tintDarken(def.accentColor(), damageShade), textured, packedLight);
                                        poseStack.popPose();
                                    });
                                }
                            }
                            poseStack.popPose();
                        });
                    }
                }
                if (destroyed) {
                    renderBurningWreckCore(poseStack, buffer.getBuffer(glowType));
                }
                poseStack.popPose();
                poseStack.popPose();
                return;
            }
        }

        // 2. Single-file custom OBJ model
        if (def.objModel() != null && !def.objModel().isBlank()) {
            ResourceLocation objLoc = ResourceLocation.tryParse(def.objModel());
            if (objLoc != null) {
                Optional<ObjModelLoader.ObjMesh> mesh = ObjModelLoader.getOrLoad(objLoc);
                if (mesh.isPresent()) {
                    mesh.get().render(poseStack, buffer.getBuffer(hullType), tintDarken(def.primaryColor(), damageShade), textured, packedLight);
                    if (destroyed) {
                        renderBurningWreckCore(poseStack, buffer.getBuffer(glowType));
                    }
                    poseStack.popPose();
                    return;
                }
            }
        }

        // 3. Sculpted realistic built-in 3D vehicle models (each material fetched cleanly from buffer)
        boolean strobeOn = !destroyed && (((System.currentTimeMillis() / 420L) % 3) == 0);
        int c1 = destroyed ? 0xCCCCCC : tintDarken(def.primaryColor(), damageShade);
        int c2 = destroyed ? 0x999999 : tintDarken(def.secondaryColor(), damageShade);
        int c3 = destroyed ? 0x777777 : tintDarken(def.accentColor(), damageShade);

        switch (def.category()) {
            case HELICOPTER -> renderHelicopter(poseStack, buffer, hullType, weaponType, glassType, glowType, entity, def,
                    c1, c2, c3, rotorAngle, turretYaw - yaw, turretPitch, barrelRecoil, muzzleFlash, strobeOn, destroyed, packedLight);
            case PLANE -> renderPlane(poseStack, buffer, hullType, weaponType, glassType, glowType, entity, def,
                    c1, c2, c3, muzzleFlash, strobeOn, destroyed, packedLight);
            case TANK -> renderTank(poseStack, buffer, hullType, weaponType, glowType,
                    c1, c2, c3, turretYaw - yaw, turretPitch, barrelRecoil, muzzleFlash, destroyed, packedLight);
            case TURRET -> renderStaticTurret(poseStack, buffer, hullType, weaponType, glowType,
                    c1, c2, c3, turretYaw - yaw, turretPitch, muzzleFlash, destroyed, packedLight);
        }

        if (destroyed) {
            renderBurningWreckCore(poseStack, buffer.getBuffer(glowType));
        }

        poseStack.popPose();
    }

    private void renderBurningWreckCore(PoseStack ps, VertexConsumer glowVc) {
        float pulse = 0.85f + 0.25f * (float) Math.sin(System.currentTimeMillis() * 0.025);
        VehicleMeshHelper.drawCenteredBox(ps, glowVc, 0, 1.15f, 0.2f, 1.35f * pulse, 0.85f * pulse, 1.65f * pulse, 0xFF5511, 0.62f, FULL_BRIGHT);
        VehicleMeshHelper.drawCenteredBox(ps, glowVc, 0, 1.35f, 0.2f, 0.78f * pulse, 0.65f * pulse, 0.95f * pulse, 0xFFCC33, 0.80f, FULL_BRIGHT);
    }

    private void renderMuzzleFlash(PoseStack ps, VertexConsumer glowVc, float x, float y, float z, float size) {
        VehicleMeshHelper.drawCylinderZ(ps, glowVc, x, y, z, z + size * 1.6f, size * 0.36f, 0.02f, 8, 0xFFAA22, 0.88f, FULL_BRIGHT);
        VehicleMeshHelper.drawCylinderZ(ps, glowVc, x, y, z, z + size * 1.0f, size * 0.22f, 0.01f, 6, 0xFFFFCC, 0.96f, FULL_BRIGHT);
        VehicleMeshHelper.drawCenteredBox(ps, glowVc, x, y, z + size * 0.25f, size * 1.25f, size * 0.16f, size * 0.16f, 0xFFDD66, 0.85f, FULL_BRIGHT);
        VehicleMeshHelper.drawCenteredBox(ps, glowVc, x, y, z + size * 0.25f, size * 0.16f, size * 1.25f, size * 0.16f, 0xFFDD66, 0.85f, FULL_BRIGHT);
    }

    private void renderDetailedMissile(PoseStack ps, VertexConsumer weaponVc, float x, float y, float zBack, float len,
                                       int bodyColor, int bandColor, int noseColor, int light) {
        float zFront = zBack + len;
        VehicleMeshHelper.drawCylinderZ(ps, weaponVc, x, y, zBack, zFront - 0.20f, 0.072f, 0.072f, 8, bodyColor, 1.0f, light);
        VehicleMeshHelper.drawCylinderZ(ps, weaponVc, x, y, zFront - 0.20f, zFront, 0.072f, 0.012f, 8, noseColor, 1.0f, light);
        VehicleMeshHelper.drawCylinderZ(ps, weaponVc, x, y, zFront - 0.42f, zFront - 0.32f, 0.076f, 0.076f, 8, bandColor, 1.0f, light);
        VehicleMeshHelper.drawCenteredBox(ps, weaponVc, x, y, zBack + 0.16f, 0.30f, 0.02f, 0.20f, DARK_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, weaponVc, x, y, zBack + 0.16f, 0.02f, 0.30f, 0.20f, DARK_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, weaponVc, x, y, zFront - 0.46f, 0.22f, 0.02f, 0.12f, DARK_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, weaponVc, x, y, zFront - 0.46f, 0.02f, 0.22f, 0.12f, DARK_METAL, light);
    }

    private void renderHelicopter(PoseStack ps, MultiBufferSource buffer,
                                  RenderType hullType, RenderType weaponType, RenderType glassType, RenderType glowType,
                                  VehicleEntity entity, VehicleDefinition def,
                                  int c1, int c2, int c3,
                                  float rotorAngle, float relTurretYaw, float turretPitch, float barrelRecoil,
                                  boolean muzzleFlash, boolean strobeOn, boolean destroyed, int light) {
        boolean isApache = "apache".equalsIgnoreCase(def.modelPreset());
        float mastY = isApache ? 2.52f : 2.72f;

        // --- PASS 1: Hull & Airframe ---
        VertexConsumer hull = buffer.getBuffer(hullType);
        if (isApache) {
            VehicleMeshHelper.drawTaperedZ(ps, hull, 0, -1.75f, 1.24f, 1.52f, 1.08f, 2.25f, 1.14f, 1.32f, 0.98f, c1, 1.0f, light);
            VehicleMeshHelper.drawTaperedZ(ps, hull, 0, 2.25f, 1.08f, 1.28f, 0.86f, 3.75f, 0.92f, 0.68f, 0.50f, c2, 1.0f, light);
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawTaperedZ(ps, hull, side * 0.82f, -0.45f, 0.88f, 0.36f, 0.46f, 2.65f, 0.86f, 0.26f, 0.34f, c2, 1.0f, light);
                VehicleMeshHelper.drawCylinderZ(ps, hull, side * 0.96f, 1.66f, -1.42f, 0.72f, 0.34f, 0.35f, 10, c2, 1.0f, light);
                VehicleMeshHelper.drawSweptWing(ps, hull, side, 0.68f, 1.12f, 0.88f, -0.35f, 0.22f,
                        2.65f, 0.96f, 0.46f, -0.35f, 0.14f, c2, light);
            }
            // AN/APG-78 Longbow radar dome atop rotor mast
            VehicleMeshHelper.drawCylinderY(ps, hull, 0, mastY + 0.08f, mastY + 0.44f, 0.1f, 0.54f, 0.50f, 12, c2, 1.0f, light);
            VehicleMeshHelper.drawCylinderY(ps, hull, 0, mastY + 0.44f, mastY + 0.54f, 0.1f, 0.50f, 0.30f, 12, c3, 1.0f, light);
        } else {
            VehicleMeshHelper.drawTaperedZ(ps, hull, 0, -1.95f, 1.30f, 2.30f, 1.36f, 2.20f, 1.26f, 2.15f, 1.26f, c1, 1.0f, light);
            VehicleMeshHelper.drawTaperedZ(ps, hull, 0, 2.20f, 1.04f, 2.06f, 0.90f, 3.72f, 0.88f, 1.34f, 0.56f, c2, 1.0f, light);
            VehicleMeshHelper.drawTaperedZ(ps, hull, 0, -1.48f, 2.18f, 1.58f, 0.56f, 1.38f, 2.16f, 1.28f, 0.50f, c2, 1.0f, light);
        }
        // Tail boom, swept vertical fin & horizontal stabilator
        VehicleMeshHelper.drawTaperedZ(ps, hull, 0, -5.45f, 1.48f, 0.34f, 0.44f, -1.68f, 1.34f, 0.88f, 0.86f, c1, 1.0f, light);
        VehicleMeshHelper.drawVerticalFin(ps, hull, 0, 0.20f, 1.44f, -4.60f, -5.48f, 3.00f, -5.24f, -5.85f, c2, light);
        VehicleMeshHelper.drawSweptWing(ps, hull, -1, 0.12f, 1.50f, -4.80f, -5.42f, 0.12f, 1.26f, 1.48f, -5.00f, -5.46f, 0.08f, c3, light);
        VehicleMeshHelper.drawSweptWing(ps, hull, 1, 0.12f, 1.50f, -4.80f, -5.42f, 0.12f, 1.26f, 1.48f, -5.00f, -5.46f, 0.08f, c3, light);

        // --- PASS 2: Weapons, Rotors, Engines & Landing Gear (Gunmetal) ---
        VertexConsumer weapon = buffer.getBuffer(weaponType);
        if (isApache) {
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 0.96f, 1.66f, 0.72f, 0.90f, 0.35f, 0.26f, 10, DARK_METAL, 1.0f, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.14f, 1.66f, -1.42f, 0.26f, 0.32f, 0.65f, DARK_METAL, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.44f, 0.94f, 0.25f, 0.14f, 0.30f, 0.82f, DARK_METAL, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 2.18f, 0.88f, 0.22f, 0.12f, 0.28f, 0.85f, DARK_METAL, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 1.44f, 0.72f, -0.45f, 1.12f, 0.25f, 0.25f, 12, GUN_METAL, 1.0f, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 1.44f, 0.72f, 1.12f, 1.20f, 0.24f, 0.20f, 12, 0x883322, 1.0f, light);
                for (float off : new float[]{-0.16f, 0.16f}) {
                    renderDetailedMissile(ps, weapon, side * 2.18f + off, 0.68f, -0.42f, 1.62f, DARK_METAL, 0xE5C100, 0xCCAA22, light);
                }
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 0.96f, 0.48f, 1.38f, 0.14f, 0.66f, 0.16f, DARK_METAL, light);
                VehicleMeshHelper.drawCylinderX(ps, weapon, side * 0.96f - 0.15f, side * 0.96f + 0.15f, 0.23f, 1.48f, 0.23f, 10, TIRE_BLACK, light);
            }
            VehicleMeshHelper.drawCylinderX(ps, weapon, -0.10f, 0.10f, 0.20f, -4.95f, 0.16f, 8, TIRE_BLACK, light);
            VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, 1.00f, 3.68f, 4.18f, 0.30f, 0.24f, 10, DARK_METAL, 1.0f, light);
            VehicleMeshHelper.drawCylinderY(ps, weapon, 0, 1.18f, 1.42f, 3.85f, 0.14f, 0.14f, 8, DARK_METAL, 1.0f, light);

            // Chin M230 30mm chain gun turret
            ps.pushPose();
            ps.translate(0, 0.46f, 2.52f);
            ps.mulPose(Axis.YP.rotationDegrees(-Mth.clamp(Mth.wrapDegrees(relTurretYaw), -110f, 110f)));
            ps.mulPose(Axis.XP.rotationDegrees(Mth.clamp(turretPitch, -20f, 55f)));
            VehicleMeshHelper.drawCylinderY(ps, weapon, 0, -0.14f, 0.22f, 0, 0.24f, 0.28f, 8, DARK_METAL, 1.0f, light);
            VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, -0.02f, 0.15f, 0.30f, 0.24f, 0.65f, GUN_METAL, light);
            float gunKick = -barrelRecoil * 0.22f;
            VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, -0.02f, 0.42f + gunKick, 1.85f + gunKick, 0.068f, 0.056f, 8, GUN_METAL, 1.0f, light);
            VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, -0.02f, 1.80f + gunKick, 2.02f + gunKick, 0.085f, 0.075f, 8, DARK_METAL, 1.0f, light);
            ps.popPose();
        } else {
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 0.60f, 2.20f, -1.72f, 0.98f, 0.28f, 0.30f, 10, DARK_METAL, 1.0f, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.26f, 1.15f, 0.0f, 0.24f, 0.22f, 0.45f, DARK_METAL, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 1.36f, 1.15f, 0.18f, 1.15f, 0.085f, 0.075f, 8, GUN_METAL, 1.0f, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.22f, 0.52f, 1.28f, 0.14f, 0.66f, 0.16f, DARK_METAL, light);
                VehicleMeshHelper.drawCylinderX(ps, weapon, side * 1.22f - 0.16f, side * 1.22f + 0.16f, 0.24f, 1.28f, 0.24f, 10, TIRE_BLACK, light);
            }
        }

        // Main rotor mast & blades
        VehicleMeshHelper.drawCylinderY(ps, weapon, 0, mastY - 0.58f, mastY + 0.06f, 0.1f, 0.22f, 0.18f, 10, DARK_METAL, 1.0f, light);
        int blades = Math.max(2, def.rotorBlades());
        float radius = Math.max(2.9f, def.rotorRadius());
        ps.pushPose();
        ps.translate(0, mastY, 0.1f);
        ps.mulPose(Axis.YP.rotationDegrees(rotorAngle));
        for (int i = 0; i < blades; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees((360.0f / blades) * i));
            VehicleMeshHelper.drawTaperedZ(ps, weapon, 0, 0.18f, 0, 0.18f, 0.06f, radius, 0, 0.26f, 0.045f, DARK_METAL, 1.0f, light);
            ps.popPose();
        }
        ps.popPose();

        // Tail rotor blades
        if (def.hasTailRotor()) {
            ps.pushPose();
            ps.translate(0.24f, 2.28f, -5.45f);
            ps.mulPose(Axis.XP.rotationDegrees(rotorAngle * 2.5f));
            VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, 0, 0, 0.06f, 1.68f, 0.15f, DARK_METAL, light);
            VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, 0, 0, 0.06f, 0.15f, 1.68f, DARK_METAL, light);
            ps.popPose();
        }

        // --- PASS 3: Reflective Aviation Canopy Glass ---
        VertexConsumer glass = buffer.getBuffer(glassType);
        if (isApache) {
            VehicleMeshHelper.drawTaperedZ(ps, glass, 0, -0.05f, 1.96f, 1.10f, 0.62f, 1.48f, 1.82f, 0.98f, 0.56f, 0xFFFFFF, 0.90f, light);
            VehicleMeshHelper.drawTaperedZ(ps, glass, 0, 1.48f, 1.74f, 0.96f, 0.48f, 2.82f, 1.38f, 0.72f, 0.28f, 0xFFFFFF, 0.90f, light);
        } else {
            VehicleMeshHelper.drawTaperedZ(ps, glass, 0, 1.78f, 1.78f, 2.02f, 0.70f, 3.20f, 1.40f, 1.50f, 0.48f, 0xFFFFFF, 0.88f, light);
        }

        // --- PASS 4: Nav Lights, Rotor Tip Stripes, Blur Disc & Muzzle Flashes ---
        VertexConsumer glow = buffer.getBuffer(glowType);
        if (isApache) {
            if (!destroyed) {
                VehicleMeshHelper.drawCenteredBox(ps, glow, 0.10f, 1.00f, 4.19f, 0.14f, 0.14f, 0.04f, 0x33FF88, 0.95f, FULL_BRIGHT);
                for (int side : new int[]{-1, 1}) {
                    VehicleMeshHelper.drawCenteredBox(ps, glow, side * 2.68f, 0.98f, 0.12f, 0.12f, 0.10f, 0.16f,
                            side < 0 ? NAV_RED : NAV_GREEN, 0.95f, FULL_BRIGHT);
                }
            }
            if (muzzleFlash) {
                ps.pushPose();
                ps.translate(0, 0.46f, 2.52f);
                ps.mulPose(Axis.YP.rotationDegrees(-Mth.clamp(Mth.wrapDegrees(relTurretYaw), -110f, 110f)));
                ps.mulPose(Axis.XP.rotationDegrees(Mth.clamp(turretPitch, -20f, 55f)));
                renderMuzzleFlash(ps, glow, 0, -0.02f, 2.02f - barrelRecoil * 0.22f, 0.55f);
                ps.popPose();
            }
        } else {
            for (int side : new int[]{-1, 1}) {
                if (!destroyed) {
                    VehicleMeshHelper.drawCenteredBox(ps, glow, side * 1.22f, 1.34f, 0.55f, 0.10f, 0.10f, 0.14f,
                            side < 0 ? NAV_RED : NAV_GREEN, 0.95f, FULL_BRIGHT);
                }
                if (muzzleFlash) {
                    renderMuzzleFlash(ps, glow, side * 1.36f, 1.15f, 1.16f, 0.36f);
                }
            }
        }
        if (strobeOn) {
            VehicleMeshHelper.drawCenteredBox(ps, glow, 0, 3.05f, -5.56f, 0.14f, 0.14f, 0.14f, NAV_WHITE, 0.95f, FULL_BRIGHT);
        }
        ps.pushPose();
        ps.translate(0, mastY, 0.1f);
        ps.mulPose(Axis.YP.rotationDegrees(rotorAngle));
        for (int i = 0; i < blades; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees((360.0f / blades) * i));
            VehicleMeshHelper.drawCenteredBox(ps, glow, 0, 0.01f, radius - 0.26f, 0.27f, 0.055f, 0.32f, 0xE8C400, 1.0f, light);
            ps.popPose();
        }
        if (!destroyed && entity.getRotorSpeed() > 0.45f) {
            VehicleMeshHelper.drawRotorDisc(ps, glow, 0, -0.02f, 0, radius, 20, 0x262C32, 0.20f * entity.getRotorSpeed(), light);
        }
        ps.popPose();
    }

    private void renderPlane(PoseStack ps, MultiBufferSource buffer,
                             RenderType hullType, RenderType weaponType, RenderType glassType, RenderType glowType,
                             VehicleEntity entity, VehicleDefinition def,
                             int c1, int c2, int c3, boolean muzzleFlash, boolean strobeOn, boolean destroyed, int light) {
        boolean isWarthog = "warthog".equalsIgnoreCase(def.modelPreset());

        // --- PASS 1: Airframe, Wings & Tail ---
        VertexConsumer hull = buffer.getBuffer(hullType);
        VehicleMeshHelper.drawTaperedZ(ps, hull, 0, -3.15f, 1.08f, 1.22f, 0.96f, 2.85f, 1.06f, 1.42f, 1.00f, c1, 1.0f, light);
        VehicleMeshHelper.drawTaperedZ(ps, hull, 0, 2.85f, 1.04f, 1.36f, 0.94f, 4.75f, 0.96f, 0.64f, 0.56f, c2, 1.0f, light);

        if (isWarthog) {
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawSweptWing(ps, hull, side, 0.68f, 0.96f, 1.38f, -0.45f, 0.24f,
                        5.25f, 1.08f, 1.08f, -0.35f, 0.14f, c1, light);
                VehicleMeshHelper.drawCylinderZ(ps, hull, side * 1.26f, 1.88f, -2.85f, -0.55f, 0.45f, 0.48f, 12, c2, 1.0f, light);
                VehicleMeshHelper.drawCenteredBox(ps, hull, side * 0.86f, 1.58f, -1.68f, 0.60f, 0.16f, 0.88f, c2, light);
                VehicleMeshHelper.drawVerticalFin(ps, hull, side * 2.00f, 0.16f, 1.18f, -2.68f, -3.60f, 2.82f, -2.88f, -3.60f, c2, light);
            }
            VehicleMeshHelper.drawSweptWing(ps, hull, -1, 0.45f, 1.32f, -2.68f, -3.48f, 0.14f, 2.00f, 1.32f, -2.68f, -3.48f, 0.12f, c3, light);
            VehicleMeshHelper.drawSweptWing(ps, hull, 1, 0.45f, 1.32f, -2.68f, -3.48f, 0.14f, 2.00f, 1.32f, -2.68f, -3.48f, 0.12f, c3, light);
        } else {
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawSweptWing(ps, hull, side, 0.68f, 1.02f, 1.62f, -1.68f, 0.20f,
                        4.35f, 0.98f, -0.58f, -1.58f, 0.10f, c1, light);
                VehicleMeshHelper.drawSweptWing(ps, hull, side, 0.52f, 1.04f, -2.28f, -3.28f, 0.12f,
                        2.40f, 0.98f, -2.88f, -3.48f, 0.08f, c3, light);
            }
            VehicleMeshHelper.drawVerticalFin(ps, hull, 0, 0.18f, 1.48f, -1.35f, -3.12f, 3.52f, -2.50f, -3.32f, c2, light);
        }

        // --- PASS 2: Weapons, Radome, Intakes, Exhaust Nozzle & Landing Gear (Gunmetal) ---
        VertexConsumer weapon = buffer.getBuffer(weaponType);
        VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, 0.96f, 4.75f, 6.05f, 0.31f, 0.03f, 12, DARK_METAL, 1.0f, light);
        VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, 1.06f, -3.72f, -3.08f, 0.43f, 0.49f, 12, DARK_METAL, 1.0f, light);

        if (isWarthog) {
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 1.26f, 1.88f, -0.55f, -0.35f, 0.48f, 0.42f, 12, DARK_METAL, 1.0f, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 1.26f, 1.88f, -3.15f, -2.85f, 0.35f, 0.43f, 12, DARK_METAL, 1.0f, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 2.25f, 0.62f, -0.25f, 1.18f, 0.23f, 0.23f, 10, GUN_METAL, 1.0f, light);
                renderDetailedMissile(ps, weapon, side * 3.15f, 0.66f, -0.35f, 1.60f, DARK_METAL, 0xE5C100, 0xCCAA22, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 4.05f, 0.68f, -0.20f, 1.10f, 0.18f, 0.06f, 8, 0x3A4735, 1.0f, light);
            }
            // True 7-barrel circular GAU-8/A Avenger rotary cannon
            float spin = muzzleFlash ? (System.currentTimeMillis() % 180L) * 2.0f : 0.0f;
            for (int b = 0; b < 7; b++) {
                double ang = Math.toRadians(spin + (360.0 / 7.0) * b);
                float bx = (float) Math.cos(ang) * 0.10f;
                float by = 0.66f + (float) Math.sin(ang) * 0.10f;
                VehicleMeshHelper.drawCylinderZ(ps, weapon, bx, by, 4.35f, 6.20f, 0.036f, 0.032f, 6, GUN_METAL, 1.0f, light);
            }
            VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, 0.66f, 5.75f, 5.95f, 0.15f, 0.15f, 10, DARK_METAL, 1.0f, light);
        } else {
            VehicleMeshHelper.drawTaperedZ(ps, weapon, 0, 0.15f, 0.56f, 0.90f, 0.44f, 2.72f, 0.58f, 0.80f, 0.44f, DARK_METAL, 1.0f, light);
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 4.38f, 0.98f, -1.05f, 0.08f, 0.10f, 1.55f, DARK_METAL, light);
                renderDetailedMissile(ps, weapon, side * 4.46f, 0.98f, -1.75f, 2.25f, 0xEBEBEB, 0xE5C100, DARK_METAL, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 2.18f, 0.84f, -0.35f, 0.10f, 0.24f, 0.85f, DARK_METAL, light);
                VehicleMeshHelper.drawCylinderZ(ps, weapon, side * 2.18f, 0.64f, -1.02f, 0.48f, 0.17f, 0.05f, 10, 0x3D4A36, 1.0f, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 2.18f, 0.64f, -0.92f, 0.44f, 0.03f, 0.24f, DARK_METAL, light);
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 2.18f, 0.64f, -0.92f, 0.03f, 0.44f, 0.24f, DARK_METAL, light);
            }
        }

        if (entity.isLandingGearDown()) {
            VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, 0.48f, 2.58f, 0.12f, 0.68f, 0.12f, DARK_METAL, light);
            VehicleMeshHelper.drawCylinderX(ps, weapon, -0.14f, 0.14f, 0.20f, 2.58f, 0.20f, 10, TIRE_BLACK, light);
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.48f, 0.48f, -0.35f, 0.14f, 0.68f, 0.14f, DARK_METAL, light);
                VehicleMeshHelper.drawCylinderX(ps, weapon, side * 1.48f - 0.16f, side * 1.48f + 0.16f, 0.22f, -0.35f, 0.22f, 10, TIRE_BLACK, light);
            }
        }

        // --- PASS 3: Reflective Gold-ITO Bubble Canopy ---
        VertexConsumer glass = buffer.getBuffer(glassType);
        VehicleMeshHelper.drawTaperedZ(ps, glass, 0, 0.55f, 1.72f, 0.98f, 0.58f, 2.70f, 1.70f, 0.90f, 0.54f, 0xFFFFFF, 0.88f, light);
        VehicleMeshHelper.drawTaperedZ(ps, glass, 0, 2.70f, 1.58f, 0.86f, 0.44f, 3.72f, 1.24f, 0.54f, 0.24f, 0xFFFFFF, 0.88f, light);

        // --- PASS 4: Nav Lights, Strobe, Muzzle Flash & Plasma Afterburner ---
        VertexConsumer glow = buffer.getBuffer(glowType);
        if (!destroyed) {
            if (isWarthog) {
                for (int side : new int[]{-1, 1}) {
                    VehicleMeshHelper.drawCenteredBox(ps, glow, side * 5.30f, 1.12f, 0.45f, 0.14f, 0.12f, 0.18f,
                            side < 0 ? NAV_RED : NAV_GREEN, 0.95f, FULL_BRIGHT);
                }
            } else {
                for (int side : new int[]{-1, 1}) {
                    VehicleMeshHelper.drawCenteredBox(ps, glow, side * 4.32f, 1.05f, -0.60f, 0.12f, 0.10f, 0.16f,
                            side < 0 ? NAV_RED : NAV_GREEN, 0.95f, FULL_BRIGHT);
                }
                if (strobeOn) {
                    VehicleMeshHelper.drawCenteredBox(ps, glow, 0, 3.58f, -2.98f, 0.14f, 0.14f, 0.14f, NAV_WHITE, 0.95f, FULL_BRIGHT);
                }
            }
        }
        if (muzzleFlash) {
            if (isWarthog) {
                renderMuzzleFlash(ps, glow, 0, 0.66f, 6.22f, 0.72f);
            } else {
                renderMuzzleFlash(ps, glow, -0.78f, 1.24f, 2.45f, 0.50f);
            }
        }
        if (!destroyed && entity.isEngineOn() && entity.getFuel() > 0 && entity.getThrottle() > 0.12f) {
            float flicker = 0.88f + 0.22f * (float) Math.sin(System.currentTimeMillis() * 0.045);
            float flameLen = (0.80f + entity.getThrottle() * 2.95f) * flicker;
            VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 1.06f, -3.72f - flameLen, -3.68f, 0.04f, 0.37f, 10, AFTERBURNER_OUTER, 0.74f, FULL_BRIGHT);
            VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 1.06f, -3.72f - flameLen * 0.68f, -3.68f, 0.03f, 0.25f, 10, AFTERBURNER_MID, 0.88f, FULL_BRIGHT);
            VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 1.06f, -3.72f - flameLen * 0.38f, -3.68f, 0.02f, 0.16f, 8, AFTERBURNER_CORE, 0.96f, FULL_BRIGHT);
        }
    }

    private void renderTank(PoseStack ps, MultiBufferSource buffer,
                            RenderType hullType, RenderType weaponType, RenderType glowType,
                            int c1, int c2, int c3,
                            float relTurretYaw, float turretPitch, float barrelRecoil,
                            boolean muzzleFlash, boolean destroyed, int light) {
        float kickZ = -barrelRecoil * 0.58f;

        // --- PASS 1: Desert Composite Armor Hull, Side Skirts, Turret & Bore Evacuator ---
        VertexConsumer hull = buffer.getBuffer(hullType);
        VehicleMeshHelper.drawCenteredBox(ps, hull, 0, 0.92f, -0.15f, 2.90f, 0.90f, 5.05f, c1, light);
        VehicleMeshHelper.drawTaperedZ(ps, hull, 0, 2.36f, 0.92f, 2.86f, 0.88f, 3.48f, 0.72f, 2.72f, 0.34f, c2, 1.0f, light);
        for (int side : new int[]{-1, 1}) {
            VehicleMeshHelper.drawCenteredBox(ps, hull, side * 1.82f, 0.92f, 0.0f, 0.18f, 0.58f, 5.65f, c2, light);
        }

        ps.pushPose();
        ps.translate(0, 1.46f, 0.12f);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));
        VehicleMeshHelper.drawCenteredBox(ps, hull, 0, 0.46f, -0.78f, 2.52f, 0.82f, 2.18f, c1, light);
        VehicleMeshHelper.drawTaperedZ(ps, hull, 0, 0.32f, 0.46f, 2.52f, 0.82f, 1.78f, 0.44f, 1.66f, 0.70f, c2, 1.0f, light);
        VehicleMeshHelper.drawCylinderY(ps, hull, 0.64f, 0.88f, 1.14f, -0.35f, 0.40f, 0.36f, 10, c2, 1.0f, light);
        VehicleMeshHelper.drawCenteredBox(ps, hull, 0.80f, 1.22f, 0.05f, 0.16f, 0.18f, 0.24f, 0x3D5236, light);
        ps.pushPose();
        ps.translate(0, 0.44f, 1.68f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        VehicleMeshHelper.drawCylinderZ(ps, hull, 0, 0, 1.72f + kickZ, 2.55f + kickZ, 0.195f, 0.195f, 10, c2, 1.0f, light);
        ps.popPose();
        ps.popPose();

        // --- PASS 2: Tracks, Road Wheels, Engine Grill, Turret Gear & 120mm Cannon (Gunmetal) ---
        VertexConsumer weapon = buffer.getBuffer(weaponType);
        VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, 1.39f, -1.88f, 2.28f, 0.10f, 1.38f, DARK_METAL, light);
        for (int side : new int[]{-1, 1}) {
            VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.58f, 0.56f, 0.0f, 0.64f, 0.84f, 5.85f, TIRE_BLACK, light);
            for (int w = 0; w < 7; w++) {
                float wz = -2.42f + w * 0.81f;
                VehicleMeshHelper.drawCylinderX(ps, weapon, side * 1.58f - 0.35f, side * 1.58f + 0.35f, 0.34f, wz, 0.29f, 10, c3, light);
            }
        }
        ps.pushPose();
        ps.translate(0, 1.46f, 0.12f);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));
        VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, 0.56f, -2.08f, 2.18f, 0.44f, 0.48f, DARK_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, weapon, 0.64f, 1.24f, 0.05f, 0.16f, 0.18f, 0.52f, DARK_METAL, light);
        VehicleMeshHelper.drawCylinderZ(ps, weapon, 0.64f, 1.25f, 0.30f, 1.32f, 0.052f, 0.042f, 8, GUN_METAL, 1.0f, light);
        VehicleMeshHelper.drawCylinderY(ps, weapon, -0.70f, 0.88f, 1.22f, 0.15f, 0.24f, 0.20f, 8, DARK_METAL, 1.0f, light);
        for (int side : new int[]{-1, 1}) {
            VehicleMeshHelper.drawCenteredBox(ps, weapon, side * 1.18f, 0.68f, 0.96f, 0.24f, 0.22f, 0.44f, DARK_METAL, light);
            VehicleMeshHelper.drawCylinderY(ps, weapon, side * 0.98f, 0.88f, 2.45f, -1.68f, 0.025f, 0.015f, 6, DARK_METAL, 1.0f, light);
        }
        ps.pushPose();
        ps.translate(0, 0.44f, 1.68f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        VehicleMeshHelper.drawCenteredBox(ps, weapon, 0, 0, 0.16f, 0.56f, 0.46f, 0.52f, DARK_METAL, light);
        VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, 0, 0.35f + kickZ, 4.65f + kickZ, 0.13f, 0.105f, 10, GUN_METAL, 1.0f, light);
        VehicleMeshHelper.drawCylinderZ(ps, weapon, 0, 0, 4.55f + kickZ, 4.78f + kickZ, 0.125f, 0.125f, 10, DARK_METAL, 1.0f, light);
        ps.popPose();
        ps.popPose();

        // --- PASS 3: Headlights & 120mm Cannon Muzzle Blast ---
        VertexConsumer glow = buffer.getBuffer(glowType);
        if (!destroyed) {
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, glow, side * 1.18f, 1.04f, 3.00f, 0.22f, 0.14f, 0.08f, 0xFFEEBB, 0.95f, FULL_BRIGHT);
            }
        }
        if (muzzleFlash) {
            ps.pushPose();
            ps.translate(0, 1.46f, 0.12f);
            ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));
            ps.translate(0, 0.44f, 1.68f);
            ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
            renderMuzzleFlash(ps, glow, 0, 0, 4.78f + kickZ, 1.15f);
            ps.popPose();
        }
    }

    private void renderStaticTurret(PoseStack ps, MultiBufferSource buffer,
                                    RenderType hullType, RenderType weaponType, RenderType glowType,
                                    int c1, int c2, int c3,
                                    float relTurretYaw, float turretPitch,
                                    boolean muzzleFlash, boolean destroyed, int light) {
        float radarSpin = destroyed ? 35.0f : (System.currentTimeMillis() % 2400L) / 2400.0f * 360.0f;

        // --- PASS 1: Armored Pedestal, Footpads, Turret Housing, Radar Dish & Stinger Tubes ---
        VertexConsumer hull = buffer.getBuffer(hullType);
        VehicleMeshHelper.drawCylinderY(ps, hull, 0, 0.05f, 0.80f, 0, 1.08f, 0.90f, 8, c2, 1.0f, light);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(45.0f + i * 90.0f));
            VehicleMeshHelper.drawCenteredBox(ps, hull, 0, 0.08f, 1.95f, 0.48f, 0.14f, 0.48f, c3, light);
            ps.popPose();
        }
        ps.pushPose();
        ps.translate(0, 0.84f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));
        VehicleMeshHelper.drawTaperedZ(ps, hull, 0, -0.98f, 0.56f, 1.58f, 0.94f, 0.78f, 0.54f, 1.42f, 0.88f, c1, 1.0f, light);
        ps.pushPose();
        ps.translate(0, 1.18f, -0.60f);
        ps.mulPose(Axis.YP.rotationDegrees(radarSpin));
        VehicleMeshHelper.drawCenteredBox(ps, hull, 0, 0.36f, 0, 1.22f, 0.48f, 0.12f, c3, light);
        ps.popPose();
        ps.pushPose();
        ps.translate(0, 0.72f, 0.50f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        VehicleMeshHelper.drawCylinderZ(ps, hull, 0.76f, 0.24f, -0.25f, 1.38f, 0.145f, 0.145f, 10, c2, 1.0f, light);
        VehicleMeshHelper.drawCylinderZ(ps, hull, 0.76f, -0.06f, -0.25f, 1.38f, 0.145f, 0.145f, 10, c2, 1.0f, light);
        ps.popPose();
        ps.popPose();

        // --- PASS 2: Outrigger Struts, Ammo Drum, Radar Mast & 6-Barrel M61 Vulcan (Gunmetal) ---
        VertexConsumer weapon = buffer.getBuffer(weaponType);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(45.0f + i * 90.0f));
            VehicleMeshHelper.drawTaperedZ(ps, weapon, 0, 0.78f, 0.32f, 0.38f, 0.34f, 1.92f, 0.14f, 0.28f, 0.22f, DARK_METAL, 1.0f, light);
            ps.popPose();
        }
        ps.pushPose();
        ps.translate(0, 0.84f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));
        VehicleMeshHelper.drawCylinderX(ps, weapon, -1.16f, -0.74f, 0.54f, -0.15f, 0.44f, 10, c2, light);
        ps.pushPose();
        ps.translate(0, 1.18f, -0.60f);
        ps.mulPose(Axis.YP.rotationDegrees(radarSpin));
        VehicleMeshHelper.drawCylinderY(ps, weapon, 0, -0.12f, 0.22f, 0, 0.12f, 0.10f, 8, DARK_METAL, 1.0f, light);
        ps.popPose();
        ps.pushPose();
        ps.translate(0, 0.72f, 0.50f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        float barrelSpin = muzzleFlash ? (System.currentTimeMillis() % 180L) * 2.0f : 0.0f;
        float barrelRingR = 0.115f;
        for (int b = 0; b < 6; b++) {
            double ang = Math.toRadians(barrelSpin + b * 60.0);
            float bx = -0.18f + (float) Math.cos(ang) * barrelRingR;
            float by = (float) Math.sin(ang) * barrelRingR;
            VehicleMeshHelper.drawCylinderZ(ps, weapon, bx, by, 0.10f, 2.55f, 0.038f, 0.034f, 6, GUN_METAL, 1.0f, light);
        }
        VehicleMeshHelper.drawCylinderZ(ps, weapon, -0.18f, 0, 1.20f, 1.36f, 0.175f, 0.175f, 10, DARK_METAL, 1.0f, light);
        VehicleMeshHelper.drawCylinderZ(ps, weapon, -0.18f, 0, 2.22f, 2.38f, 0.175f, 0.175f, 10, DARK_METAL, 1.0f, light);
        ps.popPose();
        ps.popPose();

        // --- PASS 3: Radar Beacon, Stinger Nose Caps & Vulcan Muzzle Flash ---
        VertexConsumer glow = buffer.getBuffer(glowType);
        ps.pushPose();
        ps.translate(0, 0.84f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));
        if (!destroyed) {
            ps.pushPose();
            ps.translate(0, 1.18f, -0.60f);
            ps.mulPose(Axis.YP.rotationDegrees(radarSpin));
            VehicleMeshHelper.drawCenteredBox(ps, glow, 0, 0.36f, 0.08f, 0.18f, 0.18f, 0.04f, 0x33FF66, 0.95f, FULL_BRIGHT);
            ps.popPose();
        }
        ps.pushPose();
        ps.translate(0, 0.72f, 0.50f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        VehicleMeshHelper.drawCylinderZ(ps, glow, 0.76f, 0.24f, 1.38f, 1.46f, 0.115f, 0.095f, 8, 0xEE3322, 0.95f, FULL_BRIGHT);
        VehicleMeshHelper.drawCylinderZ(ps, glow, 0.76f, -0.06f, 1.38f, 1.46f, 0.115f, 0.095f, 8, 0xEE3322, 0.95f, FULL_BRIGHT);
        if (muzzleFlash) {
            renderMuzzleFlash(ps, glow, -0.18f, 0, 2.58f, 0.62f);
        }
        ps.popPose();
        ps.popPose();
    }
}
