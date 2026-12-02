package com.rx.skills;

import java.util.Comparator;
import java.util.Iterator;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 束缚服务端状态机。
 * <p>
 * 投掷：以原版 {@link ItemEntity}（蜘蛛网方块物品掉落物外观）作为投掷物载体，
 * 从**视角中间（准星中心稍前方）**沿视线方向赋予初速度，由 ItemEntity 自带
 * 重力与阻力形成**与黑洞手雷一致的抛物线**。
 * <p>
 * 命中：每 tick 以投掷物当前位置结算碰撞区域，**率先碰到**的生物
 * （非玩家生物，按距离投掷物最近排序取第一个）被附加缓慢 V 持续 10 秒，
 * 投掷物随即消失；未命中则落地（或 8 秒超时）后自动消失。
 * 投掷后进入 60 秒冷却（服务端权威，走统一冷却/网络通道），无缩减机制。
 */
public final class BindingManager {
    private static final BindingManager INSTANCE = new BindingManager();

    /** 投掷初速度倍率（与黑洞手雷一致，ItemEntity 自带重力/阻力形成抛物线） */
    private static final double THROW_SPEED = 1.8D;

    /** 投掷物最大飞行时长（刻），8 秒后强制消失（与黑洞手雷一致，防止卡在不落地区域） */
    private static final int MAX_FLY_TICKS = 20 * 8;

    /** 碰撞检测区域半宽（格），以投掷物位置为中心 */
    private static final double HIT_HALF = 0.7D;

    /** 缓慢效果：缓慢 V（amplifier 4），持续 10 秒 = 200 tick */
    private static final int SLOW_AMPLIFIER = 4;
    private static final int SLOW_DURATION_TICKS = 20 * 10;

    /** 投掷物实体 UUID -> 投掷者 UUID */
    private final Map<UUID, ItemEntity> webs = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> webOwners = new ConcurrentHashMap<>();

    private BindingManager() {
    }

    public static BindingManager getInstance() {
        return INSTANCE;
    }

    /**
     * 射出蜘蛛网：以蜘蛛网方块物品掉落物（ItemEntity + COBWEB）为载体，
     * 从**视角中间（准星中心稍前方）**沿玩家视线方向赋予初速度（含少量上抛），
     * 之后由 ItemEntity 自带重力与阻力形成与黑洞手雷一致的抛物线。
     * <p>
     * 注意：出生点不能直接用眼睛位置（该点在玩家自身碰撞盒内，ItemEntity
     * 生成瞬间会被物理推挤到头顶上方），必须沿视线方向前移一小段，
     * 使投掷物从屏幕中心出现。
     *
     * @param player 射出蜘蛛网的玩家（激活技能）
     */
    public void launch(ServerPlayer player) {
        ServerLevel world = (ServerLevel) player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);

        // 从视角中间（准星中心）射出：沿视线方向前移 0.6 格，脱离玩家自身碰撞盒
        Vec3 spawn = eye.add(look.x * 0.6D, look.y * 0.6D, look.z * 0.6D);

        ItemEntity web = new ItemEntity(world, spawn.x, spawn.y, spawn.z,
                new ItemStack(Items.COBWEB));
        // 防止被玩家拾取/回收，保持方块掉落物外观
        web.setPickUpDelay(32767);
        // 抛物线初速度 = 视线方向 * 倍率 + 少量上抛，之后由重力/阻力自然形成抛物线
        web.setDeltaMovement(look.x * THROW_SPEED, look.y * THROW_SPEED + 0.15D, look.z * THROW_SPEED);

        webs.put(web.getUUID(), web);
        webOwners.put(web.getUUID(), player.getUUID());
        world.addFreshEntity(web);

        player.displayClientMessage(Component.literal("§b【束缚】蜘蛛网已射出！命中生物将减速 10 秒，落地或未命中将消散"), true);
    }

    /** 服务端每 tick 驱动：投掷物飞行、命中检测与距离/超时销毁。 */
    public void tick(MinecraftServer server) {
        tickWebs();
    }

    private void tickWebs() {
        if (webs.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ItemEntity>> it = webs.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ItemEntity> entry = it.next();
            UUID entityId = entry.getKey();
            ItemEntity web = entry.getValue();

            if (web.isRemoved()) {
                it.remove();
                webOwners.remove(entityId);
                continue;
            }

            // 落地或超时：抛物线命中地面（onGround）即消散，8 秒超时兜底防卡在不落地区域
            if (web.onGround() || web.tickCount >= MAX_FLY_TICKS) {
                discardWeb(web, entityId, false, it);
                continue;
            }

            // 命中检测：率先碰到的生物（非玩家），按距离投掷物最近排序取第一个
            ServerLevel world = (ServerLevel) web.level();
            Vec3 pos = web.position();
            AABB box = new AABB(pos.x - HIT_HALF, pos.y - HIT_HALF, pos.z - HIT_HALF,
                    pos.x + HIT_HALF, pos.y + HIT_HALF, pos.z + HIT_HALF);
            List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !(e instanceof ServerPlayer));
            if (!targets.isEmpty()) {
                targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(pos)));
                LivingEntity first = targets.get(0);
                first.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        SLOW_DURATION_TICKS, SLOW_AMPLIFIER));
                discardWeb(web, entityId, true, it);
                RxSkillsMod.LOGGER.info("[Binding] 蜘蛛网命中生物 {} 并附加缓慢V(10秒): pos={}",
                        first.getName().getString(), pos);
            }
        }
    }

    /** 销毁投掷物并清理记录；命中时播放音效并提示投掷者。 */
    private void discardWeb(ItemEntity web, UUID entityId, boolean hit, Iterator<Map.Entry<UUID, ItemEntity>> it) {
        UUID ownerId = webOwners.remove(entityId);
        it.remove();

        Vec3 pos = web.position();
        ServerLevel world = (ServerLevel) web.level();
        web.discard();

        if (hit) {
            world.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
            ServerPlayer owner = world.getServer() != null
                    ? world.getServer().getPlayerList().getPlayer(ownerId) : null;
            if (owner != null) {
                owner.displayClientMessage(Component.literal("§b【束缚】蜘蛛网命中！目标减速 10 秒"), true);
            }
        }
    }
}
