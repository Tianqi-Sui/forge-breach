package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 位置黑入技能（3 号技能槽）。
 * <p>
 * 激活逻辑在服务端 {@link PositionHackManager} 状态机中执行。
 * 激活后进入“心流状态”（服务端权威，最长 10 秒）：
 * <ul>
 *   <li>客户端 HUD 技能槽位绘制与图标同大的黑色方块，方块上叠加“心流状态”图标
 *       （healing_gru.png），图标从上往下逐渐消失，共 10 秒；</li>
 *   <li>服务端每 tick 令玩家视角对准 10 米内最近的生物本身（生物中心），直到该生物死亡
 *       或 10 米内无生物（可提前结束心流状态/视角跟随）；</li>
 *   <li>心流期间每 tick 给玩家周围 50 米内生物实时刷新发光（Glowing）效果，心流结束时移除；</li>
 *   <li>心流期间再次按下技能键可手动断开心流（结束视角跟随与发光）；</li>
 *   <li>心流结束（10 秒到期/提前/手动）后删除黑色方块与心流图标、恢复技能图标，
 *       并开始 40 秒冷却（冷却延后到心流结束时由服务端状态机统一启动）。</li>
 * </ul>
 */
public class PositionHackSkill extends Skill {
    public static final String SKILL_ID = "poshack";

    /** 冷却时长（刻），40 秒 = 800 tick；实际在心流状态结束后才启动（见 {@link #isCooldownDeferred()}）。 */
    public static final int COOLDOWN_TICKS = 40 * 20;

    public PositionHackSkill(int slot) {
        super(slot, SKILL_ID, "位置黑入",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_ntf_commander.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    /**
     * 冷却延后：位置黑入激活成功后不立即进入冷却，而是等心流状态结束
     * （10 秒渐隐结束或目标消失提前结束）时，由 {@link PositionHackManager}
     * 统一启动 40 秒冷却并下发 S2C 冷却开始包。
     */
    @Override
    public boolean isCooldownDeferred() {
        return true;
    }

    @Override
    public void activate(ServerPlayer player) {
        // 已处于心流时再次按下技能键视为手动断开心流（结束视角跟随与发光，进入 40 秒冷却）
        PositionHackManager.getInstance().handleActivate(player, getId());
    }
}
