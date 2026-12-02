package com.rx.skills;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * v1.6.0：控制面板「支援刷新」。
 * <p>
 * 只允许当前处于旁观模式且角色为「观察者」的玩家参与。每次刷新按编制顺序分配：
 * 优先分配非士兵角色，士兵最后补位。CI 与 GOC 使用各自入场动画和音乐。
 */
public final class SupportRefreshManager {

    public static final String SQUAD_CI = "ci";
    public static final String SQUAD_GOC = "goc";

    private static final String CI_NAME = "CI突袭部队";
    private static final String GOC_NAME = "GOC攻击小组";

    /** CI：1 扫描专员、1 恶魔、1 重装、1 指挥官，最后 3 士兵。 */
    private static final List<String> CI_ROLES = List.of(
            "混沌分裂者 扫描专员",
            "混沌分裂者 恶魔",
            "混沌分裂者 重装",
            "混沌分裂者 指挥官",
            "混沌分裂者 士兵",
            "混沌分裂者 士兵",
            "混沌分裂者 士兵");

    /** GOC：1 重装士兵、1 指挥官，最后 2 士兵。 */
    private static final List<String> GOC_ROLES = List.of(
            "GOC 重装士兵",
            "GOC 指挥官",
            "GOC 士兵",
            "GOC 士兵");

    private SupportRefreshManager() {
    }

    public static boolean isKnownSquad(String squadId) {
        return SQUAD_CI.equals(squadId) || SQUAD_GOC.equals(squadId);
    }

    public static int refresh(MinecraftServer server, ServerPlayer operator, String squadId) {
        if (server == null || operator == null || !isKnownSquad(squadId)) {
            return 0;
        }

        List<ServerPlayer> observers = collectObservers(server);
        if (observers.isEmpty()) {
            operator.displayClientMessage(Component.literal(
                    "§e【支援刷新】当前没有可参与刷新的观察者（仅旁观模式的观察者可用）"), false);
            return 0;
        }

        List<String> roles = SQUAD_CI.equals(squadId) ? CI_ROLES : GOC_ROLES;
        String squadName = SQUAD_CI.equals(squadId) ? CI_NAME : GOC_NAME;
        int assigned = Math.min(observers.size(), roles.size());
        List<String> assignedNames = new ArrayList<>();

        for (int i = 0; i < assigned; i++) {
            ServerPlayer observer = observers.get(i);
            String role = roles.get(i);
            if (RoleAssignmentService.assignRole(server, observer, role)) {
                assignedNames.add(observer.getScoreboardName() + "→" + role);
                observer.displayClientMessage(Component.literal(
                        "§a【支援刷新】你已被编入 " + squadName + "，角色：" + role), false);
            }
        }

        SkillsNetworking.broadcastSync(server);
        SkillsNetworking.broadcastRoleSync(server);

        if (assigned > 0) {
            operator.displayClientMessage(Component.literal(
                    "§a【支援刷新】" + squadName + " 已刷新 " + assigned + " 名观察者："
                            + String.join("，", assignedNames)), false);
            int extra = observers.size() - assigned;
            if (extra > 0) {
                operator.displayClientMessage(Component.literal(
                        "§e【支援刷新】" + squadName + " 编制已满，仍有 " + extra + " 名观察者保持旁观"), false);
            }
            SkillsNetworking.sendEntryAnimation(server, SQUAD_CI.equals(squadId)
                    ? EntryAnimKind.CHAOS : EntryAnimKind.GOC);
            playMusic(server, squadId);
        } else {
            operator.displayClientMessage(Component.literal("§c【支援刷新】角色分配失败"), false);
        }
        return assigned;
    }

    /**
     * 只有同时满足「旁观模式」+「观察者角色」的在线玩家才可参与支援刷新。
     * 按玩家名排序，保证同一批观察者每次拿到的编制顺序稳定。
     */
    private static List<ServerPlayer> collectObservers(MinecraftServer server) {
        List<ServerPlayer> observers = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()
                    && RoleAssignmentService.OBSERVER_ROLE.equals(
                    PlayerRoleManager.getInstance().getRole(player.getUUID()))) {
                observers.add(player);
            }
        }
        observers.sort(Comparator.comparing(ServerPlayer::getScoreboardName));
        return observers;
    }

    private static void playMusic(MinecraftServer server, String squadId) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (SQUAD_CI.equals(squadId)) {
                player.playNotifySound(RxSkillsMod.ENTRY_CI.get(), SoundSource.MASTER, 1.0F, 1.0F);
            } else {
                player.playNotifySound(RxSkillsMod.ENTRY_GOC.get(), SoundSource.MASTER, 1.0F, 1.0F);
            }
        }
    }
}
