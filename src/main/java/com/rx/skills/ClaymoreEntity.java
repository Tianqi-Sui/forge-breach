package com.rx.skills;

import java.util.List;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animatable.instance.SingletonAnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * GeckoLib 动画实体「诡雷」（v1.3.1 新增）。
 * <p>
 * 行为规则：
 * <ul>
 *   <li>放置后原地不动（{@code setNoAi(true)} + 移动速度 0），不做任何主动行为；</li>
 *   <li>每 tick 检测 1 格（{@value #TRIGGER_RANGE} 格）范围内的触发目标：
 *       「除混沌分裂者阵营外的玩家」以及「生物」进入范围即触发（混沌分裂者阵营
 *       玩家豁免，参考 {@link PlayerRoleManager#getRole} + {@link RoleRegistry#getFactionOf}，
 *       与炮台锁敌阵营判断一致；诡雷彼此不连锁触发）；</li>
 *   <li>触发后立即播放 {@code guileimusic} 音效（sounds/guileimusic.ogg），
 *       {@value #FUSE_TICKS} tick（约 0.21 秒）后爆炸；</li>
 *   <li>爆炸伤害（v1.3.1 用户修正范围）：以诡雷为中心——距离 3 格内（含 3 格）的
 *       生物受到 {@value #DAMAGE_CLOSE} 点伤害；距离 3 格外、8 格内（{@literal >3 且 <=8}）的
 *       生物受到 {@value #DAMAGE_FAR} 点伤害；8 格外不受伤害。爆炸后诡雷消失。</li>
 * </ul>
 */
public class ClaymoreEntity extends PathfinderMob implements GeoEntity {
    /** 触发半径（格）：1 格 */
    public static final double TRIGGER_RANGE = 1.0D;

    /** 触发后到爆炸的延迟（tick）：0.21 秒 ≈ 4 tick */
    public static final int FUSE_TICKS = 4;

    /** 近距离（3 格内，含）爆炸伤害：50 点 */
    public static final float DAMAGE_CLOSE = 50.0F;

    /** 远距离（3 格外、8 格内，含 8 格）爆炸伤害：25 点 */
    public static final float DAMAGE_FAR = 25.0F;

    /** 近距离判定半径（含 3 格） */
    public static final double CLOSE_RADIUS = 3.0D;

    /** 远距离判定半径（含 8 格，8 格外无伤害） */
    public static final double FAR_RADIUS = 8.0D;

    /** 触发状态同步（客户端可据此展示触发表现，暂仅服务端使用） */
    private static final EntityDataAccessor<Boolean> DATA_TRIGGERED =
            SynchedEntityData.defineId(ClaymoreEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = new SingletonAnimatableInstanceCache(this);

    /** 引信剩余 tick；-1 表示未触发 */
    private int fuseLeft = -1;

    public ClaymoreEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired(); // 不自然消失
        this.setNoAi(true);            // 原地不动，无 AI
    }

    /** 实体属性：1 点血量、不移动、免疫击退。 */
    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_TRIGGERED, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (this.isDeadOrDying()) {
            return;
        }

        if (fuseLeft < 0) {
            // 未触发：检测 1 格范围内的触发目标（非混沌分裂者玩家或任意生物）
            AABB box = this.getBoundingBox().inflate(TRIGGER_RANGE);
            List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box,
                    e -> this.shouldTrigger(e) && e.distanceToSqr(this) <= TRIGGER_RANGE * TRIGGER_RANGE);
            if (!targets.isEmpty()) {
                fuseLeft = FUSE_TICKS;
                this.entityData.set(DATA_TRIGGERED, true);
                // 触发音效：广播给周围玩家（服务端权威）
                this.level().playSound(null, this.blockPosition(),
                        RxSkillsMod.GUILEI_MUSIC.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                RxSkillsMod.LOGGER.info("[RxSkills] 诡雷触发：位置 {}，{} tick 后爆炸", this.blockPosition(), FUSE_TICKS);
            }
            return;
        }

        // 引信倒数，倒计时结束爆炸
        fuseLeft--;
        if (fuseLeft <= 0) {
            explode();
        }
    }

    /**
     * 触发判定：
     * <ul>
     *   <li>混沌分裂者阵营玩家（士兵/扫描专员/恶魔/指挥官）不触发（阵营豁免）；</li>
     *   <li>其余玩家（基金会/蛇之手/美国陆军/D级人员/scp/未知等）触发；</li>
     *   <li>所有非玩家生物触发；</li>
     *   <li>其他诡雷不触发（避免连锁爆炸）。</li>
     * </ul>
     */
    private boolean shouldTrigger(LivingEntity e) {
        if (e == this || !e.isAlive()) {
            return false;
        }
        if (e instanceof ClaymoreEntity) {
            return false;
        }
        if (e instanceof Player player) {
            String role = PlayerRoleManager.getInstance().getRole(player.getUUID());
            String faction = RoleRegistry.getFactionOf(role);
            // v1.3.2 修复：除混沌分裂者阵营豁免外，追加「未知」阵营（未分配/无角色记录）豁免，
            // 与炮台 1.2.10 锁敌豁免逻辑一致——未知角色视为友方，不触发诡雷。
            return faction != null
                    && !RoleRegistry.getRolesOfFaction("混沌分裂者").contains(role)
                    && !RoleRegistry.getRolesOfFaction("未知").contains(role);
        }
        return true;
    }

    /** 爆炸：按距离造成 50/25 点伤害（陷阱不分敌我，3 格内含 3 格 50 点，3~8 格 25 点），随后实体消失。 */
    private void explode() {
        if (this.level().isClientSide) {
            return;
        }
        Vec3 pos = this.position();
        AABB box = new AABB(pos.x - FAR_RADIUS, pos.y - FAR_RADIUS, pos.z - FAR_RADIUS,
                pos.x + FAR_RADIUS, pos.y + FAR_RADIUS, pos.z + FAR_RADIUS);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive());
        for (LivingEntity e : targets) {
            if (e == this || e instanceof ClaymoreEntity) {
                continue;
            }
            double dist = e.distanceTo(this);
            if (dist <= CLOSE_RADIUS) {
                e.hurt(this.damageSources().explosion(this, null), DAMAGE_CLOSE);
            } else if (dist <= FAR_RADIUS) {
                e.hurt(this.damageSources().explosion(this, null), DAMAGE_FAR);
            }
        }
        // 爆炸后诡雷消失
        this.remove(Entity.RemovalReason.DISCARDED);
        RxSkillsMod.LOGGER.info("[RxSkills] 诡雷爆炸：位置 {}，已消失", this.blockPosition());
    }

    /** 模型无动画，保持默认姿势即可。 */
    private PlayState handleAnim(AnimationState<ClaymoreEntity> state) {
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "claymore_controller", 0, this::handleAnim));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public double getTick(Object o) {
        return this.tickCount;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
