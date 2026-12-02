package com.rx.skills;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 武装技能服务端状态机（v1.2.1 新增，8 号技能槽）。
 * <p>
 * 激活规则（服务端权威）：
 * <ul>
 *   <li>次数上限 {@link #MAX_CHARGES}（6），技能必须生效才减一次；对空气/非玩家目标/混沌分裂者阵营目标使用只进入冷却不减次；</li>
 *   <li>0 次禁用：拒绝激活且不进入冷却（HUD 角标 0 次 + 灰色 15% 透明覆盖层，客户端按键拦截 + 服务端权威校验双保险）；</li>
 *   <li>命中玩家：角色直接改为「混沌分裂者 士兵」（已存在于 {@link RoleRegistry}），清除目标全部状态效果；</li>
 *   <li>目标为「D级人员」阵营时额外发放「混沌分裂者 士兵」角色绑定装备（RoleItemRegistry：AK74N + 全类型弹药箱 + 喷溅型瞬间治疗药水）；</li>
 *   <li>其它阵营目标仅改角色、不给任何物品；不能武装自己。</li>
 * </ul>
 * 冷却 3 秒（60 tick）由统一激活/冷却通道下发。
 */
public final class ArmedManager {
    private static final ArmedManager INSTANCE = new ArmedManager();

    /** 最大使用次数（初始 6 次，生效才减次） */
    public static final int MAX_CHARGES = 6;
    /** 冷却时长（tick），3 秒 = 60 tick */
    public static final int COOLDOWN_TICKS = 60;
    /** 射线检测距离（方块） */
    private static final double RANGE = 5.0D;

    /** 目标角色：混沌分裂者 士兵（已存在于 RoleRegistry 混沌分裂者阵营） */
    public static final String CHAOS_SOLDIER_ROLE = "混沌分裂者 士兵";
    /** 混沌分裂者阵营名（对同阵营目标仅冷却不减次） */
    private static final String CHAOS_FACTION = "混沌分裂者";
    /** D级人员阵营名（变身时额外发放士兵装备） */
    private static final String D_CLASS_FACTION = "D级人员";

    /** 激活结果码：技能生效（减次+变身） */
    public static final int RESULT_OK = 0;
    /** 激活结果码：未生效（空气/非玩家/混沌分裂者阵营），仅进入冷却不减次 */
    public static final int RESULT_COOLDOWN_ONLY = 1;
    /** 激活结果码：0 次禁用，拒绝且不进入冷却 */
    public static final int RESULT_NO_CHARGE = 2;

    /** 玩家 UUID -> 剩余次数 */
    private final Map<UUID, Integer> charges = new ConcurrentHashMap<>();

    private ArmedManager() {
    }

    public static ArmedManager getInstance() {
        return INSTANCE;
    }

    /** 当前剩余次数（未记录视为满次 {@link #MAX_CHARGES}）。 */
    public int getCharges(UUID uuid) {
        return charges.getOrDefault(uuid, MAX_CHARGES);
    }

    /** 重置为满次（重新添加武装技能时调用，客户端同步为 6）。 */
    public void resetCharges(UUID uuid) {
        charges.put(uuid, MAX_CHARGES);
    }

    /** 玩家退出时清理次数（下次登录/重新添加重新满次）。 */
    public void remove(UUID uuid) {
        charges.remove(uuid);
    }

    /**
     * 技能键触发（服务端）：
     * 1) 0 次 -> 拒绝且不进入冷却（{@link #RESULT_NO_CHARGE}）；
     * 2) 准星未命中玩家 / 不能武装自己 / 目标已是混沌分裂者阵营 -> 仅进入 3 秒冷却不减次（{@link #RESULT_COOLDOWN_ONLY}）；
     * 3) 命中玩家 -> 减一次次数、角色改为「混沌分裂者 士兵」、清除效果；目标为 D级人员时额外发放士兵绑定装备（{@link #RESULT_OK}）。
     *
     * @return 结果码，调用方（SkillsNetworking.activateSkill）据此决定冷却下发与次数同步
     */
    public int onSkillKey(ServerPlayer player) {
        UUID uuid = player.getUUID();
        int cur = getCharges(uuid);
        if (cur <= 0) {
            player.displayClientMessage(Component.literal("§c【武装】武装次数已用完（0/" + MAX_CHARGES + "），无法使用"), true);
            return RESULT_NO_CHARGE;
        }
        LivingEntity target = raycastTarget(player);
        if (!(target instanceof ServerPlayer tp)) {
            player.displayClientMessage(Component.literal("§c【武装】准星未命中玩家目标，仅进入冷却"), true);
            return RESULT_COOLDOWN_ONLY;
        }
        if (tp.getUUID().equals(uuid)) {
            player.displayClientMessage(Component.literal("§c【武装】不能武装自己，仅进入冷却"), true);
            return RESULT_COOLDOWN_ONLY;
        }
        String targetRole = PlayerRoleManager.getInstance().getRole(tp.getUUID());
        String targetFaction = RoleRegistry.getFactionOf(targetRole);
        if (CHAOS_FACTION.equals(targetFaction)) {
            player.displayClientMessage(Component.literal("§c【武装】目标已是混沌分裂者阵营，仅进入冷却"), true);
            return RESULT_COOLDOWN_ONLY;
        }
        // ===== 技能生效：减一次次数 =====
        int remain = cur - 1;
        charges.put(uuid, remain);
        // 角色直接改为混沌分裂者士兵（服务端权威），并清除目标全部状态效果（与角色切换语义一致）
        PlayerRoleManager.getInstance().setRole(tp.getUUID(), CHAOS_SOLDIER_ROLE);
        tp.removeAllEffects();
        RxSkillsMod.ensureRolePaper(tp);
        // 目标为 D级人员阵营：额外发放「混沌分裂者 士兵」角色绑定装备（AK74N + 全类型弹药箱 + 喷溅型瞬间治疗药水）
        if (D_CLASS_FACTION.equals(targetFaction)) {
            MinecraftServer server = player.server;
            for (String cmd : RoleItemRegistry.getCommandsOf(CHAOS_SOLDIER_ROLE)) {
                ServerCommandUtil.runForPlayer(server, tp, cmd);
            }
            tp.displayClientMessage(Component.literal("§a【武装】你已被武装为「" + CHAOS_SOLDIER_ROLE + "」，并获得士兵装备！"), true);
        } else {
            tp.displayClientMessage(Component.literal("§a【武装】你已被武装为「" + CHAOS_SOLDIER_ROLE + "」！"), true);
        }
        player.displayClientMessage(Component.literal("§a【武装】已武装 " + tp.getName().getString()
                + " 为「" + CHAOS_SOLDIER_ROLE + "」，剩余次数 " + remain + "/" + MAX_CHARGES), true);
        // 广播角色同步（全员看到目标角色变化）
        SkillsNetworking.broadcastRoleSync(player.server);
        return RESULT_OK;
    }

    /** 手写视线射线检测（复用肘击范式）：从玩家眼睛位置沿视线方向，在 5 米内找最近的准星目标（仅玩家，含其它玩家）。 */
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
}
