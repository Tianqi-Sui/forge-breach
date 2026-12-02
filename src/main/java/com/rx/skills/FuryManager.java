package com.rx.skills;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 暴怒技能服务端状态机（v1.1.8 新增）。
 * <p>
 * 开启（{@link #onActivate(ServerPlayer)}）：给玩家附加速度 III、抗性 III、伤害吸收 X、
 * 力量 XV（均为 15 秒 = 300 tick），给予近战武器 melee（复用给予物品里 melee 的指令，
 * lrtactical:melee + MeleeWeaponId cs2_wt:css），并下发 S2C 读条动画包
 * （WorkBarHud：图标=fury，title=杀光他们!!!，时长=15 秒）。
 * <p>
 * 到期（{@link #tick(MinecraftServer)}，读条结束即 15 秒结束）：清除上述四种效果、
 * 清除玩家背包里的 melee，并移除状态记录。
 */
public final class FuryManager {
    private static final FuryManager INSTANCE = new FuryManager();

    /** 技能持续时间（刻），15 秒 = 300 tick（与读条时长一致） */
    private static final int DURATION_TICKS = 20 * 15;

    /** 速度提升 III（amplifier 2） */
    private static final int SPEED_AMPLIFIER = 2;
    /** 抗性提升 III（amplifier 2） */
    private static final int RESISTANCE_AMPLIFIER = 2;
    /** 伤害吸收 X（amplifier 9） */
    private static final int ABSORPTION_AMPLIFIER = 9;
    /** 力量 XV（amplifier 14） */
    private static final int STRENGTH_AMPLIFIER = 14;

    /** 暴怒时给予的近战武器 id（lrtactical:melee） */
    private static final String MELEE_ITEM_ID = "lrtactical:melee";
    /** 近战武器 NBT 标识 */
    private static final String MELEE_WEAPON_ID = "cs2_wt:css";

    /** 读条 title */
    private static final String FURY_TITLE = "杀光他们!!!";

    /** 玩家 UUID -> 暴怒结束的服务器 tick */
    private final Map<UUID, Integer> endTickByPlayer = new ConcurrentHashMap<>();

    private FuryManager() {
    }

    public static FuryManager getInstance() {
        return INSTANCE;
    }

    /** 该玩家是否正处于暴怒状态。 */
    public boolean isActive(UUID playerId) {
        return endTickByPlayer.containsKey(playerId);
    }

    /** 开启暴怒（服务端技能激活入口）。 */
    public void onActivate(ServerPlayer player) {
        UUID uuid = player.getUUID();
        if (endTickByPlayer.containsKey(uuid)) {
            player.displayClientMessage(Component.literal("§c【暴怒】暴怒已激活，15 秒结束后才能再次开启"), true);
            return;
        }

        // 1. 附加四种强化效果（速度III / 抗性III / 伤害吸收X / 力量XV），持续 15 秒
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                DURATION_TICKS, SPEED_AMPLIFIER, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                DURATION_TICKS, RESISTANCE_AMPLIFIER, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,
                DURATION_TICKS, ABSORPTION_AMPLIFIER, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,
                DURATION_TICKS, STRENGTH_AMPLIFIER, false, false, true));

        // 2. 给予近战武器 melee（由服务器控制台执行，@p 替换为当前玩家名）
        ServerCommandUtil.runForPlayer(player.server, player,
                "give @p lrtactical:melee{MeleeWeaponId:\"cs2_wt:tactical\"}");

        // 3. 记录到期 tick，驱动 15 秒后清除
        endTickByPlayer.put(uuid, player.server.getTickCount() + DURATION_TICKS);

        // 4. 下发 S2C 读条动画（WorkBarHud：图标=暴怒，title=杀光他们!!!，时长=15 秒）
        SkillsNetworking.sendRunWorkStart(player, 15, FurySkill.SKILL_ID, FURY_TITLE);

        player.displayClientMessage(Component.literal(
                "§6【暴怒】已激活！速度III、抗性III、伤害吸收X、力量XV（15 秒），已装备近战武器"), true);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 开启暴怒，效果持续 15 秒", player.getName().getString());
    }

    /** 服务端每 tick 驱动：到期玩家清除效果与 melee。 */
    public void tick(MinecraftServer server) {
        if (endTickByPlayer.isEmpty()) {
            return;
        }
        long now = server.getTickCount();
        List<UUID> expired = new ArrayList<>();
        for (Map.Entry<UUID, Integer> e : endTickByPlayer.entrySet()) {
            if (now >= e.getValue()) {
                expired.add(e.getKey());
            }
        }
        for (UUID uuid : expired) {
            expire(server, uuid);
        }
    }

    /** 暴怒到期：清除效果、清除 melee、移除状态记录。 */
    private void expire(MinecraftServer server, UUID uuid) {
        endTickByPlayer.remove(uuid);
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player == null) {
            return;
        }
        player.removeEffect(MobEffects.MOVEMENT_SPEED);
        player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        player.removeEffect(MobEffects.ABSORPTION);
        player.removeEffect(MobEffects.DAMAGE_BOOST);
        removeFuryMelee(player);
        player.displayClientMessage(Component.literal("§7【暴怒】效果结束，已清除强化状态与近战武器"), true);
        RxSkillsMod.LOGGER.info("[RxSkills] {} 暴怒结束，清除效果与 melee", player.getName().getString());
    }

    /** 清除玩家背包（主背包 + 快捷栏）里本次暴怒给予的 melee。 */
    private void removeFuryMelee(ServerPlayer player) {
        Item meleeItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation("lrtactical", "melee"));
        if (meleeItem == null || meleeItem == net.minecraft.world.item.Items.AIR) {
            return;
        }
        Inventory inv = player.getInventory();
        boolean changed = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.getItem() == meleeItem && isFuryMelee(stack)) {
                inv.setItem(i, ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) {
            player.inventoryMenu.broadcastChanges();
        }
    }

    /** 是否为本技能给予的 melee（NBT MeleeWeaponId=cs2_wt:tactical）。 */
    private static boolean isFuryMelee(ItemStack stack) {
        if (stack.getTag() == null) {
            return false;
        }
        return MELEE_WEAPON_ID.equals(stack.getTag().getString("MeleeWeaponId"));
    }

    /** 清除玩家暴怒状态（改角色/退出时调用）。 */
    public void remove(UUID playerId) {
        endTickByPlayer.remove(playerId);
    }
}
