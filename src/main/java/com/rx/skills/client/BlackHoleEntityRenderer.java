package com.rx.skills.client;

import com.rx.skills.BlackHoleEntity;
import com.rx.skills.RxSkillsMod;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * 黑洞实体渲染器（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 将 {@link BlackHoleEntity} 渲染为**黑色完整不透明圆球**：
 * 使用经纬度网格（UV sphere）通过 {@code RenderType.entityTranslucent} 绘制，
 * 顶点颜色为纯黑 alpha=255（完整不透明），半径随实体当前半径缩放，
 * 球体底部始终接触落点地面（球心在实体位置上方 radius 处）。
 * 不使用任何粒子。
 */
public class BlackHoleEntityRenderer extends EntityRenderer<BlackHoleEntity> {
    /** 1x1 纯白纹理：配合顶点纯黑颜色实现不透明黑色球体 */
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation(RxSkillsMod.MOD_ID, "textures/misc/white.png");

    /** 纬度分段数 */
    private static final int LAT_SEGMENTS = 24;
    /** 经度分段数 */
    private static final int LON_SEGMENTS = 32;

    public BlackHoleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(BlackHoleEntity entity) {
        return WHITE_TEXTURE;
    }

    @Override
    public void render(BlackHoleEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        double r = entity.getCurrentRadius();
        if (r <= 0.001D) {
            return;
        }

        poseStack.pushPose();
        // 球体底部接触地面：球心位于实体位置上方 radius 处
        poseStack.translate(0.0F, (float) r, 0.0F);
        // 单位球缩放为当前半径
        poseStack.scale((float) r, (float) r, (float) r);

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(WHITE_TEXTURE));
        drawSphere(consumer, poseStack, packedLight);
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, bufferSource, packedLight);
    }

    /**
     * 绘制单位球（半径 1，球心在局部原点），顶点颜色纯黑不透明。
     */
    private static void drawSphere(VertexConsumer consumer, PoseStack poseStack, int light) {
        for (int lat = 0; lat < LAT_SEGMENTS; lat++) {
            float phi0 = (float) Math.PI * lat / LAT_SEGMENTS;
            float phi1 = (float) Math.PI * (lat + 1) / LAT_SEGMENTS;
            float v0 = (float) lat / LAT_SEGMENTS;
            float v1 = (float) (lat + 1) / LAT_SEGMENTS;

            for (int lon = 0; lon < LON_SEGMENTS; lon++) {
                float theta0 = (float) (2.0D * Math.PI) * lon / LON_SEGMENTS;
                float theta1 = (float) (2.0D * Math.PI) * (lon + 1) / LON_SEGMENTS;
                float u0 = (float) lon / LON_SEGMENTS;
                float u1 = (float) (lon + 1) / LON_SEGMENTS;

                VertexData p00 = spherePoint(phi0, theta0);
                VertexData p10 = spherePoint(phi1, theta0);
                VertexData p11 = spherePoint(phi1, theta1);
                VertexData p01 = spherePoint(phi0, theta1);

                emitQuad(consumer, poseStack, light, p00, p10, p11, p01, u0, u1, v0, v1);
            }
        }
    }

    private static VertexData spherePoint(float phi, float theta) {
        float sinPhi = Mth.sin(phi);
        return new VertexData(
                sinPhi * Mth.cos(theta),
                Mth.cos(phi),
                sinPhi * Mth.sin(theta)
        );
    }

    private static void emitQuad(VertexConsumer consumer, PoseStack poseStack, int light,
                                 VertexData p00, VertexData p10, VertexData p11, VertexData p01,
                                 float u0, float u1, float v0, float v1) {
        emitVertex(consumer, poseStack, light, p00, u0, v0);
        emitVertex(consumer, poseStack, light, p10, u0, v1);
        emitVertex(consumer, poseStack, light, p11, u1, v1);
        emitVertex(consumer, poseStack, light, p01, u1, v0);
    }

    private static void emitVertex(VertexConsumer consumer, PoseStack poseStack, int light,
                                   VertexData p, float u, float v) {
        consumer.vertex(poseStack.last().pose(), p.x, p.y, p.z)
                .color(0, 0, 0, 255)          // 纯黑完整不透明
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light == 0 ? 0xF000F0 : light) // 全黑球不受光照影响变灰
                .normal(poseStack.last().normal(), p.x, p.y, p.z)
                .endVertex();
    }

    private record VertexData(float x, float y, float z) {
    }
}
