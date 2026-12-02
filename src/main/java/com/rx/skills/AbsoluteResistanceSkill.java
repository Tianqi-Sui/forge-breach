package com.rx.skills;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 绝对抗性技能（v1.3.5 新增，占 13 号槽；v1.5.1 调整为抗性提升 V / 6 秒 / 30 秒冷却）。
 * <p>
 * 开启后给使用者自身附加抗性提升 V（Resistance 5），持续 6 秒（120 tick）；
 * 冷却 30 秒（600 tick），无次数限制，走通用冷却通道，HUD 倒计时显示。
 */
public class AbsoluteResistanceSkill extends Skill {
    public static final String SKILL_ID = "absolute_resistance";

    /** 抗性提升 V 的 amplifier：0=等级I，4=等级V */
    private static final int RESISTANCE_AMPLIFIER = 4;

    /** 持续时长（刻）：6 秒 = 120 tick */
    private static final int DURATION_TICKS = 6 * 20;

    /** 冷却时长（刻）：30 秒 = 600 tick */
    private static final int COOLDOWN_TICKS = 30 * 20;

    public AbsoluteResistanceSkill(int slot) {
        super(slot, SKILL_ID, "绝对抗性",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_nazi_commander.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DURATION_TICKS, RESISTANCE_AMPLIFIER, false, false));
        player.sendSystemMessage(Component.literal("§b【绝对抗性】获得抗性提升 V，持续 6 秒"));
        RxSkillsMod.LOGGER.info("[RxSkills] 玩家 {} 使用绝对抗性，获得抗性提升 V 6 秒",
                player.getName().getString());
    }
}
