package com.rx.skills;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端权威玩家角色管理器（v1.1.6 新增）。
 * <p>
 * 玩家角色是服务端权威保存的固定常量（{@link RoleRegistry} 27 个角色之一），
 * 角色名即背包主存储区右上角（slot 17）常驻纸物品的自定义物品名。
 * 加入时默认「未分配」；设置角色时做权威校验，不合法角色名一律拒绝。
 */
public final class PlayerRoleManager {
    private static final PlayerRoleManager INSTANCE = new PlayerRoleManager();

    /** 未分配角色显示名 */
    public static final String UNASSIGNED = "未分配";

    /** player UUID -> 角色名 */
    private final Map<UUID, String> playerRoles = new ConcurrentHashMap<>();

    private PlayerRoleManager() {
    }

    public static PlayerRoleManager getInstance() {
        return INSTANCE;
    }

    /** 确保玩家有默认角色（加入时调用，默认「未分配」）。 */
    public void ensureDefault(UUID playerId) {
        playerRoles.putIfAbsent(playerId, UNASSIGNED);
    }

    /** 获取玩家当前角色名（未记录返回「未分配」）。 */
    public String getRole(UUID playerId) {
        return playerRoles.getOrDefault(playerId, UNASSIGNED);
    }

    /**
     * 设置玩家角色（服务端权威变更，仅接受 RoleRegistry 中的已知角色）。
     *
     * @return 0=成功；1=角色不存在
     */
    public int setRole(UUID playerId, String role) {
        if (!RoleRegistry.isKnown(role)) {
            return 1;
        }
        playerRoles.put(playerId, role);
        return 0;
    }

    /** 移除玩家角色记录（退出时清理）。 */
    public void remove(UUID playerId) {
        playerRoles.remove(playerId);
    }
}
