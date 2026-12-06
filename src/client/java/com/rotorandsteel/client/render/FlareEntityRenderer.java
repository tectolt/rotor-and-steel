package com.rotorandsteel.client.render;

import com.rotorandsteel.entity.FlareEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class FlareEntityRenderer extends EntityRenderer<FlareEntity> {
    public FlareEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(FlareEntity entity) {
        return VehicleEntityRenderer.WHITE_TEXTURE;
    }

    @Override
    public void render(FlareEntity entity, float entityYaw, float partialTick,
                       PoseStack ps, MultiBufferSource buffer, int packedLight) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(VehicleEntityRenderer.WHITE_TEXTURE));
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.1f, 0, 0.28f, 0.28f, 0.28f, 0xFFEE88, 0.95f, 0xF000F0);
        VehicleMeshHelper.drawCenteredBox(ps, vc, 0, 0.1f, 0, 0.42f, 0.42f, 0.42f, 0xFF7722, 0.45f, 0xF000F0);
    }
}
