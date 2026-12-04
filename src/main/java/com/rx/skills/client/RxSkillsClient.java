package com.rx.skills.client;

import java.util.Arrays;

import com.rx.skills.ArmedSkill;
import com.rx.skills.ClaymoreSkill;
import com.rx.skills.SentryTurretSkill;
import com.rx.skills.RxSkillsMod;
import com.rx.skills.net.SkillsNetworking;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.lwjgl.glfw.GLFW;

/**
 * Rx 技能模组客户端入口（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 负责注册技能 HUD 图层、技能快捷键、技能管理页（M 键）与鼠标右键（SCP-173 眨眼瞬移）监听：
 * 按下技能按键时向服务端发送对应槽位的激活请求。
 * <p>
 * 按键不触发问题与 Fabric 版同源（1.20.1 物理键 -> 唯一 KeyBinding 分发），
 * 因此保留双重通道检测：{@code KeyMapping.wasPressed()} + 原始 GLFW 按键状态上升沿，
 * 即使绑定键被原版占用也能触发。S2C 包接收由 {@link SkillsNetworking} 各 S2C 包
 * 的 handle 在客户端侧分支统一处理（见 net/SkillsNetworking.java）。
 */
@Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RxSkillsClient {
    /** 每个技能槽上一 tick 的原始按键状态（用于上升沿检测） */
    private static final boolean[] KEY_DOWN = new boolean[SkillKeybinds.count()];
    /** 鼠标右键上一 tick 的按下状态（SCP-173 眨眼瞬移，上升沿检测） */
    private static boolean RIGHT_DOWN = false;
    /** 鼠标左键上一 tick 的按下状态（隐身斗篷取消，上升沿检测，v1.5.0） */
    private static boolean LEFT_DOWN = false;

    private RxSkillsClient() {
    }

    /** MOD 事件总线订阅：注册黑洞实体渲染器与技能快捷键（黑色完整圆球网格）。 */
    @Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModClientEvents {
        private ModClientEvents() {
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(RxSkillsMod.BLACK_HOLE_ENTITY.get(), BlackHoleEntityRenderer::new);
            event.registerEntityRenderer(RxSkillsMod.TURRET_ENTITY.get(), TurretRenderer::new);
            event.registerEntityRenderer(RxSkillsMod.CLAYMORE_ENTITY.get(), ClaymoreRenderer::new);
            // v1.7.6：Fumo 摆件（poly_mesh 三角网格）方块实体渲染器
            event.registerBlockEntityRenderer(RxSkillsMod.FUMO_BLOCK_ENTITY.get(), FumoBlockRenderer::new);
            RxSkillsMod.LOGGER.info("[RxSkills] 客户端已注册 Fumo 摆件方块实体渲染器: blockEntityType={}",
                    net.minecraft.world.level.block.entity.BlockEntityType.getKey(RxSkillsMod.FUMO_BLOCK_ENTITY.get()));
            RxSkillsMod.LOGGER.info("[RxSkills] 客户端已注册黑洞实体渲染器: entityType={}",
                    net.minecraft.world.entity.EntityType.getKey(RxSkillsMod.BLACK_HOLE_ENTITY.get()));
            RxSkillsMod.LOGGER.info("[RxSkills] 客户端已注册炮台实体渲染器(GeckoLib): entityType={}",
                    net.minecraft.world.entity.EntityType.getKey(RxSkillsMod.TURRET_ENTITY.get()));
            RxSkillsMod.LOGGER.info("[RxSkills] 客户端已注册诡雷实体渲染器(GeckoLib): entityType={}",
                    net.minecraft.world.entity.EntityType.getKey(RxSkillsMod.CLAYMORE_ENTITY.get()));
        }

        /** 客户端初始化：注册快捷键与管理页按键（在控制界面可见可改键）。 */
        @SubscribeEvent
        public static void onRegisterKeyMappings(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
            SkillKeybinds.register(event);
            for (int i = 1; i <= SkillKeybinds.count(); i++) {
                RxSkillsMod.LOGGER.info("[RxSkills] 技能槽{} 当前绑定键: {}", i, SkillKeybinds.boundKeyDebugName(i));
            }
            RxSkillsMod.LOGGER.info("[RxSkills] 客户端初始化：快捷键、管理页按键(M)与按键监听已注册");
        }
    }

    /** 每 tick 检测快捷键按下、M 键开关管理页、鼠标右键眨眼瞬移，并驱动暴怒联动状态机。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            Minecraft client = Minecraft.getInstance();
            // SCP-912 角色输入禁用：禁用跳跃（暴怒持续期间放行）、打开背包（E 键）、物品栏数字快捷键（1~9）切换
            if (client.player != null && "SCP-912".equals(ClientRoleManager.getInstance().getLocalRole())
                    && client.options != null) {
                // 暴怒持续期间（FuryClientLink.isActive）允许跳跃，结束后恢复禁用
                if (!FuryClientLink.isActive()) {
                    client.options.keyJump.setDown(false);
                    client.player.input.jumping = false;
                }
                client.options.keyInventory.consumeClick();
                // 数字键 1~9 切换快捷栏：清空原版热键栏按键点击计数，
                // 使 LocalPlayer.Inventory.processKeybind 检测不到按下，从而阻止切换
                for (KeyMapping hotbarKey : client.options.keyHotbarSlots) {
                    hotbarKey.consumeClick();
                }
            }
            // SCP-173 锁定目标期间禁用玩家全部移动按键（WASD + 空格跳跃），保持原地凝视
            if (SkillHud.isScp173Active()) {
                if (client.player != null && client.options != null) {
                    client.options.keyUp.setDown(false);
                    client.options.keyDown.setDown(false);
                    client.options.keyLeft.setDown(false);
                    client.options.keyRight.setDown(false);
                    client.options.keyJump.setDown(false);
                    client.player.input.forwardImpulse = 0.0F;
                    client.player.input.leftImpulse = 0.0F;
                    client.player.input.jumping = false;
                }
            }
            return;
        }
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null) {
            Arrays.fill(KEY_DOWN, false);
            RIGHT_DOWN = false;
            LEFT_DOWN = false;
            return;
        }

        // 暴怒联动状态机：15 秒到期后自动切回 SCP-912 手枪
        FuryClientLink.tick();

        // 控制面板仅服务器 OP 可用：权限被撤销/非 OP 时立即关闭已打开的管理页
        boolean panelAllowed = ClientPanelAccess.isAllowed();
        if (!panelAllowed && (client.screen instanceof SkillManageScreen
                || client.screen instanceof BroadcastManageScreen)) {
            SkillHud.setPanelOpen(false);
            client.setScreen(null);
        }

        // M 键开关技能管理页（仅在无界面时打开；管理页打开时再按 M 关闭）
        KeyMapping manageKey = SkillKeybinds.getManageKey();
        if (manageKey != null && manageKey.consumeClick()) {
            if (client.screen instanceof SkillManageScreen) {
                // 关闭面板：隐藏技能池、恢复正常 HUD 技能图标（技能池与 HUD 分离展示）
                SkillHud.setPanelOpen(false);
                client.setScreen(null);
            } else if (client.screen == null) {
                if (panelAllowed) {
                    client.setScreen(new SkillManageScreen());
                } else {
                    client.gui.setOverlayMessage(Component.literal("§c仅服务器 OP 可使用控制面板"), false);
                }
            }
        }

        // 打开任何界面（聊天栏、暂停菜单、背包、管理页等）时不触发技能键，并清空边沿状态
        if (client.screen != null) {
            for (int i = 0; i < SkillKeybinds.count(); i++) {
                SkillKeybinds.get(i).consumeClick();
            }
            Arrays.fill(KEY_DOWN, false);
            RIGHT_DOWN = false;
            LEFT_DOWN = false;
            return;
        }

        long windowHandle = client.getWindow().getWindow();
        for (int i = 0; i < SkillKeybinds.count(); i++) {
            KeyMapping binding = SkillKeybinds.get(i);

            // 通道 1：按键没有被其它功能占用时，Minecraft 会正常给它记一次 wasPressed()
            boolean pressed = binding.consumeClick();

            // 通道 2：直接读 GLFW 原始按键状态，绕开“一个物理键只驱动一个绑定”的限制
            InputConstants.Key boundKey = binding.getKey();
            boolean rawDown = isRawKeyDown(windowHandle, boundKey);
            boolean edge = rawDown && !KEY_DOWN[i];
            KEY_DOWN[i] = rawDown;

            if (pressed || edge) {
                int slot = i + 1;
                RxSkillsMod.LOGGER.debug("[RxSkills] 检测到技能按键: slot={}, pressed={}, edge={}", slot, pressed, edge);
                // 冷却期间客户端自行拦截，不发送激活请求（服务端同时有权威拒绝兜底）
                java.util.Optional<String> skillIdOpt = ClientSkillManager.getInstance().getLocalSkillIdAt(slot);
                if (skillIdOpt.isPresent() && ClientCooldownManager.getInstance().isOnCooldown(skillIdOpt.get())) {
                    while (binding.consumeClick()) {
                        // drain
                    }
                    continue;
                }
                // v1.2.1 武装技能 0 次禁用：客户端直接拦截不发送激活包（服务端另有权威兜底）
                if (skillIdOpt.isPresent() && ArmedSkill.SKILL_ID.equals(skillIdOpt.get())
                        && ClientArmedManager.getInstance().getCharges() <= 0) {
                    while (binding.consumeClick()) {
                        // drain
                    }
                    continue;
                }
                // v1.2.7 哨戒炮台技能 0 次禁用：客户端直接拦截不发送激活包（服务端另有权威兜底）
                if (skillIdOpt.isPresent() && SentryTurretSkill.SKILL_ID.equals(skillIdOpt.get())
                        && ClientSentryTurretManager.getInstance().getCharges() <= 0) {
                    while (binding.consumeClick()) {
                        // drain
                    }
                    continue;
                }
                // v1.3.1 诡雷技能 0 次禁用：客户端直接拦截不发送激活包（服务端另有权威兜底）
                if (skillIdOpt.isPresent() && ClaymoreSkill.SKILL_ID.equals(skillIdOpt.get())
                        && ClientClaymoreManager.getInstance().getCharges() <= 0) {
                    while (binding.consumeClick()) {
                        // drain
                    }
                    continue;
                }
                sendActivation(slot);
                // 丢掉因边沿检测而残留的计数，避免同一次按键触发两次
                while (binding.consumeClick()) {
                    // drain
                }
            }
        }

        // 隐身斗篷取消：倒计时期间左键点击（上升沿）立即取消隐身
        boolean lmbDown = GLFW.glfwGetMouseButton(windowHandle, GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;
        boolean lmbEdge = lmbDown && !LEFT_DOWN;
        LEFT_DOWN = lmbDown;
        if (lmbEdge && SkillHud.isInvisibilityActive()) {
            SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.InvisibilityCancelPacket());
            RxSkillsMod.LOGGER.debug("[RxSkills] 客户端检测到左键，发送隐身斗篷取消请求");
        }

        // SCP-173 眨眼瞬移：鼠标右键（写死，不显示在 HUD）上升沿触发
        boolean rmbDown = GLFW.glfwGetMouseButton(windowHandle, GLFW.GLFW_MOUSE_BUTTON_2) == GLFW.GLFW_PRESS;
        boolean rmbEdge = rmbDown && !RIGHT_DOWN;
        RIGHT_DOWN = rmbDown;
        if (rmbEdge) {
            SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.Scp173BlinkPacket());
            RxSkillsMod.LOGGER.debug("[RxSkills] 客户端检测到鼠标右键（SCP-173 眨眼瞬移请求）");
        }
    }

    /** HUD 技能图层：物品栏上方技能槽渲染；随后渲染 /runwork 指令触发的读条动画浮层与广播浮层。 */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        SkillHud.render(event.getGuiGraphics(), event.getPartialTick());
        WorkBarHud.render(event.getGuiGraphics(), event.getPartialTick());
        BroadcastHud.render(event.getGuiGraphics(), event.getPartialTick());
    }

    /** v1.7.6：进入世界后后台预解析全部 Fumo poly_mesh，避免首次看到摆件时卡顿。 */
    @SubscribeEvent
    public static void onPlayerLogin(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
        FumoMeshCache.preloadAll();
    }

    /** SCP-912 角色禁用鼠标滚轮切换物品（原版滚轮滚动切换快捷栏物品）。 */
    @SubscribeEvent
    public static void onMouseScrolled(InputEvent.MouseScrollingEvent event) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        if ("SCP-912".equals(ClientRoleManager.getInstance().getLocalRole())) {
            event.setCanceled(true);
        }
    }

    /** SCP-912 角色快捷栏锁定：非暴怒锁手枪槽，暴怒锁 melee 槽。 */
    private static void enforceScp912Lock(Minecraft client) {
        if (client.player == null) {
            return;
        }
        if (!"SCP-912".equals(ClientRoleManager.getInstance().getLocalRole())) {
            return;
        }
        int cur = client.player.getInventory().selected;
        int target = FuryClientLink.isActive()
                ? FuryClientLink.getFuryMeleeSlot()
                : FuryClientLink.getScp912GunSlot();
        if (target >= 0 && target < 9 && cur != target) {
            client.player.getInventory().selected = target;
        }
    }

    private static boolean isRawKeyDown(long windowHandle, InputConstants.Key key) {
        if (key == null || key.getType() != InputConstants.Type.KEYSYM) {
            return false;
        }
        int code = key.getValue();
        return code != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(windowHandle, code);
    }

    private static void sendActivation(int slot) {
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.ActivatePacket(slot));
        RxSkillsMod.LOGGER.debug("[RxSkills] 客户端发送技能激活请求: slot={}", slot);
    }
}
