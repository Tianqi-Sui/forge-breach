package com.rx.skills;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 隐身斗篷服务端状态机（v1.5.0 新增）。
 * <p>
 * 激活后获得 13 秒无粒子隐身（Invisibility，amplifier 0，不显示粒子/图标）；
 * 服务端权威倒计时，客户端 HUD 在技能槽位上绘制 {@code special_invisible.png}
 * 并从上往下逐渐消失，效果与位置黑入心流倒计时一致。
 * <ul>
 *   <li>13 秒自然到期后移除隐身并进入 40 秒冷却；</li>
 *   <li>倒计时期间再次按技能键或左键点击，立即取消隐身并进入 20 秒冷却；</li>
 *   <li>隐身效果被牛奶/其他模组提前移除时，状态机同步结束并恢复图标。</li>
 * </ul>
 */
public final class InvisibilityCloakManager {
    private static final InvisibilityCloakManager INSTANCE = new InvisibilityCloakManager();

    /** 隐身持续时长（tick）：13 秒 = 260 tick */
    public static final int DURATION_TICKS = 13 * 20;
    /** 自然到期后的冷却（tick）：40 秒 = 800 tick */
    public static final int COOLDOWN_TICKS = 40 * 20;
    /** 手动取消/左键取消后的缩短冷却（tick）：20 秒 = 400 tick */
    public static final int REDUCED_COOLDOWN_TICKS = 20 * 20;

    /** player UUID -> 剩余 tick */
    private final Map<UUID, Integer> active = new ConcurrentHashMap<>();

    private InvisibilityCloakManager() {
    }

    public static InvisibilityCloakManager getInstance() {
        return INSTANCE;
    }

    /** 技能激活入口：已隐身时再次按技能键视为取消；否则开始隐身。 */
    public void handleActivate(ServerPlayer player, String skillId) {
        if (active.containsKey(player.getUUID())) {
            end(player, skillId, true);
        } else {
            start(player, skillId);
        }
    }

    /** 开始隐身：13 秒无粒子隐身，并通知客户端 HUD 显示 special_invisible.png 倒计时。 */
    public void start(ServerPlayer player, String skillId) {
        UUID uuid = player.getUUID();
        if (active.containsKey(uuid)) {
            player.displayClientMessage(Component.literal("§c【隐身斗篷】隐身状态进行中"), true);
            return;
        }
        active.put(uuid, DURATION_TICKS);
        // ambient=false, visible=false（无粒子）, showIcon=false（不占用原版效果图标）
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, DURATION_TICKS, 0, false, false, false));
        player.displayClientMessage(Component.literal("§b【隐身斗篷】进入隐身状态（13 秒，无粒子）"), true);
        SkillsNetworking.sendInvisibilityStart(player, skillId);
        RxSkillsMod.LOGGER.info("[RxSkills] 隐身斗篷：{} 进入隐身状态（技能 {}）",
                player.getName().getString(), skillId);
    }

    /** 服务端每 tick 驱动：倒计时、检测隐身效果被提前移除、自然到期结束。 */
    public void tick(MinecraftServer server) {
        if (active.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Integer> entry : active.entrySet()) {
            UUID uuid = entry.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive()) {
                active.remove(uuid);
                continue;
            }
            // 隐身效果被牛奶/其他模组提前移除：直接结束状态，避免 HUD 与实际效果不同步
            if (!player.hasEffect(MobEffects.INVISIBILITY)) {
                end(player, InvisibilityCloakSkill.SKILL_ID, false, true);
                continue;
            }
            int left = entry.getValue() - 1;
            if (left <= 0) {
                end(player, InvisibilityCloakSkill.SKILL_ID, false, false);
            } else {
                entry.setValue(left);
            }
        }
    }

    /** 左键取消请求（C2S）：只有正在隐身时才生效。 */
    public void cancelByLeftClick(ServerPlayer player) {
        if (active.containsKey(player.getUUID())) {
            end(player, InvisibilityCloakSkill.SKILL_ID, true);
        }
    }

    private void end(ServerPlayer player, String skillId, boolean manual) {
        end(player, skillId, manual, false);
    }

    /**
     * 结束隐身。
     *
     * @param manual      是否手动取消（再次按键/左键）
     * @param effectGone  是否因隐身效果被外部提前移除
     */
    private void end(ServerPlayer player, String skillId, boolean manual, boolean effectGone) {
        if (active.remove(player.getUUID()) == null) {
            return;
        }
        player.removeEffect(MobEffects.INVISIBILITY);
        SkillsNetworking.sendInvisibilityEnd(player, skillId);
        if (manual) {
            player.displayClientMessage(Component.literal("§7【隐身斗篷】已取消隐身"), true);
        } else if (effectGone) {
            player.displayClientMessage(Component.literal("§7【隐身斗篷】隐身效果提前结束"), true);
        } else {
            player.displayClientMessage(Component.literal("§7【隐身斗篷】隐身状态结束"), true);
        }
        int cooldownTicks = manual ? REDUCED_COOLDOWN_TICKS : COOLDOWN_TICKS;
        SkillsNetworking.sendCooldownStart(player, skillId, cooldownTicks);
        RxSkillsMod.LOGGER.info("[RxSkills] 隐身斗篷：{} 隐身结束（手动={},效果提前移除={}），开始 {} 秒冷却",
                player.getName().getString(), manual, effectGone, cooldownTicks / 20);
    }

    /** 玩家是否处于隐身斗篷状态。 */
    public boolean isActive(UUID playerId) {
        return active.containsKey(playerId);
    }

    /** 玩家退出/角色变更时清理状态，并移除残留隐身效果。 */
    public void remove(ServerPlayer player) {
        if (player != null && active.remove(player.getUUID()) != null) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
    }
}
