package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;
import com.rx.skills.gun.GunRefitNetworking;

import com.tacz.guns.api.item.IGun;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import org.lwjgl.glfw.GLFW;

/**
 * 任意地点枪械改装客户端入口（v1.6.11）。
 * <p>
 * 默认 X 键（可在「设置 → 控制 → Forge Breach」改键）在任意地点打开改装界面；
 * 仅在检测到 TaCZ 时注册按键与界面，缺少 TaCZ 时整个功能静默跳过，不影响其它模组。
 */
@Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class GunRefitClient {
    private GunRefitClient() {
    }

    /** 每 tick 检测改装快捷键：无界面、手持枪械时打开 {@link GunRefitScreen}。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ModList.get().isLoaded("tacz")) {
            return;
        }
        KeyMapping key = GunRefitKey.REFIT_KEY;
        if (key == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        // 界面打开期间丢弃按键计数，避免关闭界面后误触发
        if (client.screen != null) {
            while (key.consumeClick()) {
                // drain
            }
            return;
        }
        if (client.player == null || client.level == null || client.getConnection() == null) {
            while (key.consumeClick()) {
                // drain
            }
            return;
        }
        if (!key.consumeClick()) {
            return;
        }
        ItemStack stack = client.player.getMainHandItem();
        if (IGun.getIGunOrNull(stack) == null) {
            client.player.displayClientMessage(
                    Component.translatable("gui.neoncmrx.refit.msg.no_gun"), true);
            return;
        }
        client.setScreen(new GunRefitScreen());
        RxSkillsMod.LOGGER.debug("[RxRefit] 客户端打开改装界面: gun={}", stack.getHoverName().getString());
    }

    /** S2C 配件列表 → 当前打开中的改装界面。 */
    public static void onList(GunRefitNetworking.RefitListPacket packet) {
        if (Minecraft.getInstance().screen instanceof GunRefitScreen screen) {
            screen.applyList(packet);
        }
    }

    /** S2C 改装结果 → 当前打开中的改装界面。 */
    public static void onResult(GunRefitNetworking.RefitResultPacket packet) {
        if (Minecraft.getInstance().screen instanceof GunRefitScreen screen) {
            screen.applyResult(packet);
        }
    }

    /** 快捷键注册（MOD 总线；TaCZ 不存在时不注册）。 */
    @Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModClientEvents {
        private ModClientEvents() {
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            if (!ModList.get().isLoaded("tacz")) {
                return;
            }
            GunRefitKey.register(event);
            RxSkillsMod.LOGGER.info("[RxRefit] 已注册改装快捷键（默认 X 键）");
        }
    }

    /** 改装快捷键：默认 X，分类与技能键一致。 */
    public static final class GunRefitKey {
        public static KeyMapping REFIT_KEY;

        private GunRefitKey() {
        }

        public static void register(RegisterKeyMappingsEvent event) {
            if (REFIT_KEY != null) {
                return;
            }
            REFIT_KEY = new KeyMapping(
                    "key.neoncmrx.refit",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_X,
                    "category.neoncmrx");
            event.register(REFIT_KEY);
        }
    }
}
