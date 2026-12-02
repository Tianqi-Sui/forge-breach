package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 诡雷技能（11 号技能槽，v1.3.1 新增）。
 * <p>
 * 激活逻辑走 {@link ClaymoreManager}（服务端权威状态机）：
 * 点击技能键后在玩家原地（脚下位置）生成一格诡雷实体（{@link ClaymoreEntity}），
 * 技能次数减 1；次数上限 3，0 次禁用（客户端灰色 15% 透明图层 + 服务端权威拦截双重保障）；
 * 回收：拥有该技能且次数小于上限（3）的玩家右键诡雷实体 → 诡雷消失 → 技能次数 +1（上限 3）。
 * 无冷却。
 */
public class ClaymoreSkill extends Skill {
    public static final String SKILL_ID = "claymore";

    public ClaymoreSkill(int slot) {
        super(slot, SKILL_ID, "诡雷",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/claymore.png"));
    }

    /** 诡雷技能为立即生效技能：由 SkillsNetworking.activateSkill 对 claymore 特判调用 Manager。 */
    @Override
    public void activate(ServerPlayer player) {
        ClaymoreManager.getInstance().onSkillKey(player);
    }
}
