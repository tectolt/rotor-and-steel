package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/**
 * Helper for drawing shaded 3D boxes and tapered parts for articulated vehicles.
 * Applies subtle directional face shading so military hull silhouettes pop cleanly.
 */
public final class VehicleMeshHelper {
    private VehicleMeshHelper() {}

    public static void drawBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            int rgb,
            float alpha,
            int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        // Top (+Y)
        quad(mat, pose, consumer, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, 0, 1, 0, r * 1.0f, g * 1.0f, b * 1.0f, alpha, light);
        // Bottom (-Y)
        quad(mat, pose, consumer, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, 0, -1, 0, r * 0.55f, g * 0.55f, b * 0.55f, alpha, light);
        // North/Back (-Z)
        quad(mat, pose, consumer, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0, 0, -1, r * 0.78f, g * 0.78f, b * 0.78f, alpha, light);
        // South/Front (+Z)
        quad(mat, pose, consumer, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0, 0, 1, r * 0.88f, g * 0.88f, b * 0.88f, alpha, light);
        // West (-X)
        quad(mat, pose, consumer, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1, 0, 0, r * 0.70f, g * 0.70f, b * 0.70f, alpha, light);
        // East (+X)
        quad(mat, pose, consumer, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1, 0, 0, r * 0.82f, g * 0.82f, b * 0.82f, alpha, light);
    }

    public static void drawCenteredBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            int rgb,
            float alpha,
            int light
    ) {
        float hx = sx * 0.5f;
        float hy = sy * 0.5f;
        float hz = sz * 0.5f;
        drawBox(poseStack, consumer, cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz, rgb, alpha, light);
    }

    public static void drawCenteredBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            int rgb,
            int light
    ) {
        drawCenteredBox(poseStack, consumer, cx, cy, cz, sx, sy, sz, rgb, 1.0f, light);
    }

    private static void quad(
            Matrix4f mat,
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float x4, float y4, float z4,
            float nx, float ny, float nz,
            float r, float g, float b, float a,
            int light
    ) {
        consumer.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(mat, x4, y4, z4).setColor(r, g, b, a).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
