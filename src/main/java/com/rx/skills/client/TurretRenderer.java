package com.rx.skills.client;

import com.rx.skills.TurretEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 炮台实体渲染器（GeckoLib GeoEntityRenderer）。
 * <p>
 * 模型/纹理/动画资源由 {@link TurretModel} 提供，
 * 渲染器与实体控制器（EntityType）在客户端侧注册，见 RxSkillsClient.ModClientEvents。
 */
public class TurretRenderer extends GeoEntityRenderer<TurretEntity> {

    public TurretRenderer(EntityRendererProvider.Context context) {
        super(context, new TurretModel());
    }
}
