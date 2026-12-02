package com.rx.skills;

import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 黑洞手雷落点黑洞实体。
 * <p>
 * 手雷落地后生成一个真实的自定义实体，由客户端 {@code BlackHoleEntityRenderer}
 * 渲染为**黑色完整不透明圆球**；球体半径随时间从 1 格逐渐增大至 5 格，8 秒后消失。
 * <p>
 * 生物判定与视觉球体**同步从小到大**：每 tick 以实体位置为球心、当前半径 r 结算
 * 球形区域（Box 从地面向上 r*2 覆盖整个球体）内所有 LivingEntity
 * （含玩家、无视不死图腾）直接 kill()——生物进入即死。
 * <ul>
 *   <li>半径曲线：{@code radius = MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * progress}，
 *       {@code progress = tickCount / HOLE_DURATION_TICKS}（1 格 -> 5 格，8 秒线性增长）；</li>
 *   <li>球体底部始终接触落点地面：视觉与判定球心在实体位置上方 {@code radius} 处；</li>
 *   <li>判定走 kill() 死亡结算，不经过 damage()，不死图腾不触发。</li>
 * </ul>
 */
public class BlackHoleEntity extends Entity {
    /** 黑洞起始半径（格）：落地瞬间的小半径 */
    public static final double MIN_RADIUS = 1.0D;

    /** 黑洞最终半径（格）：8 秒时达到的大半径 */
    public static final double MAX_RADIUS = 5.0D;

    /** 黑洞持续时长（刻），8 秒 = 8 * 20 tick */
    public static final int HOLE_DURATION_TICKS = 20 * 8;

    private static final EntityDimensions DIMENSIONS = EntityDimensions.scalable(0.01F, 0.01F);

    /** 是否是从存档（区块 NBT）里读出来的旧黑洞：是的话第一 tick 直接移除，避免读档后重新秒杀一片。 */
    private boolean loadedFromDisk = false;

    public BlackHoleEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setInvisible(true);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        // 只有从区块 NBT 读档时才会走到这里（新生成的黑洞不会读 NBT）
        this.loadedFromDisk = true;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    /**
     * 当前黑洞半径（格）：随实体年龄从 1 线性增长到 5（服务端与客户端一致，供判定与渲染共用）。
     */
    public double getCurrentRadius() {
        double progress = Math.min(1.0D, (double) this.tickCount / (double) HOLE_DURATION_TICKS);
        return MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * progress;
    }

    @Override
    public void tick() {
        super.tick();

        // 旧版本存档中可能残留过黑洞实体：读档后立即移除，不再重新结算 8 秒
        if (this.loadedFromDisk) {
            this.discard();
            return;
        }

        // 8 秒到期：黑洞消失（服务端与客户端一致）
        if (this.tickCount >= HOLE_DURATION_TICKS) {
            this.discard();
            return;
        }

        // 判定仅在服务端结算（权威），客户端只负责渲染
        if (this.level().isClientSide) {
            return;
        }

        // 与视觉球体完全一致的判定：球心 = 实体位置上方 radius 处（球体底部接触地面），半径 = 当前半径
        double r = getCurrentRadius();
        Vec3 center = position().add(0.0D, r, 0.0D);
        AABB box = new AABB(center.x - r, center.y - r, center.z - r,
                center.x + r, center.y + r, center.z + r);

        // 可观测性：黑洞生成初期记录一次判定现场（避免刷屏），击杀时记录命中数量，便于排查判定链路
        if (this.tickCount <= 3) {
            RxSkillsMod.LOGGER.info("[BlackHole] 黑洞实体判定运行: tick={}, pos={}, radius={}, center={}",
                    this.tickCount, position(), r, center);
        }

        // 进入球体即死：无视不死图腾（kill() 不经过 damage()）、包括玩家
        // 判定用“实体碰撞箱到球心的最近距离”，而不是实体中心点距离：
        // 球体底部与地面相切，玩家站在地面上时身体仍可能伸入球体；
        // 若只比较中心点距离，会出现“站在球内却不死、跳一下才死”的怪现象。
        List<LivingEntity> victims = level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && intersectsSphere(e.getBoundingBox(), center, r));
        if (!victims.isEmpty()) {
            RxSkillsMod.LOGGER.info("[BlackHole] 球形判定命中 {} 个生物并秒杀: tick={}, radius={}, center={}",
                    victims.size(), this.tickCount, r, center);
        }
        for (LivingEntity living : victims) {
            living.kill();
        }
    }

    /** 碰撞箱与球体是否相交（球心 center、半径 radius）：计算碰撞箱上离球心最近的点。 */
    private static boolean intersectsSphere(AABB entityBox, Vec3 center, double radius) {
        double dx = Math.max(0.0D, Math.max(entityBox.minX - center.x, center.x - entityBox.maxX));
        double dy = Math.max(0.0D, Math.max(entityBox.minY - center.y, center.y - entityBox.maxY));
        double dz = Math.max(0.0D, Math.max(entityBox.minZ - center.z, center.z - entityBox.maxZ));
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /**
     * 原版用“碰撞箱平均边长 × 64”估算可渲染距离，本实体碰撞箱只有 0.01，
     * 会导致渲染距离不足 1 格而被永久剔除（表现为黑洞伤害正常但模型完全不显示）。
     * 黑洞实际渲染体积很大，这里直接允许渲染，再由 {@link #getBoundingBoxForCulling()} 做视锥剔除。
     */
    @Override
    public boolean shouldRenderAtSqrDistance(double distSqr) {
        return true;
    }

    /**
     * 供视锥剔除使用的可见包围盒：覆盖当前半径的整个球体（原版默认返回 0.01 的碰撞箱，
     * 镜头稍微偏离球心就会把整个黑洞剔除掉）。
     */
    @Override
    public AABB getBoundingBoxForCulling() {
        double r = getCurrentRadius();
        return new AABB(getX() - r, getY(), getZ() - r,
                getX() + r, getY() + 2.0D * r, getZ() + r);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return DIMENSIONS;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /**
     * 黑洞是短生命周期的临时特效实体，不能写进存档：
     * 否则退出/重进世界时会把黑洞实体一起读回来，在落点重新持续 8 秒并秒杀周围生物。
     */
    public boolean shouldSave() {
        return false;
    }
}
