package com.rotorandsteel.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rotorandsteel.RotorAndSteelMod;
import com.rotorandsteel.data.ObjMeshParser;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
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
 * Client-side cache & renderer for Wavefront .obj 3D models loaded from custom resource packs.
 * Automatically reloads whenever the player refreshes resource packs (F3 + T) or clicks Reload in the Hangar UI.
 */
public final class ObjModelLoader implements SimpleSynchronousResourceReloadListener {
    private static final Logger LOGGER = LoggerFactory.getLogger("RotorAndSteel/Obj");
    public static final ResourceLocation RELOAD_ID = RotorAndSteelMod.id("obj_models");
    private static final Map<ResourceLocation, Optional<ObjMesh>> CACHE = new HashMap<>();
    private static final Map<ResourceLocation, Boolean> TEXTURE_EXISTS_CACHE = new HashMap<>();

    public record ObjMesh(ObjMeshParser.ParsedObjMesh parsed) {
        public void render(PoseStack poseStack, VertexConsumer consumer, int rgbColor, boolean textured, int packedLight) {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();
            float baseR = textured ? 1.0f : ((rgbColor >> 16) & 0xFF) / 255.0f;
            float baseG = textured ? 1.0f : ((rgbColor >> 8) & 0xFF) / 255.0f;
            float baseB = textured ? 1.0f : (rgbColor & 0xFF) / 255.0f;

            var verts = parsed.vertices();
            var uvs = parsed.uvs();
            var norms = parsed.normals();

            for (int[][] tri : parsed.triangles()) {
                for (int i = 0; i < 3; i++) {
                    int vIdx = tri[i][0];
                    int vtIdx = tri[i][1];
                    int vnIdx = tri[i][2];
                    if (vIdx < 0 || vIdx >= verts.size()) continue;
                    float[] v = verts.get(vIdx);
                    float[] uv = (vtIdx >= 0 && vtIdx < uvs.size()) ? uvs.get(vtIdx) : new float[]{0.5f, 0.5f};
                    float[] n = (vnIdx >= 0 && vnIdx < norms.size()) ? norms.get(vnIdx) : new float[]{0, 1, 0};

                    float shade = 0.68f + 0.32f * Math.max(0.0f, n[1] * 0.7f + 0.3f);
                    consumer.addVertex(mat, v[0], v[1], v[2])
                            .setColor(baseR * shade, baseG * shade, baseB * shade, 1.0f)
                            .setUv(uv[0], uv[1])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(packedLight)
                            .setNormal(pose, n[0], n[1], n[2]);
                }
            }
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
                LOGGER.info("Loaded custom OBJ model {} ({} tris, UVs={})",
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
