package com.rx.skills.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * 广播 HUD 图层（v1.3.6，控制面板「管理广播」功能）。
 * <p>
 * 由 {@code RenderGuiEvent.Post} 事件驱动（见 RxSkillsClient），渲染最近一次收到的广播：
 * <ul>
 *   <li><b>左下角广播</b>：文本带边框，框高与物品栏（HUD 底部物品栏）同高（20px），
 *       框长与字数相关（左右留内边距），不限制字数（v1.3.9 取消 15 字截断，显示完整文本）；显示在屏幕左下角。</li>
 *   <li><b>正中小字广播</b>：文本显示在游戏准星偏上位置（屏幕中心上方 40px），无边框。</li>
 * </ul>
 * 两种位置各自独立显示最近一次对应类型的广播（后发覆盖先发，合理默认）；
 * 显示持续 5 秒，最后 1 秒线性淡出。
 */
public final class BroadcastHud {
    /** 广播显示总时长（毫秒），5 秒 */
    private static final long SHOW_MS = 5000L;
    /** 淡出时长（毫秒），最后 1 秒 */
    private static final long FADE_MS = 1000L;
    /** 框高：与物品栏（HUD 底部物品栏）同高（原版 hotbar 含边框 20px） */
    private static final int BOX_H = 20;
    /** 框左右内边距（像素） */
    private static final int BOX_PAD_X = 5;
    /** 正中小字广播距屏幕中心上方的偏移（准星偏上） */
    private static final int CENTER_OFFSET_ABOVE = 40;

    /** 左下角广播：当前文本（null 表示无广播） */
    private static String cornerText = null;
    private static int cornerColor = 0xFFFFFFFF;
    private static long cornerStart = 0L;

    /** 正中小字广播：当前文本（null 表示无广播） */
    private static String centerText = null;
    private static int centerColor = 0xFFFFFFFF;
    private static long centerStart = 0L;

    private BroadcastHud() {
    }

    /** 展示一条广播（S2C 广播包驱动）：center=true 为正中小字，false 为左下角带框。 */
    public static void show(String text, int color, boolean center) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (center) {
            centerText = text;
            centerColor = color;
            centerStart = System.currentTimeMillis();
        } else {
            // 左下角广播不截断（v1.3.9 取消 15 字上限），保留完整文本，框长随字数自适应
            cornerText = text;
            cornerColor = color;
            cornerStart = System.currentTimeMillis();
        }
    }

    /** HUD 渲染入口（RenderGuiEvent.Post 回调，Forge 客户端）。 */
    public static void render(GuiGraphics guiGraphics, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.options == null) {
            return;
        }
        // F1 隐藏 HUD 时同步隐藏广播图层
        if (client.options.hideGui) {
            return;
        }
        int scaledWidth = guiGraphics.guiWidth();
        int scaledHeight = guiGraphics.guiHeight();
        long now = System.currentTimeMillis();
        renderCenter(guiGraphics, client, scaledWidth, scaledHeight, now);
        renderCorner(guiGraphics, client, scaledWidth, scaledHeight, now);
    }

    /** 正中小字广播：准星偏上、无框，5 秒后淡出。 */
    private static void renderCenter(GuiGraphics guiGraphics, Minecraft client, int w, int h, long now) {
        if (centerText == null) {
            return;
        }
        long elapsed = now - centerStart;
        if (elapsed >= SHOW_MS) {
            centerText = null;
            return;
        }
        int alpha = alphaAt(elapsed);
        int color = (alpha << 24) | (centerColor & 0xFFFFFF);
        int textWidth = client.font.width(centerText);
        int x = w / 2 - textWidth / 2;
        int y = h / 2 - CENTER_OFFSET_ABOVE;
        guiGraphics.drawString(client.font, Component.literal(centerText), x, y, color, true);
    }

    /** 左下角广播：带框、与物品栏同高、长度随字数、不限制字数，5 秒后淡出。 */
    private static void renderCorner(GuiGraphics guiGraphics, Minecraft client, int w, int h, long now) {
        if (cornerText == null) {
            return;
        }
        long elapsed = now - cornerStart;
        if (elapsed >= SHOW_MS) {
            cornerText = null;
            return;
        }
        int alpha = alphaAt(elapsed);
        int textWidth = client.font.width(cornerText);
        int boxW = textWidth + BOX_PAD_X * 2 + 2;
        int x = 2;
        int y = h - BOX_H; // 框底与物品栏底齐平（屏幕左下角）
        // 半透明黑底（背景不透明度 = alpha * 150 / 255，约 59%）
        int bg = ((alpha * 150 / 255) << 24) | 0x000000;
        guiGraphics.fill(x, y, x + boxW, y + BOX_H, bg);
        // 白色边框（四边，随 alpha 淡出）
        int border = (alpha << 24) | 0xFFFFFF;
        guiGraphics.fill(x, y, x + boxW, y + 1, border);
        guiGraphics.fill(x, y + BOX_H - 1, x + boxW, y + BOX_H, border);
        guiGraphics.fill(x, y, x + 1, y + BOX_H, border);
        guiGraphics.fill(x + boxW - 1, y, x + boxW, y + BOX_H, border);
        // 广播文本（按所选颜色渲染，垂直居中）
        int textColor = (alpha << 24) | (cornerColor & 0xFFFFFF);
        int textY = y + (BOX_H - 9) / 2;
        guiGraphics.drawString(client.font, Component.literal(cornerText), x + BOX_PAD_X + 1, textY, textColor, true);
    }

    /** 计算淡出 alpha（0~255）：前 4 秒全亮，最后 1 秒线性衰减。 */
    private static int alphaAt(long elapsed) {
        if (elapsed < SHOW_MS - FADE_MS) {
            return 255;
        }
        float fade = (float) (SHOW_MS - elapsed) / FADE_MS;
        return Math.max(0, Math.min(255, (int) (255 * fade)));
    }
}
