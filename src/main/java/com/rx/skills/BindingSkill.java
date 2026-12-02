package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 束缚技能（6 号技能槽）。
 * <p>
 * 激活逻辑在服务端 {@link BindingManager} 中执行。
 * 触发后向前方射出一个以方块形式（蜘蛛网掉落物外观）的蜘蛛网实体，
 * 无抛物线、完全水平射出：
 * <ul>
 *   <li>率先碰到的生物被附加缓慢 V 效果持续 10 秒；</li>
 *   <li>若未触碰到任何生物，射出 50 米后自动消失；</li>
 *   <li>冷却 60 秒，无缩减机制。</li>
 * </ul>
 */
public class BindingSkill extends Skill {
    public static final String SKILL_ID = "binding";

    /** 冷却时长（刻），60 秒 = 60 * 20 tick */
    public static final int COOLDOWN_TICKS = 60 * 20;

    public BindingSkill(int slot) {
        super(slot, SKILL_ID, "束缚",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_ntf_specialist.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        BindingManager.getInstance().launch(player);
    }
}
