package com.rx.skills;

import java.util.List;
import java.util.Optional;

/**
 * 给予物品注册表（v1.1.7 控制面板“给予物品”大选项）。
 * <p>
 * 数据来源：用户提供的物品.txt（物品名 + /give 指令），均为 tacz 模组枪械给予指令。
 * 服务端收到 {@code GiveItemPacket} 后，按物品名查表取出完整指令，
 * 由 {@link ServerCommandUtil} 把 {@code @p} 替换为面板选中玩家名，
 * 并以服务器控制台身份执行。
 */
public final class GiveItemRegistry {
    /** 单个可给予物品：显示名 + 完整给予指令（保留 {@code /give @p ...} 原始格式）。 */
    public record GiveItem(String name, String command) {
    }

    /** 可给予物品列表（顺序与物品.txt 一致）。 */
    private static final List<GiveItem> ITEMS = List.of(
            new GiveItem("QBZ-191 Tris",
                    "/give @p tacz:modern_kinetic_gun{AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxcust:lc_555\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxarms:grip_emx_double_h\"}},AttachmentMUZZLE:{Count:0b,id:\"minecraft:air\"},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxarms:sight_emx_aw_h\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_ak12\"}},GunCurrentAmmoCount:60,GunFireMode:\"AUTO\",GunId:\"emxcust:qbz191_tris\",HasBulletInBarrel:1b}"),
            new GiveItem("MP7 Shorekeeper",
                    "/give @p tacz:modern_kinetic_gun{AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxcust:lc_985\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"mk16:aeg\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_uh1\"}},GunCurrentAmmoCount:60,GunFireMode:\"AUTO\",GunId:\"emxcust:mp7_shorekeeper\",HasBulletInBarrel:1b}"),
            new GiveItem("M60 EMX57",
                    "/give @p tacz:modern_kinetic_gun{AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxcust:lc_555\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxarms:grip_emx_nested\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxarms:laser_emx_compiler\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:muzzle_silencer_aac\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"emxarms:sight_emx_aw_ba\"}},GunCurrentAmmoCount:200,GunFireMode:\"AUTO\",GunId:\"emxcust:m60_emx57\",HasBulletInBarrel:1b}"),
            new GiveItem("MK18",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:mk18_mjolnir\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:12,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sniper_extended_mag_2\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_vertical_ranger\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:laser_peq15\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_knight_qd\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:scope_vudu\",ZoomNumber:8}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:stock_haenel\"}}}"),
            new GiveItem("G17波洛克",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:block_17\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:25,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:laser_peq15\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:muzzle_silencer_block\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_sro_dot\"}}}"),
            new GiveItem("蜜罐突击步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:honeybadger\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:30,HasBulletInBarrel:1b,AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_rk1_b25u\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:laser_peq15\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:b5_stock_sand\"}}}"),
            new GiveItem("MP5K冲锋枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:mp5k\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:14,HasBulletInBarrel:1b}"),
            new GiveItem("M249",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:m249\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:150,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_2\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_vertical_ranger\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"mk16:aeg\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_exp3\"}}}"),
            new GiveItem("Blackout",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:silence_meteor\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:75,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_vertical_ranger\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_lopro\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_silencer_192\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:stock_cqr_gen1\"}}}"),
            new GiveItem("SPR-15射手步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:spr15hb\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:15,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:0b,id:\"minecraft:air\"},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_knight_qd\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:scope_elcan_4x\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_militech_b5\"}}}"),
            new GiveItem("HK416",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:hk416_sopmod\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:60,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_se_5\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_rotex5c\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_carbon_bone_c5\"}}}"),
            new GiveItem("SPAS-12",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:spas_12\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:5,HasBulletInBarrel:1b,AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_sg\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_heavy_spas_12\",VirtualOemAttachment:1b}}}"),
            new GiveItem("手枪盾",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:shield_ots33\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:18,HasBulletInBarrel:1b,AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_ptilopsis\"}}}"),
            new GiveItem("P90冲锋枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:p90_paw\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:49,HasBulletInBarrel:1b}"),
            new GiveItem("melee",
                    "/give @p lrtactical:melee{MeleeWeaponId:\"cs2_wt:css\"}"),
            new GiveItem(".50沙鹰",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:timeless50\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:13,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:ammo_mod_hp\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_brake_timeless50\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_fastfire_pistol\"}}}"),
            new GiveItem("M4 URGI",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"mk16:m4urgi\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:30,HasBulletInBarrel:1b,AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_rk0\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_silencer_192\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_uh1\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_hk_slim_line\"}}}"),
            new GiveItem("HK416D",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:hk416d\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:30,HasBulletInBarrel:1b,AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:grip_192\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_lopro\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:muzzle_creaky_silencer\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_hk_slim_line\"}}}"),
            new GiveItem("M7战斗步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"classicr:ngsw_r_renewed\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:35,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:grip_rvg_railless\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_lopro\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:muzzle_creaky_silencer\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:scope_xm157\",ZoomNumber:4}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:b5_stock_sand\"}}}"),
            new GiveItem("G3步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:hk_g3\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:19,HasBulletInBarrel:1b,AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_vertical_military\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"mk16:aeg\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:scope_qmk152\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_carbon_bone_c5\"}}}"),
            new GiveItem("定制m4",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"mk16:m4\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:50,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:grip_192\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_ursus\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_moe\"}}}"),
            new GiveItem("猎杀匕首",
                    "/give @p lrtactical:melee{MeleeWeaponId:\"cs2_wt:tactical\"}"),
            new GiveItem("爪刀",
                    "/give @p lrtactical:melee{MeleeWeaponId:\"lrtactical:karambit\"}"),
            new GiveItem(".50左轮",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"classicr:colt_python\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:6,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}}}"),
            new GiveItem("AK74N",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"mk16:ak74n\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:45,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:grip_kac_sand\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_brake_trex\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_exp3\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_sba3\"}}}"),
            new GiveItem("RPK机枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:rpk\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:50,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_rotex5c\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"mk16:m2l\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_hk_slim_line\"}}}"),
            new GiveItem("M60重机枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"classicr:m60\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:175,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_2\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_silencer_192\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_uh1\"}}}"),
            new GiveItem("SR-3M",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:sr_3m\",GunFireMode:\"AUTO\",GunCurrentAmmoCount:44,HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:ammo_mod_hap\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_sr_3m_silencer\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:b5_stock_sand\"}}}"),
            new GiveItem("qbz-191",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:qbz_191\",GunCurrentAmmoCount:45,GunFireMode:\"AUTO\",HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_se_5\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_brake_cthulhu\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_carbon_bone_c5\"}}} 1"),
            new GiveItem("mcx突击步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:mcx_virtus\",GunCurrentAmmoCount:30,GunFireMode:\"AUTO\",HasBulletInBarrel:1b,AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_se_5\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_lopro\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:muzzle_creaky_silencer\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_uh1\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_carbon_bone_c5\"}}} 1"),
            new GiveItem("CAMG战斗步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:camg_krait\",GunCurrentAmmoCount:30,GunFireMode:\"AUTO\",HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:grip_kac_sand\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_exp3\"}}} 1"),
            new GiveItem("CSLR-43A步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:cslr_43a\",GunCurrentAmmoCount:45,GunFireMode:\"AUTO\",HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_vertical_military\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_nightstick\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:muzzle_silencer_knight_qd\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}}} 1"),
            new GiveItem("G36K步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"tacz:g36k\",GunCurrentAmmoCount:75,GunFireMode:\"AUTO\",HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_2\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:grip_rk6\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_lopro\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"ccrp:muzzle_silencer_192\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_coyote\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:stock_sba3\"}}} 1"),
            new GiveItem("V308突击步枪",
                    "/give @p tacz:modern_kinetic_gun{GunId:\"ccrp:v308\",GunCurrentAmmoCount:29,GunFireMode:\"AUTO\",HasBulletInBarrel:1b,AttachmentEXTENDED_MAG:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:extended_mag_1\"}},AttachmentGRIP:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:grip_kac_sand\"}},AttachmentLASER:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:laser_compact\"}},AttachmentMUZZLE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"mk16:aeg\"}},AttachmentSCOPE:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"tacz:sight_uh1\"}},AttachmentSTOCK:{Count:1b,id:\"tacz:attachment\",tag:{AttachmentId:\"classicr:b5_stock_sand\"}}} 1")
    );


    private GiveItemRegistry() {
    }

    /** 全部可给予物品（按物品.txt 顺序）。 */
    public static List<GiveItem> getItems() {
        return ITEMS;
    }

    /** 按物品名查找给予指令（不存在返回 empty）。 */
    public static Optional<GiveItem> getByName(String name) {
        for (GiveItem item : ITEMS) {
            if (item.name().equals(name)) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }
}
