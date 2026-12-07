package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.data.ObjMeshParser;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * High-fidelity Wavefront .obj model cache & multi-pass renderer.
 * Renders opaque hull/metal geometry with depth-writing entityCutoutNoCull (zero Z-bleed),
 * glass canopy with entityTranslucent (automatically hidden in first-person when seated inside!),
 * and emissive nav lights/instruments at full brightness, with smooth 3-point vertex normal shading.
 */
public final class ObjModelLoader implements SimpleSynchronousResourceReloadListener {
    private static final Logger LOGGER = LoggerFactory.getLogger("RotorAndSteel/Obj");
    public static final ResourceLocation RELOAD_ID = RotorAndSteelMod.id("obj_models");
    private static final int FULL_BRIGHT = 0xF000F0;

    private static final Map<ResourceLocation, Optional<ObjMesh>> CACHE = new HashMap<>();
    private static final Map<ResourceLocation, Boolean> TEXTURE_EXISTS_CACHE = new HashMap<>();

    public record ObjMesh(ObjMeshParser.ParsedObjMesh parsed) {

        /**
         * Renders all material passes sequentially using proper RenderTypes:
         *  - MAT_HULL & MAT_METAL -> opaque entityCutoutNoCull (crisp Z-buffer!)
         *  - MAT_GLASS -> entityTranslucent (skipped if hideGlassInFirstPerson == true!)
         *  - MAT_GLOW -> full-bright emissive
         */
        public void renderMultiPass(
                PoseStack poseStack,
                MultiBufferSource buffer,
                ResourceLocation hullTexture,
                ResourceLocation glassTexture,
                int fallbackRgb,
                boolean textured,
                float damageShade,
                boolean hideGlassInFirstPerson,
                int packedLight
        ) {
            // Pass 1: Opaque hull + metal (crisp depth-tested RenderType.entityCutoutNoCull!)
            VertexConsumer opaqueVc = buffer.getBuffer(RenderType.entityCutoutNoCull(hullTexture));
            emitMaterialPass(poseStack, opaqueVc, ObjMeshParser.MAT_HULL, fallbackRgb, textured, damageShade, 1.0f, packedLight);
            emitMaterialPass(poseStack, opaqueVc, ObjMeshParser.MAT_METAL, fallbackRgb, textured, damageShade * 0.96f, 1.0f, packedLight);

            // Pass 2: Full-bright opaque cockpit MFDs & nav lights
            if (hasMaterial(ObjMeshParser.MAT_GLOW)) {
                VertexConsumer glowVc = buffer.getBuffer(RenderType.entityCutoutNoCull(hullTexture));
                emitMaterialPass(poseStack, glowVc, ObjMeshParser.MAT_GLOW, 0xFFFFFF, true, 1.0f, 1.0f, FULL_BRIGHT);
            }

            // Pass 3: 3D cockpit HUD combiner reticle (hidden in 1st-person since the crisp 2D tactical HUD is active,
            // and alpha-cutout in 3rd-person so you see 100% cleanly through the glass!)
            if (!hideGlassInFirstPerson && hasMaterial(ObjMeshParser.MAT_HUD)) {
                VertexConsumer hudVc = buffer.getBuffer(RenderType.entityCutoutNoCull(hullTexture));
                emitMaterialPass(poseStack, hudVc, ObjMeshParser.MAT_HUD, 0xFFFFFF, true, 1.0f, 1.0f, FULL_BRIGHT);
            }

            // Pass 4: Sleek glossy reflective tinted canopy glass (auto-hidden when seated inside in 1st-person!)
            if (!hideGlassInFirstPerson && hasMaterial(ObjMeshParser.MAT_GLASS)) {
                VertexConsumer glassVc = buffer.getBuffer(RenderType.entityTranslucent(glassTexture));
                emitMaterialPass(poseStack, glassVc, ObjMeshParser.MAT_GLASS, 0xFFFFFF, true, damageShade, 0.42f, packedLight);
            }
        }

        private boolean hasMaterial(int matId) {
            for (int m : parsed.triangleMaterials()) {
                if (m == matId) return true;
            }
            return false;
        }

        private void emitMaterialPass(
                PoseStack poseStack,
                VertexConsumer consumer,
                int targetMaterial,
                int rgbColor,
                boolean textured,
                float brightnessScale,
                float alpha,
                int light
        ) {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();
            org.joml.Matrix3f normMat = pose.normal();

            float baseR = (textured ? 1.0f : ((rgbColor >> 16) & 0xFF) / 255.0f) * brightnessScale;
            float baseG = (textured ? 1.0f : ((rgbColor >> 8) & 0xFF) / 255.0f) * brightnessScale;
            float baseB = (textured ? 1.0f : (rgbColor & 0xFF) / 255.0f) * brightnessScale;

            var verts = parsed.vertices();
            var uvs = parsed.uvs();
            var norms = parsed.normals();
            var tris = parsed.triangles();
            int[] mats = parsed.triangleMaterials();

            // World-space sun key light & half-vector for crisp Blinn-Phong metallic & glass sheen
            final float lx = 0.38f, ly = 0.84f, lz = 0.39f;
            final float hx = 0.25f, hy = 0.92f, hz = 0.29f;

            for (int t = 0; t < tris.size(); t++) {
                if (mats[t] != targetMaterial) continue;
                int[][] tri = tris.get(t);
                // Emit quad with repeated 3rd vertex (Minecraft entity vertex formats use QUADS!)
                emitVertex(mat, normMat, pose, consumer, verts, uvs, norms, tri[0], baseR, baseG, baseB, alpha, light, lx, ly, lz, hx, hy, hz, targetMaterial);
                emitVertex(mat, normMat, pose, consumer, verts, uvs, norms, tri[1], baseR, baseG, baseB, alpha, light, lx, ly, lz, hx, hy, hz, targetMaterial);
                emitVertex(mat, normMat, pose, consumer, verts, uvs, norms, tri[2], baseR, baseG, baseB, alpha, light, lx, ly, lz, hx, hy, hz, targetMaterial);
                emitVertex(mat, normMat, pose, consumer, verts, uvs, norms, tri[2], baseR, baseG, baseB, alpha, light, lx, ly, lz, hx, hy, hz, targetMaterial);
            }
        }

        private static void emitVertex(
                Matrix4f mat, org.joml.Matrix3f normMat, PoseStack.Pose pose, VertexConsumer consumer,
                java.util.List<float[]> verts, java.util.List<float[]> uvs, java.util.List<float[]> norms,
                int[] idx, float baseR, float baseG, float baseB, float alpha, int light,
                float lx, float ly, float lz, float hx, float hy, float hz, int matId
        ) {
            int vIdx = idx[0];
            int vtIdx = idx[1];
            int vnIdx = idx[2];
            if (vIdx < 0 || vIdx >= verts.size()) return;
            float[] v = verts.get(vIdx);
            float[] uv = (vtIdx >= 0 && vtIdx < uvs.size()) ? uvs.get(vtIdx) : new float[]{0.5f, 0.5f};
            float[] n = (vnIdx >= 0 && vnIdx < norms.size()) ? norms.get(vnIdx) : new float[]{0, 1, 0};

            // Transform normal to world space so sunlight & sky reflections follow aircraft pitch/roll/yaw!
            float wx = normMat.m00() * n[0] + normMat.m10() * n[1] + normMat.m20() * n[2];
            float wy = normMat.m01() * n[0] + normMat.m11() * n[1] + normMat.m21() * n[2];
            float wz = normMat.m02() * n[0] + normMat.m12() * n[1] + normMat.m22() * n[2];
            float wLen = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (wLen > 1e-5f) {
                wx /= wLen;
                wy /= wLen;
                wz /= wLen;
            }

            float r, g, b;
            if (matId == ObjMeshParser.MAT_GLOW || matId == ObjMeshParser.MAT_HUD) {
                r = baseR;
                g = baseG;
                b = baseB;
            } else {
                float ndotl = Math.max(0.0f, wx * lx + wy * ly + wz * lz);
                float hemi = 0.5f + 0.5f * wy;
                float ndoth = Math.max(0.0f, wx * hx + wy * hy + wz * hz);
                float spec = 0.0f;
                float diffuse;
                if (matId == ObjMeshParser.MAT_GLASS) {
                    // Glossy reflective canopy highlight
                    float s2 = ndoth * ndoth;
                    spec = s2 * s2 * s2 * 0.42f;
                    diffuse = 0.62f + 0.28f * hemi;
                } else if (matId == ObjMeshParser.MAT_METAL) {
                    // Brushed gunmetal / titanium specular sheen
                    float s2 = ndoth * ndoth;
                    spec = s2 * s2 * 0.24f;
                    diffuse = 0.52f + 0.30f * ndotl + 0.18f * hemi;
                } else {
                    // Satin military airframe paint with subtle sky fill & ground bounce
                    float s2 = ndoth * ndoth;
                    spec = s2 * s2 * 0.10f;
                    diffuse = 0.54f + 0.30f * ndotl + 0.18f * hemi;
                }
                r = Math.min(1.0f, baseR * diffuse + spec);
                g = Math.min(1.0f, baseG * diffuse + spec * 1.02f);
                b = Math.min(1.0f, baseB * diffuse + spec * 1.06f);
            }

            consumer.addVertex(mat, v[0], v[1], v[2])
                    .setColor(r, g, b, alpha)
                    .setUv(uv[0], uv[1])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, n[0], n[1], n[2]);
        }
    }

    public static Optional<ObjMesh> getOrLoad(ResourceLocation location) {
        return CACHE.computeIfAbsent(location, ObjModelLoader::loadFromResources);
    }

    public static boolean resourceExists(ResourceLocation location) {
        return TEXTURE_EXISTS_CACHE.computeIfAbsent(location, loc ->
                Minecraft.getInstance().getResourceManager().getResource(loc).isPresent());
    }

    public static int getLoadedModelCount() {
        return (int) CACHE.values().stream().filter(Optional::isPresent).count();
    }

    public static void clearCache() {
        CACHE.clear();
        TEXTURE_EXISTS_CACHE.clear();
        LOGGER.info("Cleared custom OBJ model & texture cache.");
    }

    private static Optional<ObjMesh> loadFromResources(ResourceLocation location) {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(location);
            if (res.isEmpty()) {
                return Optional.empty();
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(res.get().open(), StandardCharsets.UTF_8))) {
                ObjMeshParser.ParsedObjMesh parsed = ObjMeshParser.parse(reader);
                LOGGER.info("Loaded OBJ model {} ({} tris, UVs={})",
                        location, parsed.triangles().size(), parsed.hasUvs());
                return Optional.of(new ObjMesh(parsed));
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load OBJ model {}", location, e);
            return Optional.empty();
        }
    }

    @Override
    public ResourceLocation getFabricId() {
        return RELOAD_ID;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        clearCache();
    }
}
