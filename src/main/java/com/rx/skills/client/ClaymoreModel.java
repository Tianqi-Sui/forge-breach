package com.rx.skills.client;

import com.rx.skills.ClaymoreEntity;
import com.rx.skills.RxSkillsMod;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 诡雷实体 GeckoLib 模型绑定（v1.3.1 新增）。
 * 模型资源：assets/neoncmrx/geo/guilei.geo.json（identifier geometry.guilei），
 * 贴图：assets/neoncmrx/textures/entity/guilei.png，动画：空 idle（guilei.animation.json）。
 */
public class ClaymoreModel extends GeoModel<ClaymoreEntity> {
    @Override
    public ResourceLocation getModelResource(ClaymoreEntity animatable) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "geo/guilei.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(ClaymoreEntity animatable) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "textures/entity/guilei.png");
    }

    @Override
    public ResourceLocation getAnimationResource(ClaymoreEntity animatable) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "animations/guilei.animation.json");
    }
}
