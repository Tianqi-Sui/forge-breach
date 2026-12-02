package com.rx.skills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 角色注册表（v1.1.6 新增 / v1.1.7 新增 D级人员分类）。
 * <p>
 * 七个分类共 30 个角色（v1.1.6 四阵营 23 个 + v1.1.7 独立「D级人员」分类 4 个
 * + v1.1.8 「scp」阵营 SCP-912 + v1.1.9 「未知」分类「未分配」角色），
 * 角色名即背包主存储区右上角（slot 17）常驻纸物品的自定义物品名。
 * 分类与角色均为固定常量，服务端权威校验，客户端管理面板按分类分组展示。
 */
public final class RoleRegistry {
    /** 阵营 -> 角色名列表（保持插入顺序） */
    private static final Map<String, List<String>> ROLES_BY_FACTION = new LinkedHashMap<>();

    static {
        ROLES_BY_FACTION.put("基金会", List.of(
                "MTF 士兵",
                "MTF 医疗兵",
                "MTF 中尉",
                "MTF 安全主管",
                "设施主管",
                "九尾狐 士兵",
                "九尾狐 狙击手",
                "九尾狐 战斗专家",
                "九尾狐 道具专家",
                "九尾狐 指挥官"));
        ROLES_BY_FACTION.put("混沌分裂者", List.of(
                "混沌分裂者 士兵",
                "混沌分裂者 扫描专员",
                "混沌分裂者 恶魔",
                "混沌分裂者 重装",
                "混沌分裂者 指挥官"));
        ROLES_BY_FACTION.put("蛇之手", List.of(
                "蛇之手 士兵",
                "蛇之手 特种专员",
                "蛇之手 疯子",
                "蛇之手 指挥官",
                "蛇之手 间谍"));
        ROLES_BY_FACTION.put("美国陆军", List.of(
                "特异事故处 士兵",
                "特异事故处 战斗专家",
                "特异事故处 特别专员",
                "特异事故处 指挥官",
                "特异事故处 渗透者"));
        // v1.5.0：新增「全球超自然联盟」分类（GOC 士兵 / GOC 重装士兵 / GOC 指挥官）
        ROLES_BY_FACTION.put("全球超自然联盟", List.of(
                "GOC 士兵",
                "GOC 重装士兵",
                "GOC 指挥官"));
        // v1.6.5：新增「科研人员」分类（5 个角色，对应 SCI 系列 YSM 模型）
        // v1.6.6：新增「高级研究员」
        ROLES_BY_FACTION.put("科研人员", List.of(
                "医生",
                "科研人员",
                "高级研究员",
                "人事主管",
                "道德伦理检查官",
                "科研助手"));
        // v1.1.7：新增独立「D级人员」分类（4 个角色）
        ROLES_BY_FACTION.put("D级人员", List.of(
                "D级人员",
                "D级人员 黑客",
                "D级人员 胖逼",
                "D级人员 摔角手"));
        // v1.1.8：新增「scp」阵营（SCP-912 角色，常驻力量 VIII、绑定暴怒技能与 SCP-912 手枪）
        ROLES_BY_FACTION.put("scp", List.of(
                "SCP-912"));
        // v1.1.9：新增「未知」分类（「未分配」角色，即进入世界时的初始/默认未分配角色；
        // 修改为该角色后清除全部状态效果并清空背包，不绑定任何物品/技能）
        // v1.6.0：新增「观察者」角色，切换后进入旁观模式，可参与控制面板「支援刷新」
        ROLES_BY_FACTION.put("未知", List.of(
                "未分配",
                "观察者"));
    }

    private RoleRegistry() {
    }

    /** 全部角色名（按阵营顺序平铺）。 */
    public static List<String> getAllRoles() {
        List<String> all = new ArrayList<>();
        for (List<String> roles : ROLES_BY_FACTION.values()) {
            all.addAll(roles);
        }
        return Collections.unmodifiableList(all);
    }

    /** 阵营名列表（保持注册顺序）。 */
    public static List<String> getFactions() {
        return Collections.unmodifiableList(new ArrayList<>(ROLES_BY_FACTION.keySet()));
    }

    /** 某阵营的角色名列表（只读）。 */
    public static List<String> getRolesOfFaction(String faction) {
        List<String> roles = ROLES_BY_FACTION.get(faction);
        return roles == null ? List.of() : roles;
    }

    /** 查询角色所属阵营；未知角色返回 null。 */
    public static String getFactionOf(String role) {
        for (Map.Entry<String, List<String>> e : ROLES_BY_FACTION.entrySet()) {
            if (e.getValue().contains(role)) {
                return e.getKey();
            }
        }
        return null;
    }

    /** 角色名是否在 29 个已知角色中。 */
    public static boolean isKnown(String role) {
        return getFactionOf(role) != null;
    }
}
