package com.rx.skills.client;

import com.rx.skills.net.SkillsNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.lwjgl.glfw.GLFW;

/**
 * 广播管理页（v1.3.6，控制面板「管理广播」大选项点击后展开）。
 * <p>
 * 布局：顶部蓝条标题栏（右上角返回按钮）；内容区从上到下依次为
 * 文字输入框、字体颜色选择（7 色块）、广播位置单选（正中小字 / 左下角）、发送按钮。
 * 客户端 GUI 只负责收集输入，实际发送由服务端权威处理并广播（C2S 广播请求包 +
 * S2C 广播包全服下发）。
 */
public class BroadcastManageScreen extends Screen {
    /** 面板宽度 */
    private static final int PANEL_W = 300;
    /** 面板高度 */
    private static final int PANEL_H = 230;
    /** 顶部蓝条标题栏高度 */
    private static final int TOP_AREA_H = 22;

    // ===== 配色（与 SkillManageScreen 一致） =====
    private static final int COLOR_BG = 0xFFE8E8E8;
    private static final int COLOR_BORDER = 0xFF606060;
    private static final int COLOR_POOL_BG = 0xFF4488CC;
    private static final int COLOR_BTN_BG = 0x66FFF3C4;
    private static final int COLOR_BTN_SELECTED = 0x88FFD75F;
    private static final int COLOR_TEXT = 0xFF202020;
    private static final int COLOR_TITLE = 0xFF102030;

    /** 可选字体颜色（ARGB）：红/黄/绿/青/蓝/紫/白 */
    private static final int[] COLORS = {
            0xFFFF5555, 0xFFFFFF55, 0xFF55FF55, 0xFF55FFFF, 0xFF55AAFF, 0xFFFF55FF, 0xFFFFFFFF
    };
    private static final String[] COLOR_NAMES = { "红", "黄", "绿", "青", "蓝", "紫", "白" };
    private static final int COLOR_COUNT = COLORS.length;
    private static final int COLOR_BOX = 20;
    private static final int COLOR_STEP = 24;

    private int x0;
    private int y0;
    private EditBox inputBox;
    /** 当前选中颜色下标（默认白） */
    private int selectedColorIndex = 6;
    /** 广播位置：true=正中小字，false=左下角（默认正中小字） */
    private boolean positionCenter = true;
    /** 状态提示文字 */
    private String statusText = "";
    private long statusExpireAt = 0L;

    public BroadcastManageScreen() {
        super(Component.translatable("gui.neoncmrx.broadcast.title"));
    }

    @Override
    protected void init() {
        x0 = 6;
        y0 = (this.height - PANEL_H) / 2;
        inputBox = new EditBox(this.font, x0 + 10, y0 + 44, PANEL_W - 20, 18,
                Component.translatable("gui.neoncmrx.broadcast.hint"));
        inputBox.setMaxLength(60);
        inputBox.setBordered(true);
        // EditBox bordered 模式内部背景为纯黑（0xFF000000），文字色必须用亮色否则看不见
        inputBox.setTextColor(0xFFFFFFFF);
        inputBox.setTextColorUneditable(0xFFA0A0A0);
        // 加入事件监听（点击聚焦/键盘输入），渲染在 render 中手动调用以保证盖在面板之上
        addWidget(inputBox);
    }

    // ===== 布局辅助 =====
    private int inputY() {
        return y0 + 44;
    }

    private int colorLabelY() {
        return y0 + 72;
    }

    private int colorRowY() {
        return y0 + 84;
    }

    private int posLabelY() {
        return y0 + 114;
    }

    private int posRowY() {
        return y0 + 126;
    }

    private int sendY() {
        return y0 + 160;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        Minecraft client = Minecraft.getInstance();

        // ===== 面板背景：白色带点灰 + 深灰边框 =====
        guiGraphics.fill(x0, y0, x0 + PANEL_W, y0 + PANEL_H, COLOR_BG);
        guiGraphics.fill(x0 - 1, y0 - 1, x0 + PANEL_W + 1, y0, COLOR_BORDER);
        guiGraphics.fill(x0 - 1, y0 + PANEL_H, x0 + PANEL_W + 1, y0 + PANEL_H + 1, COLOR_BORDER);
        guiGraphics.fill(x0 - 1, y0 - 1, x0, y0 + PANEL_H + 1, COLOR_BORDER);
        guiGraphics.fill(x0 + PANEL_W, y0 - 1, x0 + PANEL_W + 1, y0 + PANEL_H + 1, COLOR_BORDER);

        // ===== 顶部蓝条标题栏 + 返回按钮 =====
        guiGraphics.fill(x0, y0, x0 + PANEL_W, y0 + TOP_AREA_H, COLOR_POOL_BG);
        guiGraphics.fill(x0, y0 + TOP_AREA_H - 1, x0 + PANEL_W, y0 + TOP_AREA_H, COLOR_BORDER);
        guiGraphics.drawString(client.font, Component.translatable("gui.neoncmrx.broadcast.title"),
                x0 + 4, y0 + 5, 0xFFFFFFFF, true);
        // 返回按钮（蓝条右上角）
        guiGraphics.fill(x0 + PANEL_W - 46, y0 + 2, x0 + PANEL_W - 2, y0 + TOP_AREA_H - 4, 0x44FFFFFF);
        guiGraphics.drawString(client.font, Component.translatable("gui.neoncmrx.broadcast.back"),
                x0 + PANEL_W - 42, y0 + 5, 0xFFFFFFFF, true);

        // ===== 文字输入框标签 + 输入框 =====
        guiGraphics.drawString(client.font, Component.translatable("gui.neoncmrx.broadcast.input"),
                x0 + 8, inputY() - 10, COLOR_TITLE, true);
        inputBox.render(guiGraphics, mouseX, mouseY, partialTick);

        // ===== 字体颜色选择（7 色块） =====
        guiGraphics.drawString(client.font, Component.translatable("gui.neoncmrx.broadcast.color"),
                x0 + 8, colorLabelY(), COLOR_TITLE, true);
        for (int i = 0; i < COLOR_COUNT; i++) {
            int cx = x0 + 10 + i * COLOR_STEP;
            int cy = colorRowY();
            // 外框：选中为白色高亮，未选中为深灰
            int border = (i == selectedColorIndex) ? 0xFFFFFFFF : 0xFF404040;
            guiGraphics.fill(cx - 2, cy - 2, cx + COLOR_BOX + 2, cy + COLOR_BOX + 2, border);
            guiGraphics.fill(cx - 1, cy - 1, cx + COLOR_BOX + 1, cy + COLOR_BOX + 1, 0xFF000000);
            guiGraphics.fill(cx, cy, cx + COLOR_BOX, cy + COLOR_BOX, COLORS[i]);
            // 颜色名（色块下方小字）
            guiGraphics.drawString(client.font, Component.literal(COLOR_NAMES[i]),
                    cx + 3, cy + COLOR_BOX + 2, 0xFF404040, false);
        }

        // ===== 广播位置选择（单选） =====
        guiGraphics.drawString(client.font, Component.translatable("gui.neoncmrx.broadcast.position"),
                x0 + 8, posLabelY(), COLOR_TITLE, true);
        drawPositionOption(guiGraphics, client, x0 + 10, posRowY(), 140,
                Component.translatable("gui.neoncmrx.broadcast.center").getString(), positionCenter);
        drawPositionOption(guiGraphics, client, x0 + 155, posRowY(), 140,
                Component.translatable("gui.neoncmrx.broadcast.corner").getString(), !positionCenter);

        // ===== 发送按钮 =====
        int sendX = x0 + 70;
        int sendW = 160;
        guiGraphics.fill(sendX, sendY(), sendX + sendW, sendY() + 22, COLOR_BTN_BG);
        guiGraphics.fill(sendX, sendY(), sendX + sendW, sendY() + 1, COLOR_BORDER);
        guiGraphics.fill(sendX, sendY() + 21, sendX + sendW, sendY() + 22, COLOR_BORDER);
        guiGraphics.fill(sendX, sendY(), sendX + 1, sendY() + 22, COLOR_BORDER);
        guiGraphics.fill(sendX + sendW - 1, sendY(), sendX + sendW, sendY() + 22, COLOR_BORDER);
        guiGraphics.drawCenteredString(client.font, Component.translatable("gui.neoncmrx.broadcast.send"),
                sendX + sendW / 2, sendY() + 6, COLOR_TEXT);

        // ===== 状态提示（2 秒后自动消失） =====
        if (!statusText.isEmpty() && System.currentTimeMillis() < statusExpireAt) {
            guiGraphics.drawCenteredString(client.font, Component.literal(statusText),
                    x0 + PANEL_W / 2, y0 + PANEL_H - 12, 0xFF202020);
        } else {
            statusText = "";
        }
    }

    /** 绘制位置单选按钮（左侧圆形标记 + 文本，选中高亮）。 */
    private void drawPositionOption(GuiGraphics guiGraphics, Minecraft client, int x, int y, int w, String label, boolean selected) {
        guiGraphics.fill(x, y, x + w, y + 20, selected ? COLOR_BTN_SELECTED : COLOR_BTN_BG);
        guiGraphics.fill(x, y, x + w, y + 1, COLOR_BORDER);
        guiGraphics.fill(x, y + 19, x + w, y + 20, COLOR_BORDER);
        guiGraphics.fill(x, y, x + 1, y + 20, COLOR_BORDER);
        guiGraphics.fill(x + w - 1, y, x + w, y + 20, COLOR_BORDER);
        // 圆形单选标记
        guiGraphics.fill(x + 5, y + 6, x + 13, y + 14, selected ? 0xFF202020 : 0xFFB0B0B0);
        if (selected) {
            guiGraphics.fill(x + 7, y + 8, x + 11, y + 12, 0xFFFFFFFF);
        }
        guiGraphics.drawString(client.font, Component.literal(label), x + 18, y + 6, COLOR_TEXT, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // 返回按钮
            if (mouseX >= x0 + PANEL_W - 46 && mouseX <= x0 + PANEL_W - 2
                    && mouseY >= y0 + 2 && mouseY <= y0 + TOP_AREA_H - 4) {
                Minecraft.getInstance().setScreen(new SkillManageScreen());
                return true;
            }
            // 颜色块选择
            for (int i = 0; i < COLOR_COUNT; i++) {
                int cx = x0 + 10 + i * COLOR_STEP;
                if (mouseX >= cx && mouseX <= cx + COLOR_BOX
                        && mouseY >= colorRowY() && mouseY <= colorRowY() + COLOR_BOX) {
                    selectedColorIndex = i;
                    return true;
                }
            }
            // 位置单选：正中小字
            if (mouseX >= x0 + 10 && mouseX <= x0 + 150
                    && mouseY >= posRowY() && mouseY <= posRowY() + 20) {
                positionCenter = true;
                return true;
            }
            // 位置单选：左下角
            if (mouseX >= x0 + 155 && mouseX <= x0 + 295
                    && mouseY >= posRowY() && mouseY <= posRowY() + 20) {
                positionCenter = false;
                return true;
            }
            // 发送按钮
            if (mouseX >= x0 + 70 && mouseX <= x0 + 230
                    && mouseY >= sendY() && mouseY <= sendY() + 22) {
                sendBroadcast();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // ESC 返回控制面板（而非直接关闭回游戏）
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            Minecraft.getInstance().setScreen(new SkillManageScreen());
            return true;
        }
        // 其余按键交由 Screen 自动分发到聚焦的 EditBox（无需手动转发，避免双写）
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** 发送广播请求（C2S）：文本 + 颜色 + 位置，由服务端权威处理并全服广播。 */
    private void sendBroadcast() {
        String text = inputBox.getValue().trim();
        if (text.isEmpty()) {
            setStatus(Component.translatable("gui.neoncmrx.broadcast.status.empty").getString());
            return;
        }
        if (text.length() > 60) {
            text = text.substring(0, 60);
        }
        SkillsNetworking.CHANNEL.sendToServer(
                new SkillsNetworking.BroadcastSendPacket(text, COLORS[selectedColorIndex], positionCenter));
        inputBox.setValue("");
        setStatus(Component.translatable("gui.neoncmrx.broadcast.status.sent").getString());
    }

    private void setStatus(String text) {
        statusText = text;
        statusExpireAt = System.currentTimeMillis() + 2000L;
    }
}
