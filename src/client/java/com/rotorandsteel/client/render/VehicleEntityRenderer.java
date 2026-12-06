package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Optional;

/**
 * MCHeli-grade high-poly articulated 3D renderer for Rotor & Steel.
 * Renders smooth-shaded multi-part Wavefront .obj models with 512x512 UV military liveries,
 * depth-tested opaque cutouts, translucent reflective canopy glass (auto-hidden in 1st-person
 * cockpit view for crystal-clear pilot visibility!), spinning rotors + circular motion blur discs,
 * flickering plasma afterburners, physical cannon barrel recoil, 3D muzzle flashes, and charred burning wreckage.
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
    private static final int AFTERBURNER_OUTER = 0xFF6A14;
    private static final int AFTERBURNER_MID = 0xFFCC44;
    private static final int AFTERBURNER_CORE = 0x99EEFF;

    public VehicleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 2.6f;
    }

    @Override
    public ResourceLocation getTextureLocation(VehicleEntity entity) {
        return MILITARY_OLIVE;
    }

    private ResourceLocation selectFallbackHullTexture(VehicleDefinition def) {
        return switch (def.category()) {
            case PLANE -> FIGHTER_GREY;
            case TANK -> DESERT_TAN;
            case HELICOPTER, TURRET -> MILITARY_OLIVE;
        };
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
        float damageShade = destroyed ? 0.65f : (hpRatio < 0.45f ? 0.72f + hpRatio * 0.6f : 1.0f);

        Minecraft mc = Minecraft.getInstance();
        boolean firstPersonInside = mc.options.getCameraType().isFirstPerson()
                && mc.player != null && entity.hasPassenger(mc.player);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));

        float renderScale = def.renderScale();
        poseStack.scale(renderScale, renderScale, renderScale);

        // Resolve livery texture: Wreck > Configured Custom/Built-In 512x512 Livery > Fallback Camo
        ResourceLocation activeTexture = destroyed ? WRECK_TEXTURE : selectFallbackHullTexture(def);
        boolean hasCustomTexture = false;
        if (!destroyed && def.hasCustomTexture()) {
            ResourceLocation customTex = ResourceLocation.tryParse(def.texture());
            if (customTex != null && ObjModelLoader.resourceExists(customTex)) {
                activeTexture = customTex;
                hasCustomTexture = true;
            }
        }
        final ResourceLocation hullTex = activeTexture;
        final ResourceLocation glassTex = destroyed ? WRECK_TEXTURE : CANOPY_TEXTURE;
        final boolean textured = hasCustomTexture || destroyed;
        final float finalRotorAngle = rotorAngle;
        final float relTurretYaw = turretYaw - yaw;

        boolean renderedObj = false;

        // 1. Articulated multi-part high-poly OBJ model (used by ALL built-in vehicles & custom packs!)
        if (def.objParts() != null && def.objParts().hasBody()) {
            var parts = def.objParts();
            ResourceLocation bodyLoc = ResourceLocation.tryParse(parts.body());
            Optional<ObjModelLoader.ObjMesh> bodyMesh = bodyLoc != null ? ObjModelLoader.getOrLoad(bodyLoc) : Optional.empty();
            if (bodyMesh.isPresent()) {
                renderedObj = true;
                poseStack.pushPose();
                poseStack.translate(0.0f, parts.offsetY(), 0.0f);
                poseStack.scale(parts.scale(), parts.scale(), parts.scale());

                bodyMesh.get().renderMultiPass(poseStack, buffer, hullTex, glassTex,
                        def.primaryColor(), textured, damageShade, firstPersonInside, packedLight);

                // Spinning main rotor OBJ + high-RPM circular blur disc
                if (parts.hasMainRotor()) {
                    ResourceLocation rLoc = ResourceLocation.tryParse(parts.mainRotor());
                    if (rLoc != null) {
                        ObjModelLoader.getOrLoad(rLoc).ifPresent(rotorMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(0.0f, parts.rotorPivotY(), parts.rotorPivotZ());
                            poseStack.mulPose(Axis.YP.rotationDegrees(finalRotorAngle));
                            rotorMesh.renderMultiPass(poseStack, buffer, hullTex, glassTex,
                                    def.secondaryColor(), textured, damageShade, false, packedLight);
                            if (!destroyed && entity.getRotorSpeed() > 0.45f) {
                                VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEXTURE));
                                float discR = Math.max(3.2f, def.rotorRadius());
                                VehicleMeshHelper.drawRotorDisc(poseStack, glow, 0, -0.02f, 0, discR, 24,
                                        0x22282E, 0.19f * entity.getRotorSpeed(), packedLight);
                            }
                            poseStack.popPose();
                        });
                    }
                }

                // Spinning tail rotor OBJ
                if (parts.hasTailRotor()) {
                    ResourceLocation trLoc = ResourceLocation.tryParse(parts.tailRotor());
                    if (trLoc != null) {
                        ObjModelLoader.getOrLoad(trLoc).ifPresent(tailMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(parts.tailRotorPivotX(), parts.tailRotorPivotY(), parts.tailRotorPivotZ());
                            poseStack.mulPose(Axis.XP.rotationDegrees(finalRotorAngle * 2.6f));
                            tailMesh.renderMultiPass(poseStack, buffer, hullTex, glassTex,
                                    def.secondaryColor(), textured, damageShade, false, packedLight);
                            poseStack.popPose();
                        });
                    }
                }

                // Independently slewing turret (360-deg for tanks/AA, ±110-deg chin turret for gunships) & recoiling barrel OBJ
                if (parts.hasTurret()) {
                    ResourceLocation tLoc = ResourceLocation.tryParse(parts.turret());
                    if (tLoc != null) {
                        ObjModelLoader.getOrLoad(tLoc).ifPresent(turretMesh -> {
                            float clampedTurretYaw = def.category() == VehicleCategory.HELICOPTER
                                    ? Mth.clamp(Mth.wrapDegrees(relTurretYaw), -110.0f, 110.0f)
                                    : relTurretYaw;
                            poseStack.pushPose();
                            poseStack.translate(0.0f, parts.turretPivotY(), parts.turretPivotZ());
                            poseStack.mulPose(Axis.YP.rotationDegrees(-clampedTurretYaw));
                            turretMesh.renderMultiPass(poseStack, buffer, hullTex, glassTex,
                                    def.primaryColor(), textured, damageShade, firstPersonInside, packedLight);

                            if (parts.hasBarrel()) {
                                ResourceLocation bLoc = ResourceLocation.tryParse(parts.barrel());
                                if (bLoc != null) {
                                    ObjModelLoader.getOrLoad(bLoc).ifPresent(barrelMesh -> {
                                        poseStack.pushPose();
                                        poseStack.translate(0.0f, parts.barrelPivotY(), parts.barrelPivotZ());
                                        float clampedPitch = def.category() == VehicleCategory.HELICOPTER
                                                ? Mth.clamp(turretPitch, -20.0f, 55.0f)
                                                : turretPitch;
                                        poseStack.mulPose(Axis.XP.rotationDegrees(clampedPitch));
                                        float kickZ = -barrelRecoil * (def.category() == VehicleCategory.TANK ? 0.58f : 0.14f);
                                        poseStack.translate(0.0f, 0.0f, kickZ);
                                        barrelMesh.renderMultiPass(poseStack, buffer, hullTex, glassTex,
                                                def.accentColor(), textured, damageShade, false, packedLight);
                                        if (muzzleFlash) {
                                            VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEXTURE));
                                            float fz = switch (def.category()) {
                                                case TANK -> 4.86f;
                                                case HELICOPTER -> 1.55f;
                                                default -> 2.68f;
                                            };
                                            float fx = def.category() == VehicleCategory.TURRET ? -0.18f : 0.0f;
                                            float fSize = def.category() == VehicleCategory.TANK ? 1.15f : 0.58f;
                                            renderMuzzleFlash(poseStack, glow, fx, 0.0f, fz, fSize);
                                        }
                                        poseStack.popPose();
                                    });
                                }
                            }
                            poseStack.popPose();
                        });
                    }
                }

                // Dynamic jet plasma afterburner & nose cannon muzzle flash
                renderDynamicFx(poseStack, buffer, entity, def, muzzleFlash, destroyed);

                poseStack.popPose();
            }
        }

        // 2. Single-file custom OBJ model
        if (!renderedObj && def.objModel() != null && !def.objModel().isBlank()) {
            ResourceLocation objLoc = ResourceLocation.tryParse(def.objModel());
            if (objLoc != null) {
                Optional<ObjModelLoader.ObjMesh> mesh = ObjModelLoader.getOrLoad(objLoc);
                if (mesh.isPresent()) {
                    renderedObj = true;
                    mesh.get().renderMultiPass(poseStack, buffer, hullTex, glassTex,
                            def.primaryColor(), textured, damageShade, firstPersonInside, packedLight);
                    renderDynamicFx(poseStack, buffer, entity, def, muzzleFlash, destroyed);
                }
            }
        }

        // 3. Fallback procedural block mesh if a custom pack references an unloaded/missing OBJ
        if (!renderedObj) {
            VertexConsumer fallbackVc = buffer.getBuffer(RenderType.entityCutoutNoCull(hullTex));
            VehicleMeshHelper.drawCenteredBox(poseStack, fallbackVc, 0, 1.1f, 0, 2.2f, 1.2f, 4.4f, def.primaryColor(), packedLight);
        }

        // Glowing fiery wreck core when destroyed
        if (destroyed) {
            renderBurningWreckCore(poseStack, buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEXTURE)));
        }

        poseStack.popPose();
    }

    private void renderDynamicFx(PoseStack ps, MultiBufferSource buffer, VehicleEntity entity,
                                 VehicleDefinition def, boolean muzzleFlash, boolean destroyed) {
        if (destroyed) return;
        boolean hasAfterburner = def.category() == VehicleCategory.PLANE
                && entity.isEngineOn() && entity.getFuel() > 0 && entity.getThrottle() > 0.12f;
        boolean hasArticulatedBarrel = def.objParts() != null && def.objParts().hasBarrel();
        boolean hasFixedMuzzle = muzzleFlash && !hasArticulatedBarrel
                && (def.category() == VehicleCategory.PLANE || def.category() == VehicleCategory.HELICOPTER);
        if (!hasAfterburner && !hasFixedMuzzle) return;

        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEXTURE));
        if (hasAfterburner) {
            float flicker = 0.88f + 0.22f * (float) Math.sin(System.currentTimeMillis() * 0.045);
            float flameLen = (0.85f + entity.getThrottle() * 3.10f) * flicker;
            if ("warthog".equalsIgnoreCase(def.modelPreset())) {
                // Twin high-mounted A-10 TF34 jet plumes
                for (int side : new int[]{-1, 1}) {
                    VehicleMeshHelper.drawCylinderZ(ps, glow, side * 1.28f, 1.94f, -3.15f - flameLen * 0.7f, -3.12f,
                            0.04f, 0.30f, 10, AFTERBURNER_OUTER, 0.72f, FULL_BRIGHT);
                    VehicleMeshHelper.drawCylinderZ(ps, glow, side * 1.28f, 1.94f, -3.15f - flameLen * 0.42f, -3.12f,
                            0.02f, 0.18f, 8, AFTERBURNER_CORE, 0.94f, FULL_BRIGHT);
                }
            } else {
                // F-16 main afterburner plasma cone
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 1.06f, -3.95f - flameLen, -3.90f, 0.04f, 0.38f, 10, AFTERBURNER_OUTER, 0.74f, FULL_BRIGHT);
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 1.06f, -3.95f - flameLen * 0.68f, -3.90f, 0.03f, 0.26f, 10, AFTERBURNER_MID, 0.88f, FULL_BRIGHT);
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 1.06f, -3.95f - flameLen * 0.38f, -3.90f, 0.02f, 0.16f, 8, AFTERBURNER_CORE, 0.96f, FULL_BRIGHT);
            }
        }
        if (hasFixedMuzzle) {
            if ("warthog".equalsIgnoreCase(def.modelPreset())) {
                renderMuzzleFlash(ps, glow, 0.0f, 0.66f, 6.25f, 0.80f);
            } else if ("falcon".equalsIgnoreCase(def.modelPreset())) {
                renderMuzzleFlash(ps, glow, -0.78f, 1.24f, 2.55f, 0.55f);
            } else if ("apache".equalsIgnoreCase(def.modelPreset())) {
                renderMuzzleFlash(ps, glow, 0.0f, 0.48f, 3.85f, 0.55f);
            } else {
                renderMuzzleFlash(ps, glow, 1.35f, 1.15f, 1.25f, 0.40f);
                renderMuzzleFlash(ps, glow, -1.35f, 1.15f, 1.25f, 0.40f);
            }
        }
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
}
