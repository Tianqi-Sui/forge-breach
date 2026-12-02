package com.rx.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * 技能抽象基类。
 * <p>
 * 每个技能占用技能池注册槽位（1~7 号，供 {@link SkillRegistry} 排布），
 * 玩家同时拥有的技能数量上限由 {@link SkillRegistry#MAX_SKILLS} 控制；每个技能拥有唯一 id、显示名称与图标资源，
 * 激活逻辑由子类实现（在服务端执行）。
 */
public abstract class Skill {
    /** 技能槽位，范围 1~14（v1.5.0 由 13 扩至 14，隐身斗篷占 14 号槽） */
    private final int slot;
    /** 技能唯一标识，如 "rage" */
    private final String id;
    /** 技能显示名称 */
    private final String name;
    /** 技能图标资源路径 */
    private final ResourceLocation icon;

    protected Skill(int slot, String id, String name, ResourceLocation icon) {
        if (slot < 1 || slot > 14) {
            throw new IllegalArgumentException("技能槽位必须在 1~14 之间: " + slot);
        }
        this.slot = slot;
        this.id = id;
        this.name = name;
        this.icon = icon;
    }

    public int getSlot() {
        return slot;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public ResourceLocation getIcon() {
        return icon;
    }

    /**
     * 技能冷却时长（游戏刻，20 tick = 1 秒），默认 0 表示无冷却。
     * 服务端激活成功后进入冷却，并向客户端发送冷却开始包驱动 HUD 倒计时。
     */
    public int getCooldownTicks() {
        return 0;
    }

    /**
     * 按玩家动态返回技能冷却时长（游戏刻），默认与 {@link #getCooldownTicks()} 一致。
     * 子类可覆盖以根据本次激活结果调整冷却（例如肘击未命中目标时下一次冷却缩短为 5 秒）。
     *
     * @param player 激活技能的玩家（冷却为本次激活的结果）
     */
    public int getCooldownTicksFor(ServerPlayer player) {
        return getCooldownTicks();
    }

    /**
     * 是否将冷却延后到技能自身逻辑结束时启动（默认 false）。
     * 为 true 时 {@code SkillsNetworking} 不在该技能激活成功后立即下发冷却，
     * 改由技能自身（如服务端状态机）在适当时机启动冷却并下发 S2C 冷却开始包
     * （例如位置黑入：心流状态 10 秒结束/提前结束时才进入 40 秒冷却）。
     */
    public boolean isCooldownDeferred() {
        return false;
    }

    /**
     * 在服务端执行技能激活逻辑。
     *
     * @param player 激活技能的玩家
     */
    public abstract void activate(ServerPlayer player);

    /**
     * 便捷方法：为玩家批量附加状态效果。
     */
    protected void applyEffects(ServerPlayer player, MobEffectInstance... effects) {
        for (MobEffectInstance effect : effects) {
            player.addEffect(effect);
        }
    }
}
