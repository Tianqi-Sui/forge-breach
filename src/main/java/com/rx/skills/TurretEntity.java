package com.rx.skills;

import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animatable.instance.SingletonAnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * GeckoLib 动画实体「炮台」（v1.2.3 新增）。
 * <p>
 * 行为规则：
 * <ul>
 *   <li>血量 50 点（{@link #createAttributes()} 注册到 {@code Attributes.MAX_HEALTH}）；</li>
 *   <li>不动不攻击时循环播放 {@code gangcheck}（正常巡逻待机）；</li>
 *   <li>每 tick 检测 80 米（{@value #DETECT_RANGE} 格）内最近的<b>对玩家敌对</b>生物作为目标，
 *       命中后循环播放 {@code attack}，并每 5 tick（{@value #ATTACK_INTERVAL}）对目标造成
 *       15 点（{@value #ATTACK_DAMAGE}）伤害；无目标时回到待机；</li>
 *   <li>锁敌规则（v1.2.10）：不攻击其他炮台、不攻击基金会大类与「未知/未分配」模组角色玩家、
 *       不攻击未激怒的中立生物（僵尸猪灵/猪灵等 NeutralMob）与被动的友好生物；
 *       攻击非基金会（混沌分裂者/蛇之手/美国陆军/D级人员/scp）模组角色玩家、
 *       对玩家敌对的生物与原版敌对生物，详见 {@link #shouldAttack(LivingEntity)}；</li>
 *   <li>伤害施加（v1.2.10 修复）：攻击时若目标（玩家）处于无敌帧（20 tick）导致本次 15 点
 *       伤害被吞，清零其无敌帧后重试一次，保证每 {@value #ATTACK_INTERVAL} tick 稳定结算
 *       15 点伤害，不再被原版无敌帧机制抵消；</li>
 *   <li>死亡时播放 {@code die} 动画，动画播完（{@value #DIE_ANIM_TICKS} tick = 0.6 秒）后实体消失。</li>
 * </ul>
 * 攻击中标志通过 {@link SynchedEntityData} 同步给客户端，保证客户端渲染动画与服务端行为一致。
 */
public class TurretEntity extends PathfinderMob implements GeoEntity {
    /** 目标探测半径（格）：80 米 */
    public static final double DETECT_RANGE = 80.0D;

    /** 攻击间隔（tick）：每 5 tick 发射一次 */
    public static final int ATTACK_INTERVAL = 5;

    /** 单次伤害：15 点 */
    public static final float ATTACK_DAMAGE = 15.0F;

    /**
     * die 动画时长（tick）：与 Blockbench 里的 {@code die.model.new} 对齐（0.5 秒 = 10 tick），
     * 留 2 tick 余量 → 12 tick 后实体移除消失。
     */
    public static final int DIE_ANIM_TICKS = 12;

    /** 攻击中状态同步（客户端渲染 attack 动画用） */
    private static final EntityDataAccessor<Boolean> DATA_ATTACKING =
            SynchedEntityData.defineId(TurretEntity.class, EntityDataSerializers.BOOLEAN);

    /**
     * 目标无敌帧字段（v1.2.10 新增）。
     * <p>
     * 原版 {@link LivingEntity} 每次受伤后有 20 tick 无敌帧，而炮台每 5 tick 射击一次，
     * 连续射击中约 3/4 的伤害会被目标无敌帧吞掉，玩家几乎看不到掉血。
     * 攻击玩家时若 {@code hurt()} 因无敌帧返回 {@code false}，清零该字段后重试一次，
     * 保证每 5 tick 稳定结算 15 点伤害。
     * <p>
     * 字段名兼容两种环境：reobf 运行环境为 SRG 名 {@code f_19802_}，开发环境
     * （official 映射）为 {@code invulnerableTime}；找不到时返回 {@code null}，
     * 伤害逻辑自动退化为原版行为，不影响模组运行。
     */
    private static final Field LIVING_INVULNERABLE_TIME = findInvulnerableTimeField();

    private static Field findInvulnerableTimeField() {
        for (String name : new String[]{"f_19802_", "invulnerableTime"}) {
            try {
                Field f = LivingEntity.class.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (ReflectiveOperationException ignored) {
                // 尝试下一个字段名
            }
        }
        return null;
    }

    private final AnimatableInstanceCache cache = new SingletonAnimatableInstanceCache(this);

    /** 当前目标（仅服务端权威结算；客户端不参与） */
    private LivingEntity target;

    /** 攻击冷却：剩余 tick 数 */
    private int attackCooldown;

    public TurretEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired(); // 不自然消失
    }

    /** 实体属性：50 血量、不移动、免疫击退。 */
    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ATTACKING, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        // 死亡后不再结算行为（移除时机由 tickDeath 控制）
        if (this.isDeadOrDying()) {
            return;
        }

        // 80 米球体内寻找最近的可攻击目标
        // 规则（v1.2.10）：攻击非基金会模组角色玩家、对玩家敌对的生物、原版敌对生物；
        // 排除友方炮台、基金会与未分配角色玩家、未激怒的中立生物（僵尸猪灵/猪灵等）与被动生物
        this.target = null;
        AABB box = this.getBoundingBox().inflate(DETECT_RANGE);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> this.shouldAttack(e) && e.distanceToSqr(this) <= DETECT_RANGE * DETECT_RANGE);
        if (!candidates.isEmpty()) {
            this.target = candidates.stream()
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(this)))
                    .orElse(null);
        }

        if (this.target != null) {
            if (this.attackCooldown <= 0) {
                // v1.2.10 修复：玩家 20 tick 无敌帧会吞掉炮台每 5 tick 的连续射击，
                // 导致炮台看似打不出伤害。若 hurt() 因无敌帧失败且目标是玩家，
                // 清零目标无敌帧后重试一次，保证每次射击稳定结算 15 点伤害。
                if (!this.target.hurt(this.damageSources().mobAttack(this), ATTACK_DAMAGE)
                        && this.target instanceof Player
                        && LIVING_INVULNERABLE_TIME != null) {
                    try {
                        LIVING_INVULNERABLE_TIME.setInt(this.target, 0);
                        this.target.hurt(this.damageSources().mobAttack(this), ATTACK_DAMAGE);
                    } catch (IllegalAccessException ignored) {
                        // 反射失败时保持原版行为，不影响模组运行
                    }
                }
                this.attackCooldown = ATTACK_INTERVAL;
                if (!this.target.isAlive()) {
                    this.target = null;
                }
            } else {
                this.attackCooldown--;
            }
        } else {
            this.attackCooldown = 0;
        }

        // 同步攻击中状态给客户端（驱动 attack 动画）
        boolean attacking = this.target != null;
        if (this.entityData.get(DATA_ATTACKING) != attacking) {
            this.entityData.set(DATA_ATTACKING, attacking);
        }
    }

    /**
     * 锁敌判定（v1.2.10）：保留 v1.2.6 全部规则，按模组角色体系判定玩家敌我。
     * <ul>
     *   <li>玩家：角色属于「基金会」大类（MTF 士兵…九尾狐 指挥官等）不攻击；
     *       角色属于「未知」大类（「未分配」/ 无角色记录）不攻击；
     *       角色属于非基金会大类（混沌分裂者/蛇之手/美国陆军/D级人员/scp）视为攻击目标；</li>
     *   <li>友方炮台（TurretEntity）永不攻击；</li>
     *   <li>中立可激怒生物（僵尸猪灵/猪灵/末影人/狼/铁傀儡/蜜蜂等 NeutralMob）：
     *       仅当处于激怒状态且激怒目标为玩家时视为敌对，未激怒不攻击；</li>
     *   <li>正以玩家为目标（正在攻击/追踪玩家）的任意生物视为敌对；</li>
     *   <li>其余仅攻击原版敌对生物（Monster），被动/友好生物（动物、村民等）不攻击。</li>
     * </ul>
     */
    private boolean shouldAttack(LivingEntity e) {
        if (e == this || !e.isAlive()) {
            return false;
        }
        // 不攻击其他炮台
        if (e instanceof TurretEntity) {
            return false;
        }
        // 玩家：按模组角色判定（v1.2.10）——「基金会」大类与「未知」（未分配/无角色记录）
        // 视为友方不攻击；其余已知非基金会角色（混沌分裂者/蛇之手/美国陆军/D级人员/scp）攻击
        if (e instanceof Player player) {
            String role = PlayerRoleManager.getInstance().getRole(player.getUUID());
            String faction = RoleRegistry.getFactionOf(role);
            return faction != null
                    && !RoleRegistry.getRolesOfFaction("基金会").contains(role)
                    && !RoleRegistry.getRolesOfFaction("未知").contains(role);
        }
        // 正在攻击/追踪玩家 → 明确敌对
        if (e instanceof Mob mob && mob.getTarget() instanceof Player) {
            return true;
        }
        // 中立可激怒生物（NeutralMob）：仅当激怒目标为玩家时视为敌对，未激怒不攻击
        if (e instanceof NeutralMob neutral) {
            UUID angerTarget = neutral.getPersistentAngerTarget();
            return angerTarget != null && this.level().getPlayerByUUID(angerTarget) instanceof Player;
        }
        // 其余：仅原版敌对生物（Monster）可攻击，被动/友好生物不攻击
        return e instanceof Monster;
    }

    /**
     * 死亡计时：覆盖原版 20 tick 即移除的行为，改为等待 die 动画完整播放
     * （{@value #DIE_ANIM_TICKS} tick）后再移除消失。
     */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DIE_ANIM_TICKS) {
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    /**
     * 动画状态机：
     * <ul>
     *   <li>死亡中 -> {@code die}（播放一次，播完实体移除）；</li>
     *   <li>存在攻击目标 -> {@code attack}（循环）；</li>
     *   <li>否则 -> {@code gangcheck}（循环待机巡逻）。</li>
     * </ul>
     */
    private PlayState handleAnim(AnimationState<TurretEntity> state) {
        RawAnimation die = RawAnimation.begin().thenPlay("animation.turret.die");
        RawAnimation attack = RawAnimation.begin().thenLoop("animation.turret.attack");
        RawAnimation idle = RawAnimation.begin().thenLoop("animation.turret.gangcheck");

        if (this.isDeadOrDying()) {
            if (!state.isCurrentAnimation(die)) {
                state.getController().setAnimation(die);
            }
        } else if (this.entityData.get(DATA_ATTACKING)) {
            if (!state.isCurrentAnimation(attack)) {
                state.getController().setAnimation(attack);
            }
        } else {
            if (!state.isCurrentAnimation(idle)) {
                state.getController().setAnimation(idle);
            }
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "turret_controller", 0, this::handleAnim));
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
