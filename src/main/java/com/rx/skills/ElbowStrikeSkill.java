package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 肘击技能（5 号技能槽）。
 * <p>
 * 激活逻辑在服务端 {@link ElbowStrikeManager} 状态机中执行。
 * 激活时对玩家视线方向（准星）5 米内射线检测目标（含玩家与生物）：
 * 命中后施法者与目标**双方**定身 1.8 秒（36 tick），1.8 秒到期后目标被服务端直接击杀
 * （无视距离变化），随后施法者解除定身。
 * 冷却 45 秒（900 tick），服务端权威冷却，走统一冷却/网络通道（HUD 灰色倒计时图层）。
 * <p>
 * 冷却减缩机制：若本次激活未选中目标（射线未命中或已有锁定结算中），则下一次冷却缩短为
 * 5 秒（100 tick），直到下一次成功击中目标为止（击中后冷却恢复 45 秒）。
 */
public class ElbowStrikeSkill extends Skill {
    public static final String SKILL_ID = "elbow_strike";

    /** 冷却时长（刻），45 秒 = 45 * 20 tick */
    public static final int COOLDOWN_TICKS = 45 * 20;

    /** 未命中目标时的缩短冷却（刻），5 秒 = 5 * 20 tick */
    public static final int REDUCED_COOLDOWN_TICKS = 5 * 20;

    /** 玩家 UUID -> 最近一次激活是否成功选中目标（true=命中进入锁定，false=未命中/结算中） */
    private final Map<UUID, Boolean> lastHit = new ConcurrentHashMap<>();

    public ElbowStrikeSkill(int slot) {
        super(slot, SKILL_ID, "肘击",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_bor_takedown.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public int getCooldownTicksFor(ServerPlayer player) {
        Boolean hit = lastHit.get(player.getUUID());
        // 未记录或未命中 -> 缩短冷却 5 秒；命中 -> 正常 45 秒
        return (hit != null && hit) ? COOLDOWN_TICKS : REDUCED_COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        lastHit.put(player.getUUID(), ElbowStrikeManager.getInstance().onSkillKey(player));
    }
}
