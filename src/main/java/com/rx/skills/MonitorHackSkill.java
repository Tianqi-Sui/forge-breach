package com.rx.skills;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * 监控黑入技能（12 号技能槽，v1.3.3 新增）。
 * <p>
 * 服务端权威执行：以施放玩家为中心、半径 100 格（100 米）内的所有生物与玩家
 * （含施放者本人与其他玩家）获得发光（Glowing）效果，持续 8 秒（160 tick）。
 * 无次数限制（一次性范围标记，不消耗次数），冷却 30 秒（600 tick），
 * 冷却期间 HUD 倒计时显示。
 */
public class MonitorHackSkill extends Skill {
    public static final String SKILL_ID = "monitorhack";

    /** 范围半径（格）：100 格 = 100 米 */
    public static final double RADIUS = 100.0D;

    /** 发光持续时长（刻）：8 秒 = 160 tick */
    public static final int GLOW_DURATION_TICKS = 8 * 20;

    /** 冷却时长（刻）：30 秒 = 600 tick */
    public static final int COOLDOWN_TICKS = 30 * 20;

    public MonitorHackSkill(int slot) {
        super(slot, SKILL_ID, "监控黑入",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_fbi_commander.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(RADIUS);
        int count = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (target.distanceToSqr(player) <= RADIUS * RADIUS) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_DURATION_TICKS, 0, false, false));
                count++;
            }
        }
        player.sendSystemMessage(Component.literal(
                "§b【监控黑入】已标记半径 100 格内 " + count + " 个目标，发光持续 8 秒"));
        RxSkillsMod.LOGGER.info("[RxSkills] 玩家 {} 使用监控黑入，标记 {} 个目标",
                player.getName().getString(), count);
    }
}
