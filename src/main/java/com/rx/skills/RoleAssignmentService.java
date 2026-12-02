package com.rx.skills;

import java.util.List;
import java.util.UUID;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v1.6.0：服务端角色分配统一入口。
 * <p>
 * 控制面板「修改角色」、死亡复活转观察者、以及「支援刷新」都走这里：
 * 先清空旧技能/背包/状态，再写入新角色并赋予对应技能、物品与 YSM 模型。
 * 观察者角色会切换为旁观模式；从旁观模式转回其他角色时恢复生存模式。
 */
public final class RoleAssignmentService {

    /** 观察者角色名（仅旁观模式下的观察者可参与支援刷新）。 */
    public static final String OBSERVER_ROLE = "观察者";

    private RoleAssignmentService() {
    }

    /**
     * 服务端权威分配角色。
     *
     * @return true=角色合法并已分配；false=未知角色
     */
    public static boolean assignRole(MinecraftServer server, ServerPlayer target, String role) {
        if (server == null || target == null || !RoleRegistry.isKnown(role)) {
            return false;
        }
        UUID targetUuid = target.getUUID();

        // 1. 清空旧技能与持续状态
        List<String> oldSkills = PlayerSkillManager.getInstance().clearSkills(targetUuid);
        for (String skillId : oldSkills) {
            SkillCooldownManager.getInstance().clearCooldown(targetUuid, skillId);
            SkillsNetworking.sendCooldownClear(target, skillId);
        }
        Scp173Manager.getInstance().remove(targetUuid);
        PositionHackManager.getInstance().remove(targetUuid);
        InvisibilityCloakManager.getInstance().remove(target);
        ElbowStrikeManager.getInstance().remove(targetUuid);
        FuryManager.getInstance().remove(targetUuid);

        // 2. 清空背包；角色纸槽由 ensureRolePaper 兜底补回
        for (int i = 0; i < target.getInventory().getContainerSize(); i++) {
            target.getInventory().setItem(i, ItemStack.EMPTY);
        }
        target.inventoryMenu.broadcastChanges();

        // 3. 写入角色（服务端权威）并清除全部状态效果
        PlayerRoleManager.getInstance().setRole(targetUuid, role);
        target.removeAllEffects();

        // 3.1 先切换游戏模式：观察者进旁观；从旁观转其他角色先回生存，再发放技能/物品
        if (OBSERVER_ROLE.equals(role)) {
            if (!target.isSpectator()) {
                target.setGameMode(GameType.SPECTATOR);
            }
        } else if (target.isSpectator()) {
            target.setGameMode(GameType.SURVIVAL);
            target.setHealth(target.getMaxHealth());
            target.getFoodData().setFoodLevel(20);
            target.clearFire();
        }

        // 4. 赋予角色绑定技能
        for (String skillId : RoleItemRegistry.getSkillsOf(role)) {
            PlayerSkillManager.getInstance().addSkill(targetUuid, skillId);
        }
        if (RoleItemRegistry.getSkillsOf(role).contains(ArmedSkill.SKILL_ID)) {
            ArmedManager.getInstance().resetCharges(targetUuid);
            SkillsNetworking.sendArmedCharges(target, ArmedManager.getInstance().getCharges(targetUuid));
        }
        if (RoleItemRegistry.getSkillsOf(role).contains(SentryTurretSkill.SKILL_ID)) {
            SentryTurretManager.getInstance().resetCharges(targetUuid);
            SkillsNetworking.sendSentryCharges(target, SentryTurretManager.getInstance().getCharges(targetUuid));
        }
        if (RoleItemRegistry.getSkillsOf(role).contains(ClaymoreSkill.SKILL_ID)) {
            ClaymoreManager.getInstance().resetCharges(targetUuid);
            SkillsNetworking.sendClaymoreCharges(target, ClaymoreManager.getInstance().getCharges(targetUuid));
        }

        // 5. 赋予角色绑定物品（服务器控制台执行，@p 替换为目标玩家名）
        for (String cmd : RoleItemRegistry.getCommandsOf(role)) {
            ServerCommandUtil.runForPlayer(server, target, cmd);
        }

        // 6. 切换 YSM 模型（仅配置了映射的角色）
        String ysmModel = RoleItemRegistry.getYsmModel(role);
        if (ysmModel != null) {
            if (server.getCommands().getDispatcher().getRoot().getChild("ysm") == null) {
                RxSkillsMod.LOGGER.warn("[RxSkills] 未检测到 /ysm 指令，跳过 YSM 模型切换: role={}", role);
            } else {
                ServerCommandUtil.runForPlayer(server, target,
                        "ysm model set " + target.getScoreboardName() + " " + ysmModel + " - true");
                RxSkillsMod.LOGGER.info("[RxSkills] 角色切换同步 YSM 模型: role={}, model={}, target={}",
                        role, ysmModel, target.getScoreboardName());
            }
        }

        // 7. 刷新角色纸
        RxSkillsMod.ensureRolePaper(target);
        return true;
    }
}
