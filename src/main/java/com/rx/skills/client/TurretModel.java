package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;
import com.rx.skills.TurretEntity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 炮台 GeckoLib 模型：绑定 geo/turret.geo.json、textures/entity/turret.png、
 * animations/turret.animation.json 三个资源。
 */
public class TurretModel extends GeoModel<TurretEntity> {

    @Override
    public ResourceLocation getModelResource(TurretEntity animatable) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "geo/turret.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(TurretEntity animatable) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "textures/entity/turret.png");
    }

    @Override
    public ResourceLocation getAnimationResource(TurretEntity animatable) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "animations/turret.animation.json");
    }
}
