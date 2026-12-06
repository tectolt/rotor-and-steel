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
            emitMaterialPass(poseStack, opaqueVc, ObjMeshParser.MAT_METAL, fallbackRgb, textured, damageShade * 0.92f, 1.0f, packedLight);

            // Pass 2: Emissive lights, HUD glass & cockpit MFDs (full-bright)
            if (hasMaterial(ObjMeshParser.MAT_GLOW)) {
                VertexConsumer glowVc = buffer.getBuffer(RenderType.entityCutoutNoCull(hullTexture));
                emitMaterialPass(poseStack, glowVc, ObjMeshParser.MAT_GLOW, 0xFFFFFF, true, 1.0f, 1.0f, FULL_BRIGHT);
            }

            // Pass 3: Translucent reflective canopy glass (hidden in 1st-person cockpit view for crystal-clear visibility!)
            if (!hideGlassInFirstPerson && hasMaterial(ObjMeshParser.MAT_GLASS)) {
                VertexConsumer glassVc = buffer.getBuffer(RenderType.entityTranslucent(glassTexture));
                emitMaterialPass(poseStack, glassVc, ObjMeshParser.MAT_GLASS, 0xFFFFFF, true, damageShade, 0.72f, packedLight);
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

            float baseR = (textured ? 1.0f : ((rgbColor >> 16) & 0xFF) / 255.0f) * brightnessScale;
            float baseG = (textured ? 1.0f : ((rgbColor >> 8) & 0xFF) / 255.0f) * brightnessScale;
            float baseB = (textured ? 1.0f : (rgbColor & 0xFF) / 255.0f) * brightnessScale;

            var verts = parsed.vertices();
            var uvs = parsed.uvs();
            var norms = parsed.normals();
            var tris = parsed.triangles();
            int[] mats = parsed.triangleMaterials();

            // Key light vector (normalized diagonal top-front-right) for crisp MCHeli-style metallic shading
            final float lx = 0.42f, ly = 0.80f, lz = 0.43f;

            for (int t = 0; t < tris.size(); t++) {
                if (mats[t] != targetMaterial) continue;
                int[][] tri = tris.get(t);
                // Emit quad with repeated 3rd vertex (Minecraft entity vertex formats use QUADS!)
                emitVertex(mat, pose, consumer, verts, uvs, norms, tri[0], baseR, baseG, baseB, alpha, light, lx, ly, lz, targetMaterial);
                emitVertex(mat, pose, consumer, verts, uvs, norms, tri[1], baseR, baseG, baseB, alpha, light, lx, ly, lz, targetMaterial);
                emitVertex(mat, pose, consumer, verts, uvs, norms, tri[2], baseR, baseG, baseB, alpha, light, lx, ly, lz, targetMaterial);
                emitVertex(mat, pose, consumer, verts, uvs, norms, tri[2], baseR, baseG, baseB, alpha, light, lx, ly, lz, targetMaterial);
            }
        }

        private static void emitVertex(
                Matrix4f mat, PoseStack.Pose pose, VertexConsumer consumer,
                java.util.List<float[]> verts, java.util.List<float[]> uvs, java.util.List<float[]> norms,
                int[] idx, float baseR, float baseG, float baseB, float alpha, int light,
                float lx, float ly, float lz, int matId
        ) {
            int vIdx = idx[0];
            int vtIdx = idx[1];
            int vnIdx = idx[2];
            if (vIdx < 0 || vIdx >= verts.size()) return;
            float[] v = verts.get(vIdx);
            float[] uv = (vtIdx >= 0 && vtIdx < uvs.size()) ? uvs.get(vtIdx) : new float[]{0.5f, 0.5f};
            float[] n = (vnIdx >= 0 && vnIdx < norms.size()) ? norms.get(vnIdx) : new float[]{0, 1, 0};

            float shade;
            if (matId == ObjMeshParser.MAT_GLOW) {
                shade = 1.0f;
            } else {
                float ndotl = Math.max(0.0f, n[0] * lx + n[1] * ly + n[2] * lz);
                float hemi = 0.5f + 0.5f * n[1];
                shade = Math.min(1.0f, 0.48f + 0.34f * ndotl + 0.22f * hemi);
            }

            consumer.addVertex(mat, v[0], v[1], v[2])
                    .setColor(baseR * shade, baseG * shade, baseB * shade, alpha)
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
