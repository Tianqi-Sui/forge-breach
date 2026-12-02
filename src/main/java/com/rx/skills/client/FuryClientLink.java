package com.rx.skills.client;

import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 暴怒技能客户端联动（v1.1.8 新增，仅 SCP-912 角色生效）。
 * <p>
 * 由 S2C 读条包（tex=fury）触发 {@link #onFuryStart()}：
 * 记录当前武器槽（SCP-912 手枪），自动切换到背包里的近战武器 melee；
 * 15 秒（与读条时长一致）后由 {@link #tick()} 驱动：melee 已被服务端清除，
 * 自动切回原本的手枪（若原槽位被占用则重新搜索 SCP-912 手枪）。
 */
public final class FuryClientLink {
    /** 联动持续时长（毫秒），与暴怒读条 / 技能 15 秒一致 */
    private static final long FURY_DURATION_MS = 15_000L;

    /** 联动是否激活 */
    private static boolean active = false;
    /** 开启暴怒前记录的武器槽位 */
    private static int savedSlot = 0;
    /** 联动结束时间戳（毫秒） */
    private static long endMillis = 0L;

    private FuryClientLink() {
    }

    public static boolean isActive() {
        return active;
    }

    /** S2C 读条包（tex=fury）到达时调用：记录原武器槽，自动切换到 melee。 */
    public static void onFuryStart() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        Inventory inv = client.player.getInventory();
        savedSlot = inv.selected;
        int meleeSlot = findFirstSlot(inv, FuryClientLink::isFuryMelee);
        // 仅当 melee 在快捷栏（0~8）时才实际切换；主背包内则保持当前槽（give 默认优先放快捷栏空位）
        if (meleeSlot >= 0 && meleeSlot < 9) {
            inv.selected = meleeSlot;
        }
        active = true;
        endMillis = System.currentTimeMillis() + FURY_DURATION_MS;
    }

    /** 每客户端 tick 驱动：15 秒到期后切回 SCP-912 手枪（原武器槽，槽位被占用时重新搜索）。 */
    public static void tick() {
        if (!active) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            active = false;
            return;
        }
        if (System.currentTimeMillis() < endMillis) {
            return;
        }
        Inventory inv = client.player.getInventory();
        if (savedSlot >= 0 && savedSlot < 9 && !isFuryMelee(inv.getItem(savedSlot))) {
            inv.selected = savedSlot;
        } else {
            int gunSlot = findFirstSlot(inv, FuryClientLink::isScp912Gun);
            if (gunSlot >= 0 && gunSlot < 9) {
                inv.selected = gunSlot;
            } else {
                inv.selected = savedSlot;
            }
        }
        active = false;
    }

    /** 是否为暴怒给予的近战武器（lrtactical:melee + MeleeWeaponId cs2_wt:tactical）。 */
    private static boolean isFuryMelee(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return false;
        }
        if (!"lrtactical".equals(key.getNamespace()) || !"melee".equals(key.getPath())) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && "cs2_wt:tactical".equals(tag.getString("MeleeWeaponId"));
    }

    /** 是否为 SCP-912 手枪（tacz:modern_kinetic_gun + GunId tacz:timeless50）。 */
    private static boolean isScp912Gun(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return false;
        }
        if (!"tacz".equals(key.getNamespace()) || !"modern_kinetic_gun".equals(key.getPath())) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && "tacz:timeless50".equals(tag.getString("GunId"));
    }

    /** 返回 SCP-912 手枪所在槽位（0~35，快捷栏为 0~8）；未找到返回 -1。 */
    public static int getScp912GunSlot() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return -1;
        }
        return findFirstSlot(client.player.getInventory(), FuryClientLink::isScp912Gun);
    }

    /** 返回暴怒近战武器 melee 所在槽位（0~35，快捷栏为 0~8）；未找到返回 -1。 */
    public static int getFuryMeleeSlot() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return -1;
        }
        return findFirstSlot(client.player.getInventory(), FuryClientLink::isFuryMelee);
    }

    /** 全背包（主背包 + 快捷栏）搜索首个匹配物品槽位；未找到返回 -1。 */
    private static int findFirstSlot(Inventory inv, Predicate<ItemStack> predicate) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (predicate.test(inv.getItem(i))) {
                return i;
            }
        }
        return -1;
    }
}
