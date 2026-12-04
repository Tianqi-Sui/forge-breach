package com.rx.skills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端权威玩家技能分配管理器。
 * <p>
 * 记录每个玩家已分配的技能 id 列表（按分配顺序，上限 {@link SkillRegistry#MAX_SKILLS}），
 * 技能分配由服务端权威保存；玩家加入时默认分配 1 号槽血怒。
 * 槽位 = 列表索引 + 1（连续槽位）：删除某个技能后，其后技能自动前移补位，
 * 槽位与对应快捷键（R/G/Z/B/V 对应 1~5）随之同步更新，
 * 服务端权威保存的技能列表与客户端 HUD 显示、按键触发槽位始终一致。
 * 分配变更后由 {@code SkillsNetworking} 广播 S2C 同步包，客户端据此渲染 HUD 与管理页。
 * <p>
 * v1.0.7 新增；v1.1.3 改为按技能 id 顺序列表存储，删除后槽位/键位自动前移。
 */
public final class PlayerSkillManager {
    private static final PlayerSkillManager INSTANCE = new PlayerSkillManager();

    /** 默认技能：血怒 */
    private static final String DEFAULT_SKILL_ID = "rage";

    /** player UUID -> 已分配技能 id 列表（顺序即槽位顺序） */
    private final Map<UUID, List<String>> playerSkillIds = new ConcurrentHashMap<>();

    private PlayerSkillManager() {
    }

    public static PlayerSkillManager getInstance() {
        return INSTANCE;
    }

    /** 确保玩家有默认分配（加入时调用）。 */
    public void ensureDefault(UUID playerId) {
        playerSkillIds.computeIfAbsent(playerId, id -> {
            List<String> list = new ArrayList<>();
            // 「未分配」角色（进入世界默认角色）不自动给予/保留默认血怒，技能为空；
            // 角色记录为非「未分配」时仍补默认血怒；手动分配（addSkill）不受影响。
            if (!PlayerRoleManager.UNASSIGNED.equals(PlayerRoleManager.getInstance().getRole(playerId))) {
                list.add(DEFAULT_SKILL_ID);
            }
            return list;
        });
        // v1.7.9：技能槽固定 4 个，旧存档里超过 4 个的技能截断（只保留前 4 个）
        List<String> stored = playerSkillIds.get(playerId);
        if (stored != null && stored.size() > SkillRegistry.MAX_SKILLS) {
            playerSkillIds.put(playerId, new ArrayList<>(stored.subList(0, SkillRegistry.MAX_SKILLS)));
        }
    }

    /** 玩家已分配技能 id 列表（按槽位顺序，只读副本；最多 {@link SkillRegistry#MAX_SKILLS} 个）。 */
    public List<String> getSkillIds(UUID playerId) {
        ensureDefault(playerId);
        List<String> stored = playerSkillIds.get(playerId);
        int max = Math.min(stored.size(), SkillRegistry.MAX_SKILLS);
        return Collections.unmodifiableList(new ArrayList<>(stored.subList(0, max)));
    }

    /** 玩家已拥有技能数量。 */
    public int getSkillCount(UUID playerId) {
        return getSkillIds(playerId).size();
    }

    /** 玩家是否拥有某槽位技能（槽位 1~5，对应列表索引 slot-1）。 */
    public boolean hasSkill(UUID playerId, int slot) {
        return getSkillIdAt(playerId, slot).isPresent();
    }

    /** 获取某槽位技能 id（槽位 1~5；无技能返回 empty）。 */
    public Optional<String> getSkillIdAt(UUID playerId, int slot) {
        List<String> ids = getSkillIds(playerId);
        int index = slot - 1;
        if (index < 0 || index >= ids.size()) {
            return Optional.empty();
        }
        return Optional.ofNullable(ids.get(index));
    }

    /** 获取某技能当前所在槽位（未拥有返回 -1）。 */
    public int getSlotOf(UUID playerId, String skillId) {
        List<String> ids = getSkillIds(playerId);
        for (int i = 0; i < ids.size(); i++) {
            if (ids.get(i).equals(skillId)) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * 将某技能添加进玩家技能列表（服务端权威变更）。
     *
     * @return 0=成功；1=技能不存在；2=已拥有；3=技能数量已达上限
     */
    public int addSkill(UUID playerId, String skillId) {
        Optional<Skill> opt = SkillRegistry.getInstance().getById(skillId);
        if (opt.isEmpty()) {
            return 1;
        }
        ensureDefault(playerId);
        List<String> list = playerSkillIds.get(playerId);
        if (list.contains(skillId)) {
            return 2;
        }
        if (list.size() >= SkillRegistry.MAX_SKILLS) {
            return 3;
        }
        list.add(skillId);
        return 0;
    }

    /**
     * 移除玩家某技能槽（面板右键删除，v1.1.3 前移修复）。
     * 移除后该槽位从分配列表删除，后续技能槽自然前移补位，
     * 槽位与对应快捷键（R/G/Z/B/V）随之同步更新，
     * 服务端权威列表 / 客户端 HUD / 按键触发槽位始终一致。
     *
     * @return 0=成功；1=无该槽位技能
     */
    public int removeSkill(UUID playerId, int slot) {
        ensureDefault(playerId);
        List<String> list = playerSkillIds.get(playerId);
        int index = slot - 1;
        if (index < 0 || index >= list.size()) {
            return 1;
        }
        list.remove(index);
        return 0;
    }

    /**
     * 清空玩家全部已分配技能（角色变更时调用，v1.1.8）。
     * 清空后保留空列表占位，避免后续 {@link #getSkillIds} 的 ensureDefault 重新补回默认血怒；
     * 调用方负责对返回的旧技能逐一清理冷却与持续状态，并广播 S2C 技能同步。
     *
     * @return 被清空前的技能 id 列表（只读副本，可能为空）
     */
    public List<String> clearSkills(UUID playerId) {
        List<String> old = playerSkillIds.remove(playerId);
        playerSkillIds.put(playerId, new ArrayList<>());
        return old == null ? List.of() : List.copyOf(old);
    }

    /** 移除玩家记录（退出时清理）。 */
    public void remove(UUID playerId) {
        playerSkillIds.remove(playerId);
    }
}
