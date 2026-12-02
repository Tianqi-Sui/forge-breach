package com.rx.skills;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 肘击技能服务端状态机。
 * <p>
 * 激活后对玩家视线方向（准星）5 米内做射线检测（命中实体含玩家与生物）：
 * 命中后记录双方锁定坐标，施法者与目标**双方**真正完全无法移动 1.8 秒（36 tick，
 * {@link StunUtil} 每 tick 锁回原位，锁位置而非缓慢 buff），1.8 秒到期后目标被服务端权威
 * 直接击杀（kill() 死亡结算，无视距离变化）、双方解除锁定；目标消失则解除。
 * 冷却 45 秒由统一激活/冷却通道下发（{@link ElbowStrikeSkill#COOLDOWN_TICKS}）。
 */
public final class ElbowStrikeManager {
    private static final ElbowStrikeManager INSTANCE = new ElbowStrikeManager();

    /** 射线检测距离（方块），近战肘击 5 米 */
    private static final double RANGE = 5.0D;
    /** 双方锁定时长（tick），1.8 秒 = 36 tick */
    private static final int STUN_TICKS = 36;

    /** 目标类型：玩家 */
    private static final int TARGET_PLAYER = 1;
    /** 目标类型：普通生物 */
    private static final int TARGET_ENTITY = 2;

    /** 单个施法者的肘击锁定/处决状态 */
    private static final class State {
        final int targetType;
        /** 目标为玩家时记录其 UUID */
        final UUID targetPlayerUuid;
        /** 目标为普通生物时记录实体 id */
        final int targetEntityId;
        /** 目标为普通生物时记录其所在世界 */
        final ServerLevel targetWorld;
        /** 施法者锁定坐标（锁定开始时记录） */
        final Vec3 casterLockPos;
        /** 目标锁定坐标（锁定开始时记录） */
        final Vec3 targetLockPos;
        int ticksLeft;

        State(int targetType, UUID targetPlayerUuid, int targetEntityId, ServerLevel targetWorld,
              int ticksLeft, Vec3 casterLockPos, Vec3 targetLockPos) {
            this.targetType = targetType;
            this.targetPlayerUuid = targetPlayerUuid;
            this.targetEntityId = targetEntityId;
            this.targetWorld = targetWorld;
            this.ticksLeft = ticksLeft;
            this.casterLockPos = casterLockPos;
            this.targetLockPos = targetLockPos;
        }
    }

    /** 施法者 UUID -> 肘击状态 */
    private final Map<UUID, State> states = new ConcurrentHashMap<>();

    private ElbowStrikeManager() {
    }

    public static ElbowStrikeManager getInstance() {
        return INSTANCE;
    }

    /**
     * 技能键触发（服务端）：对视线方向 5 米内射线检测目标（含玩家与生物），
     * 命中后记录双方锁定坐标并启动 1.8 秒处决计时。
     *
     * @return true 表示成功选中目标进入锁定；false 表示未命中目标或已有锁定结算中
     */
    public boolean onSkillKey(ServerPlayer player) {
        if (states.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.literal("§c【肘击】定身结算中，无法重复激活"), true);
            return false;
        }
        LivingEntity target = raycastTarget(player);
        if (target == null) {
            player.displayClientMessage(Component.literal("§c【肘击】准星未命中目标"), true);
            return false;
        }
        Vec3 casterLockPos = player.position();
        Vec3 targetLockPos = target.position();
        // 登记状态（目标为玩家记录 UUID；普通生物记录实体 id + 世界，避免引用失效）
        if (target instanceof ServerPlayer targetPlayer) {
            states.put(player.getUUID(), new State(TARGET_PLAYER, targetPlayer.getUUID(), 0, null,
                    STUN_TICKS, casterLockPos, targetLockPos));
        } else {
            ServerLevel world = target.level() instanceof ServerLevel sw ? sw : null;
            states.put(player.getUUID(), new State(TARGET_ENTITY, null, target.getId(), world,
                    STUN_TICKS, casterLockPos, targetLockPos));
        }
        player.displayClientMessage(Component.literal("§c【肘击】命中 " + target.getName().getString()
                + "！双方完全锁定 1.8 秒，即将处决"), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** 手写视线射线检测：从玩家眼睛位置沿视线方向，在 5 米内找最近的准星目标（LivingEntity，含玩家与生物）。 */
    private LivingEntity raycastTarget(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        ServerLevel world = (ServerLevel) player.level();
        List<Entity> candidates = world.getEntitiesOfClass(Entity.class,
                player.getBoundingBox().inflate(RANGE),
                e -> e instanceof LivingEntity && e != player && e.isAlive());
        LivingEntity nearest = null;
        double nearestScore = RANGE;
        for (Entity e : candidates) {
            Vec3 delta = e.getBoundingBox().getCenter().subtract(eye);
            double dist = delta.length();
            if (dist > RANGE) {
                continue;
            }
            Vec3 dir = delta.normalize();
            double dot = dir.dot(look);
            // 准星角度阈值：目标中心与视线夹角约 21.8 度以内（cos >= 0.928）
            if (dot < 0.928D) {
                continue;
            }
            // 目标中心到视线的垂直距离（近似命中判定，放宽至 1.5 格）
            Vec3 projection = look.scale(delta.dot(look));
            double perp = delta.subtract(projection).length();
            if (perp > 1.5D) {
                continue;
            }
            // 综合评分：距离优先、夹角越正越好
            double score = dist / dot;
            if (score < nearestScore) {
                nearestScore = score;
                nearest = (LivingEntity) e;
            }
        }
        return nearest;
    }

    /** 服务端每 tick 驱动锁定计时与处决结算。 */
    public void tick(MinecraftServer server) {
        if (states.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, State> entry : states.entrySet()) {
            UUID casterId = entry.getKey();
            ServerPlayer caster = server.getPlayerList().getPlayer(casterId);
            if (caster == null) {
                states.remove(casterId);
                continue;
            }
            State state = entry.getValue();
            LivingEntity target = resolveTarget(server, state);
            if (target == null || !target.isAlive()) {
                // 目标已消失/死亡：解除双方锁定（恢复双方移动速度），终止结算
                StunUtil.unlockEntity(caster);
                if (target != null) {
                    StunUtil.unlockEntity(target);
                }
                states.remove(casterId);
                caster.displayClientMessage(Component.literal("§c【肘击】目标已消失，定身解除"), true);
                continue;
            }
            // 锁定维持：每 tick 把双方锁回原位，真正完全无法移动
            StunUtil.lockEntity(caster, state.casterLockPos);
            StunUtil.lockEntity(target, state.targetLockPos);
            state.ticksLeft--;
            if (state.ticksLeft <= 0) {
                // 1.8 秒到期：目标直接死亡（服务端权威，无视距离变化），双方解除锁定
                String targetName = target.getName().getString();
                target.kill();
                StunUtil.unlockEntity(caster);
                StunUtil.unlockEntity(target);
                states.remove(casterId);
                caster.displayClientMessage(Component.literal("§d【肘击】目标 " + targetName + " 已被处决！"), true);
                caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                        SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
    }

    /** 解析当前目标（玩家目标按 UUID 查；生物目标按实体 id + 世界查）。 */
    private LivingEntity resolveTarget(MinecraftServer server, State state) {
        if (state.targetType == TARGET_PLAYER) {
            return server.getPlayerList().getPlayer(state.targetPlayerUuid);
        }
        if (state.targetWorld == null) {
            return null;
        }
        Entity entity = state.targetWorld.getEntity(state.targetEntityId);
        return entity instanceof LivingEntity living ? living : null;
    }

    /** 玩家退出时清理状态。 */
    public void remove(UUID playerId) {
        states.remove(playerId);
    }
}
