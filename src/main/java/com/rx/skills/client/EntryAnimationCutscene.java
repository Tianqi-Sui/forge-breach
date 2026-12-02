package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * v1.6.1：入场动画的纯净过场模式。
 * <p>
 * 动画播放期间取消所有 HUD overlay（聊天栏、物品栏、技能 HUD 等），
 * 关闭聊天输入框，并隐藏本地玩家模型与第一人称手臂；只保留最高层的入场动画。
 */
@Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EntryAnimationCutscene {

    /** 与 EntryAnimationClientSetup 注册的 overlay path 保持一致。 */
    private static final String ENTRY_ANIMATION_PATH = "forge_breach_entry_animation";

    private EntryAnimationCutscene() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            EntryAnimationsClient.tick();
        }
    }

    @SubscribeEvent
    public static void onRenderGuiOverlay(RenderGuiOverlayEvent.Pre event) {
        if (!EntryAnimationsClient.isPlaying()) {
            return;
        }
        if (!ENTRY_ANIMATION_PATH.equals(event.getOverlay().id().getPath())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (EntryAnimationsClient.shouldHideLocalPlayer()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        if (EntryAnimationsClient.shouldHideLocalPlayer()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (EntryAnimationsClient.shouldHideLocalPlayer() && minecraft.player == event.getEntity()) {
            event.setCanceled(true);
        }
    }
}
