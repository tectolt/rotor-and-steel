package com.rotorandsteel.client.render;

import com.rotorandsteel.data.WeaponType;
import com.rotorandsteel.entity.VehicleProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class ProjectileEntityRenderer extends EntityRenderer<VehicleProjectileEntity> {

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

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(VehicleEntityRenderer.WHITE_TEXTURE));
        WeaponType type = entity.getWeaponType();
        int color = entity.getTracerColor();
        int fullBright = 0xF000F0;

        switch (type) {
            case MACHINE_GUN -> VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.08f, 0.08f, 0.95f, color, 1.0f, fullBright);
            case ROCKET -> {
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.16f, 0.16f, 0.95f, 0x444B52, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, -0.58f, 0.12f, 0.12f, 0.30f, color, 0.9f, fullBright);
            }
            case MISSILE -> {
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.18f, 0.18f, 1.45f, 0xE6E6E6, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0.78f, 0.14f, 0.14f, 0.25f, 0x222222, packedLight);
                // Fins
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, -0.45f, 0.55f, 0.04f, 0.28f, 0x333840, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, -0.45f, 0.04f, 0.55f, 0.28f, 0x333840, packedLight);
                // Exhaust plume
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, -0.88f, 0.15f, 0.15f, 0.38f, 0xFF8822, 0.95f, fullBright);
            }
            case BOMB -> {
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.32f, 0.32f, 1.15f, 0x3A4535, packedLight);
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, -0.55f, 0.48f, 0.48f, 0.28f, 0x262E24, packedLight);
            }
            case CANNON -> {
                VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0, 0, 0.20f, 0.20f, 0.85f, color, 1.0f, fullBright);
            }
        }

        ps.popPose();
    }
}
