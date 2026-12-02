package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 哨戒炮台技能（10 号技能槽，v1.2.7 新增）。
 * <p>
 * 使用次数上限 1 次：点击技能后在玩家原地（脚下位置）放置一个炮台实体（复用 {@link TurretEntity}，
 * 注册名 neoncmrx:turret），技能次数减 1；0 次禁用（HUD 图标不隐藏、覆盖灰色 15% 透明图层，
 * 客户端与服务端双重拦截），直到次数恢复大于 0（右键拾取已放置炮台加次）。
 * <p>
 * 拾取机制：拥有此技能且技能次数为 0 的玩家，右键炮台实体 → 炮台消失（移除实体）→ 技能次数 +1，
 * 由 {@link SentryTurretManager} 服务端权威处理，并由 {@code SkillsNetworking.activateSkill} 对
 * sentry 特判调用（结果码决定次数同步），拾取走 Forge 交互事件（见 RxSkillsMod.onEntityInteract）。
 */
public class SentryTurretSkill extends Skill {
    public static final String SKILL_ID = "sentry_turret";

    public SentryTurretSkill(int slot) {
        super(slot, SKILL_ID, "哨戒炮台",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/sentry_turret.png"));
    }

    @Override
    public void activate(ServerPlayer player) {
        // 正常情况下不会被调用：SkillsNetworking.activateSkill 对 sentry_turret 特判拦截并直接按结果码处理。
        // 兜底调用确保逻辑一致（结果码由调用方忽略，仅作为防御）。
        SentryTurretManager.getInstance().onSkillKey(player);
    }
}
