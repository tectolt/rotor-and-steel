package com.rotorandsteel.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java Wavefront .obj parser supporting vertices (v), texture coordinates (vt),
 * normals (vn), negative relative indices, quads/polygons via fan triangulation,
 * and automatic flat face normal calculation when vertex normals are omitted.
 */
public final class ObjMeshParser {
    private ObjMeshParser() {}

    public record ParsedObjMesh(
            List<float[]> vertices,
            List<float[]> uvs,
            List<float[]> normals,
            List<int[][]> triangles // each triangle is 3 vertices: {vIdx, vtIdx, vnIdx}
    ) {
        public boolean hasUvs() {
            return !uvs.isEmpty();
        }
    }

    public static ParsedObjMesh parse(BufferedReader reader) throws IOException {
        List<float[]> vertices = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        List<int[][]> triangles = new ArrayList<>();

        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\\s+");
            switch (parts[0]) {
                case "v" -> {
                    if (parts.length >= 4) {
                        vertices.add(new float[]{
                                Float.parseFloat(parts[1]),
                                Float.parseFloat(parts[2]),
                                Float.parseFloat(parts[3])
                        });
                    }
                }
                case "vt" -> {
                    if (parts.length >= 3) {
                        float u = Float.parseFloat(parts[1]);
                        // Flip V from OBJ bottom-left origin to Minecraft/OpenGL top-left UV origin
                        float v = 1.0f - Float.parseFloat(parts[2]);
                        uvs.add(new float[]{u, v});
                    }
                }
                case "vn" -> {
                    if (parts.length >= 4) {
                        normals.add(new float[]{
                                Float.parseFloat(parts[1]),
                                Float.parseFloat(parts[2]),
                                Float.parseFloat(parts[3])
                        });
                    }
                }
                case "f" -> {
                    if (parts.length >= 4) {
                        int count = parts.length - 1;
                        int[][] faceVerts = new int[count][3];
                        for (int i = 0; i < count; i++) {
                            String[] idx = parts[i + 1].split("/");
                            int vIdx = resolveIndex(idx[0], vertices.size());
                            int vtIdx = (idx.length >= 2 && !idx[1].isEmpty()) ? resolveIndex(idx[1], uvs.size()) : -1;
                            int vnIdx = (idx.length >= 3 && !idx[2].isEmpty()) ? resolveIndex(idx[2], normals.size()) : -1;
                            faceVerts[i][0] = vIdx;
                            faceVerts[i][1] = vtIdx;
                            faceVerts[i][2] = vnIdx;
                        }
                        // Fan triangulation for tris, quads, and convex n-gons
                        for (int i = 1; i < count - 1; i++) {
                            triangles.add(new int[][]{faceVerts[0], faceVerts[i], faceVerts[i + 1]});
                        }
                    }
                }
            }
        }

        // Compute flat face normals for any triangle missing explicit vn indices
        for (int[][] tri : triangles) {
            boolean needsNormal = tri[0][2] < 0 || tri[1][2] < 0 || tri[2][2] < 0;
            if (needsNormal && tri[0][0] >= 0 && tri[1][0] >= 0 && tri[2][0] >= 0
                    && tri[0][0] < vertices.size() && tri[1][0] < vertices.size() && tri[2][0] < vertices.size()) {
                float[] a = vertices.get(tri[0][0]);
                float[] b = vertices.get(tri[1][0]);
                float[] c = vertices.get(tri[2][0]);
                float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
                float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
                float nx = uy * vz - uz * vy;
                float ny = uz * vx - ux * vz;
                float nz = ux * vy - uy * vx;
                float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (len > 1e-5f) {
                    nx /= len;
                    ny /= len;
                    nz /= len;
                } else {
                    nx = 0;
                    ny = 1;
                    nz = 0;
                }
                int generatedIdx = normals.size();
                normals.add(new float[]{nx, ny, nz});
                for (int k = 0; k < 3; k++) {
                    if (tri[k][2] < 0) tri[k][2] = generatedIdx;
                }
            }
        }

        return new ParsedObjMesh(vertices, uvs, normals, triangles);
    }

    private static int resolveIndex(String token, int size) {
        int raw = Integer.parseInt(token);
        return raw < 0 ? size + raw : raw - 1;
    }
}
