package com.rx.skills.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import com.rx.skills.EntryAnimKind;
import com.rx.skills.RoleAssignmentService;
import com.rx.skills.SupportRefreshManager;
import com.rx.skills.ArmedManager;
import com.rx.skills.ArmedSkill;
import com.rx.skills.ClaymoreManager;
import com.rx.skills.ClaymoreSkill;
import com.rx.skills.ElbowStrikeManager;
import com.rx.skills.FuryManager;
import com.rx.skills.GiveItemRegistry;
import com.rx.skills.InvisibilityCloakManager;
import com.rx.skills.PlayerRoleManager;
import com.rx.skills.PlayerSkillManager;
import com.rx.skills.PositionHackManager;
import com.rx.skills.RoleItemRegistry;
import com.rx.skills.RoleRegistry;
import com.rx.skills.RxSkillsMod;
import com.rx.skills.Scp173Manager;
import com.rx.skills.SentryTurretManager;
import com.rx.skills.SentryTurretSkill;
import com.rx.skills.ServerCommandUtil;
import com.rx.skills.Skill;
import com.rx.skills.SkillCooldownManager;
import com.rx.skills.SkillRegistry;
import com.rx.skills.SoundPlayRegistry;
import com.rx.skills.SoundPlayService;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.world.item.ItemStack;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 技能网络通信（Forge 1.20.1 移植版，行为与 Fabric 版完全一致）。
 * <p>
 * 使用 Forge SimpleChannel 统一注册全部数据包，方向由包类型决定：
 * <ul>
 *   <li>C2S：技能激活、添加技能、同步请求、SCP-173 眨眼、移除技能、设置角色；</li>
 *   <li>S2C：冷却开始、技能同步、心流开始/结束、冷却清除、角色同步。</li>
 * </ul>
 * 服务端权威逻辑与 Fabric 版一一对应：激活校验/冷却检查/添加/移除/角色设置/广播同步。
 */
public final class SkillsNetworking {
    /** 网络通道版本协议（简单版本字符串） */
    private static final String PROTOCOL_VERSION = "6";

    /** 唯一通道：neoncmrx:main */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RxSkillsMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private SkillsNetworking() {
    }

    /** 注册全部数据包（commonSetup 的 enqueueWork 中调用，必须在注册表并发窗口内）。 */
    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, ActivatePacket.class,
                ActivatePacket::encode, ActivatePacket::decode, ActivatePacket::handle);
        CHANNEL.registerMessage(id++, AddSkillPacket.class,
                AddSkillPacket::encode, AddSkillPacket::decode, AddSkillPacket::handle);
        CHANNEL.registerMessage(id++, RequestSyncPacket.class,
                RequestSyncPacket::encode, RequestSyncPacket::decode, RequestSyncPacket::handle);
        CHANNEL.registerMessage(id++, Scp173BlinkPacket.class,
                Scp173BlinkPacket::encode, Scp173BlinkPacket::decode, Scp173BlinkPacket::handle);
        CHANNEL.registerMessage(id++, RemoveSkillPacket.class,
                RemoveSkillPacket::encode, RemoveSkillPacket::decode, RemoveSkillPacket::handle);
        CHANNEL.registerMessage(id++, SetRolePacket.class,
                SetRolePacket::encode, SetRolePacket::decode, SetRolePacket::handle);
        CHANNEL.registerMessage(id++, GiveItemPacket.class,
                GiveItemPacket::encode, GiveItemPacket::decode, GiveItemPacket::handle);
        CHANNEL.registerMessage(id++, CooldownStartPacket.class,
                CooldownStartPacket::encode, CooldownStartPacket::decode, CooldownStartPacket::handle);
        CHANNEL.registerMessage(id++, CooldownClearPacket.class,
                CooldownClearPacket::encode, CooldownClearPacket::decode, CooldownClearPacket::handle);
        CHANNEL.registerMessage(id++, SkillSyncPacket.class,
                SkillSyncPacket::encode, SkillSyncPacket::decode, SkillSyncPacket::handle);
        CHANNEL.registerMessage(id++, RoleSyncPacket.class,
                RoleSyncPacket::encode, RoleSyncPacket::decode, RoleSyncPacket::handle);
        CHANNEL.registerMessage(id++, FlowStartPacket.class,
                FlowStartPacket::encode, FlowStartPacket::decode, FlowStartPacket::handle);
        CHANNEL.registerMessage(id++, FlowEndPacket.class,
                FlowEndPacket::encode, FlowEndPacket::decode, FlowEndPacket::handle);
        CHANNEL.registerMessage(id++, Scp173StatePacket.class,
                Scp173StatePacket::encode, Scp173StatePacket::decode, Scp173StatePacket::handle);
        CHANNEL.registerMessage(id++, RunWorkStartPacket.class,
                RunWorkStartPacket::encode, RunWorkStartPacket::decode, RunWorkStartPacket::handle);
        CHANNEL.registerMessage(id++, ArmedChargesPacket.class,
                ArmedChargesPacket::encode, ArmedChargesPacket::decode, ArmedChargesPacket::handle);
        // v1.2.8 修复：补注册哨戒炮台剩余次数包（此前漏注册导致 S2C 发送失败、客户端角标与灰层不实时刷新）
        CHANNEL.registerMessage(id++, SentryChargesPacket.class,
                SentryChargesPacket::encode, SentryChargesPacket::decode, SentryChargesPacket::handle);
        // v1.3.1：诡雷剩余次数包（放置减次/回收加次后 S2C 同步客户端角标与 0 次禁用灰层）
        CHANNEL.registerMessage(id++, ClaymoreChargesPacket.class,
                ClaymoreChargesPacket::encode, ClaymoreChargesPacket::decode, ClaymoreChargesPacket::handle);
        // v1.3.6：广播请求包（C2S，控制面板「管理广播」发送）与广播包（S2C，服务端全服下发）
        CHANNEL.registerMessage(id++, BroadcastSendPacket.class,
                BroadcastSendPacket::encode, BroadcastSendPacket::decode, BroadcastSendPacket::handle);
        CHANNEL.registerMessage(id++, BroadcastPacket.class,
                BroadcastPacket::encode, BroadcastPacket::decode, BroadcastPacket::handle);
        // v1.6.8：控制面板「音效播放」请求（C2S，音效 id + 目标选择器/玩家名）
        CHANNEL.registerMessage(id++, SoundPlayPacket.class,
                SoundPlayPacket::encode, SoundPlayPacket::decode, SoundPlayPacket::handle);
        // v1.4.9：服务端 OP 权限同步包（S2C，每秒一次；客户端据此决定 M 键控制面板是否可打开）
        CHANNEL.registerMessage(id++, PanelAccessPacket.class,
                PanelAccessPacket::encode, PanelAccessPacket::decode, PanelAccessPacket::handle);
        // v1.5.0：隐身斗篷倒计时开始/结束（S2C）与左键/再次按键取消（C2S）
        CHANNEL.registerMessage(id++, InvisibilityStartPacket.class,
                InvisibilityStartPacket::encode, InvisibilityStartPacket::decode, InvisibilityStartPacket::handle);
        CHANNEL.registerMessage(id++, InvisibilityEndPacket.class,
                InvisibilityEndPacket::encode, InvisibilityEndPacket::decode, InvisibilityEndPacket::handle);
        CHANNEL.registerMessage(id++, InvisibilityCancelPacket.class,
                InvisibilityCancelPacket::encode, InvisibilityCancelPacket::decode, InvisibilityCancelPacket::handle);
        // v1.6.0：支援刷新（C2S）与入场动画（S2C）
        CHANNEL.registerMessage(id++, SupportRefreshPacket.class,
                SupportRefreshPacket::encode, SupportRefreshPacket::decode, SupportRefreshPacket::handle);
        CHANNEL.registerMessage(id++, EntryAnimPacket.class,
                EntryAnimPacket::encode, EntryAnimPacket::decode, EntryAnimPacket::handle);
        RxSkillsMod.LOGGER.info("[RxSkills] 网络通道注册完成，共 {} 个数据包", id);
    }

    /** 控制面板/管理包服务端兜底：只有 OP（permission level >= 2）能执行。 */
    private static boolean requireOperator(ServerPlayer player, String area) {
        if (player.hasPermissions(2)) {
            return true;
        }
        player.displayClientMessage(Component.literal("§c【" + area + "】仅服务器 OP 可使用控制面板"), true);
        return false;
    }

    // ==================== C2S 包 ====================

    /** C2S：技能激活请求（槽位号）。 */
    public static final class ActivatePacket {
        final int slot;

        public ActivatePacket(int slot) {
            this.slot = slot;
        }

        static void encode(ActivatePacket p, FriendlyByteBuf buf) {
            buf.writeInt(p.slot);
        }

        static ActivatePacket decode(FriendlyByteBuf buf) {
            return new ActivatePacket(buf.readInt());
        }

        static void handle(ActivatePacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                RxSkillsMod.LOGGER.info("[RxSkills] 服务端收到技能激活请求: slot={}, player={}",
                        msg.slot, player.getName().getString());
                activateSkill(player, msg.slot);
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：添加技能请求（目标玩家名 + 技能 id）。 */
    public static final class AddSkillPacket {
        final String targetName;
        final String skillId;

        public AddSkillPacket(String targetName, String skillId) {
            this.targetName = targetName;
            this.skillId = skillId;
        }

        static void encode(AddSkillPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.targetName);
            buf.writeUtf(p.skillId);
        }

        static AddSkillPacket decode(FriendlyByteBuf buf) {
            return new AddSkillPacket(buf.readUtf(32767), buf.readUtf(32767));
        }

        static void handle(AddSkillPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                MinecraftServer server = player.server;
                ServerPlayer target = server.getPlayerList().getPlayerByName(msg.targetName);
                if (target == null) {
                    player.displayClientMessage(Component.literal("§c【技能管理】目标玩家 " + msg.targetName + " 不在线"), true);
                    return;
                }
                if (!requireOperator(player, "技能管理")) {
                    return;
                }
                int result = PlayerSkillManager.getInstance().addSkill(target.getUUID(), msg.skillId);
                switch (result) {
                    case 0 -> {
                        // v1.1.5：重新添加同技能时清除该技能既有冷却，冷却重置为 0、可立即使用（服务端 + S2C 同步客户端）
                        SkillCooldownManager.getInstance().clearCooldown(target.getUUID(), msg.skillId);
                        sendCooldownClear(target, msg.skillId);
                        target.displayClientMessage(Component.literal("§a【技能管理】你获得了新技能：" + msg.skillId), true);
                        player.displayClientMessage(Component.literal("§a【技能管理】已为 " + msg.targetName + " 添加技能 " + msg.skillId), true);
                        if (ArmedSkill.SKILL_ID.equals(msg.skillId)) {
                            // v1.2.1：添加/重新添加武装技能时服务端重置次数为满次 6，并同步客户端角标
                            ArmedManager.getInstance().resetCharges(target.getUUID());
                            sendArmedCharges(target, ArmedManager.getInstance().getCharges(target.getUUID()));
                        }
                        if (SentryTurretSkill.SKILL_ID.equals(msg.skillId)) {
                            // v1.2.7：添加/重新添加哨戒炮台技能时服务端重置次数为满次 1，并同步客户端角标
                            SentryTurretManager.getInstance().resetCharges(target.getUUID());
                            sendSentryCharges(target, SentryTurretManager.getInstance().getCharges(target.getUUID()));
                        }
                        if (ClaymoreSkill.SKILL_ID.equals(msg.skillId)) {
                            // v1.3.1：添加/重新添加诡雷技能时服务端重置次数为满次 3，并同步客户端角标
                            ClaymoreManager.getInstance().resetCharges(target.getUUID());
                            sendClaymoreCharges(target, ClaymoreManager.getInstance().getCharges(target.getUUID()));
                        }
                        broadcastSync(server);
                    }
                    case 1 -> player.displayClientMessage(Component.literal("§c【技能管理】技能 " + msg.skillId + " 不存在"), true);
                    case 2 -> player.displayClientMessage(Component.literal("§c【技能管理】" + msg.targetName + " 已拥有技能 " + msg.skillId), true);
                    case 3 -> player.displayClientMessage(Component.literal("§c【技能管理】无法添加，" + SkillRegistry.MAX_SKILLS + " 个技能槽已满（右键删除已有技能可空出槽位）"), true);
                    default -> {
                    }
                }
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：技能分配同步请求（管理页打开时，拉取全部在线玩家技能与角色）。 */
    public static final class RequestSyncPacket {
        public RequestSyncPacket() {
        }

        static void encode(RequestSyncPacket p, FriendlyByteBuf buf) {
        }

        static RequestSyncPacket decode(FriendlyByteBuf buf) {
            return new RequestSyncPacket();
        }

        static void handle(RequestSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                if (!requireOperator(player, "控制面板")) {
                    return;
                }
                sendSyncTo(player);
                sendRoleSyncTo(player);
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：SCP-173 眨眼瞬移请求（鼠标右键）。 */
    public static final class Scp173BlinkPacket {
        public Scp173BlinkPacket() {
        }

        static void encode(Scp173BlinkPacket p, FriendlyByteBuf buf) {
        }

        static Scp173BlinkPacket decode(FriendlyByteBuf buf) {
            return new Scp173BlinkPacket();
        }

        static void handle(Scp173BlinkPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> Scp173Manager.getInstance().onBlinkAction(player));
            context.setPacketHandled(true);
        }
    }

    /** C2S：移除技能请求（目标玩家名 + 槽位，右键删除，后续技能前移补位）。 */
    public static final class RemoveSkillPacket {
        final String targetName;
        final int slot;

        public RemoveSkillPacket(String targetName, int slot) {
            this.targetName = targetName;
            this.slot = slot;
        }

        static void encode(RemoveSkillPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.targetName);
            buf.writeInt(p.slot);
        }

        static RemoveSkillPacket decode(FriendlyByteBuf buf) {
            return new RemoveSkillPacket(buf.readUtf(32767), buf.readInt());
        }

        static void handle(RemoveSkillPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                MinecraftServer server = player.server;
                ServerPlayer target = server.getPlayerList().getPlayerByName(msg.targetName);
                if (target == null) {
                    player.displayClientMessage(Component.literal("§c【技能管理】目标玩家 " + msg.targetName + " 不在线"), true);
                    return;
                }
                if (!requireOperator(player, "技能管理")) {
                    return;
                }
                Optional<String> removedSkillId = PlayerSkillManager.getInstance().getSkillIdAt(target.getUUID(), msg.slot);
                int result = PlayerSkillManager.getInstance().removeSkill(target.getUUID(), msg.slot);
                if (result == 0) {
                    removedSkillId.ifPresent(id -> {
                        SkillCooldownManager.getInstance().clearCooldown(target.getUUID(), id);
                        sendCooldownClear(target, id);
                    });
                    target.displayClientMessage(Component.literal("§a【技能管理】技能槽 " + msg.slot + " 已移除（后续技能前移补位）"), true);
                    player.displayClientMessage(Component.literal("§a【技能管理】已为 " + msg.targetName + " 移除技能槽 " + msg.slot), true);
                    broadcastSync(server);
                } else {
                    player.displayClientMessage(Component.literal("§c【技能管理】" + msg.targetName + " 无该槽位技能，无法移除"), true);
                }
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：设置角色请求（目标玩家名 + 角色名，管理面板“修改角色”大选项）。 */
    public static final class SetRolePacket {
        final String targetName;
        final String role;

        public SetRolePacket(String targetName, String role) {
            this.targetName = targetName;
            this.role = role;
        }

        static void encode(SetRolePacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.targetName);
            buf.writeUtf(p.role);
        }

        static SetRolePacket decode(FriendlyByteBuf buf) {
            return new SetRolePacket(buf.readUtf(32767), buf.readUtf(32767));
        }

        static void handle(SetRolePacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                MinecraftServer server = player.server;
                ServerPlayer target = server.getPlayerList().getPlayerByName(msg.targetName);
                if (target == null) {
                    player.displayClientMessage(Component.literal("§c【角色管理】目标玩家 " + msg.targetName + " 不在线"), true);
                    return;
                }
                if (!requireOperator(player, "角色管理")) {
                    return;
                }
                if (!RoleRegistry.isKnown(msg.role)) {
                    player.displayClientMessage(Component.literal("§c【角色管理】未知角色：" + msg.role), true);
                    return;
                }
                if (!RoleAssignmentService.assignRole(server, target, msg.role)) {
                    player.displayClientMessage(Component.literal("§c【角色管理】角色分配失败：" + msg.role), true);
                    return;
                }
                // 刷新角色纸 + 广播技能/角色同步由分配服务与调用方完成
                target.displayClientMessage(Component.literal("§a【角色管理】你的角色已变更为：" + msg.role + "（背包与技能已重置）"), true);
                player.displayClientMessage(Component.literal("§a【角色管理】已为 " + msg.targetName + " 设置角色 " + msg.role), true);
                broadcastSync(server);
                broadcastRoleSync(server);
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：给予物品请求（目标玩家名 + 物品名，控制面板“给予物品”大选项）。 */
    public static final class GiveItemPacket {
        final String targetName;
        final String itemName;

        public GiveItemPacket(String targetName, String itemName) {
            this.targetName = targetName;
            this.itemName = itemName;
        }

        static void encode(GiveItemPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.targetName);
            buf.writeUtf(p.itemName);
        }

        static GiveItemPacket decode(FriendlyByteBuf buf) {
            return new GiveItemPacket(buf.readUtf(32767), buf.readUtf(32767));
        }

        static void handle(GiveItemPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                MinecraftServer server = player.server;
                ServerPlayer target = server.getPlayerList().getPlayerByName(msg.targetName);
                if (target == null) {
                    player.displayClientMessage(Component.literal("§c【给予物品】目标玩家 " + msg.targetName + " 不在线"), true);
                    return;
                }
                if (!requireOperator(player, "给予物品")) {
                    return;
                }
                GiveItemRegistry.getByName(msg.itemName).ifPresentOrElse(item -> {
                    // 由服务器控制台执行；@p 替换为面板选中的目标玩家名
                    ServerCommandUtil.runForPlayer(server, target, item.command());
                    target.displayClientMessage(Component.literal("§a【给予物品】你获得了 " + msg.itemName), true);
                    player.displayClientMessage(Component.literal("§a【给予物品】已为 " + msg.targetName + " 给予 " + msg.itemName), true);
                    RxSkillsMod.LOGGER.info("[RxSkills] 给予物品: item={}, target={}", msg.itemName, msg.targetName);
                }, () -> player.displayClientMessage(Component.literal("§c【给予物品】未知物品：" + msg.itemName), true));
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：支援刷新请求（CI / GOC，控制面板「支援刷新」大选项）。 */
    public static final class SupportRefreshPacket {
        final String squadId;

        public SupportRefreshPacket(String squadId) {
            this.squadId = squadId;
        }

        static void encode(SupportRefreshPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.squadId);
        }

        static SupportRefreshPacket decode(FriendlyByteBuf buf) {
            return new SupportRefreshPacket(buf.readUtf(32767));
        }

        static void handle(SupportRefreshPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                if (!requireOperator(player, "支援刷新")) {
                    return;
                }
                if (!SupportRefreshManager.isKnownSquad(msg.squadId)) {
                    player.displayClientMessage(Component.literal("§c【支援刷新】未知编队：" + msg.squadId), true);
                    return;
                }
                SupportRefreshManager.refresh(player.server, player, msg.squadId);
            });
            context.setPacketHandled(true);
        }
    }

    // ==================== S2C 包 ====================

    /** S2C：播放/停止入场动画（EntryAnims 移植）。 */
    public static final class EntryAnimPacket {
        public static final int ACTION_STOP = 2;

        final int action;

        public EntryAnimPacket(EntryAnimKind kind) {
            this.action = kind.ordinal();
        }

        public EntryAnimPacket(int action) {
            this.action = action;
        }

        static void encode(EntryAnimPacket p, FriendlyByteBuf buf) {
            buf.writeByte(p.action);
        }

        static EntryAnimPacket decode(FriendlyByteBuf buf) {
            return new EntryAnimPacket(buf.readByte());
        }

        static void handle(EntryAnimPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> {
                    if (msg.action == ACTION_STOP) {
                        com.rx.skills.client.EntryAnimationsClient.stop();
                        return;
                    }
                    EntryAnimKind kind = EntryAnimKind.byAction(msg.action);
                    if (kind != null) {
                        com.rx.skills.client.EntryAnimationsClient.play(kind);
                    }
                });
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：技能冷却开始（技能 id + 冷却 tick）。 */
    public static final class CooldownStartPacket {
        final String skillId;
        final int ticks;

        public CooldownStartPacket(String skillId, int ticks) {
            this.skillId = skillId;
            this.ticks = ticks;
        }

        static void encode(CooldownStartPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.skillId);
            buf.writeInt(p.ticks);
        }

        static CooldownStartPacket decode(FriendlyByteBuf buf) {
            return new CooldownStartPacket(buf.readUtf(32767), buf.readInt());
        }

        static void handle(CooldownStartPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.ClientCooldownManager.getInstance()
                        .startCooldown(msg.skillId, msg.ticks));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到冷却开始包: skill={}, ticks={}", msg.skillId, msg.ticks);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：技能冷却清除（技能 id，删除/重添加同技能时同步清除客户端冷却显示）。 */
    public static final class CooldownClearPacket {
        final String skillId;

        public CooldownClearPacket(String skillId) {
            this.skillId = skillId;
        }

        static void encode(CooldownClearPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.skillId);
        }

        static CooldownClearPacket decode(FriendlyByteBuf buf) {
            return new CooldownClearPacket(buf.readUtf(32767));
        }

        static void handle(CooldownClearPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.ClientCooldownManager.getInstance()
                        .clearCooldown(msg.skillId));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到冷却清除包: skill={}", msg.skillId);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：玩家技能分配同步（UUID + 技能 id 列表）。 */
    public static final class SkillSyncPacket {
        final UUID playerUuid;
        final List<String> skillIds;

        public SkillSyncPacket(UUID playerUuid, List<String> skillIds) {
            this.playerUuid = playerUuid;
            this.skillIds = skillIds;
        }

        static void encode(SkillSyncPacket p, FriendlyByteBuf buf) {
            buf.writeUUID(p.playerUuid);
            buf.writeInt(p.skillIds.size());
            for (String id : p.skillIds) {
                buf.writeUtf(id);
            }
        }

        static SkillSyncPacket decode(FriendlyByteBuf buf) {
            UUID uuid = buf.readUUID();
            int count = buf.readInt();
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                ids.add(buf.readUtf(32767));
            }
            return new SkillSyncPacket(uuid, ids);
        }

        static void handle(SkillSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.ClientSkillManager.getInstance()
                        .onSync(msg.playerUuid, msg.skillIds));
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：玩家角色同步（UUID + 角色名）。 */
    public static final class RoleSyncPacket {
        final UUID playerUuid;
        final String role;

        public RoleSyncPacket(UUID playerUuid, String role) {
            this.playerUuid = playerUuid;
            this.role = role;
        }

        static void encode(RoleSyncPacket p, FriendlyByteBuf buf) {
            buf.writeUUID(p.playerUuid);
            buf.writeUtf(p.role);
        }

        static RoleSyncPacket decode(FriendlyByteBuf buf) {
            return new RoleSyncPacket(buf.readUUID(), buf.readUtf(32767));
        }

        static void handle(RoleSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> {
                    com.rx.skills.client.ClientRoleManager.getInstance().onSync(msg.playerUuid, msg.role);
                    // 身份变为 SCP-912 时自动切换到快捷栏 1 号位（.50沙鹰）
                    Minecraft client = Minecraft.getInstance();
                    if ("SCP-912".equals(msg.role)
                            && client != null && client.player != null
                            && msg.playerUuid.equals(client.player.getUUID())) {
                        client.player.getInventory().selected = 0;
                    }
                });
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：位置黑入心流开始（技能 id，客户端绘制黑色方块 + 心流图标渐隐）。 */
    public static final class FlowStartPacket {
        final String skillId;

        public FlowStartPacket(String skillId) {
            this.skillId = skillId;
        }

        static void encode(FlowStartPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.skillId);
        }

        static FlowStartPacket decode(FriendlyByteBuf buf) {
            return new FlowStartPacket(buf.readUtf(32767));
        }

        static void handle(FlowStartPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.SkillHud.startFlow(msg.skillId));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到心流开始包: skill={}", msg.skillId);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：位置黑入心流结束（技能 id，客户端立即恢复技能图标）。 */
    public static final class FlowEndPacket {
        final String skillId;

        public FlowEndPacket(String skillId) {
            this.skillId = skillId;
        }

        static void encode(FlowEndPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.skillId);
        }

        static FlowEndPacket decode(FriendlyByteBuf buf) {
            return new FlowEndPacket(buf.readUtf(32767));
        }

        static void handle(FlowEndPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.SkillHud.endFlow(msg.skillId));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到心流结束包: skill={}", msg.skillId);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：SCP-173 被动图标状态（激活锁定有目标 -> 客户端切新图标并 2.4 秒渐隐；关闭/无目标 -> 恢复原图标）。 */
    public static final class Scp173StatePacket {
        final boolean active;

        public Scp173StatePacket(boolean active) {
            this.active = active;
        }

        static void encode(Scp173StatePacket p, FriendlyByteBuf buf) {
            buf.writeBoolean(p.active);
        }

        static Scp173StatePacket decode(FriendlyByteBuf buf) {
            return new Scp173StatePacket(buf.readBoolean());
        }

        static void handle(Scp173StatePacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.SkillHud.setScp173Active(msg.active));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到 SCP-173 图标状态包: active={}", msg.active);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：读条动画开始（/runwork &lt;time&gt; &lt;tex&gt; &lt;title&gt; 指令触发，seconds + tex + title）。
     * 客户端绘制从左到右完整跑完指定时长的读条，条内左侧显示 tex 对应技能图标、右侧显示 title 文字。 */
    public static final class RunWorkStartPacket {
        final int seconds;
        final String tex;
        final String title;

        public RunWorkStartPacket(int seconds, String tex, String title) {
            this.seconds = seconds;
            this.tex = tex;
            this.title = title;
        }

        static void encode(RunWorkStartPacket p, FriendlyByteBuf buf) {
            buf.writeInt(p.seconds);
            buf.writeUtf(p.tex);
            buf.writeUtf(p.title);
        }

        static RunWorkStartPacket decode(FriendlyByteBuf buf) {
            return new RunWorkStartPacket(buf.readInt(), buf.readUtf(32767), buf.readUtf(32767));
        }

        static void handle(RunWorkStartPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> {
                    com.rx.skills.client.WorkBarHud.startWork(msg.seconds, msg.tex, msg.title);
                    // 暴怒联动（仅 SCP-912 角色）：开启暴怒时自动切换到背包里的 melee，
                    // 15 秒读条结束（暴怒到期）后由 FuryClientLink 切回手枪
                    if ("fury".equals(msg.tex)
                            && "SCP-912".equals(com.rx.skills.client.ClientRoleManager.getInstance().getLocalRole())) {
                        com.rx.skills.client.FuryClientLink.onFuryStart();
                    }
                });
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到读条动画包: seconds={}, tex={}, title={}",
                        msg.seconds, msg.tex, msg.title);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：武装技能剩余次数同步（激活生效后/添加武装技能/打开管理页时下发本人剩余次数，HUD 角标与 0 次禁用灰层用）。 */
    public static final class ArmedChargesPacket {
        final int charges;

        public ArmedChargesPacket(int charges) {
            this.charges = charges;
        }

        static void encode(ArmedChargesPacket p, FriendlyByteBuf buf) {
            buf.writeInt(p.charges);
        }

        static ArmedChargesPacket decode(FriendlyByteBuf buf) {
            return new ArmedChargesPacket(buf.readInt());
        }

        static void handle(ArmedChargesPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.ClientArmedManager.getInstance()
                        .setCharges(msg.charges));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到武装剩余次数包: charges={}", msg.charges);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：哨戒炮台剩余次数同步（放置炮台减次/拾取炮台恢复后下发，驱动客户端 HUD 角标与 0 次禁用）。 */
    public static final class SentryChargesPacket {
        final int charges;

        public SentryChargesPacket(int charges) {
            this.charges = charges;
        }

        static void encode(SentryChargesPacket p, FriendlyByteBuf buf) {
            buf.writeInt(p.charges);
        }

        static SentryChargesPacket decode(FriendlyByteBuf buf) {
            return new SentryChargesPacket(buf.readInt());
        }

        static void handle(SentryChargesPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.ClientSentryTurretManager.getInstance()
                        .setCharges(msg.charges));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到哨戒炮台剩余次数包: charges={}", msg.charges);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：诡雷剩余次数同步（放置诡雷减次/回收诡雷恢复后下发，驱动客户端 HUD 角标与 0 次禁用）。 */
    public static final class ClaymoreChargesPacket {
        final int charges;

        public ClaymoreChargesPacket(int charges) {
            this.charges = charges;
        }

        static void encode(ClaymoreChargesPacket p, FriendlyByteBuf buf) {
            buf.writeInt(p.charges);
        }

        static ClaymoreChargesPacket decode(FriendlyByteBuf buf) {
            return new ClaymoreChargesPacket(buf.readInt());
        }

        static void handle(ClaymoreChargesPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.ClientClaymoreManager.getInstance()
                        .setCharges(msg.charges));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到诡雷剩余次数包: charges={}", msg.charges);
            }
            context.setPacketHandled(true);
        }
    }

    // ==================== 服务端权威激活与发送辅助 ====================

    /**
     * 服务端权威激活：校验玩家拥有该槽位技能；冷却检查；调用技能逻辑并下发冷却包。
     * 按“技能 id 连续列表”定位技能：槽位 = 列表索引 + 1，删除技能前移后键位同步。
     */
    private static void activateSkill(ServerPlayer player, int slot) {
        if (slot < 1 || slot > SkillRegistry.MAX_SKILLS) {
            RxSkillsMod.LOGGER.warn("[RxSkills] 技能槽位越界，忽略激活: slot={}", slot);
            return;
        }
        Optional<String> skillIdOpt = PlayerSkillManager.getInstance().getSkillIdAt(player.getUUID(), slot);
        if (skillIdOpt.isEmpty()) {
            player.displayClientMessage(Component.literal("§c你没有该技能槽位的技能"), true);
            RxSkillsMod.LOGGER.info("[RxSkills] 玩家未拥有槽位技能，拒绝激活: slot={}, player={}",
                    slot, player.getName().getString());
            return;
        }
        String skillId = skillIdOpt.get();
        // v1.2.1 武装技能兜底：剩余次数为 0 时禁用（客户端已拦截，服务端再拒绝一次）
        if (ArmedSkill.SKILL_ID.equals(skillId)
                && ArmedManager.getInstance().getCharges(player.getUUID()) <= 0) {
            player.displayClientMessage(Component.literal("§c【武装】次数已用完，技能禁用"), true);
            RxSkillsMod.LOGGER.info("[RxSkills] 武装技能次数为 0，拒绝激活: slot={}, player={}",
                    slot, player.getName().getString());
            return;
        }
        // v1.2.7 哨戒炮台兜底：剩余次数为 0 时禁用（客户端已拦截，服务端再拒绝一次）
        if (SentryTurretSkill.SKILL_ID.equals(skillId)
                && SentryTurretManager.getInstance().getCharges(player.getUUID()) <= 0) {
            player.displayClientMessage(Component.literal("§c【哨戒炮台】次数已用完，技能禁用"), true);
            RxSkillsMod.LOGGER.info("[RxSkills] 哨戒炮台技能次数为 0，拒绝激活: slot={}, player={}",
                    slot, player.getName().getString());
            return;
        }
        SkillRegistry.getInstance().getById(skillId)
                .ifPresentOrElse(skill -> {
                    if (SkillCooldownManager.getInstance().isOnCooldown(player.getUUID(), skill.getId())) {
                        long remainSec = (SkillCooldownManager.getInstance().remainingMillis(player.getUUID(), skill.getId()) + 999L) / 1000L;
                        player.displayClientMessage(Component.literal("§c技能冷却中，剩余 " + remainSec + " 秒"), false);
                        RxSkillsMod.LOGGER.info("[RxSkills] 技能 {} 冷却中，拒绝激活: slot={}, player={}",
                                skill.getId(), slot, player.getName().getString());
                        return;
                    }
                    RxSkillsMod.LOGGER.info("[RxSkills] 激活技能: {} (slot={})", skill.getId(), slot);

                    // v1.2.1 武装技能特判：按结果码决定冷却与次数同步（生效 RESULT_OK 减次；空气/混沌分裂者目标 RESULT_COOLDOWN_ONLY 只冷却不减次）
                    if (ArmedSkill.SKILL_ID.equals(skill.getId())) {
                        int result = ArmedManager.getInstance().onSkillKey(player);
                        if (result == ArmedManager.RESULT_OK || result == ArmedManager.RESULT_COOLDOWN_ONLY) {
                            sendCooldownStart(player, skill.getId(), ArmedManager.COOLDOWN_TICKS);
                        }
                        // 无论结果如何都同步剩余次数（生效减次后角标立即更新；仅冷却时不变仍同步保持准确）
                        sendArmedCharges(player, ArmedManager.getInstance().getCharges(player.getUUID()));
                        return;
                    }

                    // v1.2.7 哨戒炮台特判：放置炮台成功才减次并同步次数角标（0 次在上层已拒绝，无需冷却）
                    if (SentryTurretSkill.SKILL_ID.equals(skill.getId())) {
                        int result = SentryTurretManager.getInstance().onSkillKey(player);
                        if (result == SentryTurretManager.RESULT_OK) {
                            sendSentryCharges(player, SentryTurretManager.getInstance().getCharges(player.getUUID()));
                        }
                        return;
                    }

                    skill.activate(player);

                    // 激活成功后进入冷却；位置黑入为延后冷却技能（心流结束时统一启动）
                    // 冷却时长按玩家动态获取（如肘击未命中目标时缩短为 5 秒）
                    int cooldownTicks = skill.getCooldownTicksFor(player);
                    if (cooldownTicks > 0 && !skill.isCooldownDeferred()) {
                        sendCooldownStart(player, skill.getId(), cooldownTicks);
                    }
                }, () -> RxSkillsMod.LOGGER.warn("[RxSkills] 技能 {} 不存在，忽略激活", skillId));
    }

    /** 向玩家发送 S2C 冷却开始包，并启动服务端权威冷却（技能 id + 冷却 tick）。 */
    public static void sendCooldownStart(ServerPlayer player, String skillId, int ticks) {
        if (ticks <= 0) {
            return;
        }
        SkillCooldownManager.getInstance().startCooldown(player.getUUID(), skillId, ticks * 50L);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CooldownStartPacket(skillId, ticks));
        RxSkillsMod.LOGGER.info("[RxSkills] 技能 {} 进入冷却: ticks={}, player={}",
                skillId, ticks, player.getName().getString());
    }

    /** 向玩家发送 S2C 冷却清除包（删除技能/重新添加同技能时同步清除客户端冷却显示）。 */
    public static void sendCooldownClear(ServerPlayer player, String skillId) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CooldownClearPacket(skillId));
        RxSkillsMod.LOGGER.info("[RxSkills] 技能 {} 冷却已清除并同步客户端: player={}",
                skillId, player.getName().getString());
    }

    /** 向玩家发送 S2C 心流开始包（位置黑入）：客户端开始绘制黑色方块与心流图标渐隐。 */
    public static void sendFlowStart(ServerPlayer player, String skillId) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FlowStartPacket(skillId));
    }

    /** 向玩家发送 S2C 武装剩余次数包（武装技能激活后 / 添加武装技能时 / 同步时下发本人剩余次数）。 */
    public static void sendArmedCharges(ServerPlayer player, int charges) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ArmedChargesPacket(charges));
        RxSkillsMod.LOGGER.info("[RxSkills] 武装剩余次数下发: charges={}, player={}",
                charges, player.getName().getString());
    }

    /** 向玩家发送 S2C 哨戒炮台剩余次数包（技能激活后 / 添加技能时 / 拾取炮台后 / 同步时下发本人剩余次数）。 */
    public static void sendSentryCharges(ServerPlayer player, int charges) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SentryChargesPacket(charges));
        RxSkillsMod.LOGGER.info("[RxSkills] 哨戒炮台剩余次数下发: charges={}, player={}",
                charges, player.getName().getString());
    }

    /** 向玩家发送 S2C 诡雷剩余次数包（技能激活后 / 添加技能时 / 回收诡雷后 / 同步时下发本人剩余次数）。 */
    public static void sendClaymoreCharges(ServerPlayer player, int charges) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ClaymoreChargesPacket(charges));
        RxSkillsMod.LOGGER.info("[RxSkills] 诡雷剩余次数下发: charges={}, player={}",
                charges, player.getName().getString());
    }

    /** 向玩家发送 S2C 心流结束包（位置黑入）：客户端立即恢复技能图标。 */
    public static void sendFlowEnd(ServerPlayer player, String skillId) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FlowEndPacket(skillId));
    }

    /** 向玩家发送 S2C 隐身斗篷开始包：客户端开始 13 秒 special_invisible.png 渐隐倒计时。 */
    public static void sendInvisibilityStart(ServerPlayer player, String skillId) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new InvisibilityStartPacket(skillId));
    }

    /** 向玩家发送 S2C 隐身斗篷结束包：客户端立即恢复技能图标。 */
    public static void sendInvisibilityEnd(ServerPlayer player, String skillId) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new InvisibilityEndPacket(skillId));
    }

    /** 向玩家发送 S2C SCP-173 图标状态包（激活锁定有目标 / 关闭、无目标恢复原图标）。 */
    public static void sendScp173State(ServerPlayer player, boolean active) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Scp173StatePacket(active));
    }

    /** 向玩家发送 S2C 控制面板权限（true=服务器 OP，可打开 M 键管理页；false=普通玩家）。 */
    public static void sendPanelAccess(ServerPlayer player, boolean allowed) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PanelAccessPacket(allowed));
    }

    /** 向玩家发送 S2C 读条动画开始包（/runwork &lt;time&gt; &lt;tex&gt; &lt;title&gt; 指令触发）：
     * 客户端绘制指定时长读条，条内左侧显示 tex 对应技能图标、右侧显示 title 文字。 */
    public static void sendRunWorkStart(ServerPlayer player, int seconds, String tex, String title) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RunWorkStartPacket(seconds, tex, title));
        RxSkillsMod.LOGGER.info("[RxSkills] 服务端下发读条动画: seconds={}, tex={}, title={}, player={}",
                seconds, tex, title, player.getName().getString());
    }

    /** 向指定接收者发送所有在线玩家的技能分配同步包（技能 id 列表）。 */
    public static void sendSyncTo(ServerPlayer receiver) {
        MinecraftServer server = receiver.server;
        if (server == null) {
            return;
        }
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            List<String> skillIds = PlayerSkillManager.getInstance().getSkillIds(target.getUUID());
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> receiver), new SkillSyncPacket(target.getUUID(), skillIds));
            // v1.2.1：同步时附带武装剩余次数（管理页打开/重连后角标与 0 次禁用灰层保持正确）
            if (receiver.getUUID().equals(target.getUUID())
                    && skillIds.contains(ArmedSkill.SKILL_ID)) {
                sendArmedCharges(receiver, ArmedManager.getInstance().getCharges(receiver.getUUID()));
            }
            // v1.2.7：同步时附带哨戒炮台剩余次数（管理页打开/重连后角标与 0 次禁用灰层保持正确）
            if (receiver.getUUID().equals(target.getUUID())
                    && skillIds.contains(SentryTurretSkill.SKILL_ID)) {
                sendSentryCharges(receiver, SentryTurretManager.getInstance().getCharges(receiver.getUUID()));
            }
            // v1.3.1：同步时附带诡雷剩余次数（管理页打开/重连后角标与 0 次禁用灰层保持正确）
            if (receiver.getUUID().equals(target.getUUID())
                    && skillIds.contains(ClaymoreSkill.SKILL_ID)) {
                sendClaymoreCharges(receiver, ClaymoreManager.getInstance().getCharges(receiver.getUUID()));
            }
        }
    }

    /** 向所有在线玩家广播技能分配同步包。 */
    public static void broadcastSync(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer receiver : server.getPlayerList().getPlayers()) {
            sendSyncTo(receiver);
        }
    }

    /** 向指定接收者发送全部在线玩家的角色同步包。 */
    public static void sendRoleSyncTo(ServerPlayer receiver) {
        MinecraftServer server = receiver.server;
        if (server == null) {
            return;
        }
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            String role = PlayerRoleManager.getInstance().getRole(target.getUUID());
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> receiver), new RoleSyncPacket(target.getUUID(), role));
        }
    }

    /** 向所有在线玩家广播角色同步包。 */
    public static void broadcastRoleSync(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer receiver : server.getPlayerList().getPlayers()) {
            sendRoleSyncTo(receiver);
        }
    }

    /** v1.6.0：向全服广播入场动画；客户端在最高层 HUD 绘制。 */
    public static void sendEntryAnimation(MinecraftServer server, EntryAnimKind kind) {
        if (server == null || kind == null) {
            return;
        }
        CHANNEL.send(PacketDistributor.ALL.noArg(), new EntryAnimPacket(kind));
        RxSkillsMod.LOGGER.info("[RxSkills] 广播入场动画: kind={}", kind.id());
    }

    /** v1.6.0：停止全服入场动画。 */
    public static void stopEntryAnimation(MinecraftServer server) {
        if (server == null) {
            return;
        }
        CHANNEL.send(PacketDistributor.ALL.noArg(), new EntryAnimPacket(EntryAnimPacket.ACTION_STOP));
    }

    // ==================== 广播管理（v1.3.6） ====================

    /** C2S：广播发送请求（控制面板「管理广播」页发送按钮触发）：
     * 携带广播文本、字体颜色（ARGB）与位置（true=正中小字，false=左下角）。
     * 服务端权威处理：空文本拒绝、正中小字上限 60 字（左下角不截断，保留完整文本），然后全服广播。 */
    public static final class BroadcastSendPacket {
        final String text;
        final int color;
        final boolean center;

        public BroadcastSendPacket(String text, int color, boolean center) {
            this.text = text;
            this.color = color;
            this.center = center;
        }

        static void encode(BroadcastSendPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.text == null ? "" : p.text);
            buf.writeInt(p.color);
            buf.writeBoolean(p.center);
        }

        static BroadcastSendPacket decode(FriendlyByteBuf buf) {
            return new BroadcastSendPacket(buf.readUtf(32767), buf.readInt(), buf.readBoolean());
        }

        static void handle(BroadcastSendPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                if (!requireOperator(player, "广播管理")) {
                    return;
                }
                String text = msg.text == null ? "" : msg.text.trim();
                if (text.isEmpty()) {
                    player.displayClientMessage(Component.literal("§c【广播】广播内容不能为空"), true);
                    return;
                }
                // 正中小字广播上限 60 字（防滥用）；左下角带框广播不截断，保留完整文本（v1.3.9 取消 15 字上限）
                if (msg.center && text.length() > 60) {
                    text = text.substring(0, 60);
                }
                // 颜色仅取 RGB（强制 alpha 不透明），避免异常值
                int color = 0xFF000000 | (msg.color & 0xFFFFFF);
                RxSkillsMod.LOGGER.info("[RxSkills] 服务端广播: text={}, color=0x{:08X}, center={}, sender={}",
                        text, color, msg.center, player.getName().getString());
                CHANNEL.send(PacketDistributor.ALL.noArg(), new BroadcastPacket(text, color, msg.center));
            });
            context.setPacketHandled(true);
        }
    }

    /** C2S：音效播放请求（音效 id + 目标选择器/玩家名，控制面板「音效播放」；v1.6.10 跟随目标）。 */
    public static final class SoundPlayPacket {
        final String soundId;
        final String target;

        public SoundPlayPacket(String soundId, String target) {
            this.soundId = soundId;
            this.target = target;
        }

        static void encode(SoundPlayPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.soundId == null ? "" : p.soundId);
            buf.writeUtf(p.target == null ? "" : p.target);
        }

        static SoundPlayPacket decode(FriendlyByteBuf buf) {
            return new SoundPlayPacket(buf.readUtf(32767), buf.readUtf(32767));
        }

        static void handle(SoundPlayPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> {
                if (!requireOperator(player, "音效播放")) {
                    return;
                }
                SoundPlayRegistry.getById(msg.soundId).ifPresentOrElse(entry -> {
                    String target = SoundPlayRegistry.resolveTarget(player.server, msg.target);
                    if (target == null) {
                        player.displayClientMessage(Component.literal(
                                "§c【音效播放】目标不在线或无效：" + msg.target), true);
                        return;
                    }
                    try {
                        int sent = SoundPlayService.playFollowing(
                                player.createCommandSourceStack(), target, entry);
                        if (sent < 0) {
                            player.displayClientMessage(Component.literal(
                                    "§c【音效播放】音效尚未注册：" + entry.eventId()), true);
                            return;
                        }
                        if (sent == 0) {
                            player.displayClientMessage(Component.literal(
                                    "§c【音效播放】没有找到可播放的目标：" + target), true);
                            return;
                        }
                        player.displayClientMessage(Component.literal(
                                "§a【音效播放】已播放（实时跟随目标）：" + entry.label() + " → " + target), true);
                        RxSkillsMod.LOGGER.info("[RxSkills] 音效播放（跟随目标）: sound={}, target={}, packets={}, operator={}",
                                entry.eventId(), target, sent, player.getName().getString());
                    } catch (CommandSyntaxException e) {
                        player.displayClientMessage(Component.literal(
                                "§c【音效播放】目标选择器无效：" + e.getMessage()), true);
                    }
                }, () -> player.displayClientMessage(Component.literal(
                        "§c【音效播放】未知音效：" + msg.soundId), true));
            });
            context.setPacketHandled(true);
        }
    }

    /** S2C：广播包（服务端权威处理广播请求后全服下发）：
     * 客户端 BroadcastHud 按位置独立渲染最近一次广播（左下角带框 / 正中小字），5 秒淡出。 */
    public static final class BroadcastPacket {
        final String text;
        final int color;
        final boolean center;

        public BroadcastPacket(String text, int color, boolean center) {
            this.text = text;
            this.color = color;
            this.center = center;
        }

        static void encode(BroadcastPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.text);
            buf.writeInt(p.color);
            buf.writeBoolean(p.center);
        }

        static BroadcastPacket decode(FriendlyByteBuf buf) {
            return new BroadcastPacket(buf.readUtf(32767), buf.readInt(), buf.readBoolean());
        }

        static void handle(BroadcastPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() ->
                        com.rx.skills.client.BroadcastHud.show(msg.text, msg.color, msg.center));
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：控制面板权限（服务端 OP 才允许按 M 打开管理页；技能快捷键不受影响）。 */
    public static final class PanelAccessPacket {
        final boolean allowed;

        public PanelAccessPacket(boolean allowed) {
            this.allowed = allowed;
        }

        static void encode(PanelAccessPacket p, FriendlyByteBuf buf) {
            buf.writeBoolean(p.allowed);
        }

        static PanelAccessPacket decode(FriendlyByteBuf buf) {
            return new PanelAccessPacket(buf.readBoolean());
        }

        static void handle(PanelAccessPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() ->
                        com.rx.skills.client.ClientPanelAccess.setAllowed(msg.allowed));
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：隐身斗篷开始（技能 id，客户端绘制 special_invisible.png 并开始 13 秒渐隐倒计时）。 */
    public static final class InvisibilityStartPacket {
        final String skillId;

        public InvisibilityStartPacket(String skillId) {
            this.skillId = skillId;
        }

        static void encode(InvisibilityStartPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.skillId);
        }

        static InvisibilityStartPacket decode(FriendlyByteBuf buf) {
            return new InvisibilityStartPacket(buf.readUtf(32767));
        }

        static void handle(InvisibilityStartPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.SkillHud.startInvisibility(msg.skillId));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到隐身斗篷开始包: skill={}", msg.skillId);
            }
            context.setPacketHandled(true);
        }
    }

    /** S2C：隐身斗篷结束（自然到期/手动取消/效果被提前移除，客户端立即恢复技能图标）。 */
    public static final class InvisibilityEndPacket {
        final String skillId;

        public InvisibilityEndPacket(String skillId) {
            this.skillId = skillId;
        }

        static void encode(InvisibilityEndPacket p, FriendlyByteBuf buf) {
            buf.writeUtf(p.skillId);
        }

        static InvisibilityEndPacket decode(FriendlyByteBuf buf) {
            return new InvisibilityEndPacket(buf.readUtf(32767));
        }

        static void handle(InvisibilityEndPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (context.getDirection().getReceptionSide().isClient()) {
                context.enqueueWork(() -> com.rx.skills.client.SkillHud.endInvisibility(msg.skillId));
                RxSkillsMod.LOGGER.info("[RxSkills] 客户端收到隐身斗篷结束包: skill={}", msg.skillId);
            }
            context.setPacketHandled(true);
        }
    }

    /** C2S：隐身斗篷左键取消请求（仅在隐身倒计时期间生效）。 */
    public static final class InvisibilityCancelPacket {
        public InvisibilityCancelPacket() {
        }

        static void encode(InvisibilityCancelPacket p, FriendlyByteBuf buf) {
        }

        static InvisibilityCancelPacket decode(FriendlyByteBuf buf) {
            return new InvisibilityCancelPacket();
        }

        static void handle(InvisibilityCancelPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            context.enqueueWork(() -> InvisibilityCloakManager.getInstance().cancelByLeftClick(player));
            context.setPacketHandled(true);
        }
    }
}
