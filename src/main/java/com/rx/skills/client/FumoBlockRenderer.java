package com.rx.skills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rx.skills.FumoBlock;
import com.rx.skills.FumoBlockEntity;
import com.rx.skills.FumoVariant;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Fumo 摆件渲染器（v1.7.6 新增）。
 * <p>
 * 用 {@link RenderType#entityCutoutNoCull} 绘制 {@link FumoMesh}：源模型贴图是
 * {@code $alphatest}（裙边、发梢为 1-bit 透明），cutout 能避免黑边；同时关闭背面剔除，
 * 兼容单面三角网格。
 */
public class FumoBlockRenderer implements BlockEntityRenderer<FumoBlockEntity> {

    public FumoBlockRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(FumoBlockEntity blockEntity, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        FumoVariant variant = blockEntity.variant();
        FumoMesh mesh = FumoMeshCache.get(variant);
        if (mesh == null) {
            FumoMeshCache.requestLoad(variant);
            return;
        }
        Direction facing = blockEntity.getBlockState().getValue(FumoBlock.FACING);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(variant.textureLocation()));
        mesh.render(poseStack.last(), consumer, facing, packedLight, packedOverlay);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
