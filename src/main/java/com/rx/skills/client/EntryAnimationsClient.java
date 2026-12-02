package com.rx.skills.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.rx.skills.EntryAnimKind;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;

/**
 * 客户端入场动画状态与过场模式。
 * <p>
 * 动画期间会临时接管 HUD：取消原版与其它模组的 GUI overlay，关闭聊天输入界面，
 * 并隐藏本地玩家/第一人称手臂；动画结束后恢复玩家原本的 F1（hideGui）状态。
 */
public final class EntryAnimationsClient {

    public static final float DURATION = 12.0F;

    private static EntryAnimKind active;
    private static long startedAt;
    private static boolean cutscenePrepared;
    private static boolean previousHideGui;

    private EntryAnimationsClient() {
    }

    public static void play(EntryAnimKind kind) {
        if (!cutscenePrepared) {
            Minecraft minecraft = Minecraft.getInstance();
            previousHideGui = minecraft != null && minecraft.options.hideGui;
            cutscenePrepared = true;
        }
        active = kind;
        startedAt = System.nanoTime();
        keepCutsceneClean();
    }

    public static void stop() {
        active = null;
        finishCutscene();
    }

    /** 客户端每 tick 维持过场状态：F1 不遮挡动画，聊天输入界面自动关闭。 */
    public static void tick() {
        if (active == null) {
            return;
        }
        keepCutsceneClean();
    }

    private static void keepCutsceneClean() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        if (minecraft.options.hideGui) {
            minecraft.options.hideGui = false;
        }
        if (minecraft.screen instanceof ChatScreen) {
            minecraft.setScreen(null);
        }
    }

    private static void finishCutscene() {
        if (!cutscenePrepared) {
            return;
        }
        cutscenePrepared = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.options.hideGui = previousHideGui;
        }
    }

    public static boolean isPlaying() {
        return active != null;
    }

    /** 动画进行时隐藏本地玩家模型与第一人称手臂。 */
    public static boolean shouldHideLocalPlayer() {
        return active != null;
    }

    public static void render(GuiGraphics graphics, int screenWidth, int screenHeight) {
        if (active == null) {
            return;
        }
        float time = (System.nanoTime() - startedAt) / 1_000_000_000.0F;
        if (time > DURATION + 0.3F) {
            active = null;
            finishCutscene();
            return;
        }

        // v1.6.4：改为全屏铺满（cover）。按屏幕宽高比较大的比例缩放，必要时裁掉少量边缘，
        // 不再用 min 缩放留下左右/上下黑边。
        float scale = Math.max(screenWidth / AnimDraw.W, screenHeight / AnimDraw.H);
        float offsetX = (screenWidth - AnimDraw.W * scale) * 0.5F;
        float offsetY = (screenHeight - AnimDraw.H * scale) * 0.5F;

        // The overlay owns the whole screen while it runs.
        graphics.fill(0, 0, screenWidth, screenHeight, 0xFF040706);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.pose().pushPose();
        graphics.pose().translate(offsetX, offsetY, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);

        if (active == EntryAnimKind.CHAOS) {
            ChaosAnimation.render(graphics, time);
        } else {
            GocAnimation.render(graphics, time);
        }

        graphics.flush();
        graphics.pose().popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
