package com.rx.skills;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * 位置黑入技能服务端状态机（心流状态 + 视角跟随 + 50 米生物发光）。
 * <p>
 * 激活后进入“心流状态”（最长 10 秒）：
 * <ul>
 *   <li>服务端每 tick 查找以玩家为中心 10 米内最近的生物，令玩家视角持续对准该生物本身
 *       （生物碰撞箱中心）；</li>
 *   <li>心流期间每 tick 给玩家周围 50 米内的生物实时刷新发光（Glowing）效果；</li>
 *   <li>当最近生物死亡、或 10 米内不再有任何生物时，提前结束心流状态与视角跟随；</li>
 *   <li>心流期间再次按下技能键可手动断开心流状态（结束视角跟随与发光）；</li>
 *   <li>10 秒到期时正常结束心流状态；</li>
 *   <li>心流结束（到期/提前/手动）时向客户端发送 S2C 心流结束包，移除 50 米内生物发光，
 *       并统一启动 40 秒冷却。</li>
 * </ul>
 * 客户端渲染（黑色方块 + 心流图标从上往下渐隐 10 秒）由 S2C 心流开始/结束包驱动。
 */
public final class PositionHackManager {
    private static final PositionHackManager INSTANCE = new PositionHackManager();

    /** 心流持续时长（tick），10 秒 = 200 tick */
    public static final int FLOW_DURATION_TICKS = 10 * 20;
    /** 视角跟随半径（方块），10 米 */
    public static final double RANGE = 10.0D;
    /** 发光作用半径（方块），50 米 */
    public static final double GLOW_RANGE = 50.0D;
    /** 发光效果单次持续时长（tick），心流期间每 tick 刷新保持实时（2 秒 = 40 tick） */
    public static final int GLOW_DURATION_TICKS = 40;
    /** 心流结束后冷却时长（tick），40 秒 = 800 tick */
    public static final int COOLDOWN_TICKS = 40 * 20;

    /** 手动关闭/距离过远断开后的缩短冷却（tick），20 秒 = 400 tick（自然到期不生效，保持原 40 秒） */
    public static final int REDUCED_COOLDOWN_TICKS = 20 * 20;

    /** 单个玩家的心流状态 */
    private static final class FlowState {
        final String skillId;
        int ticksLeft;
        /** 最近一次刷新时被施加发光的生物 UUID（心流结束时移除发光） */
        final Set<UUID> affected = new HashSet<>();

        FlowState(String skillId, int ticksLeft) {
            this.skillId = skillId;
            this.ticksLeft = ticksLeft;
        }
    }

    /** player UUID -> 心流状态 */
    private final Map<UUID, FlowState> flows = new ConcurrentHashMap<>();

    private PositionHackManager() {
    }

    public static PositionHackManager getInstance() {
        return INSTANCE;
    }

    /**
     * 技能激活入口：若玩家已在心流状态，则再次按下技能键视为手动断开心流
     * （结束视角跟随与发光，进入 40 秒冷却）；否则尝试开始心流状态。
     */
    public void handleActivate(ServerPlayer player, String skillId) {
        if (flows.containsKey(player.getUUID())) {
            endFlow(player, skillId, true, true);
        } else {
            startFlow(player, skillId);
        }
    }

    /**
     * 开始心流状态（服务端权威，由 {@link PositionHackSkill#activate} 调用）。
     *
     * @return true 表示成功进入心流；false 表示 10 米内无生物
     */
    public boolean startFlow(ServerPlayer player, String skillId) {
        UUID uuid = player.getUUID();
        if (flows.containsKey(uuid)) {
            player.displayClientMessage(Component.literal("§c【位置黑入】心流状态进行中，无法重复激活"), true);
            return false;
        }
        if (findNearest(player) == null) {
            player.displayClientMessage(Component.literal("§c【位置黑入】10 米内没有生物，无法进入心流"), true);
            return false;
        }
        flows.put(uuid, new FlowState(skillId, FLOW_DURATION_TICKS));
        player.displayClientMessage(Component.literal("§e【位置黑入】心流状态开启！视角将跟随 10 米内最近生物（10 秒），50 米内生物发光"), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.0F);
        SkillsNetworking.sendFlowStart(player, skillId);
        RxSkillsMod.LOGGER.info("[RxSkills] 位置黑入：{} 进入心流状态（技能 {}）", player.getName().getString(), skillId);
        return true;
    }

    /**
     * 服务端每 tick 驱动：视角跟随 10 米内最近生物、实时刷新 50 米内生物发光；
     * 目标死亡/跑出 10 米时提前结束心流，10 秒到期时正常结束。
     */
    public void tick(MinecraftServer server) {
        if (flows.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, FlowState> entry : flows.entrySet()) {
            UUID uuid = entry.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive()) {
                flows.remove(uuid);
                continue;
            }
            FlowState state = entry.getValue();
            LivingEntity nearest = findNearest(player);
            if (nearest == null) {
                // 最近生物死亡或 10 米内无生物：提前结束心流状态与视角跟随
                endFlow(player, state.skillId, true, false);
                continue;
            }
            // 视角始终跟随 10 米内最近生物本身（生物碰撞箱中心）
            player.lookAt(EntityAnchorArgument.Anchor.EYES, nearest.getBoundingBox().getCenter());

            // 实时刷新 50 米内生物发光：每 tick 重新施加，记录本次批次供结束时移除
            refreshGlow(player, state);

            state.ticksLeft--;
            if (state.ticksLeft <= 0) {
                endFlow(player, state.skillId, false, false);
            }
        }
    }

    /** 给玩家周围 50 米内的生物实时刷新发光效果，并记录本次批次。 */
    private void refreshGlow(ServerPlayer player, FlowState state) {
        state.affected.clear();
        ServerLevel world = (ServerLevel) player.level();
        List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class,
                new AABB(player.getX() - GLOW_RANGE, player.getY() - GLOW_RANGE, player.getZ() - GLOW_RANGE,
                        player.getX() + GLOW_RANGE, player.getY() + GLOW_RANGE, player.getZ() + GLOW_RANGE),
                e -> e != player && !(e instanceof ServerPlayer) && e.isAlive());
        for (LivingEntity e : targets) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_DURATION_TICKS, 0, false, false));
            state.affected.add(e.getUUID());
        }
    }

    /**
     * 结束心流状态：清除状态、移除 50 米内生物发光、通知客户端恢复技能图标，
     * 并启动 40 秒冷却（服务端权威记录 + S2C 冷却开始包驱动客户端 HUD 倒计时）。
     *
     * @param premature 是否提前结束（目标消失 / 手动断开）
     * @param manual    是否手动断开（心流期间再次按技能键）
     */
    private void endFlow(ServerPlayer player, String skillId, boolean premature, boolean manual) {
        FlowState state = flows.remove(player.getUUID());
        if (state != null) {
            removeGlow(player, state);
        }
        SkillsNetworking.sendFlowEnd(player, skillId);
        if (manual) {
            player.displayClientMessage(Component.literal("§7【位置黑入】已手动断开心流状态"), true);
        } else if (premature) {
            player.displayClientMessage(Component.literal("§7【位置黑入】目标消失，心流状态提前结束"), true);
        } else {
            player.displayClientMessage(Component.literal("§7【位置黑入】心流状态结束"), true);
        }
        // 冷却减缩：玩家主动关闭（manual）或距离过远断开/目标消失（premature 且非手动）下一次冷却缩短为 20 秒，
        // 心流自然到期（非手动关闭、非提前断开）保持原 40 秒冷却
        int cooldownTicks = (manual || (premature && !manual)) ? REDUCED_COOLDOWN_TICKS : COOLDOWN_TICKS;
        SkillsNetworking.sendCooldownStart(player, skillId, cooldownTicks);
        RxSkillsMod.LOGGER.info("[RxSkills] 位置黑入：{} 心流结束（提前={},手动={}），开始 {} 秒冷却",
                player.getName().getString(), premature, manual, cooldownTicks / 20);
    }

    /** 移除最后一次刷新批次中生物身上的发光效果（仅移除本技能施加过的目标）。 */
    private void removeGlow(ServerPlayer player, FlowState state) {
        if (state.affected.isEmpty()) {
            return;
        }
        ServerLevel world = (ServerLevel) player.level();
        for (UUID id : state.affected) {
            Entity e = world.getEntity(id);
            if (e instanceof LivingEntity le) {
                le.removeEffect(MobEffects.GLOWING);
            }
        }
    }

    /** 查找以玩家为中心 10 米内最近的生物（排除玩家自身与其他玩家）。 */
    private LivingEntity findNearest(ServerPlayer player) {
        ServerLevel world = (ServerLevel) player.level();
        List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class,
                new AABB(player.getX() - RANGE, player.getY() - RANGE, player.getZ() - RANGE,
                        player.getX() + RANGE, player.getY() + RANGE, player.getZ() + RANGE),
                e -> e != player && !(e instanceof ServerPlayer) && e.isAlive());
        LivingEntity nearest = null;
        double nearestDist = Double.MAX_VALUE;
        for (LivingEntity e : targets) {
            double d = player.distanceToSqr(e);
            if (d < nearestDist) {
                nearestDist = d;
                nearest = e;
            }
        }
        return nearest;
    }

    /** 玩家是否处于心流状态（激活拦截兜底）。 */
    public boolean isInFlow(UUID playerId) {
        return flows.containsKey(playerId);
    }

    /** 玩家退出时清理状态。 */
    public void remove(UUID playerId) {
        flows.remove(playerId);
    }
}
