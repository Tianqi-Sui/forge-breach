package com.rx.skills;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 角色绑定物品注册表（v1.1.8 新增）。
 * <p>
 * 九尾狐五个子角色与 SCP-912 角色在服务端设置角色时，先清空玩家背包与技能，
 * 再按本注册表赋予对应技能与物品（/give 指令；执行时由 {@link ServerCommandUtil}
 * 把 {@code @p} 替换为面板选中玩家名，并以服务器控制台身份执行）。
 * <ul>
 *   <li>角色物品为服务端权威固定常量，仅用于角色绑定，不进入控制面板「给予物品」列表；</li>
 *   <li>非绑定角色无配置，改角色仅清空背包与技能（保持空技能）。</li>
 * </ul>
 */
public final class RoleItemRegistry {

    /** 角色 -> 该角色物品 /give 指令列表（按用户指定顺序） */
    private static final Map<String, List<String>> ITEM_COMMANDS = new LinkedHashMap<>();

    /** 角色 -> 该角色绑定技能 id 列表（可为空，见各技能 {@code SKILL_ID}） */
    private static final Map<String, List<String>> ROLE_SKILLS = new LinkedHashMap<>();

    /**
     * 角色 -> YSM 模型 id（v1.7.5 按 YSM custom 目录补齐现有角色映射）。
     * <p>
     * 有对应模型的角色使用 custom 模型；没有对应模型的角色显式回退 {@code default}，
     * 避免切换角色后残留上一个角色的模型。{@code scp811} 暂无对应现有角色，
     * {@code sci_speedwone} 按此前要求不启用。
     */
    private static final Map<String, String> YSM_MODEL_BY_ROLE = Map.ofEntries(
            // 基金会
            Map.entry("MTF 士兵", "default"),
            Map.entry("MTF 医疗兵", "default"),
            Map.entry("MTF 中尉", "mtf_commander"),
            Map.entry("MTF 安全主管", "mtf_internal"),
            Map.entry("设施主管", "default"),
            Map.entry("九尾狐 士兵", "default"),
            Map.entry("九尾狐 狙击手", "default"),
            Map.entry("九尾狐 战斗专家", "default"),
            Map.entry("九尾狐 道具专家", "default"),
            Map.entry("九尾狐 指挥官", "default"),
            // 混沌分裂者
            Map.entry("混沌分裂者 士兵", "ci_soldier"),
            Map.entry("混沌分裂者 扫描专员", "ci_scanner"),
            Map.entry("混沌分裂者 恶魔", "ci_demoman"),
            Map.entry("混沌分裂者 重装", "ci_juggernaut"),
            Map.entry("混沌分裂者 指挥官", "ci_commander"),
            // 蛇之手
            Map.entry("蛇之手 士兵", "sh_soldier"),
            Map.entry("蛇之手 特种专员", "sh_chemist"),
            Map.entry("蛇之手 疯子", "default"),
            Map.entry("蛇之手 指挥官", "sh_commander"),
            Map.entry("蛇之手 间谍", "default"),
            // 美国陆军 / 特异事故处
            Map.entry("特异事故处 士兵", "uiu_soldier"),
            Map.entry("特异事故处 战斗专家", "default"),
            Map.entry("特异事故处 特别专员", "uiu_specialist"),
            Map.entry("特异事故处 指挥官", "uiu_commander"),
            Map.entry("特异事故处 渗透者", "uiu_infiltrator"),
            // 全球超自然联盟
            Map.entry("GOC 士兵", "goc_soldier"),
            Map.entry("GOC 重装士兵", "goc_juggernaut"),
            Map.entry("GOC 指挥官", "goc_commander"),
            // 科研人员
            Map.entry("医生", "sci_medic"),
            Map.entry("科研人员", "sci_scientist"),
            Map.entry("高级研究员", "sci_researcher"),
            Map.entry("人事主管", "sci_personnel"),
            Map.entry("道德伦理检查官", "sci_ethics"),
            Map.entry("科研助手", "sci_assistant"),
            // D级人员
            Map.entry("D级人员", "d_class_normal"),
            Map.entry("D级人员 黑客", "d_class_hacker"),
            Map.entry("D级人员 胖逼", "d_class_fat"),
            Map.entry("D级人员 摔角手", "d_class_wrestler"),
            // SCP
            Map.entry("SCP-912", "scp912"),
            // 未知
            Map.entry("未分配", "default"),
            Map.entry("观察者", "default"));

    static {
        // v1.5.0：全球超自然联盟（GOC）三个角色
        // GOC 士兵：无技能；MP7 Shorekeeper + 全类型弹药盒 + 一瓶喷溅型瞬间治疗 II
        ROLE_SKILLS.put("GOC 士兵", List.of());
        ITEM_COMMANDS.put("GOC 士兵", List.of(
                give("MP7 Shorekeeper"),
                "/give @p tacz:ammo_box{AllTypeCreative:1b}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strong_healing\"}"));

        // GOC 指挥官：技能 隐身斗篷；QBZ-191 Tris + 全类型弹药盒 + 一瓶喷溅型瞬间治疗 II
        ROLE_SKILLS.put("GOC 指挥官", List.of("invisibility_cloak"));
        ITEM_COMMANDS.put("GOC 指挥官", List.of(
                give("QBZ-191 Tris"),
                "/give @p tacz:ammo_box{AllTypeCreative:1b}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strong_healing\"}"));

        // GOC 重装士兵：技能 绝对抗性；M60 EMX57 + 全类型弹药盒 + 一瓶喷溅型瞬间治疗 II
        // 常驻抗性提升 II 由 RxSkillsMod#onServerTick 每 tick 保障（绝对抗性 V 生效期间跳过）
        ROLE_SKILLS.put("GOC 重装士兵", List.of("absolute_resistance"));
        ITEM_COMMANDS.put("GOC 重装士兵", List.of(
                give("M60 EMX57"),
                "/give @p tacz:ammo_box{AllTypeCreative:1b}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strong_healing\"}"));

        // 1. 九尾狐 士兵：无技能；P90冲锋枪 + 全类型弹药盒
        ROLE_SKILLS.put("九尾狐 士兵", List.of());
        ITEM_COMMANDS.put("九尾狐 士兵", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:p90_paw\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:49,HasBulletInBarrel:1b}",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 2. 九尾狐 狙击手：无技能；MK18 + 全类型弹药盒
        ROLE_SKILLS.put("九尾狐 狙击手", List.of());
        ITEM_COMMANDS.put("九尾狐 狙击手", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:mk18_mjolnir\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:12,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sniper_extended_mag_2\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_vertical_ranger\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:laser_peq15\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_knight_qd\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:scope_vudu\",ZoomNumber:8}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:stock_haenel\"}}}",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 3. 九尾狐 战斗专家：技能 束缚；P90冲锋枪
        ROLE_SKILLS.put("九尾狐 战斗专家", List.of("binding"));
        ITEM_COMMANDS.put("九尾狐 战斗专家", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:p90_paw\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:49,HasBulletInBarrel:1b}"));

        // 4. 九尾狐 道具专家：技能 黑洞手雷；G17波洛克 + 药水套装 + 战术装备 + 全类型弹药箱
        ROLE_SKILLS.put("九尾狐 道具专家", List.of("blackhole_grenade"));
        ITEM_COMMANDS.put("九尾狐 道具专家", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:block_17\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:25,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:laser_peq15\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:muzzle_silencer_block\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_sro_dot\"}}}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:harming\"} 2",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:poison\"}",
                "/give @p minecraft:lingering_potion{Potion:\"minecraft:regeneration\"} 3",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strength\"} 2",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:turtle_master\"} 2",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strong_swiftness\"} 2",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:healing\"} 6",
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:shield_ots33\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:18,HasBulletInBarrel:1b,AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_ptilopsis\"}}}",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:molotov\"} 3",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:rgn\"} 3",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:smoke_grenade\"} 2",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 5. 九尾狐 指挥官：技能 位置黑入；HK416 + 闪光盾牌 + 全类型弹药盒
        ROLE_SKILLS.put("九尾狐 指挥官", List.of("poshack"));
        ITEM_COMMANDS.put("九尾狐 指挥官", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:hk416_sopmod\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:60,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_se_5\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_rotex5c\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_carbon_bone_c5\"}}}",
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:shield_ots33\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:18,HasBulletInBarrel:1b,AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_ptilopsis\"}}}",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 6. scp 阵营 SCP-912：技能 暴怒；SCP-912 手枪（给予物品里的 SCP-912 同款指令）
        ROLE_SKILLS.put("SCP-912", List.of("fury"));
        ITEM_COMMANDS.put("SCP-912", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:timeless50\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:13,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:ammo_mod_hp\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_brake_timeless50\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_fastfire_pistol\"}}}"));

        // 7. 美国陆军 特异事故处 渗透者：技能 血怒；爪刀 + .50左轮 + 3瓶瞬间治疗药水 + 2颗手雷 + 全类型弹药箱
        ROLE_SKILLS.put("特异事故处 渗透者", List.of("rage"));
        ITEM_COMMANDS.put("特异事故处 渗透者", List.of(
                "/give @p lrtactical:melee{MeleeWeaponId:\"lrtactical:karambit\"}",
                "/give @p tacz:modern_kinetic_gun{GunId:\"classicr:colt_python\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:6,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}}}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:healing\"} 3",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:rgn\"} 2",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 8. 混沌分裂者 士兵：无技能；AK74N（给予物品同款完整指令）+ 全类型弹药箱 + 一瓶喷溅型瞬间治疗药水
        ROLE_SKILLS.put("混沌分裂者 士兵", List.of());
        ITEM_COMMANDS.put("混沌分裂者 士兵", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"mk16:ak74n\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:45,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:grip_kac_sand\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_brake_trex\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_exp3\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_sba3\"}}}",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:healing\"}"));

        // 9. 混沌分裂者 指挥官：技能 武装（1号位）+ 监控黑入（2号位，v1.3.3 由战场上的勇士改为监控黑入）；
        // SR-3M + 手枪盾 + 两颗手雷 + 全类型创造弹药箱（v1.7.4 新增）
        ROLE_SKILLS.put("混沌分裂者 指挥官", List.of("armed", "monitorhack"));
        ITEM_COMMANDS.put("混沌分裂者 指挥官", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:sr_3m\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:44,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_sr_3m_silencer\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:b5_stock_sand\"}}}",
                "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:shield_ots33\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:18,HasBulletInBarrel:1b,AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_ptilopsis\"}}}",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:rgn\"} 2",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 10. 混沌分裂者 扫描专员：技能 监控黑入；SPR-15射手步枪 + 一颗手雷 + 一颗烟雾弹 + 全类型弹药箱
        ROLE_SKILLS.put("混沌分裂者 扫描专员", List.of("monitorhack"));
        ITEM_COMMANDS.put("混沌分裂者 扫描专员", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:spr15hb\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:15,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:0b,id:\"minecraft:air\"},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_knight_qd\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:scope_elcan_4x\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_militech_b5\"}}}",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:rgn\"}",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:smoke_grenade\"}",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 11. 混沌分裂者 恶魔：技能 诡雷；SPAS-12霰弹枪 + 一瓶喷溅型瞬间治疗II + 两颗手雷 + 全类型弹药箱
        ROLE_SKILLS.put("混沌分裂者 恶魔", List.of("claymore"));
        ITEM_COMMANDS.put("混沌分裂者 恶魔", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:spas_12\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:5,HasBulletInBarrel:1b,AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_sg\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_heavy_spas_12\",VirtualOemAttachment:1b}}}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strong_healing\"}",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:rgn\"} 2",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));

        // 12. 混沌分裂者 重装：技能 绝对抗性（v1.3.5 新增）；常驻抗性提升III（onServerTick 每 tick 保障）+ M60重机枪 + 一瓶喷溅型瞬间治疗II + 一颗手雷 + 全类型弹药箱（v1.3.5 移除喷溅型神龟药水）
        ROLE_SKILLS.put("混沌分裂者 重装", List.of("absolute_resistance"));
        ITEM_COMMANDS.put("混沌分裂者 重装", List.of(
                "/give @p tacz:modern_kinetic_gun{GunId:\"classicr:m60\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:175,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_2\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_silencer_192\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_uh1\"}}}",
                "/give @p minecraft:splash_potion{Potion:\"minecraft:strong_healing\"}",
                "/give @p lrtactical:throwable{ThrowableId:\"lrtactical:rgn\"}",
                "/give @p tacz:ammo_box{AllTypeCreative:1b}"));
    }

    private RoleItemRegistry() {
    }

    /** 取「给予物品」注册表中的完整指令，保证角色装备与控制面板给予物品完全一致。 */
    private static String give(String itemName) {
        return GiveItemRegistry.getByName(itemName)
                .map(GiveItemRegistry.GiveItem::command)
                .orElseThrow(() -> new IllegalStateException("缺少给予物品定义: " + itemName));
    }

    /** 角色绑定技能 id 列表（未配置角色返回空列表）。 */
    public static List<String> getSkillsOf(String role) {
        List<String> skills = ROLE_SKILLS.get(role);
        return skills == null ? List.of() : skills;
    }

    /** 角色绑定物品 /give 指令列表（未配置角色返回空列表）。 */
    public static List<String> getCommandsOf(String role) {
        List<String> commands = ITEM_COMMANDS.get(role);
        return commands == null ? List.of() : commands;
    }

    /** 角色绑定的 YSM 模型 id（GOC 三角色与 D级人员四角色有值，其余返回 null）。 */
    public static String getYsmModel(String role) {
        return YSM_MODEL_BY_ROLE.get(role);
    }

    /** 角色是否配置了绑定物品（目前为九尾狐五个子角色与 scp 阵营 SCP-912）。 */
    public static boolean hasBindings(String role) {
        return ITEM_COMMANDS.containsKey(role);
    }

    /** 全部已配置绑定物品的角色名（按注册顺序）。 */
    public static List<String> getBoundRoles() {
        return Collections.unmodifiableList(new java.util.ArrayList<>(ITEM_COMMANDS.keySet()));
    }
}
