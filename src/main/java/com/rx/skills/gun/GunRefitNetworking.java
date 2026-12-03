package com.rx.skills.gun;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

import com.rx.skills.RxSkillsMod;

import com.tacz.guns.api.item.attachment.AttachmentType;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 任意地点枪械改装专用网络通道（v1.6.11，协议 1）。
 * <p>
 * 与技能主通道分离，避免影响现有协议版本；仅在 TaCZ 存在时注册。
 * 数据包：
 * <ul>
 *   <li>C2S {@link RefitOpenPacket}：请求当前手持枪械的可安装配件列表；</li>
 *   <li>C2S {@link RefitActionPacket}：安装/卸下某个已注册配件；</li>
 *   <li>S2C {@link RefitListPacket}：配件列表 + 已安装槽位；</li>
 *   <li>S2C {@link RefitResultPacket}：改装结果 + 最新已安装槽位。</li>
 * </ul>
 */
public final class GunRefitNetworking {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RxSkillsMod.MOD_ID, "gun_refit"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private GunRefitNetworking() {
    }

    /** 注册全部数据包（commonSetup 的 enqueueWork 中调用）。 */
    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, RefitOpenPacket.class,
                RefitOpenPacket::encode, RefitOpenPacket::decode, RefitOpenPacket::handle);
        CHANNEL.registerMessage(id++, RefitActionPacket.class,
                RefitActionPacket::encode, RefitActionPacket::decode, RefitActionPacket::handle);
        CHANNEL.registerMessage(id++, RefitListPacket.class,
                RefitListPacket::encode, RefitListPacket::decode, RefitListPacket::handle);
        CHANNEL.registerMessage(id++, RefitResultPacket.class,
                RefitResultPacket::encode, RefitResultPacket::decode, RefitResultPacket::handle);
        RxSkillsMod.LOGGER.info("[RxRefit] 网络通道注册完成，共 {} 个数据包", id);
    }

    /** 向指定玩家发送 S2C 包。 */
    public static void send(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    // ==================== C2S ====================

    /** C2S：打开改装界面时请求列表。 */
    public static final class RefitOpenPacket {
        public RefitOpenPacket() {
        }

        public static void encode(RefitOpenPacket p, FriendlyByteBuf buf) {
        }

        public static RefitOpenPacket decode(FriendlyByteBuf buf) {
            return new RefitOpenPacket();
        }

        public static void handle(RefitOpenPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context context = ctxSupplier.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> GunRefitService.sendList(player));
            context.setPacketHandled(true);
        }
    }

    /** C2S：安装（install=true）或卸下（install=false）指定槽位的配件。 */
    public static final class RefitActionPacket {
        public final ResourceLocation attachmentId;
        public final AttachmentType type;
        public final boolean install;

        public RefitActionPacket(ResourceLocation attachmentId, AttachmentType type, boolean install) {
            this.attachmentId = attachmentId;
            this.type = type;
            this.install = install;
        }

        public static void encode(RefitActionPacket p, FriendlyByteBuf buf) {
            buf.writeResourceLocation(p.attachmentId);
            buf.writeEnum(p.type);
            buf.writeBoolean(p.install);
        }

        public static RefitActionPacket decode(FriendlyByteBuf buf) {
            return new RefitActionPacket(buf.readResourceLocation(),
                    buf.readEnum(AttachmentType.class), buf.readBoolean());
        }

        public static void handle(RefitActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context context = ctxSupplier.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> GunRefitService.apply(player, msg));
            context.setPacketHandled(true);
        }
    }

    // ==================== S2C ====================

    /** S2C：可安装配件列表与当前已安装槽位。 */
    public static final class RefitListPacket {
        public final boolean hasGun;
        public final boolean locked;
        public final int allowedMask;
        public final List<ResourceLocation> ids;
        public final List<AttachmentType> types;
        public final EnumMap<AttachmentType, ResourceLocation> installed;

        public RefitListPacket(boolean hasGun, boolean locked, int allowedMask,
                               List<ResourceLocation> ids, List<AttachmentType> types,
                               EnumMap<AttachmentType, ResourceLocation> installed) {
            this.hasGun = hasGun;
            this.locked = locked;
            this.allowedMask = allowedMask;
            this.ids = new ArrayList<>(ids);
            this.types = new ArrayList<>(types);
            this.installed = new EnumMap<>(AttachmentType.class);
            if (installed != null) {
                this.installed.putAll(installed);
            }
        }

        public static void encode(RefitListPacket p, FriendlyByteBuf buf) {
            buf.writeBoolean(p.hasGun);
            buf.writeBoolean(p.locked);
            buf.writeInt(p.allowedMask);
            buf.writeInt(p.ids.size());
            for (int i = 0; i < p.ids.size(); i++) {
                buf.writeResourceLocation(p.ids.get(i));
                buf.writeEnum(p.types.get(i));
            }
            writeInstalled(buf, p.installed);
        }

        public static RefitListPacket decode(FriendlyByteBuf buf) {
            boolean hasGun = buf.readBoolean();
            boolean locked = buf.readBoolean();
            int mask = buf.readInt();
            int count = buf.readInt();
            List<ResourceLocation> ids = new ArrayList<>(count);
            List<AttachmentType> types = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ids.add(buf.readResourceLocation());
                types.add(buf.readEnum(AttachmentType.class));
            }
            return new RefitListPacket(hasGun, locked, mask, ids, types, readInstalled(buf));
        }

        public static void handle(RefitListPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context context = ctxSupplier.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.GunRefitClient.onList(msg));
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：改装结果与最新已安装槽位。 */
    public static final class RefitResultPacket {
        public final boolean success;
        public final Component message;
        public final EnumMap<AttachmentType, ResourceLocation> installed;
        public final boolean hasGun;
        public final boolean locked;

        public RefitResultPacket(boolean success, Component message,
                                 EnumMap<AttachmentType, ResourceLocation> installed,
                                 boolean hasGun, boolean locked) {
            this.success = success;
            this.message = message;
            this.installed = new EnumMap<>(AttachmentType.class);
            if (installed != null) {
                this.installed.putAll(installed);
            }
            this.hasGun = hasGun;
            this.locked = locked;
        }

        public static void encode(RefitResultPacket p, FriendlyByteBuf buf) {
            buf.writeBoolean(p.success);
            buf.writeComponent(p.message);
            buf.writeBoolean(p.hasGun);
            buf.writeBoolean(p.locked);
            writeInstalled(buf, p.installed);
        }

        public static RefitResultPacket decode(FriendlyByteBuf buf) {
            boolean success = buf.readBoolean();
            Component message = buf.readComponent();
            boolean hasGun = buf.readBoolean();
            boolean locked = buf.readBoolean();
            return new RefitResultPacket(success, message, readInstalled(buf), hasGun, locked);
        }

        public static void handle(RefitResultPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context context = ctxSupplier.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.GunRefitClient.onResult(msg));
            }
            context.setPacketHandled(true);
        }
    }

    /** 按固定六槽顺序写「已安装配件」：present 布尔 + 资源位置。 */
    private static void writeInstalled(FriendlyByteBuf buf,
                                       EnumMap<AttachmentType, ResourceLocation> installed) {
        for (AttachmentType type : GunRefitService.TYPES) {
            ResourceLocation id = installed.get(type);
            buf.writeBoolean(id != null);
            if (id != null) {
                buf.writeResourceLocation(id);
            }
        }
    }

    private static EnumMap<AttachmentType, ResourceLocation> readInstalled(FriendlyByteBuf buf) {
        EnumMap<AttachmentType, ResourceLocation> installed = new EnumMap<>(AttachmentType.class);
        for (AttachmentType type : GunRefitService.TYPES) {
            if (buf.readBoolean()) {
                installed.put(type, buf.readResourceLocation());
            }
        }
        return installed;
    }
}
