package com.rx.skills.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.PlayerRoleManager;

import net.minecraft.client.Minecraft;

/**
 * 客户端角色分配视图（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 由服务端 S2C 角色同步包驱动，记录各玩家当前角色名，
 * 供管理面板展示所选玩家角色；本地玩家角色名由服务端纸物品机制直接体现。
 */
public final class ClientRoleManager {
    private static final ClientRoleManager INSTANCE = new ClientRoleManager();

    /** player UUID -> 角色名 */
    private final Map<UUID, String> roleByPlayer = new ConcurrentHashMap<>();

    private ClientRoleManager() {
    }

    public static ClientRoleManager getInstance() {
        return INSTANCE;
    }

    /** 服务端同步：覆盖某玩家角色。 */
    public void onSync(UUID playerId, String role) {
        roleByPlayer.put(playerId, role == null ? PlayerRoleManager.UNASSIGNED : role);
    }

    /** 某玩家当前角色名（未同步/未知返回「未分配」）。 */
    public String getRoleOf(UUID playerId) {
        return roleByPlayer.getOrDefault(playerId, PlayerRoleManager.UNASSIGNED);
    }

    /** 当前本地玩家角色名。 */
    public String getLocalRole() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return PlayerRoleManager.UNASSIGNED;
        }
        return getRoleOf(client.player.getUUID());
    }
}
