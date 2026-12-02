package com.rx.skills;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * 黑洞手雷服务端状态机。
 * <p>
 * 投掷：以原版 {@link ItemEntity}（重生锚方块掉落物外观）作为投掷物载体，
 * 服务端赋予初速度后由掉落物自带重力与阻力形成**类似三叉戟的抛物线**。
 * <p>
 * 落点：手雷落地（或 8 秒超时）后在落点生成真实黑色完整圆球实体
 * （{@link BlackHoleEntity}，客户端由 BlackHoleEntityRenderer 球体网格渲染）：
 * <ul>
 *   <li>球体半径从落地时的 1 格线性增长到 5 格，8 秒后自动消失；</li>
 *   <li>生物判定与视觉球体同步从小到大：实体每 tick 以球体球心、当前半径 r 结算区域内
 *       所有 LivingEntity（含玩家、无视不死图腾）直接 kill()——生物进入即死；</li>
 *   <li>投掷后仍进入 50 秒冷却（服务端权威，走统一冷却/网络通道）。</li>
 * </ul>
 */
public final class BlackHoleGrenadeManager {
    private static final BlackHoleGrenadeManager INSTANCE = new BlackHoleGrenadeManager();

    /** 手雷最大飞行时长（刻），8 秒后强制引爆（防止卡在不落地区域） */
    private static final int MAX_FLY_TICKS = 20 * 8;

    /** 投掷初速度倍率（模拟三叉戟投掷轨迹，ItemEntity 自带重力/阻力形成抛物线） */
    private static final double THROW_SPEED = 1.8D;

    /** 手雷实体 UUID -> 投掷者 UUID */
    private final Map<UUID, ItemEntity> grenades = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> grenadeOwners = new ConcurrentHashMap<>();

    private BlackHoleGrenadeManager() {
    }

    public static BlackHoleGrenadeManager getInstance() {
        return INSTANCE;
    }

    /**
     * 投掷一颗黑洞手雷：以重生锚掉落物（ItemEntity + Respawn Anchor）为载体，
     * 从玩家眼睛位置沿视线方向赋予初速度（含少量上抛），
     * 之后由 ItemEntity 自带重力与阻力形成类似三叉戟的抛物线。
     *
     * @param player 投掷手雷的玩家（激活技能）
     */
    public void launch(ServerPlayer player) {
        ServerLevel world = (ServerLevel) player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);

        ItemEntity grenade = new ItemEntity(world, eye.x, eye.y, eye.z,
                new ItemStack(Items.RESPAWN_ANCHOR));
        // 防止被玩家拾取/回收：无限拾取延迟，保持方块掉落物外观
        grenade.setPickUpDelay(32767);
        // 初速度 = 视线方向 * 倍率 + 少量上抛，之后由重力/阻力自然形成抛物线
        grenade.setDeltaMovement(look.x * THROW_SPEED, look.y * THROW_SPEED + 0.15D, look.z * THROW_SPEED);

        grenades.put(grenade.getUUID(), grenade);
        grenadeOwners.put(grenade.getUUID(), player.getUUID());
        world.addFreshEntity(grenade);

        player.displayClientMessage(Component.literal("§5【黑洞手雷】已投掷！落点将形成持续 8 秒、由小到大的黑色球体黑洞"), true);
    }

    /** 服务端每 tick 驱动：手雷落地/超时 -> 生成黑洞实体（半径增长/秒杀由实体自行处理）。 */
    public void tick(MinecraftServer server) {
        tickGrenades();
    }

    /** 手雷飞行：落地或超时则生成黑洞并清理手雷记录。 */
    private void tickGrenades() {
        if (grenades.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ItemEntity>> it = grenades.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ItemEntity> entry = it.next();
            UUID entityId = entry.getKey();
            ItemEntity grenade = entry.getValue();

            if (grenade.isRemoved()) {
                it.remove();
                grenadeOwners.remove(entityId);
                continue;
            }
            if (grenade.onGround() || grenade.tickCount >= MAX_FLY_TICKS) {
                UUID ownerId = grenadeOwners.remove(entityId);
                createHole(grenade, ownerId);
                it.remove();
            }
        }
    }

    /** 手雷落地/超时后生成黑洞实体：移除手雷实体，在落点生成 {@link BlackHoleEntity}。 */
    private void createHole(ItemEntity grenade, UUID ownerId) {
        ServerLevel world = (ServerLevel) grenade.level();
        Vec3 pos = grenade.position();
        grenade.discard();

        // 生成黑色完整圆球实体：半径 1 -> 5 格线性增长、判定同步、8 秒后自动消失
        BlackHoleEntity hole = new BlackHoleEntity(RxSkillsMod.BLACK_HOLE_ENTITY.get(), world);
        hole.setPos(pos.x, pos.y, pos.z);
        world.addFreshEntity(hole);
        // 可观测性：记录黑洞实体生成链路（落点/世界），便于确认 spawn 是否成功
        RxSkillsMod.LOGGER.info("[BlackHole] 手雷引爆生成黑洞实体: pos={}, world={}, typeId={}",
                pos, world.dimension().location(), EntityType.getKey(RxSkillsMod.BLACK_HOLE_ENTITY.get()));

        world.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2F, 0.6F);
        ServerPlayer owner = world.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            owner.displayClientMessage(Component.literal("§5【黑洞手雷】已引爆：黑色球体黑洞形成，8 秒内由 1 格扩张至 5 格，区域内生物进入即湮灭！"), true);
        }
    }
}
