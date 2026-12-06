package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/**
 * Rich 3D procedural geometry builder for Rotor & Steel vehicles.
 * Supports tiled UV boxes, sloped tapered frustums (noses, glacis armor, canopies, tail booms),
 * swept airfoil wings & tail fins, multi-sided cylinders/cones (barrels, nacelles, missiles, wheels),
 * and circular rotor blur discs with smooth per-face directional lighting.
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

        float sx = Math.max(0.25f, Math.abs(x2 - x1) * 0.5f);
        float sy = Math.max(0.25f, Math.abs(y2 - y1) * 0.5f);
        float sz = Math.max(0.25f, Math.abs(z2 - z1) * 0.5f);

        // Top (+Y)
        quad(mat, pose, consumer, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1,
                0, 1, 0, r * 1.0f, g * 1.0f, b * 1.0f, alpha, light, sx, sz);
        // Bottom (-Y)
        quad(mat, pose, consumer, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2,
                0, -1, 0, r * 0.54f, g * 0.54f, b * 0.54f, alpha, light, sx, sz);
        // Back (-Z)
        quad(mat, pose, consumer, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1,
                0, 0, -1, r * 0.78f, g * 0.78f, b * 0.78f, alpha, light, sx, sy);
        // Front (+Z)
        quad(mat, pose, consumer, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2,
                0, 0, 1, r * 0.90f, g * 0.90f, b * 0.90f, alpha, light, sx, sy);
        // West (-X)
        quad(mat, pose, consumer, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1,
                -1, 0, 0, r * 0.72f, g * 0.72f, b * 0.72f, alpha, light, sz, sy);
        // East (+X)
        quad(mat, pose, consumer, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2,
                1, 0, 0, r * 0.84f, g * 0.84f, b * 0.84f, alpha, light, sz, sy);
    }

    public static void drawCenteredBox(
            PoseStack poseStack, VertexConsumer consumer,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            int rgb, float alpha, int light
    ) {
        float hx = sx * 0.5f;
        float hy = sy * 0.5f;
        float hz = sz * 0.5f;
        drawBox(poseStack, consumer, cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz, rgb, alpha, light);
    }

    public static void drawCenteredBox(
            PoseStack poseStack, VertexConsumer consumer,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            int rgb, int light
    ) {
        drawCenteredBox(poseStack, consumer, cx, cy, cz, sx, sy, sz, rgb, 1.0f, light);
    }

    /**
     * Draws a sloped frustum along Z from zBack to zFront with independent cross-sections.
     * Ideal for tapered noses, sloped tank armor, angled canopies, and helicopter tail booms.
     */
    public static void drawTaperedZ(
            PoseStack poseStack, VertexConsumer consumer,
            float cx,
            float zBack, float yBackCenter, float wBack, float hBack,
            float zFront, float yFrontCenter, float wFront, float hFront,
            int rgb, float alpha, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float bx1 = cx - wBack * 0.5f, bx2 = cx + wBack * 0.5f;
        float by1 = yBackCenter - hBack * 0.5f, by2 = yBackCenter + hBack * 0.5f;
        float fx1 = cx - wFront * 0.5f, fx2 = cx + wFront * 0.5f;
        float fy1 = yFrontCenter - hFront * 0.5f, fy2 = yFrontCenter + hFront * 0.5f;

        float lenUv = Math.max(0.3f, Math.abs(zFront - zBack) * 0.5f);
        float wUv = Math.max(0.3f, Math.max(wBack, wFront) * 0.5f);
        float hUv = Math.max(0.3f, Math.max(hBack, hFront) * 0.5f);

        // Top face
        quad(mat, pose, consumer, bx1, by2, zBack, fx1, fy2, zFront, fx2, fy2, zFront, bx2, by2, zBack,
                0, 1, 0, r * 1.0f, g * 1.0f, b * 1.0f, alpha, light, wUv, lenUv);
        // Bottom face
        quad(mat, pose, consumer, fx1, fy1, zFront, bx1, by1, zBack, bx2, by1, zBack, fx2, fy1, zFront,
                0, -1, 0, r * 0.55f, g * 0.55f, b * 0.55f, alpha, light, wUv, lenUv);
        // Left (-X)
        quad(mat, pose, consumer, bx1, by1, zBack, fx1, fy1, zFront, fx1, fy2, zFront, bx1, by2, zBack,
                -1, 0, 0, r * 0.74f, g * 0.74f, b * 0.74f, alpha, light, lenUv, hUv);
        // Right (+X)
        quad(mat, pose, consumer, fx2, fy1, zFront, bx2, by1, zBack, bx2, by2, zBack, fx2, fy2, zFront,
                1, 0, 0, r * 0.86f, g * 0.86f, b * 0.86f, alpha, light, lenUv, hUv);
        // Back cap (-Z)
        if (wBack > 0.01f && hBack > 0.01f) {
            quad(mat, pose, consumer, bx2, by1, zBack, bx1, by1, zBack, bx1, by2, zBack, bx2, by2, zBack,
                    0, 0, -1, r * 0.78f, g * 0.78f, b * 0.78f, alpha, light, wUv, hUv);
        }
        // Front cap (+Z)
        if (wFront > 0.01f && hFront > 0.01f) {
            quad(mat, pose, consumer, fx1, fy1, zFront, fx2, fy1, zFront, fx2, fy2, zFront, fx1, fy2, zFront,
                    0, 0, 1, r * 0.92f, g * 0.92f, b * 0.92f, alpha, light, wUv, hUv);
        }
    }

    /**
     * Draws a true swept airfoil wing (side = -1 for left, +1 for right).
     */
    public static void drawSweptWing(
            PoseStack poseStack, VertexConsumer consumer,
            int side,
            float rootX, float rootY, float rootZFront, float rootZBack, float rootThick,
            float tipX, float tipY, float tipZFront, float tipZBack, float tipThick,
            int rgb, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float rx = side * rootX;
        float tx = side * tipX;
        float rTop = rootY + rootThick * 0.5f, rBot = rootY - rootThick * 0.5f;
        float tTop = tipY + tipThick * 0.5f, tBot = tipY - tipThick * 0.5f;

        float spanUv = Math.max(0.4f, Math.abs(tipX - rootX) * 0.5f);
        float chordUv = Math.max(0.4f, Math.abs(rootZFront - rootZBack) * 0.5f);

        if (side > 0) {
            // Top
            quad(mat, pose, consumer, rx, rTop, rootZBack, rx, rTop, rootZFront, tx, tTop, tipZFront, tx, tTop, tipZBack,
                    0, 1, 0, r, g, b, 1.0f, light, spanUv, chordUv);
            // Bottom
            quad(mat, pose, consumer, rx, rBot, rootZFront, rx, rBot, rootZBack, tx, tBot, tipZBack, tx, tBot, tipZFront,
                    0, -1, 0, r * 0.58f, g * 0.58f, b * 0.58f, 1.0f, light, spanUv, chordUv);
            // Leading edge
            quad(mat, pose, consumer, rx, rBot, rootZFront, tx, tBot, tipZFront, tx, tTop, tipZFront, rx, rTop, rootZFront,
                    0, 0, 1, r * 0.90f, g * 0.90f, b * 0.90f, 1.0f, light, spanUv, 0.2f);
            // Trailing edge
            quad(mat, pose, consumer, tx, tBot, tipZBack, rx, rBot, rootZBack, rx, rTop, rootZBack, tx, tTop, tipZBack,
                    0, 0, -1, r * 0.72f, g * 0.72f, b * 0.72f, 1.0f, light, spanUv, 0.2f);
            // Wingtip cap
            quad(mat, pose, consumer, tx, tBot, tipZFront, tx, tBot, tipZBack, tx, tTop, tipZBack, tx, tTop, tipZFront,
                    1, 0, 0, r * 0.82f, g * 0.82f, b * 0.82f, 1.0f, light, chordUv, 0.2f);
        } else {
            // Top (reversed winding for left side so normals point up)
            quad(mat, pose, consumer, tx, tTop, tipZBack, tx, tTop, tipZFront, rx, rTop, rootZFront, rx, rTop, rootZBack,
                    0, 1, 0, r, g, b, 1.0f, light, spanUv, chordUv);
            // Bottom
            quad(mat, pose, consumer, tx, tBot, tipZFront, tx, tBot, tipZBack, rx, rBot, rootZBack, rx, rBot, rootZFront,
                    0, -1, 0, r * 0.58f, g * 0.58f, b * 0.58f, 1.0f, light, spanUv, chordUv);
            // Leading edge
            quad(mat, pose, consumer, tx, tBot, tipZFront, rx, rBot, rootZFront, rx, rTop, rootZFront, tx, tTop, tipZFront,
                    0, 0, 1, r * 0.90f, g * 0.90f, b * 0.90f, 1.0f, light, spanUv, 0.2f);
            // Trailing edge
            quad(mat, pose, consumer, rx, rBot, rootZBack, tx, tBot, tipZBack, tx, tTop, tipZBack, rx, rTop, rootZBack,
                    0, 0, -1, r * 0.72f, g * 0.72f, b * 0.72f, 1.0f, light, spanUv, 0.2f);
            // Wingtip cap
            quad(mat, pose, consumer, tx, tBot, tipZBack, tx, tBot, tipZFront, tx, tTop, tipZFront, tx, tTop, tipZBack,
                    -1, 0, 0, r * 0.82f, g * 0.82f, b * 0.82f, 1.0f, light, chordUv, 0.2f);
        }
    }

    /**
     * Draws a swept vertical tail fin (centered at finX, rising from yBase to yTop).
     */
    public static void drawVerticalFin(
            PoseStack poseStack, VertexConsumer consumer,
            float finX, float thickness,
            float yBase, float zBaseFront, float zBaseBack,
            float yTop, float zTopFront, float zTopBack,
            int rgb, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float x1 = finX - thickness * 0.5f;
        float x2 = finX + thickness * 0.5f;
        float hUv = Math.max(0.3f, (yTop - yBase) * 0.5f);
        float cUv = Math.max(0.3f, Math.abs(zBaseFront - zBaseBack) * 0.5f);

        // Left side (-X)
        quad(mat, pose, consumer, x1, yBase, zBaseBack, x1, yBase, zBaseFront, x1, yTop, zTopFront, x1, yTop, zTopBack,
                -1, 0, 0, r * 0.76f, g * 0.76f, b * 0.76f, 1.0f, light, cUv, hUv);
        // Right side (+X)
        quad(mat, pose, consumer, x2, yBase, zBaseFront, x2, yBase, zBaseBack, x2, yTop, zTopBack, x2, yTop, zTopFront,
                1, 0, 0, r * 0.88f, g * 0.88f, b * 0.88f, 1.0f, light, cUv, hUv);
        // Leading edge
        quad(mat, pose, consumer, x1, yBase, zBaseFront, x2, yBase, zBaseFront, x2, yTop, zTopFront, x1, yTop, zTopFront,
                0, 0, 1, r * 0.94f, g * 0.94f, b * 0.94f, 1.0f, light, 0.2f, hUv);
        // Trailing edge
        quad(mat, pose, consumer, x2, yBase, zBaseBack, x1, yBase, zBaseBack, x1, yTop, zTopBack, x2, yTop, zTopBack,
                0, 0, -1, r * 0.70f, g * 0.70f, b * 0.70f, 1.0f, light, 0.2f, hUv);
        // Top cap
        quad(mat, pose, consumer, x1, yTop, zTopBack, x1, yTop, zTopFront, x2, yTop, zTopFront, x2, yTop, zTopBack,
                0, 1, 0, r, g, b, 1.0f, light, 0.2f, cUv);
    }

    /**
     * Draws a multi-sided sculpted cylinder or tapered cone along the Z axis (zBack -> zFront).
     */
    public static void drawCylinderZ(
            PoseStack poseStack, VertexConsumer consumer,
            float cx, float cy, float zBack, float zFront,
            float rBack, float rFront, int segments,
            int rgb, float alpha, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float lenUv = Math.max(0.25f, Math.abs(zFront - zBack) * 0.5f);
        for (int i = 0; i < segments; i++) {
            double a0 = (i / (double) segments) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) segments) * Math.PI * 2.0;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (c0 + c1) * 0.5f, ny = (s0 + s1) * 0.5f;
            float shade = 0.68f + 0.32f * Math.max(0.0f, ny * 0.7f + 0.35f);

            // Side wall
            quad(mat, pose, consumer,
                    cx + c0 * rBack, cy + s0 * rBack, zBack,
                    cx + c0 * rFront, cy + s0 * rFront, zFront,
                    cx + c1 * rFront, cy + s1 * rFront, zFront,
                    cx + c1 * rBack, cy + s1 * rBack, zBack,
                    nx, ny, 0, r * shade, g * shade, b * shade, alpha, light, lenUv, 0.25f);

            // End caps (triangulated via degenerate quad)
            if (rFront > 0.01f) {
                quad(mat, pose, consumer,
                        cx, cy, zFront,
                        cx + c0 * rFront, cy + s0 * rFront, zFront,
                        cx + c1 * rFront, cy + s1 * rFront, zFront,
                        cx, cy, zFront,
                        0, 0, 1, r * 0.9f, g * 0.9f, b * 0.9f, alpha, light, 0.2f, 0.2f);
            }
            if (rBack > 0.01f) {
                quad(mat, pose, consumer,
                        cx, cy, zBack,
                        cx + c1 * rBack, cy + s1 * rBack, zBack,
                        cx + c0 * rBack, cy + s0 * rBack, zBack,
                        cx, cy, zBack,
                        0, 0, -1, r * 0.65f, g * 0.65f, b * 0.65f, alpha, light, 0.2f, 0.2f);
            }
        }
    }

    /**
     * Draws a cylinder along the X axis (ideal for tank road wheels and aircraft landing wheels).
     */
    public static void drawCylinderX(
            PoseStack poseStack, VertexConsumer consumer,
            float xLeft, float xRight, float cy, float cz,
            float radius, int segments,
            int rgb, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        for (int i = 0; i < segments; i++) {
            double a0 = (i / (double) segments) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) segments) * Math.PI * 2.0;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float shade = 0.66f + 0.34f * Math.max(0.0f, (s0 + s1) * 0.35f + 0.35f);

            // Tread ring
            quad(mat, pose, consumer,
                    xLeft, cy + s0 * radius, cz + c0 * radius,
                    xRight, cy + s0 * radius, cz + c0 * radius,
                    xRight, cy + s1 * radius, cz + c1 * radius,
                    xLeft, cy + s1 * radius, cz + c1 * radius,
                    0, (s0 + s1) * 0.5f, (c0 + c1) * 0.5f, r * shade, g * shade, b * shade, 1.0f, light, 0.25f, 0.25f);
            // Outer rim caps
            quad(mat, pose, consumer,
                    xRight, cy, cz,
                    xRight, cy + s0 * radius, cz + c0 * radius,
                    xRight, cy + s1 * radius, cz + c1 * radius,
                    xRight, cy, cz,
                    1, 0, 0, r * 0.82f, g * 0.82f, b * 0.82f, 1.0f, light, 0.2f, 0.2f);
            quad(mat, pose, consumer,
                    xLeft, cy, cz,
                    xLeft, cy + s1 * radius, cz + c1 * radius,
                    xLeft, cy + s0 * radius, cz + c0 * radius,
                    xLeft, cy, cz,
                    -1, 0, 0, r * 0.72f, g * 0.72f, b * 0.72f, 1.0f, light, 0.2f, 0.2f);
        }
    }

    /**
     * Draws a cylinder along the Y axis (ideal for rotor hubs, AA turret pedestals, cupolas).
     */
    public static void drawCylinderY(
            PoseStack poseStack, VertexConsumer consumer,
            float cx, float yBot, float yTop, float cz,
            float rBot, float rTop, int segments,
            int rgb, float alpha, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        for (int i = 0; i < segments; i++) {
            double a0 = (i / (double) segments) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) segments) * Math.PI * 2.0;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float shade = 0.74f + 0.26f * Math.max(0.0f, (c0 + c1) * 0.35f + 0.4f);

            quad(mat, pose, consumer,
                    cx + c0 * rBot, yBot, cz + s0 * rBot,
                    cx + c1 * rBot, yBot, cz + s1 * rBot,
                    cx + c1 * rTop, yTop, cz + s1 * rTop,
                    cx + c0 * rTop, yTop, cz + s0 * rTop,
                    (c0 + c1) * 0.5f, 0, (s0 + s1) * 0.5f, r * shade, g * shade, b * shade, alpha, light, 0.3f, 0.3f);

            if (rTop > 0.01f) {
                quad(mat, pose, consumer,
                        cx, yTop, cz,
                        cx + c0 * rTop, yTop, cz + s0 * rTop,
                        cx + c1 * rTop, yTop, cz + s1 * rTop,
                        cx, yTop, cz,
                        0, 1, 0, r, g, b, alpha, light, 0.2f, 0.2f);
            }
        }
    }

    /**
     * Draws a true circular translucent rotor blur disc in the XZ plane.
     */
    public static void drawRotorDisc(
            PoseStack poseStack, VertexConsumer consumer,
            float cx, float cy, float cz, float radius,
            int segments, int rgb, float alpha, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float inner = radius * 0.16f;
        for (int i = 0; i < segments; i++) {
            double a0 = (i / (double) segments) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) segments) * Math.PI * 2.0;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // Slight radial shading bands for authentic spinning-blade illusion
            float bandAlpha = (i % 4 == 0) ? alpha * 1.45f : alpha;
            // Top & bottom sides so visible from below and above
            quad(mat, pose, consumer,
                    cx + c0 * inner, cy, cz + s0 * inner,
                    cx + c0 * radius, cy, cz + s0 * radius,
                    cx + c1 * radius, cy, cz + s1 * radius,
                    cx + c1 * inner, cy, cz + s1 * inner,
                    0, 1, 0, r, g, b, bandAlpha, light, 0.2f, 0.2f);
            quad(mat, pose, consumer,
                    cx + c1 * inner, cy - 0.01f, cz + s1 * inner,
                    cx + c1 * radius, cy - 0.01f, cz + s1 * radius,
                    cx + c0 * radius, cy - 0.01f, cz + s0 * radius,
                    cx + c0 * inner, cy - 0.01f, cz + s0 * inner,
                    0, -1, 0, r * 0.8f, g * 0.8f, b * 0.8f, bandAlpha, light, 0.2f, 0.2f);
        }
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
            int light,
            float uMax, float vMax
    ) {
        consumer.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(0f, vMax).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(uMax, vMax).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(mat, x4, y4, z4).setColor(r, g, b, a).setUv(uMax, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
