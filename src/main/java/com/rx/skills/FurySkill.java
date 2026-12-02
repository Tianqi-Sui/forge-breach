package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 暴怒技能（7 号技能槽，v1.1.8 新增）。
 * <p>
 * 开启后由服务端 {@link FuryManager} 状态机赋予玩家速度 III、抗性 III、伤害吸收 X、
 * 力量 XV（均持续 15 秒），并给予近战武器 melee（lrtactical:melee，MeleeWeaponId=cs2_wt:tactical）；
 * 同时触发客户端读条动画（WorkBarHud：图标=暴怒技能 fury.png，title=杀光他们!!!，时长=15 秒），
 * 读条结束（15 秒到期）后清除上述效果与背包里的 melee。
 * <p>
 * 与 SCP-912 角色联动（见客户端 {@code FuryClientLink}）：开启暴怒时客户端自动切换到 melee，
 * 15 秒结束清除 melee 并自动切回原本的手枪（SCP-912 枪）。
 */
public class FurySkill extends Skill {
    public static final String SKILL_ID = "fury";

    public FurySkill(int slot) {
        super(slot, SKILL_ID, "暴怒",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/fury.png"));
    }

    @Override
    public void activate(ServerPlayer player) {
        FuryManager.getInstance().onActivate(player);
    }
}
