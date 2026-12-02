package com.rx.skills.client;

import com.rx.skills.ClaymoreEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 诡雷实体 GeckoLib 渲染器（v1.3.1 新增），绑定 {@link ClaymoreModel}。
 */
public class ClaymoreRenderer extends GeoEntityRenderer<ClaymoreEntity> {
    public ClaymoreRenderer(EntityRendererProvider.Context context) {
        super(context, new ClaymoreModel());
    }
}
