package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 隐身斗篷技能（v1.5.0 新增，占 14 号槽）。
 * <p>
 * 激活后进入 13 秒无粒子隐身（服务端 {@link InvisibilityCloakManager} 状态机）。
 * 客户端技能图标切换为 {@code special_invisible.png} 并从下往上渐隐倒计时，
 * 与位置黑入心流状态的倒计时表现一致。
 * <p>
 * 冷却延后：隐身自然结束后进入 40 秒冷却；倒计时期间再次按技能键或左键点击
 * 立即取消隐身，并进入 20 秒缩短冷却。
 */
public class InvisibilityCloakSkill extends Skill {
    public static final String SKILL_ID = "invisibility_cloak";

    public InvisibilityCloakSkill(int slot) {
        super(slot, SKILL_ID, "隐身斗篷",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_goc_invisibility.png"));
    }

    @Override
    public int getCooldownTicks() {
        return InvisibilityCloakManager.COOLDOWN_TICKS;
    }

    @Override
    public boolean isCooldownDeferred() {
        return true;
    }

    @Override
    public void activate(ServerPlayer player) {
        InvisibilityCloakManager.getInstance().handleActivate(player, getId());
    }
}
