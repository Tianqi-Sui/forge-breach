package com.rx.skills;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端权威技能冷却管理器。
 * <p>
 * 记录每个玩家每个技能的冷却结束时间戳（毫秒，System.currentTimeMillis()），
 * 冷却期间技能不可激活。删除技能时同时清理该技能冷却记录，
 * 重新添加同技能走全新初始化路径，确保冷却归零、状态干净（v1.1.0）。
 * 服务端冷却开始后向客户端发送冷却开始包驱动 HUD 倒计时。
 */
public final class SkillCooldownManager {
    private static final SkillCooldownManager INSTANCE = new SkillCooldownManager();

    /** player UUID -> (skillId -> 冷却结束毫秒时间戳) */
    private final Map<UUID, Map<String, Long>> cooldowns = new ConcurrentHashMap<>();

    private SkillCooldownManager() {
    }

    public static SkillCooldownManager getInstance() {
        return INSTANCE;
    }

    /** 技能是否处于冷却中。 */
    public boolean isOnCooldown(UUID playerId, String skillId) {
        Map<String, Long> map = cooldowns.get(playerId);
        if (map == null) {
            return false;
        }
        Long end = map.get(skillId);
        return end != null && end > System.currentTimeMillis();
    }

    /** 开始技能冷却（毫秒时长）。 */
    public void startCooldown(UUID playerId, String skillId, long durationMs) {
        if (durationMs <= 0) {
            return;
        }
        cooldowns.computeIfAbsent(playerId, id -> new ConcurrentHashMap<>())
                .put(skillId, System.currentTimeMillis() + durationMs);
    }

    /** 立即清除某玩家某技能冷却记录（删除技能时调用，v1.1.0）。 */
    public void clearCooldown(UUID playerId, String skillId) {
        Map<String, Long> map = cooldowns.get(playerId);
        if (map != null) {
            map.remove(skillId);
        }
    }

    /** 剩余冷却毫秒数（未冷却返回 0，供服务端提示“剩余 X 秒”）。 */
    public long remainingMillis(UUID playerId, String skillId) {
        Map<String, Long> map = cooldowns.get(playerId);
        if (map == null) {
            return 0L;
        }
        Long end = map.get(skillId);
        if (end == null) {
            return 0L;
        }
        long remain = end - System.currentTimeMillis();
        return remain > 0L ? remain : 0L;
    }

    /** 清除玩家全部冷却记录（退出时清理）。 */
    public void remove(UUID playerId) {
        cooldowns.remove(playerId);
    }
}
