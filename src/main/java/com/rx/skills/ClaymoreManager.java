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
 * 诡雷技能服务端状态机（v1.3.1 新增，11 号技能槽）。
 * <p>
 * 激活规则（服务端权威）：
 * <ul>
 *   <li>次数上限 {@link #MAX_CHARGES}（3），点击技能后在玩家原地（脚下位置）放置诡雷实体
 *       （{@link ClaymoreEntity}，注册名 neoncmrx:claymore）并减一次次数；</li>
 *   <li>0 次禁用：拒绝激活且不进入冷却（HUD 角标 0 次 + 灰色 15% 透明覆盖层，客户端按键拦截
 *       + 服务端权威校验双保险），直到次数恢复大于 0；</li>
 *   <li>回收机制：拥有此技能且技能次数小于上限（3）的玩家右键诡雷实体 → 诡雷消失（移除实体）
 *       → 技能次数 +1（上限 3），由 {@code RxSkillsMod.onEntityInteract}
 *       （PlayerInteractEvent.EntityInteract）在服务端调用 {@link #tryPickup(ServerPlayer, ClaymoreEntity)}。</li>
 * </ul>
 * 次数状态由服务端权威管理，通过 S2C {@code ClaymoreChargesPacket} 同步客户端角标。
 */
public final class ClaymoreManager {
    private static final ClaymoreManager INSTANCE = new ClaymoreManager();

    /** 最大使用次数（初始 3 次，放置诡雷才减次） */
    public static final int MAX_CHARGES = 3;

    /** 激活结果码：技能生效（放置诡雷+减次） */
    public static final int RESULT_OK = 0;
    /** 激活结果码：0 次禁用，拒绝且不进入冷却 */
    public static final int RESULT_NO_CHARGE = 1;

    /** 玩家 UUID -> 剩余次数 */
    private final Map<UUID, Integer> charges = new ConcurrentHashMap<>();

    private ClaymoreManager() {
    }

    public static ClaymoreManager getInstance() {
        return INSTANCE;
    }

    /** 当前剩余次数（未记录视为满次 {@link #MAX_CHARGES}）。 */
    public int getCharges(UUID uuid) {
        return charges.getOrDefault(uuid, MAX_CHARGES);
    }

    /** 重置为满次（重新添加诡雷技能时调用，客户端同步为 3）。 */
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
     * 2) 次数 > 0 -> 玩家原地（脚下位置）放置诡雷实体、减一次次数（{@link #RESULT_OK}）。
     *
     * @return 结果码，调用方（SkillsNetworking.activateSkill）据此决定次数同步
     */
    public int onSkillKey(ServerPlayer player) {
        UUID uuid = player.getUUID();
        int cur = getCharges(uuid);
        if (cur <= 0) {
            player.displayClientMessage(Component.literal("§c【诡雷】次数已用完（0/" + MAX_CHARGES + "），无法使用"), true);
            return RESULT_NO_CHARGE;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return RESULT_NO_CHARGE;
        }
        ClaymoreEntity claymore = RxSkillsMod.CLAYMORE_ENTITY.get().create(level);
        if (claymore == null) {
            return RESULT_NO_CHARGE;
        }
        // 玩家原地（脚下位置）放置：以玩家脚底坐标为诡雷位置
        Vec3 pos = player.position();
        claymore.setPos(pos.x, pos.y, pos.z);
        claymore.setYRot(player.getYRot());
        level.addFreshEntity(claymore);
        // ===== 技能生效：减一次次数 =====
        int remain = cur - 1;
        charges.put(uuid, remain);
        player.displayClientMessage(Component.literal("§a【诡雷】已放置诡雷，剩余次数 " + remain + "/" + MAX_CHARGES), true);
        // v1.3.2 修复：放置减次后立即同步客户端次数角标（此前仅在回收时同步，导致 HUD 数字不即时刷新）
        SkillsNetworking.sendClaymoreCharges(player, remain);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 放置诡雷，剩余次数 {}", player.getName().getString(), remain);
        return RESULT_OK;
    }

    /**
     * 回收诡雷（服务端交互事件调用）：
     * 拥有诡雷技能且技能次数小于上限（3）的玩家右键诡雷实体即可回收：
     * 诡雷消失（移除实体）→ 技能次数 +1（上限 3）。
     *
     * @return true=回收成功（调用方应取消该次交互并同步次数）；false=条件不满足（放行原交互）
     */
    public boolean tryPickup(ServerPlayer player, ClaymoreEntity claymore) {
        UUID uuid = player.getUUID();
        // 必须拥有诡雷技能
        if (!PlayerSkillManager.getInstance().getSkillIds(uuid).contains(ClaymoreSkill.SKILL_ID)) {
            return false;
        }
        // 次数小于上限（3）才允许回收（满次 3 时无需回收，直接再放即可）
        if (getCharges(uuid) >= MAX_CHARGES) {
            return false;
        }
        claymore.remove(Entity.RemovalReason.DISCARDED);
        int newCharges = getCharges(uuid) + 1;
        charges.put(uuid, newCharges);
        player.displayClientMessage(Component.literal("§a【诡雷】已回收诡雷，次数恢复 " + newCharges + "/" + MAX_CHARGES), true);
        // 同步客户端次数角标
        SkillsNetworking.sendClaymoreCharges(player, newCharges);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 回收诡雷，次数恢复为 {}", player.getName().getString(), newCharges);
        return true;
    }
}
