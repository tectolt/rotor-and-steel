package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rotorandsteel.data.WeaponType;
import com.rotorandsteel.entity.VehicleProjectileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class ProjectileEntityRenderer extends EntityRenderer<VehicleProjectileEntity> {
    private static final int FULL_BRIGHT = 0xF000F0;

    public ProjectileEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(VehicleProjectileEntity entity) {
        return VehicleEntityRenderer.WHITE_TEXTURE;
    }

    @Override
    public void render(VehicleProjectileEntity entity, float entityYaw, float partialTick,
                       PoseStack ps, MultiBufferSource buffer, int packedLight) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        ps.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));

        WeaponType type = entity.getWeaponType();
        int color = entity.getTracerColor();

        switch (type) {
            case MACHINE_GUN -> {
                VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, -0.65f, 0.55f, 0.035f, 0.055f, 6, color, 0.95f, FULL_BRIGHT);
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, -0.35f, 0.45f, 0.02f, 0.03f, 6, 0xFFFFEE, 1.0f, FULL_BRIGHT);
            }
            case ROCKET -> {
                VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, -0.55f, 0.55f, 0.09f, 0.09f, 8, 0x464E56, 1.0f, packedLight);
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, 0.55f, 0.80f, 0.09f, 0.01f, 8, 0xCC4422, 1.0f, packedLight);
                VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, -1.05f, -0.55f, 0.02f, 0.10f, 8, color, 0.92f, FULL_BRIGHT);
            }
            case MISSILE -> {
                VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, -0.75f, 0.75f, 0.095f, 0.095f, 10, 0xEEEEEE, 1.0f, packedLight);
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, 0.75f, 1.05f, 0.095f, 0.015f, 10, 0x22262A, 1.0f, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, solid, 0, 0, -0.52f, 0.56f, 0.03f, 0.28f, 0x333840, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, solid, 0, 0, -0.52f, 0.03f, 0.56f, 0.28f, 0x333840, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, solid, 0, 0, 0.42f, 0.36f, 0.025f, 0.16f, 0x444A52, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, solid, 0, 0, 0.42f, 0.025f, 0.36f, 0.16f, 0x444A52, packedLight);
                VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, -1.45f, -0.75f, 0.02f, 0.12f, 8, 0xFF8822, 0.92f, FULL_BRIGHT);
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, -1.10f, -0.75f, 0.02f, 0.07f, 8, 0xFFEE99, 1.0f, FULL_BRIGHT);
            }
            case BOMB -> {
                VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, -0.45f, 0.35f, 0.16f, 0.18f, 10, 0x3A4735, 1.0f, packedLight);
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, 0.35f, 0.75f, 0.18f, 0.04f, 10, 0x2E382A, 1.0f, packedLight);
                VehicleMeshHelper.drawCylinderZ(ps, solid, 0, 0, -0.78f, -0.45f, 0.08f, 0.16f, 10, 0x2A3227, 1.0f, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, solid, 0, 0, -0.68f, 0.52f, 0.04f, 0.30f, 0x262E24, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, solid, 0, 0, -0.68f, 0.04f, 0.52f, 0.30f, 0x262E24, packedLight);
            }
            case CANNON -> {
                VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucent(VehicleEntityRenderer.WHITE_TEXTURE));
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, -0.55f, 0.55f, 0.08f, 0.11f, 8, color, 1.0f, FULL_BRIGHT);
                VehicleMeshHelper.drawCylinderZ(ps, glow, 0, 0, 0.55f, 0.78f, 0.11f, 0.02f, 8, 0xFFEEAA, 1.0f, FULL_BRIGHT);
            }
        }

        ps.popPose();
    }
}
