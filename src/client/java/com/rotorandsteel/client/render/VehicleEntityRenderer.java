package com.rotorandsteel.client.render;

import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.data.VehicleCategory;
import com.rotorandsteel.data.VehicleDefinition;
import com.rotorandsteel.entity.VehicleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Optional;

/**
 * Articulated 3D renderer for all Rotor & Steel vehicle classes (Helicopters, Planes/Jets,
 * Tanks, Static AA Turrets) with spinning rotors, slewing turrets, elevating gun barrels,
 * retractable landing gear, jet afterburners, and optional custom Wavefront .obj meshes.
 */
public class VehicleEntityRenderer extends EntityRenderer<VehicleEntity> {
    public static final ResourceLocation WHITE_TEXTURE = RotorAndSteelMod.id("textures/entity/white.png");
    private static final int GLASS_COLOR = 0x224455;
    private static final int DARK_METAL = 0x1E2124;
    private static final int GUN_METAL = 0x2E3238;
    private static final int TIRE_BLACK = 0x161618;
    private static final int AFTERBURNER_ORANGE = 0xFF7711;
    private static final int AFTERBURNER_CORE = 0xFFEE99;

    public VehicleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.6f;
    }

    @Override
    public ResourceLocation getTextureLocation(VehicleEntity entity) {
        return WHITE_TEXTURE;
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
        float rotorAngle = Mth.lerp(partialTick, entity.prevRotorAngle, entity.rotorAngle);
        if (entity.rotorAngle < entity.prevRotorAngle) {
            rotorAngle = Mth.lerp(partialTick, entity.prevRotorAngle, entity.rotorAngle + 360.0f);
        }

        poseStack.pushPose();
        // Align local +Z with Minecraft entity forward (-sin(yaw), 0, cos(yaw))
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));

        // Resolve custom skin texture from resource packs if configured & present
        ResourceLocation activeTexture = WHITE_TEXTURE;
        boolean hasCustomTexture = false;
        if (def.hasCustomTexture()) {
            ResourceLocation customTex = ResourceLocation.tryParse(def.texture());
            if (customTex != null && ObjModelLoader.resourceExists(customTex)) {
                activeTexture = customTex;
                hasCustomTexture = true;
            }
        }

        final float finalRotorAngle = rotorAngle;
        final boolean textured = hasCustomTexture;

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(activeTexture));

        // 1. Articulated multi-part OBJ model from custom resource pack
        if (def.objParts() != null && def.objParts().hasBody()) {
            var parts = def.objParts();
            ResourceLocation bodyLoc = ResourceLocation.tryParse(parts.body());
            Optional<ObjModelLoader.ObjMesh> bodyMesh = bodyLoc != null ? ObjModelLoader.getOrLoad(bodyLoc) : Optional.empty();
            if (bodyMesh.isPresent()) {
                poseStack.pushPose();
                poseStack.translate(0.0f, parts.offsetY(), 0.0f);
                poseStack.scale(parts.scale(), parts.scale(), parts.scale());
                bodyMesh.get().render(poseStack, vc, def.primaryColor(), textured, packedLight);

                // Optional spinning main rotor OBJ
                if (parts.hasMainRotor()) {
                    ResourceLocation rLoc = ResourceLocation.tryParse(parts.mainRotor());
                    if (rLoc != null) {
                        ObjModelLoader.getOrLoad(rLoc).ifPresent(rotorMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(0.0f, parts.rotorPivotY(), parts.rotorPivotZ());
                            poseStack.mulPose(Axis.YP.rotationDegrees(finalRotorAngle));
                            rotorMesh.render(poseStack, vc, def.secondaryColor(), textured, packedLight);
                            poseStack.popPose();
                        });
                    }
                }
                // Optional spinning tail rotor OBJ
                if (parts.hasTailRotor()) {
                    ResourceLocation trLoc = ResourceLocation.tryParse(parts.tailRotor());
                    if (trLoc != null) {
                        ObjModelLoader.getOrLoad(trLoc).ifPresent(tailMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(parts.tailRotorPivotX(), parts.tailRotorPivotY(), parts.tailRotorPivotZ());
                            poseStack.mulPose(Axis.XP.rotationDegrees(finalRotorAngle * 2.4f));
                            tailMesh.render(poseStack, vc, def.secondaryColor(), textured, packedLight);
                            poseStack.popPose();
                        });
                    }
                }
                // Optional slewing turret & elevating barrel OBJ
                if (parts.hasTurret()) {
                    ResourceLocation tLoc = ResourceLocation.tryParse(parts.turret());
                    if (tLoc != null) {
                        ObjModelLoader.getOrLoad(tLoc).ifPresent(turretMesh -> {
                            poseStack.pushPose();
                            poseStack.translate(0.0f, parts.turretPivotY(), parts.turretPivotZ());
                            poseStack.mulPose(Axis.YP.rotationDegrees(-(turretYaw - yaw)));
                            turretMesh.render(poseStack, vc, def.primaryColor(), textured, packedLight);
                            if (parts.hasBarrel()) {
                                ResourceLocation bLoc = ResourceLocation.tryParse(parts.barrel());
                                if (bLoc != null) {
                                    ObjModelLoader.getOrLoad(bLoc).ifPresent(barrelMesh -> {
                                        poseStack.pushPose();
                                        poseStack.translate(0.0f, parts.barrelPivotY(), parts.barrelPivotZ());
                                        poseStack.mulPose(Axis.XP.rotationDegrees(turretPitch));
                                        barrelMesh.render(poseStack, vc, def.accentColor(), textured, packedLight);
                                        poseStack.popPose();
                                    });
                                }
                            }
                            poseStack.popPose();
                        });
                    }
                }
                poseStack.popPose();
                poseStack.popPose();
                return;
            }
        }

        // 2. Single-file custom OBJ model from resource pack
        if (def.objModel() != null && !def.objModel().isBlank()) {
            ResourceLocation objLoc = ResourceLocation.tryParse(def.objModel());
            if (objLoc != null) {
                Optional<ObjModelLoader.ObjMesh> mesh = ObjModelLoader.getOrLoad(objLoc);
                if (mesh.isPresent()) {
                    mesh.get().render(poseStack, vc, def.primaryColor(), hasCustomTexture, packedLight);
                    poseStack.popPose();
                    return;
                }
            }
        }

        // 3. Built-in articulated 3D vehicle models (also respects custom texture overlays!)
        switch (def.category()) {
            case HELICOPTER -> renderHelicopter(poseStack, vc, entity, def, rotorAngle, turretYaw - yaw, turretPitch, packedLight);
            case PLANE -> renderPlane(poseStack, vc, entity, def, packedLight);
            case TANK -> renderTank(poseStack, vc, def, turretYaw - yaw, turretPitch, packedLight);
            case TURRET -> renderStaticTurret(poseStack, vc, entity, def, turretYaw - yaw, turretPitch, packedLight);
        }

        poseStack.popPose();
    }

    private void renderHelicopter(PoseStack ps, VertexConsumer vc, VehicleEntity entity, VehicleDefinition def,
                                  float rotorAngle, float relTurretYaw, float turretPitch, int light) {
        int c1 = def.primaryColor();
        int c2 = def.secondaryColor();
        int c3 = def.accentColor();
        boolean isApache = "apache".equalsIgnoreCase(def.modelPreset());

        // Main fuselage body
        if (isApache) {
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.15f, 0.3f, 1.45f, 1.1f, 4.4f, c1, light);
            // Tapered nose & sensor TADS pod
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.95f, 2.95f, 1.0f, 0.72f, 1.4f, c2, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.95f, 3.75f, 0.55f, 0.48f, 0.45f, DARK_METAL, light);
            // Tandem armored cockpit canopy
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.85f, 1.25f, 1.1f, 0.62f, 2.35f, GLASS_COLOR, 0.78f, light);
            // Stub weapon wings
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, 0.3f, 4.6f, 0.22f, 1.0f, c2, light);
            // Rocket pods & Hellfire racks under stub wings
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.45f, 0.78f, 0.45f, 0.46f, 0.46f, 1.35f, GUN_METAL, light);
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 2.05f, 0.80f, 0.40f, 0.32f, 0.32f, 1.45f, DARK_METAL, light);
                // Side twin-turbine engine nacelles
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 0.88f, 1.55f, -0.3f, 0.55f, 0.60f, 2.1f, c2, light);
            }
            // Chin 30mm chain gun turret
            ps.pushPose();
            ps.translate(0, 0.48f, 2.45f);
            ps.mulPose(Axis.YP.rotationDegrees(-Mth.clamp(Mth.wrapDegrees(relTurretYaw), -110f, 110f)));
            ps.mulPose(Axis.XP.rotationDegrees(Mth.clamp(turretPitch, -20f, 55f)));
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.42f, 0.32f, 0.55f, DARK_METAL, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, -0.04f, 0.85f, 0.14f, 0.14f, 1.45f, GUN_METAL, light);
            ps.popPose();
        } else {
            // Black Hawk / Utility Helicopter wider transport cabin
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.25f, 0.3f, 2.25f, 1.35f, 4.6f, c1, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, 2.95f, 1.75f, 0.85f, 1.15f, c2, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.65f, 2.45f, 1.85f, 0.75f, 1.15f, GLASS_COLOR, 0.75f, light);
            // Top twin turbine cowling
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 2.15f, 0.1f, 1.45f, 0.52f, 2.6f, c2, light);
            // Side door miniguns
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.38f, 1.15f, 0.3f, 0.18f, 0.18f, 1.15f, GUN_METAL, light);
            }
        }

        // Landing skids / wheels
        for (int side : new int[]{-1, 1}) {
            VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.05f, 0.12f, 0.3f, 0.18f, 0.16f, 3.6f, DARK_METAL, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, side * 0.92f, 0.42f, 1.3f, 0.14f, 0.55f, 0.14f, DARK_METAL, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, side * 0.92f, 0.42f, -0.8f, 0.14f, 0.55f, 0.14f, DARK_METAL, light);
        }

        // Tail boom & vertical fin
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.32f, -3.4f, 0.62f, 0.68f, 3.8f, c1, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.92f, -5.2f, 0.24f, 1.55f, 0.85f, c2, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.25f, -4.9f, 2.1f, 0.14f, 0.55f, c3, light);

        // Main rotor mast & spinning blades
        float mastY = isApache ? 2.42f : 2.62f;
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, mastY - 0.25f, 0.1f, 0.34f, 0.55f, 0.34f, DARK_METAL, light);

        ps.pushPose();
        ps.translate(0, mastY, 0.1f);
        ps.mulPose(Axis.YP.rotationDegrees(rotorAngle));
        int blades = Math.max(2, def.rotorBlades());
        float radius = Math.max(2.5f, def.rotorRadius());
        for (int i = 0; i < blades; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees((360.0f / blades) * i));
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, radius * 0.5f, 0.24f, 0.05f, radius, DARK_METAL, light);
            // Yellow rotor tip stripes
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.01f, radius - 0.22f, 0.25f, 0.06f, 0.32f, 0xE5C100, light);
            ps.popPose();
        }
        // Semi-transparent rotor motion blur disc at high RPM
        if (entity.getRotorSpeed() > 0.55f) {
            float blurAlpha = 0.14f * entity.getRotorSpeed();
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, -0.02f, 0, radius * 1.9f, 0.02f, radius * 1.9f, 0x22262A, blurAlpha, light);
        }
        ps.popPose();

        // Spinning tail rotor
        if (def.hasTailRotor()) {
            ps.pushPose();
            ps.translate(0.28f, 2.05f, -5.2f);
            ps.mulPose(Axis.XP.rotationDegrees(rotorAngle * 2.4f));
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.06f, 1.55f, 0.16f, DARK_METAL, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.06f, 0.16f, 1.55f, DARK_METAL, light);
            ps.popPose();
        }
    }

    private void renderPlane(PoseStack ps, VertexConsumer vc, VehicleEntity entity, VehicleDefinition def, int light) {
        int c1 = def.primaryColor();
        int c2 = def.secondaryColor();
        int c3 = def.accentColor();
        boolean isWarthog = "warthog".equalsIgnoreCase(def.modelPreset());

        // Main fuselage
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, 0.2f, 1.35f, 0.98f, 6.2f, c1, light);
        // Pointed nose cone
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.0f, 4.1f, 0.92f, 0.72f, 1.7f, c2, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.98f, 5.25f, 0.45f, 0.42f, 0.85f, DARK_METAL, light);
        // Bubble cockpit canopy
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.72f, 1.85f, 0.92f, 0.58f, 2.15f, GLASS_COLOR, 0.72f, light);

        if (isWarthog) {
            // A-10 Warthog: long straight thick attack wings, GAU-8 nose gun, twin rear engines, H-tail
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.95f, 0.35f, 9.4f, 0.22f, 1.75f, c1, light);
            // GAU-8 Avenger rotary cannon sticking out of nose
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.74f, 5.15f, 0.28f, 0.28f, 1.4f, GUN_METAL, light);
            // Twin high-mounted rear turbofan nacelles
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.15f, 1.78f, -1.75f, 0.78f, 0.78f, 2.25f, c2, light);
                // Under-wing ordnance pylons (rockets/bombs)
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 2.4f, 0.65f, 0.4f, 0.36f, 0.36f, 1.45f, GUN_METAL, light);
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 3.5f, 0.68f, 0.4f, 0.24f, 0.24f, 1.55f, c3, light);
            }
            // H-Tail horizontal stabilizer + twin vertical fins
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.32f, -3.15f, 3.6f, 0.16f, 0.95f, c2, light);
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.72f, 1.92f, -3.15f, 0.18f, 1.35f, 0.95f, c2, light);
            }
        } else {
            // F-16 Falcon: swept delta wings, ventral intake, single tall tail fin, wingtip Sidewinders
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.02f, -0.35f, 7.6f, 0.18f, 2.4f, c1, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.02f, 0.95f, 4.2f, 0.18f, 1.4f, c2, light);
            // Ventral intake under fuselage
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.56f, 1.25f, 0.85f, 0.42f, 2.6f, DARK_METAL, light);
            // Wingtip AIM-9 missiles & under-wing bombs
            for (int side : new int[]{-1, 1}) {
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 3.92f, 1.02f, -0.25f, 0.18f, 0.18f, 1.9f, 0xEEEEEE, light);
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 2.15f, 0.72f, -0.2f, 0.34f, 0.34f, 1.45f, GUN_METAL, light);
            }
            // Single tall vertical tail fin & horizontal elevons
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 2.15f, -2.55f, 0.2f, 1.85f, 1.45f, c2, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, -2.95f, 3.8f, 0.14f, 1.05f, c3, light);
        }

        // Jet exhaust nozzle & dynamic afterburner flame cone
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, -3.15f, 0.78f, 0.78f, 0.65f, DARK_METAL, light);
        if (entity.isEngineOn() && entity.getFuel() > 0 && entity.getThrottle() > 0.15f) {
            float flameLen = 0.6f + entity.getThrottle() * 2.2f;
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, -3.45f - flameLen * 0.5f, 0.56f, 0.56f, flameLen, AFTERBURNER_ORANGE, 0.85f, 0xF000F0);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.05f, -3.45f - flameLen * 0.35f, 0.30f, 0.30f, flameLen * 0.7f, AFTERBURNER_CORE, 0.95f, 0xF000F0);
        }

        // Retractable landing gear
        if (entity.isLandingGearDown()) {
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.34f, 2.5f, 0.22f, 0.65f, 0.22f, TIRE_BLACK, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, -1.35f, 0.34f, -0.4f, 0.26f, 0.65f, 0.26f, TIRE_BLACK, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, 1.35f, 0.34f, -0.4f, 0.26f, 0.65f, 0.26f, TIRE_BLACK, light);
        }
    }

    private void renderTank(PoseStack ps, VertexConsumer vc, VehicleDefinition def,
                            float relTurretYaw, float turretPitch, int light) {
        int c1 = def.primaryColor();
        int c2 = def.secondaryColor();
        int c3 = def.accentColor();

        // Main armored hull
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.88f, 0.0f, 2.75f, 0.92f, 5.2f, c1, light);
        // Sloped glacis armor plate
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.78f, 2.85f, 2.55f, 0.62f, 0.75f, c2, light);
        // Rear engine deck grill
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.38f, -1.75f, 2.15f, 0.12f, 1.35f, DARK_METAL, light);

        // Left & right armored tracks + road wheels + side skirts
        for (int side : new int[]{-1, 1}) {
            VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.48f, 0.52f, 0.0f, 0.64f, 0.88f, 5.5f, TIRE_BLACK, light);
            VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.62f, 0.88f, 0.0f, 0.22f, 0.55f, 5.3f, c2, light);
            for (int w = -2; w <= 2; w++) {
                VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.52f, 0.32f, w * 1.05f, 0.68f, 0.45f, 0.45f, c3, light);
            }
        }

        // Independently rotating 360-degree armored turret
        ps.pushPose();
        ps.translate(0, 1.45f, 0.15f);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));

        // Turret bustle & angular cheeks
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.45f, -0.25f, 2.35f, 0.82f, 3.05f, c1, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.45f, 1.45f, 1.75f, 0.74f, 0.65f, c2, light);
        // Commander cupola + roof .50 cal MG
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0.58f, 0.98f, -0.35f, 0.65f, 0.28f, 0.65f, c2, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0.58f, 1.24f, 0.25f, 0.16f, 0.18f, 1.15f, GUN_METAL, light);
        // Smoke grenade dischargers
        for (int side : new int[]{-1, 1}) {
            VehicleMeshHelper.drawCenteredBox(ps, vc, side * 1.18f, 0.62f, 0.92f, 0.22f, 0.22f, 0.42f, DARK_METAL, light);
        }

        // Independently elevating 120mm main cannon barrel + bore evacuator
        ps.pushPose();
        ps.translate(0, 0.42f, 1.65f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0.2f, 0.42f, 0.38f, 0.45f, DARK_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 2.15f, 0.22f, 0.22f, 3.85f, GUN_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 1.85f, 0.32f, 0.32f, 0.75f, c2, light); // bore evacuator
        ps.popPose();

        ps.popPose();
    }

    private void renderStaticTurret(PoseStack ps, VertexConsumer vc, VehicleEntity entity, VehicleDefinition def,
                                    float relTurretYaw, float turretPitch, int light) {
        int c1 = def.primaryColor();
        int c2 = def.secondaryColor();
        int c3 = def.accentColor();

        // Reinforced stationary pedestal & outrigger legs
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.35f, 0, 1.65f, 0.70f, 1.65f, c2, light);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(45.0f + i * 90.0f));
            VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.16f, 1.15f, 0.34f, 0.28f, 1.1f, DARK_METAL, light);
            ps.popPose();
        }

        // Rotating 360-degree AA turret assembly
        ps.pushPose();
        ps.translate(0, 0.85f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-relTurretYaw));

        // Turret housing + ammo drum + radar dish
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.55f, -0.15f, 1.45f, 0.92f, 1.55f, c1, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 1.35f, -0.68f, 0.95f, 0.55f, 0.18f, c3, light);

        // Elevating Vulcan rotary cannon + twin Stinger SAM launcher box
        ps.pushPose();
        ps.translate(0, 0.72f, 0.45f);
        ps.mulPose(Axis.XP.rotationDegrees(turretPitch));
        // Multi-barrel Vulcan rotary assembly
        VehicleMeshHelper.drawCenteredBox(ps, vc, -0.18f, 0, 1.15f, 0.34f, 0.34f, 2.35f, GUN_METAL, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, -0.18f, 0, 2.15f, 0.40f, 0.40f, 0.22f, DARK_METAL, light);
        // Side-mounted twin Stinger SAM tubes
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0.72f, 0.18f, 0.45f, 0.45f, 0.42f, 1.45f, c2, light);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0.72f, 0.18f, 1.22f, 0.36f, 0.34f, 0.16f, 0xCC3322, light);
        ps.popPose();

        ps.popPose();
    }
}
