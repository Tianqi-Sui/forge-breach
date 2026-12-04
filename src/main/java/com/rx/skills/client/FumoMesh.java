package com.rx.skills.client;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rx.skills.FumoVariant;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.server.packs.resources.Resource;

/**
 * Bedrock {@code poly_mesh} 三角网格（v1.7.6 新增）。
 * <p>
 * GeckoLib 4.8.4 只把 {@code poly_mesh} 反序列化成原始数据、并不参与烘焙与渲染，
 * 因此这里自己解析 Bedrock 1.16 的 {@code poly_mesh}（positions / normals / uvs / polys），
 * 逐三角形提交到 {@link VertexConsumer}，1:1 保留源模型的 1 万级三角面。
 * <p>
 * 坐标在加载时一次性换算到方块空间：源模型 1 单位 = 1/16 格，乘 {@link FumoVariant#SCALE}
 * 后再除以 16；X/Z 以方块中心为原点（源模型本身左右对称），Y 从 0 起。
 */
public final class FumoMesh {

    private final float[] px;
    private final float[] py;
    private final float[] pz;
    private final float[] nx;
    private final float[] ny;
    private final float[] nz;
    private final float[] u;
    private final float[] v;
    private final int[] indices;

    private FumoMesh(float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz,
            float[] u, float[] v, int[] indices) {
        this.px = px;
        this.py = py;
        this.pz = pz;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.u = u;
        this.v = v;
        this.indices = indices;
    }

    public int triangleCount() {
        return this.indices.length / 3;
    }

    /**
     * 从模组资源读取并解析几何文件（耗时操作，必须在后台线程调用）。
     */
    public static FumoMesh load(FumoVariant variant) throws Exception {
        Resource resource = Minecraft.getInstance().getResourceManager()
                .getResource(variant.geoLocation())
                .orElseThrow(() -> new IllegalStateException("缺少几何文件: " + variant.geoLocation()));
        try (InputStream in = resource.open();
                Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject(), variant);
        }
    }

    private static FumoMesh parse(JsonObject root, FumoVariant variant) {
        JsonElement geoElement = root.get("minecraft:geometry");
        JsonObject geo = geoElement.isJsonArray()
                ? geoElement.getAsJsonArray().get(0).getAsJsonObject()
                : geoElement.getAsJsonObject();
        JsonObject desc = geo.has("description") ? geo.getAsJsonObject("description") : new JsonObject();
        double texW = desc.has("texture_width") ? desc.get("texture_width").getAsDouble() : 64.0D;
        double texH = desc.has("texture_height") ? desc.get("texture_height").getAsDouble() : 64.0D;

        List<float[]> positions = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<int[]> tris = new ArrayList<>();

        JsonArray bones = geo.getAsJsonArray("bones");
        for (JsonElement boneElement : bones) {
            JsonObject bone = boneElement.getAsJsonObject();
            if (!bone.has("poly_mesh")) {
                continue;
            }
            JsonObject mesh = bone.getAsJsonObject("poly_mesh");
            boolean normalizedUv = !mesh.has("normalized_uvs") || mesh.get("normalized_uvs").getAsBoolean();
            JsonArray posArray = mesh.getAsJsonArray("positions");
            JsonArray uvArray = mesh.getAsJsonArray("uvs");
            JsonArray nrmArray = mesh.has("normals") ? mesh.getAsJsonArray("normals") : null;

            int base = positions.size();
            for (int i = 0; i < posArray.size(); i++) {
                JsonArray p = posArray.get(i).getAsJsonArray();
                positions.add(new float[] { p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat() });
                if (nrmArray != null && i < nrmArray.size()) {
                    JsonArray n = nrmArray.get(i).getAsJsonArray();
                    normals.add(new float[] { n.get(0).getAsFloat(), n.get(1).getAsFloat(), n.get(2).getAsFloat() });
                } else {
                    normals.add(new float[] { 0.0F, 1.0F, 0.0F });
                }
                JsonArray t = uvArray.get(i).getAsJsonArray();
                float uu = t.get(0).getAsFloat();
                float vv = t.get(1).getAsFloat();
                if (!normalizedUv) {
                    uu /= (float) texW;
                    vv /= (float) texH;
                }
                uvs.add(new float[] { uu, vv });
            }

            JsonArray polys = mesh.getAsJsonArray("polys");
            for (JsonElement polyElement : polys) {
                JsonArray poly = polyElement.getAsJsonArray();
                int count = poly.size();
                if (count < 3) {
                    continue;
                }
                for (int i = 1; i + 1 < count; i++) {
                    tris.add(new int[] {
                            base + poly.get(0).getAsInt(),
                            base + poly.get(i).getAsInt(),
                            base + poly.get(i + 1).getAsInt() });
                }
            }
        }

        int vertexCount = positions.size();
        float[] px = new float[vertexCount];
        float[] py = new float[vertexCount];
        float[] pz = new float[vertexCount];
        float[] nx = new float[vertexCount];
        float[] ny = new float[vertexCount];
        float[] nz = new float[vertexCount];
        float[] u = new float[vertexCount];
        float[] v = new float[vertexCount];
        float scale = FumoVariant.SCALE / 16.0F;
        for (int i = 0; i < vertexCount; i++) {
            float[] p = positions.get(i);
            px[i] = p[0] * scale;
            py[i] = p[1] * scale;
            pz[i] = p[2] * scale;
            float[] n = normals.get(i);
            nx[i] = n[0];
            ny[i] = n[1];
            nz[i] = n[2];
            float[] t = uvs.get(i);
            u[i] = t[0];
            v[i] = t[1];
        }
        int[] indices = new int[tris.size() * 3];
        for (int i = 0; i < tris.size(); i++) {
            int[] t = tris.get(i);
            indices[i * 3] = t[0];
            indices[i * 3 + 1] = t[1];
            indices[i * 3 + 2] = t[2];
        }
        return new FumoMesh(px, py, pz, nx, ny, nz, u, v, indices);
    }

    /**
     * 提交整块网格。{@code pose} 只含"方块相对相机"的平移（渲染器不再叠加旋转），
     * 朝向旋转在这里按 90° 整数倍直接换算 X/Z，避免逐顶点矩阵乘法。
     */
    public void render(PoseStack.Pose pose, VertexConsumer consumer, Direction facing,
            int packedLight, int overlay) {
        int quarter = facing.get2DDataValue();
        for (int t = 0; t < this.indices.length; t++) {
            int i = this.indices[t];
            float x = this.px[i];
            float z = this.pz[i];
            float vnx = this.nx[i];
            float vnz = this.nz[i];
            float rx;
            float rz;
            float rnx;
            float rnz;
            switch (quarter) {
                case 1: // WEST：绕 Y -90°
                    rx = -z;
                    rz = x;
                    rnx = -vnz;
                    rnz = vnx;
                    break;
                case 2: // NORTH：绕 Y 180°
                    rx = -x;
                    rz = -z;
                    rnx = -vnx;
                    rnz = -vnz;
                    break;
                case 3: // EAST：绕 Y +90°
                    rx = z;
                    rz = -x;
                    rnx = vnz;
                    rnz = -vnx;
                    break;
                default: // SOUTH：无旋转（源模型正面 +Z）
                    rx = x;
                    rz = z;
                    rnx = vnx;
                    rnz = vnz;
                    break;
            }
            consumer.vertex(pose.pose(), rx + 0.5F, this.py[i], rz + 0.5F)
                    .color(255, 255, 255, 255)
                    .uv(this.u[i], this.v[i])
                    .overlayCoords(overlay)
                    .uv2(packedLight)
                    .normal(pose.normal(), rnx, this.ny[i], rnz)
                    .endVertex();
        }
    }

}
