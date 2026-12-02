package com.rx.skills;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 血怒技能（1 号技能槽）。
 * <p>
 * 激活后获得：
 * <ul>
 *   <li>速度 III（14 秒）</li>
 *   <li>瞬间治疗 III（瞬间生效）</li>
 *   <li>抗性提升 IV（14 秒）</li>
 * </ul>
 * 无台词广播（v1.1.8 移除原 “Gray flash surges!” 台词）。
 * <p>
 * 移植自 Fabric 版 v1.1.7，行为保持一致。
 */
public class RageSkill extends Skill {
    /** 效果持续时间（刻），14 秒 = 14 * 20 tick */
    public static final int DURATION_TICKS = 14 * 20;

    /** 血怒冷却时长（刻），30 秒 = 30 * 20 tick */
    public static final int COOLDOWN_TICKS = 30 * 20;

    public RageSkill(int slot) {
        super(slot, "rage", "血怒",
                new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/rage.png"));
    }

    @Override
    public int getCooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public void activate(ServerPlayer player) {
        // 速度 III（amplifier 2）
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                DURATION_TICKS, 2, false, false, true));
        // 瞬间治疗 III（amplifier 2）：瞬间效果，持续时间只需 1 tick
        player.addEffect(new MobEffectInstance(MobEffects.HEAL,
                1, 2, false, false, true));
        // 抗性提升 IV（amplifier 3）
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                DURATION_TICKS, 3, false, false, true));

        // 反馈：咆哮音效 + 动作栏提示
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.literal("§c【血怒】已激活！速度III、瞬间治疗III、抗性提升IV（14秒）"), true);
    }
}
