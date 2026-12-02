package com.rx.skills.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.Skill;
import com.rx.skills.SkillRegistry;

import net.minecraft.client.Minecraft;

/**
 * 客户端技能分配视图（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 由服务端 S2C 技能同步包驱动，记录各玩家已分配技能槽位，
 * 供 HUD 渲染当前玩家技能与管理页展示所选玩家技能。
 */
public final class ClientSkillManager {
    private static final ClientSkillManager INSTANCE = new ClientSkillManager();

    /** player UUID -> 已分配技能 id 列表（顺序即槽位顺序） */
    private final Map<UUID, List<String>> playerSkillIds = new ConcurrentHashMap<>();

    private ClientSkillManager() {
    }

    public static ClientSkillManager getInstance() {
        return INSTANCE;
    }

    /** 服务端同步：覆盖某玩家技能分配（按技能 id 列表）。 */
    public void onSync(UUID playerId, List<String> skillIds) {
        playerSkillIds.put(playerId, new ArrayList<>(skillIds));
    }

    /** 当前本地玩家拥有的技能（HUD 用，按槽位顺序）。 */
    public List<Skill> getLocalSkills() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return List.of();
        }
        return getSkillsOf(client.player.getUUID());
    }

    /** 当前本地玩家槽位上的技能 id（槽位 1~5；无技能返回 empty）。 */
    public java.util.Optional<String> getLocalSkillIdAt(int slot) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return java.util.Optional.empty();
        }
        List<String> ids = playerSkillIds.getOrDefault(client.player.getUUID(), List.of());
        int index = slot - 1;
        if (index < 0 || index >= ids.size()) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.ofNullable(ids.get(index));
    }

    /** 某玩家拥有的技能（管理页用）。 */
    public List<Skill> getSkillsOf(UUID playerId) {
        List<String> ids = playerSkillIds.getOrDefault(playerId, List.of());
        List<Skill> result = new ArrayList<>();
        for (String id : ids) {
            SkillRegistry.getInstance().getById(id).ifPresent(result::add);
        }
        return result;
    }
}
