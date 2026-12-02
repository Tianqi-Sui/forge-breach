package com.rx.skills;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 哨戒炮台技能服务端状态机（v1.2.7 新增，10 号技能槽）。
 * <p>
 * 激活规则（服务端权威）：
 * <ul>
 *   <li>次数上限 {@link #MAX_CHARGES}（1），点击技能后在玩家原地（脚下位置）放置炮台实体
 *       （复用 {@link TurretEntity}，注册名 neoncmrx:turret）并减一次次数；</li>
 *   <li>0 次禁用：拒绝激活且不进入冷却（HUD 角标 0 次 + 灰色 15% 透明覆盖层，客户端按键拦截
 *       + 服务端权威校验双保险），直到次数恢复大于 0；</li>
 *   <li>拾取机制：拥有此技能且技能次数为 0 的玩家右键炮台实体 → 炮台消失（移除实体）→ 技能次数 +1
 *       （恢复为满次 1），由 {@code RxSkillsMod.onEntityInteract}（PlayerInteractEvent.EntityInteractSpecific）
 *       在服务端调用 {@link #tryPickup(ServerPlayer, TurretEntity)}。</li>
 * </ul>
 * 次数状态由服务端权威管理，通过 S2C {@code SentryChargesPacket} 同步客户端角标。
 */
public final class SentryTurretManager {
    private static final SentryTurretManager INSTANCE = new SentryTurretManager();

    /** 最大使用次数（初始 1 次，放置炮台才减次） */
    public static final int MAX_CHARGES = 1;

    /** 激活结果码：技能生效（放置炮台+减次） */
    public static final int RESULT_OK = 0;
    /** 激活结果码：0 次禁用，拒绝且不进入冷却 */
    public static final int RESULT_NO_CHARGE = 1;

    /** 玩家 UUID -> 剩余次数 */
    private final Map<UUID, Integer> charges = new ConcurrentHashMap<>();

    private SentryTurretManager() {
    }

    public static SentryTurretManager getInstance() {
        return INSTANCE;
    }

    /** 当前剩余次数（未记录视为满次 {@link #MAX_CHARGES}）。 */
    public int getCharges(UUID uuid) {
        return charges.getOrDefault(uuid, MAX_CHARGES);
    }

    /** 重置为满次（重新添加哨戒炮台技能时调用，客户端同步为 1）。 */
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
     * 2) 次数 > 0 -> 玩家原地（脚下位置）放置炮台实体、减一次次数（{@link #RESULT_OK}）。
     *
     * @return 结果码，调用方（SkillsNetworking.activateSkill）据此决定次数同步
     */
    public int onSkillKey(ServerPlayer player) {
        UUID uuid = player.getUUID();
        int cur = getCharges(uuid);
        if (cur <= 0) {
            player.displayClientMessage(Component.literal("§c【哨戒炮台】炮台次数已用完（0/" + MAX_CHARGES + "），无法使用"), true);
            return RESULT_NO_CHARGE;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return RESULT_NO_CHARGE;
        }
        TurretEntity turret = RxSkillsMod.TURRET_ENTITY.get().create(level);
        if (turret == null) {
            return RESULT_NO_CHARGE;
        }
        // 玩家原地（脚下位置）放置：以玩家脚底坐标为炮台位置
        Vec3 pos = player.position();
        turret.setPos(pos.x, pos.y, pos.z);
        turret.setYRot(player.getYRot());
        level.addFreshEntity(turret);
        // ===== 技能生效：减一次次数 =====
        int remain = cur - 1;
        charges.put(uuid, remain);
        player.displayClientMessage(Component.literal("§a【哨戒炮台】已放置炮台，剩余次数 " + remain + "/" + MAX_CHARGES), true);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 放置哨戒炮台，剩余次数 {}", player.getName().getString(), remain);
        return RESULT_OK;
    }

    /**
     * 拾取炮台（服务端交互事件调用）：
     * 仅当玩家拥有哨戒炮台技能且技能次数为 0 时允许拾取：
     * 炮台消失（移除实体）→ 技能次数 +1（恢复为满次 1）。
     *
     * @return true=拾取成功（调用方应取消该次交互并同步次数）；false=条件不满足（放行原交互）
     */
    public boolean tryPickup(ServerPlayer player, TurretEntity turret) {
        UUID uuid = player.getUUID();
        // 必须拥有哨戒炮台技能
        if (!PlayerSkillManager.getInstance().getSkillIds(uuid).contains(SentryTurretSkill.SKILL_ID)) {
            return false;
        }
        // 次数必须为 0 才能拾取（有次数时可直接再放，无需回收）
        if (getCharges(uuid) > 0) {
            return false;
        }
        turret.remove(Entity.RemovalReason.DISCARDED);
        charges.put(uuid, MAX_CHARGES);
        player.displayClientMessage(Component.literal("§a【哨戒炮台】已拾取炮台，次数恢复 " + MAX_CHARGES + "/" + MAX_CHARGES), true);
        // 同步客户端次数角标（恢复为 1）
        SkillsNetworking.sendSentryCharges(player, MAX_CHARGES);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 拾取哨戒炮台，次数恢复为 {}", player.getName().getString(), MAX_CHARGES);
        return true;
    }
}
