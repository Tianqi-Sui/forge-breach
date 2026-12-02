package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 黑洞手雷技能（4 号技能槽）。
 * <p>
 * 激活逻辑在服务端 {@link BlackHoleGrenadeManager} 中执行。
 * 激活后向玩家视线方向投掷一颗“黑洞手雷”：
 * <ul>
 *   <li>投掷物以重生锚掉落物（ItemEntity + Respawn Anchor 方块物品）外观呈现，
 *       带重力与向前初速度，模拟三叉戟抛物线飞行；</li>
 *   <li>手雷落地（或 8 秒超时）后引爆：落点生成真实黑色完整圆球实体
 *       （BlackHoleEntity，半径 1 -> 5 格线性增长、判定同步、8 秒消失），
 *       黑洞持续期间区域内所有 LivingEntity（含玩家）无视不死图腾进入即死；</li>
 *   <li>冷却 50 秒，服务端权威冷却，走统一冷却/网络通道（HUD 灰色倒计时图层）。</li>
 * </ul>
 */
public class BlackHoleGrenadeSkill extends Skill {
    public static final String SKILL_ID = "blackhole_grenade";

    /** 冷却时长（刻），50 秒 = 50 * 20 tick */
    public static final int COOLDOWN_TICKS = 50 * 20;

    public BlackHoleGrenadeSkill(int slot) {
        super(slot, SKILL_ID, "黑洞手雷",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/sts_grenade_scream.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        BlackHoleGrenadeManager.getInstance().launch(player);
    }
}
