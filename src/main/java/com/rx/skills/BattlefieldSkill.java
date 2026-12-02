package com.rx.skills;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 战场上的勇士技能（9 号技能槽，v1.2.2 新增）。
 * <p>
 * 激活后为所有在线且属于「混沌分裂者」阵营的玩家（含开启者本人，若其为混沌分裂者阵营）
 * 提供持续 30 秒 = 600 tick 的强化：
 * <ul>
 *   <li>速度 II（amplifier 1）</li>
 *   <li>抗性提升 III（amplifier 2）</li>
 *   <li>力量 III（amplifier 2）</li>
 *   <li>瞬间恢复 II（amplifier 1，即时生效一次）</li>
 * </ul>
 * 冷却 30 秒（与血怒一致惯例），无次数限制；效果到期自然消失，无需状态机清除。
 */
public class BattlefieldSkill extends Skill {
    public static final String SKILL_ID = "battlefield";

    /** 效果持续时间（刻），30 秒 = 30 * 20 tick */
    public static final int DURATION_TICKS = 20 * 30;

    /** 冷却时长（刻），30 秒 = 30 * 20 tick */
    public static final int COOLDOWN_TICKS = 20 * 30;

    /** 目标阵营名 */
    private static final String FACTION = "混沌分裂者";

    public BattlefieldSkill(int slot) {
        super(slot, SKILL_ID, "战场上的勇士",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_bor_takedown.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        int affected = 0;
        for (ServerPlayer target : player.server.getPlayerList().getPlayers()) {
            String role = PlayerRoleManager.getInstance().getRole(target.getUUID());
            if (FACTION.equals(RoleRegistry.getFactionOf(role))) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                        DURATION_TICKS, 1, false, false, true));
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                        DURATION_TICKS, 2, false, false, true));
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,
                        DURATION_TICKS, 2, false, false, true));
                target.addEffect(new MobEffectInstance(MobEffects.HEAL,
                        1, 1, false, false, true));
                target.displayClientMessage(Component.literal(
                        "§6【战场上的勇士】混沌分裂者阵营强化已生效！速度II、抗性提升III、力量III（30 秒）"), true);
                affected++;
            }
        }
        player.displayClientMessage(Component.literal(
                "§6【战场上的勇士】已强化 " + affected + " 名混沌分裂者阵营玩家（30 秒）"), true);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 开启战场上的勇士，影响混沌分裂者阵营玩家 {} 名",
                player.getName().getString(), affected);
    }
}
