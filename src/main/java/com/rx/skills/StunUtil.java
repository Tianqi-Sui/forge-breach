package com.rx.skills;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 实体完全锁定（锁位置 + 移动速度归零）工具类。
 * <p>
 * 供各状态机每 tick 调用，将实体完全锁定在锁定坐标：
 * 清空速度（{@code setDeltaMovement(Vec3.ZERO)}）、标记位置脏（{@code hurtMarked=true}，
 * 强制同步客户端）并直接 {@code setPos} 回锁定坐标；同时把移动速度属性基值设为 0，
 * 使玩家/生物无法产生任何基于速度的水平移动（修复"仅 setPos 对玩家无效、仍可走动"的问题，
 * 因为玩家位置由客户端移动包驱动，服务端只 setPos 会被下一 tick 的移动包覆盖）。
 * <p>
 * 使用方需在锁定开始时记录实体的锁定坐标（{@code entity.position()}），
 * 并在状态机每 tick 调用本方法把实体锁回原位；状态结束时调用 {@link #unlockEntity(Entity)}
 * 恢复移动速度属性基值并解除锁定。
 */
public final class StunUtil {
    private StunUtil() {
    }

    /** 被锁定实体的原移动速度基值缓存（实体 UUID -> 原 baseValue），解除锁定时恢复。 */
    private static final Map<UUID, Double> SPEED_ORIGINALS = new ConcurrentHashMap<>();

    /**
     * 将实体完全锁定在指定坐标（每 tick 调用一次）。
     *
     * @param entity  被锁定的实体
     * @param lockPos 锁定坐标（锁定开始时记录的脚底位置）
     */
    public static void lockEntity(Entity entity, Vec3 lockPos) {
        if (entity == null || lockPos == null) {
            return;
        }
        entity.setDeltaMovement(Vec3.ZERO);
        entity.hurtMarked = true;
        entity.setPos(lockPos.x, lockPos.y, lockPos.z);
        // 移动速度属性基值置 0：对玩家同样生效（服务端权威移动速度），彻底禁止走动/疾跑
        if (entity instanceof LivingEntity living) {
            AttributeInstance speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                SPEED_ORIGINALS.putIfAbsent(entity.getUUID(), speed.getBaseValue());
                speed.setBaseValue(0.0D);
            }
        }
    }

    /**
     * 解除实体的完全锁定：恢复其移动速度属性基值。
     * 之后状态机停止每 tick 调用 {@link #lockEntity} 即可。
     */
    public static void unlockEntity(Entity entity) {
        if (entity == null) {
            return;
        }
        Double original = SPEED_ORIGINALS.remove(entity.getUUID());
        if (original == null) {
            return;
        }
        if (entity instanceof LivingEntity living) {
            AttributeInstance speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.setBaseValue(original);
            }
        }
    }
}
