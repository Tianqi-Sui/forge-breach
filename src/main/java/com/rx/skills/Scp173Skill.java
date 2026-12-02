package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * SCP-173 技能（2 号技能槽，可开关被动）。
 * <p>
 * 开关逻辑在服务端 {@link Scp173Manager} 状态机中执行。
 * 技能键（槽2）点击为开关切换：未开启 -> 开启被动并提示；已开启 -> 关闭被动、解除全部禁锢并提示。
 * 开启后每 tick 检测以玩家为中心 50 米内最近活体目标（含其它玩家与生物，排除施法者自己），
 * 有目标则将该目标完全禁锢（锁位置，真正无法移动），持续禁锢直到被瞬移秒杀/死亡/被动关闭；
 * 目标被禁锢满 2.4 秒（48 tick）后可右键瞬移并 kill() 秒杀，随后自动锁定下一个最近目标继续循环。
 * 创造模式飞行玩家免疫：免疫玩家开启被动无效并提示。
 */
public class Scp173Skill extends Skill {
    public static final String SKILL_ID = "scp173";

    public Scp173Skill(int slot) {
        super(slot, SKILL_ID, "SCP-173",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/scp173_eye.png"));
    }

    @Override
    public void activate(ServerPlayer player) {
        Scp173Manager.getInstance().onSkillKey(player);
    }
}
