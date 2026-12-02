package com.rx.skills;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * SCP-173 技能服务端状态机（可开关被动）。
 * <p>
 * 技能键（槽2）点击为开关切换：未开启 -> 开启被动并提示（施法者获得速度 III）；已开启 -> 关闭被动并提示。
 * 开启后每 tick 检测以玩家为中心 50 米内最近活体目标（LivingEntity，含其它玩家与生物，排除施法者自己）；
 * 范围内有目标：清除施法者速度 III，改为对施法者自身施加缓慢效果（缓慢 V + 跳跃减弱，表示凝视锁定目标时自身凝滞），
 * 目标生物不受任何效果影响；范围内无目标：恢复施法者速度 III，清除自身缓慢；
 * 持续到瞬移秒杀/目标死亡/被动关闭；目标被锁定满 2.4 秒（48 tick）后进入"可瞬移"状态，此时鼠标右键
 * （Scp173BlinkPacket -> onBlinkAction）可瞬移到该目标并 kill() 秒杀，随后自动锁定范围内下一个最近目标继续循环；
 * 目标死亡/消失则解除缓慢效果并重新寻找。
 * 创造模式飞行玩家免疫：免疫玩家开启被动无效并提示。
 * 锁定目标成功/失败/关闭时会下发 S2C 图标状态包（{@link SkillsNetworking#sendScp173State}），
 * 驱动客户端 HUD：激活态切换新图标 + 30% 灰色图层 + 图标从上到下渐显（2.4 秒完整显示，届时可瞬移）、右上角提示改为 mR；
 * 关闭/无目标时恢复原图标。
 */
public final class Scp173Manager {
    private static final Scp173Manager INSTANCE = new Scp173Manager();

    /** 缓慢满 2.4 秒（48 tick）后可右键瞬移 */
    private static final int STUN_TICKS = 48;
    /** 感知/锁定半径（方块），50 米 */
    private static final double RANGE = 50.0D;
    /** 无目标重找与提示冷却（tick），5 秒一次避免刷屏 */
    private static final int NO_TARGET_PROMPT_INTERVAL = 100;
    /** 目标缓慢效果持续时间（tick），每 tick 刷新维持 */
    private static final int SLOW_DURATION = 100;
    /** 目标缓慢等级（amplifier=4 为缓慢 V，移动速度大幅降低但可缓慢移动） */
    private static final int SLOW_AMPLIFIER = 4;
    /** 施法者激活被动获得的速度等级（amplifier=2 为速度 III） */
    private static final int SPEED_AMPLIFIER = 2;

    /** 目标类型：无 */
    private static final int TARGET_NONE = 0;
    /** 目标类型：玩家 */
    private static final int TARGET_PLAYER = 1;
    /** 目标类型：普通生物 */
    private static final int TARGET_ENTITY = 2;

    /** 单个玩家的 SCP-173 被动状态 */
    private static final class State {
        /** 被动是否开启 */
        boolean active;
        /** 当前锁定目标类型 */
        int targetType = TARGET_NONE;
        /** 目标为玩家时记录其 UUID */
        UUID targetPlayerUuid;
        /** 目标为普通生物时记录实体 id */
        int targetEntityId;
        /** 目标为普通生物时记录其所在世界 */
        ServerLevel targetWorld;
        /** 目标锁定坐标（锁定时记录） */
        Vec3 lockPos;
        /** 目标已被缓慢的 tick 数 */
        int stunTicks;
        /** 目标缓慢满 2.4 秒，可右键瞬移 */
        boolean blinkReady;
        /** 无目标重找/提示冷却 */
        int noTargetPromptCooldown;
    }

    /** player UUID -> SCP-173 被动状态 */
    private final Map<UUID, State> states = new ConcurrentHashMap<>();

    private Scp173Manager() {
    }

    public static Scp173Manager getInstance() {
        return INSTANCE;
    }

    /**
     * 技能键触发（服务端）：开关切换。
     * 未开启 -> 开启被动并提示（施法者获得速度 III）；已开启 -> 关闭被动、清除施法者自身速度/缓慢效果并提示。
     * 创造模式飞行免疫玩家：开启被动无效并提示。
     */
    public void onSkillKey(ServerPlayer player) {
        if (isImmune(player)) {
            clearState(player);
            player.displayClientMessage(Component.literal("§7【SCP-173】创造飞行模式下免疫，被动无法开启"), true);
            return;
        }
        State state = states.get(player.getUUID());
        if (state != null && state.active) {
            clearState(player);
            player.displayClientMessage(Component.literal("§c【SCP-173】被动已关闭，自身效果已清除"), true);
            return;
        }
        State newState = new State();
        newState.active = true;
        states.put(player.getUUID(), newState);
        player.displayClientMessage(Component.literal("§a【SCP-173】被动已开启，开始凝视 50 米内最近目标"), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_STARE, SoundSource.PLAYERS, 1.0F, 1.0F);
        // 激活被动：施法者获得速度 III
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SLOW_DURATION, SPEED_AMPLIFIER, false, false));
        findNextTarget(player, newState);
    }

    /**
     * 鼠标右键触发（客户端直发 blink 包）：目标锁定满 2.4 秒后可瞬移并 kill() 秒杀，
     * 随后自动锁定范围内下一个最近目标继续循环；目标死亡/消失则重新寻找。
     */
    public void onBlinkAction(ServerPlayer player) {
        State state = states.get(player.getUUID());
        if (state == null || !state.active) {
            return;
        }
        LivingEntity target = resolveTarget(player.server, state);
        if (target == null || !target.isAlive()) {
            state.blinkReady = false;
            state.stunTicks = 0;
            findNextTarget(player, state);
            return;
        }
        if (!state.blinkReady) {
            player.displayClientMessage(Component.literal("§c【SCP-173】目标凝视未满 2.4 秒，暂不可瞬移"), true);
            return;
        }
        player.teleportTo(target.getX(), target.getY(), target.getZ());
        target.kill();
        // 瞬移击杀后自动落回地面：向下扫描首个实心方块并落到其上方一格，避免击杀空中目标后玩家悬空/被定住
        landPlayer(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.literal("§d【SCP-173】眨眼瞬移！已秒杀 " + target.getName().getString()), true);
        // 秒杀目标后清除施法者自身缓慢（目标本身不受效果影响），随后自动锁定范围内下一个最近目标继续循环
        removeSelfSlowEffect(player);
        state.blinkReady = false;
        state.stunTicks = 0;
        findNextTarget(player, state);
    }

    /** 服务端每 tick 驱动被动状态机：搜寻/缓慢目标、累计时长并在满 2.4 秒时提示可瞬移。 */
    public void tick(MinecraftServer server) {
        if (states.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, State> entry : states.entrySet()) {
            UUID uuid = entry.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive()) {
                states.remove(uuid);
                continue;
            }
            State state = entry.getValue();
            if (!state.active) {
                continue;
            }
            if (isImmune(player)) {
                clearState(player);
                player.displayClientMessage(Component.literal("§7【SCP-173】创造飞行模式下免疫，被动已关闭"), true);
                continue;
            }
            LivingEntity target = resolveTarget(server, state);
            if (target == null || !target.isAlive()) {
                // 无目标：恢复施法者速度 III 并清除自身缓慢（目标不受效果影响），同步客户端图标恢复原状（低频重找与提示，避免刷屏）
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SLOW_DURATION, SPEED_AMPLIFIER, false, false));
                removeSelfSlowEffect(player);
                SkillsNetworking.sendScp173State(player, false);
                state.blinkReady = false;
                state.stunTicks = 0;
                state.noTargetPromptCooldown--;
                if (state.noTargetPromptCooldown <= 0) {
                    state.noTargetPromptCooldown = NO_TARGET_PROMPT_INTERVAL;
                    findNextTarget(player, state);
                }
                continue;
            }
            // 范围内有目标：清除施法者速度 III，改为对施法者自身施加缓慢效果（每 tick 刷新维持；目标生物不受任何效果）
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            applySelfSlowEffect(player);
            state.stunTicks++;
            if (state.stunTicks >= STUN_TICKS && !state.blinkReady) {
                state.blinkReady = true;
                player.displayClientMessage(Component.literal("§e【SCP-173】目标 " + target.getName().getString()
                        + " 已凝视 2.4 秒，可右键瞬移秒杀！"), true);
            }
        }
    }

    /** 寻找 50 米内最近活体目标并锁定；无目标时保持开启等待并提示。 */
    private void findNextTarget(ServerPlayer player, State state) {
        // 更换目标前先清除施法者自身缓慢效果
        removeSelfSlowEffect(player);
        LivingEntity nearest = findNearestTarget(player);
        if (nearest == null) {
            state.targetType = TARGET_NONE;
            state.targetPlayerUuid = null;
            state.targetEntityId = 0;
            state.targetWorld = null;
            state.lockPos = null;
            state.stunTicks = 0;
            state.blinkReady = false;
            // 范围内无目标：恢复施法者速度 III 并清除自身缓慢，同步客户端图标恢复原状
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SLOW_DURATION, SPEED_AMPLIFIER, false, false));
            removeSelfSlowEffect(player);
            SkillsNetworking.sendScp173State(player, false);
            player.displayClientMessage(Component.literal("§7【SCP-173】50 米内暂无目标，被动保持开启等待"), true);
            return;
        }
        if (nearest instanceof ServerPlayer targetPlayer) {
            state.targetType = TARGET_PLAYER;
            state.targetPlayerUuid = targetPlayer.getUUID();
            state.targetEntityId = 0;
            state.targetWorld = null;
        } else {
            ServerLevel world = nearest.level() instanceof ServerLevel sw ? sw : null;
            state.targetType = TARGET_ENTITY;
            state.targetPlayerUuid = null;
            state.targetEntityId = nearest.getId();
            state.targetWorld = world;
        }
        state.lockPos = nearest.position();
        state.stunTicks = 0;
        state.blinkReady = false;
        // 锁定目标成功：清除施法者速度 III，改为对施法者自身施加缓慢效果（目标生物不受任何效果），同步客户端图标切换为激活态（新图标 + 30% 灰色图层 + 从上到下渐显、右上角 mR）
        player.removeEffect(MobEffects.MOVEMENT_SPEED);
        applySelfSlowEffect(player);
        SkillsNetworking.sendScp173State(player, true);
        player.displayClientMessage(Component.literal("§c【SCP-173】已锁定目标 " + nearest.getName().getString()
                + "，凝视中（2.4 秒后可右键瞬移）"), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_STARE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** 扫描 50 米内最近活体目标（LivingEntity，含其它玩家与生物，排除施法者自己）。 */
    private LivingEntity findNearestTarget(ServerPlayer player) {
        ServerLevel world = (ServerLevel) player.level();
        List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class,
                new AABB(player.getX() - RANGE, player.getY() - RANGE, player.getZ() - RANGE,
                        player.getX() + RANGE, player.getY() + RANGE, player.getZ() + RANGE),
                e -> e != player && e.isAlive());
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

    /** 对施法者自身施加缓慢效果（SCP-173 凝视锁定目标时自身凝滞：移动速度大幅降低 + 跳跃减弱），每 tick 刷新维持。 */
    private void applySelfSlowEffect(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_DURATION, SLOW_AMPLIFIER, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, SLOW_DURATION, 250, false, false));
    }

    /** 清除施法者自身缓慢效果（目标死亡/切换/关闭被动时调用）。 */
    private void removeSelfSlowEffect(ServerPlayer player) {
        if (player == null) {
            return;
        }
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.JUMP);
    }

    /**
     * 瞬移击杀后让玩家落回地面：从当前 Y 向下扫描首个实心方块，将玩家放到其上方一格并重置坠落距离。
     * 解决瞬移击杀空中目标后玩家悬在空中无法正常下落、被“定住”的问题。
     */
    private void landPlayer(ServerPlayer player) {
        ServerLevel world = (ServerLevel) player.level();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = (int) Math.floor(player.getY()); dy > world.getMinBuildHeight(); dy--) {
            cursor.set(player.getX(), dy, player.getZ());
            BlockState bs = world.getBlockState(cursor);
            if (!bs.isAir() && bs.isSolid()) {
                player.teleportTo(player.getX(), dy + 1.0D, player.getZ());
                player.fallDistance = 0.0F;
                break;
            }
        }
    }

    /** 解析当前锁定目标（玩家按 UUID 查；生物按实体 id + 世界查）。 */
    private LivingEntity resolveTarget(MinecraftServer server, State state) {
        if (state.targetType == TARGET_PLAYER) {
            if (state.targetPlayerUuid == null) {
                return null;
            }
            return server.getPlayerList().getPlayer(state.targetPlayerUuid);
        }
        if (state.targetType == TARGET_ENTITY) {
            if (state.targetWorld == null) {
                return null;
            }
            Entity entity = state.targetWorld.getEntity(state.targetEntityId);
            return entity instanceof LivingEntity living ? living : null;
        }
        return null;
    }

    /** 创造模式飞行玩家免疫判定。 */
    private boolean isImmune(ServerPlayer player) {
        return player.getAbilities().instabuild && player.getAbilities().flying;
    }

    /** 关闭被动并清除状态（移除施法者自身速度 III 与缓慢效果、同步客户端图标恢复原状）。 */
    private void clearState(ServerPlayer player) {
        states.remove(player.getUUID());
        // 关闭被动：清除施法者自身速度 III 与缓慢效果，同步客户端图标恢复原状
        player.removeEffect(MobEffects.MOVEMENT_SPEED);
        removeSelfSlowEffect(player);
        SkillsNetworking.sendScp173State(player, false);
    }

    /** 玩家退出时清理状态。 */
    public void remove(UUID playerId) {
        states.remove(playerId);
    }
}
