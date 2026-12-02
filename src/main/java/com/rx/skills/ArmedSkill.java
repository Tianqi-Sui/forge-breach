package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 武装技能（8 号技能槽，v1.2.1 新增）。
 * <p>
 * 将准星指向的玩家直接改造为「混沌分裂者 士兵」：次数上限 6 次、冷却 3 秒；
 * 技能必须生效（命中非混沌分裂者玩家）才减次数；对空气/非玩家目标/混沌分裂者阵营目标使用仅进入冷却不减次；
 * 目标为 D级人员阵营时额外发放「混沌分裂者 士兵」角色绑定装备（AK74N + 全类型弹药箱 + 喷溅型瞬间治疗药水）；
 * 其它阵营目标仅改角色、不发物品；0 次禁用（HUD 图标不隐藏、覆盖灰色 15% 透明图层，客户端与服务端双重拦截）。
 * <p>
 * 该技能为“生效才减次 / 仅冷却不减次 / 0 次禁用”的特殊技能，核心逻辑在 {@link ArmedManager}，
 * 由 {@code SkillsNetworking.activateSkill} 对 armed 特判调用并按结果码决定冷却与次数同步。
 */
public class ArmedSkill extends Skill {
    public static final String SKILL_ID = "armed";

    public ArmedSkill(int slot) {
        super(slot, SKILL_ID, "武装",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_chaos_commander.png"));
    }

    @Override
    public void activate(ServerPlayer player) {
        // 正常情况下不会被调用：SkillsNetworking.activateSkill 对 armed 特判拦截并直接按结果码处理。
        // 兜底调用确保逻辑一致（结果码由调用方忽略，仅作为防御）。
        ArmedManager.getInstance().onSkillKey(player);
    }
}
