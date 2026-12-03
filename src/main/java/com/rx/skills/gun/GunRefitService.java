package com.rx.skills.gun;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.rx.skills.RxSkillsMod;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

/**
 * 任意地点枪械改装（v1.6.11）。
 * <p>
 * 服务端权威逻辑：
 * <ul>
 *   <li>打开界面时下发「当前手持枪械 + 全部已注册且该枪可安装的配件」列表；</li>
 *   <li>安装/卸下不检查、也不消耗玩家背包中的配件物品，直接写入枪械 NBT；</li>
 *   <li>安装前仍用 TaCZ 的 {@link IGun#allowAttachment} 校验，保证只会装上该枪械真正支持
 *       （tags 允许）的已注册配件；</li>
 *   <li>强制改装会绕过枪械的「配件锁定」；</li>
 *   <li>仅当配件是玩家自己带进改装界面的正品（非本模组免费安装）时，卸下/替换才把旧配件退回背包，
 *       避免正品配件凭空消失。</li>
 * </ul>
 * TaCZ 的 {@code installAttachment} 本身只负责写 NBT，不校验锁定、不消耗物品，正好可作为底座。
 */
public final class GunRefitService {
    /** 六个可改装槽位（与 TaCZ 的 AttachmentType 对应，NONE 不参与）。 */
    public static final AttachmentType[] TYPES = {
            AttachmentType.SCOPE,
            AttachmentType.MUZZLE,
            AttachmentType.STOCK,
            AttachmentType.GRIP,
            AttachmentType.LASER,
            AttachmentType.EXTENDED_MAG
    };

    /** 记录「本模组免费安装」的配件槽位，用于卸下时不退还物品、也不丢失玩家自带的正品。 */
    private static final String FREE_TAG = "RxForgeRefitFree";

    private GunRefitService() {
    }

    /** C2S 打开界面：收集并下发可以安装到当前手持枪械的全部已注册配件。 */
    public static void sendList(ServerPlayer player) {
        ItemStack gunStack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(gunStack);
        EnumMap<AttachmentType, ResourceLocation> installed = collectInstalled(gun, gunStack);
        if (gun == null) {
            GunRefitNetworking.send(player, new GunRefitNetworking.RefitListPacket(
                    false, false, 0, List.of(), List.of(), installed));
            return;
        }

        // id 与 type 必须成对排序，否则客户端拿到的「配件类型」会与 id 错位
        List<Map.Entry<ResourceLocation, AttachmentType>> allowed = new ArrayList<>();
        for (Map.Entry<ResourceLocation, CommonAttachmentIndex> entry
                : TimelessAPI.getAllCommonAttachmentIndex()) {
            CommonAttachmentIndex index = entry.getValue();
            AttachmentType type = index == null ? null : index.getType();
            if (type == null || type == AttachmentType.NONE) {
                continue;
            }
            ItemStack attachment = AttachmentItemBuilder.create().setId(entry.getKey()).build();
            if (!gun.allowAttachment(gunStack, attachment)) {
                continue;
            }
            allowed.add(Map.entry(entry.getKey(), type));
        }
        allowed.sort(Comparator.comparing(e -> e.getKey().toString()));
        List<ResourceLocation> ids = new ArrayList<>(allowed.size());
        List<AttachmentType> types = new ArrayList<>(allowed.size());
        for (Map.Entry<ResourceLocation, AttachmentType> entry : allowed) {
            ids.add(entry.getKey());
            types.add(entry.getValue());
        }

        int mask = allowedTypeMask(gun, gunStack);
        boolean locked = gun.hasAttachmentLock(gunStack);
        GunRefitNetworking.send(player, new GunRefitNetworking.RefitListPacket(
                true, locked, mask, ids, types, installed));
        RxSkillsMod.LOGGER.info("[RxRefit] 下发改装列表: gun={}, 可安装配件={}, 已安装槽位={}, 锁定={}",
                gun.getGunId(gunStack), ids.size(), installed.size(), locked);
    }

    /** C2S 改装动作：安装或卸下，全部校验在服务端完成。 */
    public static void apply(ServerPlayer player, GunRefitNetworking.RefitActionPacket msg) {
        ItemStack gunStack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) {
            reply(player, null, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.no_gun"));
            return;
        }
        if (msg.type == null || msg.type == AttachmentType.NONE) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.type_mismatch"));
            return;
        }
        if (msg.install) {
            install(player, gunStack, gun, msg);
        } else {
            unload(player, gunStack, gun, msg);
        }
    }

    private static void install(ServerPlayer player, ItemStack gunStack, IGun gun,
                                GunRefitNetworking.RefitActionPacket msg) {
        if (msg.attachmentId == null) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.unknown"));
            return;
        }
        Optional<CommonAttachmentIndex> index = TimelessAPI.getCommonAttachmentIndex(msg.attachmentId);
        if (index.isEmpty()) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.unknown"));
            return;
        }
        ItemStack attachment = AttachmentItemBuilder.create().setId(msg.attachmentId).build();
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
        if (iAttachment == null) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.unknown"));
            return;
        }
        AttachmentType actualType = iAttachment.getType(attachment);
        if (actualType == null || actualType == AttachmentType.NONE || actualType != msg.type) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.type_mismatch"));
            return;
        }
        // 关键校验：只允许该枪械真正支持（TaCZ 附件 tags）的已注册配件
        if (!gun.allowAttachment(gunStack, attachment)) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.incompatible"));
            return;
        }

        ItemStack old = gun.getAttachment(gunStack, msg.type);
        ResourceLocation oldId = gun.getAttachmentId(gunStack, msg.type);
        boolean oldWasFree = !old.isEmpty() && isFree(gunStack, msg.type, oldId);

        gun.installAttachment(gunStack, attachment);
        AttachmentPropertyManager.postChangeEvent(player, gunStack);
        if (msg.type == AttachmentType.EXTENDED_MAG) {
            gun.dropAllAmmo(player, gunStack);
        }

        // 旧配件：免费安装的直接丢弃（否则会凭空产出物品）；玩家自带的正品退回背包/掉落
        if (!old.isEmpty() && !oldWasFree) {
            returnToPlayer(player, old);
        }
        setFree(gunStack, msg.type, msg.attachmentId);

        player.inventoryMenu.broadcastChanges();
        reply(player, gun, gunStack, true,
                Component.translatable("gui.neoncmrx.refit.msg.installed", attachmentName(msg.attachmentId)));
    }

    private static void unload(ServerPlayer player, ItemStack gunStack, IGun gun,
                               GunRefitNetworking.RefitActionPacket msg) {
        ItemStack current = gun.getAttachment(gunStack, msg.type);
        if (current.isEmpty()) {
            reply(player, gun, gunStack, false, Component.translatable("gui.neoncmrx.refit.msg.empty_slot"));
            return;
        }
        ResourceLocation removedId = gun.getAttachmentId(gunStack, msg.type);
        boolean wasFree = isFree(gunStack, msg.type, removedId);

        gun.unloadAttachment(gunStack, msg.type);
        AttachmentPropertyManager.postChangeEvent(player, gunStack);
        if (msg.type == AttachmentType.EXTENDED_MAG) {
            gun.dropAllAmmo(player, gunStack);
        }
        if (!wasFree) {
            returnToPlayer(player, current);
        }
        clearFree(gunStack, msg.type);

        player.inventoryMenu.broadcastChanges();
        reply(player, gun, gunStack, true,
                Component.translatable("gui.neoncmrx.refit.msg.unloaded", attachmentName(removedId)));
    }

    /**
     * 服务端安全的配件显示名：只读取公共索引（{@code AttachmentIndexPOJO.name}，语言键或字面名），
     * 不调用 {@code ItemStack.getHoverName()}——TaCZ 的 AttachmentItem  getName 会访问客户端索引，
     * 专用服务器上会触发 NoClassDefFoundError。
     */
    public static Component attachmentName(ResourceLocation id) {
        if (id == null) {
            return Component.literal("?");
        }
        return TimelessAPI.getCommonAttachmentIndex(id)
                .map(index -> {
                    String name = index.getPojo() == null ? null : index.getPojo().getName();
                    return name == null || name.isEmpty()
                            ? Component.literal(id.toString())
                            : Component.translatable(name);
                })
                .orElse(Component.literal(id.toString()));
    }

    /** 读取枪械当前六个槽位的已安装配件 ID（空槽位不写入）。 */
    public static EnumMap<AttachmentType, ResourceLocation> collectInstalled(IGun gun, ItemStack gunStack) {
        EnumMap<AttachmentType, ResourceLocation> installed = new EnumMap<>(AttachmentType.class);
        if (gun == null) {
            return installed;
        }
        for (AttachmentType type : TYPES) {
            ResourceLocation id = gun.getAttachmentId(gunStack, type);
            if (id != null && !DefaultAssets.isEmptyAttachmentId(id)) {
                installed.put(type, id);
            }
        }
        return installed;
    }

    /** 枪械数据里允许的槽位位掩码（bit = type.ordinal()）。 */
    public static int allowedTypeMask(IGun gun, ItemStack gunStack) {
        int mask = 0;
        if (gun == null) {
            return mask;
        }
        for (AttachmentType type : TYPES) {
            if (gun.allowAttachmentType(gunStack, type)) {
                mask |= 1 << type.ordinal();
            }
        }
        return mask;
    }

    private static void reply(ServerPlayer player, IGun gun, ItemStack gunStack,
                              boolean success, Component message) {
        player.displayClientMessage(message, true);
        EnumMap<AttachmentType, ResourceLocation> installed = collectInstalled(gun, gunStack);
        boolean hasGun = gun != null;
        boolean locked = hasGun && gun.hasAttachmentLock(gunStack);
        GunRefitNetworking.send(player, new GunRefitNetworking.RefitResultPacket(
                success, message, installed, hasGun, locked));
        RxSkillsMod.LOGGER.info("[RxRefit] {}: player={}, msg={}",
                success ? "成功" : "失败", player.getName().getString(), message.getString());
    }

    /** 把正品配件退回背包；背包满则掉落在玩家脚下。 */
    private static void returnToPlayer(ServerPlayer player, ItemStack stack) {
        ItemStack copy = stack.copy();
        if (!player.getInventory().add(copy)) {
            player.drop(copy, false);
        }
    }

    private static boolean isFree(ItemStack gunStack, AttachmentType type, ResourceLocation id) {
        if (id == null) {
            return false;
        }
        CompoundTag tag = gunStack.getTag();
        if (tag == null || !tag.contains(FREE_TAG, Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag freeTag = tag.getCompound(FREE_TAG);
        return freeTag.contains(type.name(), Tag.TAG_STRING)
                && id.toString().equals(freeTag.getString(type.name()));
    }

    private static void setFree(ItemStack gunStack, AttachmentType type, ResourceLocation id) {
        if (id == null) {
            return;
        }
        CompoundTag tag = gunStack.getOrCreateTag();
        CompoundTag freeTag = tag.contains(FREE_TAG, Tag.TAG_COMPOUND)
                ? tag.getCompound(FREE_TAG) : new CompoundTag();
        freeTag.putString(type.name(), id.toString());
        tag.put(FREE_TAG, freeTag);
    }

    private static void clearFree(ItemStack gunStack, AttachmentType type) {
        CompoundTag tag = gunStack.getTag();
        if (tag == null || !tag.contains(FREE_TAG, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag freeTag = tag.getCompound(FREE_TAG);
        freeTag.remove(type.name());
        if (freeTag.size() == 0) {
            tag.remove(FREE_TAG);
        } else {
            tag.put(FREE_TAG, freeTag);
        }
    }
}
