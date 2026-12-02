package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;
import com.rx.skills.Skill;
import com.rx.skills.SkillRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 读条动画 HUD 图层（/runwork &lt;time&gt; &lt;tex&gt; &lt;title&gt; 指令触发）。
 * <p>
 * 由 {@code RenderGuiEvent.Post} 事件驱动（见 RxSkillsClient），与技能 HUD 并列渲染：
 * <ul>
 *   <li>读条位于技能 HUD 技能图标下方 10px，水平居中于技能图标整体；</li>
 *   <li>宽度固定 200px、高度 20px（比技能图标高 4px），细白边外框 + 内部半透明背景；</li>
 *   <li>蓝色进度填充从左到右完整跑完指定时长；</li>
 *   <li>条内显示 tex 指定的技能图标贴图（rage/binding/poshack 等技能 id），图标在条内
 *       垂直与水平居中，图标右侧显示 title 自定义文字；无其他装饰元素。</li>
 * </ul>
 * 客户端收到 S2C {@code RunWorkStartPacket}（seconds + tex + title）后调用
 * {@link #startWork(int, String, String)} 启动读条；时长跑完后自动隐藏。
 */
public final class WorkBarHud {
    /** 读条是否激活 */
    private static boolean active = false;
    /** 读条开始时间戳（毫秒） */
    private static long startMillis = 0L;
    /** 读条总时长（毫秒） */
    private static long durationMillis = 0L;

    /** 当前显示图片（tex 指定的技能图标贴图） */
    private static ResourceLocation currentIcon = null;
    /** 当前显示文字（title） */
    private static String currentTitle = "";

    /** 未指定 tex / 未知 tex 时的默认图标（复用血怒技能贴图 rage.png） */
    private static final ResourceLocation DEFAULT_ICON =
            new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/rage.png");

    /** 读条宽度（像素） */
    private static final int BAR_WIDTH = 200;
    /** 读条高度（像素），原技能图标 16px 基础上加 4px */
    private static final int BAR_HEIGHT = 20;
    /** 外框边线粗细（像素） */
    private static final int BORDER = 1;
    /** 技能图标边长（像素，对齐 SkillHud.ICON_SIZE） */
    private static final int ICON_SIZE = 16;
    /** 技能图标间距（像素，对齐 SkillHud.ICON_GAP） */
    private static final int ICON_GAP = 4;

    private WorkBarHud() {
    }

    /**
     * 开始读条动画（S2C RunWorkStartPacket 驱动）：指定时长秒数、显示图片 tex
     * （技能 id，映射到对应技能图标贴图）与自定义文字 title；
     * 读条从左到右完整跑完该时长，结束后自动隐藏。
     */
    public static void startWork(int seconds, String tex, String title) {
        if (seconds <= 0) {
            return;
        }
        active = true;
        startMillis = System.currentTimeMillis();
        durationMillis = seconds * 1000L;
        currentIcon = resolveIcon(tex);
        currentTitle = title == null ? "" : title;
        RxSkillsMod.LOGGER.info("[RxSkills] 客户端开始读条动画: {} 秒, tex={}, title={}",
                seconds, tex, currentTitle);
    }

    /** 查询读条是否激活。 */
    public static boolean isActive() {
        return active;
    }

    /** tex（技能 id）-> 技能图标贴图；未知 / 空时回退默认图标。 */
    private static ResourceLocation resolveIcon(String tex) {
        if (tex == null || tex.isEmpty()) {
            return DEFAULT_ICON;
        }
        return SkillRegistry.getInstance().getById(tex)
                .map(Skill::getIcon)
                .orElse(DEFAULT_ICON);
    }

    /** HUD 渲染入口（RenderGuiEvent.Post 回调，与 SkillHud 并列）。 */
    public static void render(GuiGraphics guiGraphics, float partialTick) {
        if (!active) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.options == null) {
            return;
        }
        // F1 隐藏 HUD 时同步隐藏读条
        if (client.options.hideGui) {
            return;
        }

        long elapsed = System.currentTimeMillis() - startMillis;
        if (elapsed >= durationMillis) {
            active = false;
            return;
        }
        // 进度 0 -> 1，决定蓝色填充宽度
        float progress = (float) elapsed / (float) durationMillis;

        int scaledWidth = guiGraphics.guiWidth();
        int scaledHeight = guiGraphics.guiHeight();

        // ---- 对齐 SkillHud：技能图标 16x16、间距 4px，整体水平居中，位于原版物品栏上方 20px ----
        int skillCount = ClientSkillManager.getInstance().getLocalSkills().size();
        int safeCount = Math.max(1, skillCount);
        int totalWidth = safeCount * ICON_SIZE + (safeCount - 1) * ICON_GAP;
        int startX = scaledWidth / 2 - totalWidth / 2;
        int iconTopY = scaledHeight - 82 - 20 - ICON_SIZE / 2;

        // ---- 读条位置：技能图标下方 10px，水平居中于技能图标整体 ----
        int barX = startX + totalWidth / 2 - BAR_WIDTH / 2;
        int barY = iconTopY + ICON_SIZE + 10;
        int innerX = barX + BORDER;
        int innerY = barY + BORDER;
        int innerW = BAR_WIDTH - BORDER * 2;
        int innerH = BAR_HEIGHT - BORDER * 2;

        // ---- 1. 内部浅色半透明背景（半透明浮层效果） ----
        guiGraphics.fill(innerX, innerY, innerX + innerW, innerY + innerH, 0xAAE0E8F0);

        // ---- 2. 蓝色进度填充（从左到右，覆盖内部区已跑部分） ----
        int fillW = (int) (innerW * progress);
        if (fillW > 0) {
            guiGraphics.fill(innerX, innerY, innerX + fillW, innerY + innerH, 0x993088F0);
        }

        // ---- 3. 细白边矩形外框（四边各 BORDER 像素，白色实线） ----
        guiGraphics.fill(barX, barY, barX + BAR_WIDTH, barY + BORDER, 0xFFFFFFFF);
        guiGraphics.fill(barX, barY + BAR_HEIGHT - BORDER, barX + BAR_WIDTH, barY + BAR_HEIGHT, 0xFFFFFFFF);
        guiGraphics.fill(barX, barY, barX + BORDER, barY + BAR_HEIGHT, 0xFFFFFFFF);
        guiGraphics.fill(barX + BAR_WIDTH - BORDER, barY, barX + BAR_WIDTH, barY + BAR_HEIGHT, 0xFFFFFFFF);

        // ---- 4. 指定图片（tex 技能图标，16x16，条内左侧贴边、垂直居中，文字保持在图片右侧） ----
        int iconX = barX + BORDER;
        int iconY = barY + (BAR_HEIGHT - ICON_SIZE) / 2;
        guiGraphics.blit(currentIcon, iconX, iconY, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

        // ---- 5. 指定文字（title，图标右侧，白字带阴影，可溢出外框右侧） ----
        if (currentTitle != null && !currentTitle.isEmpty()) {
            guiGraphics.drawString(client.font, Component.literal(currentTitle),
                    iconX + ICON_SIZE + 4, barY + BAR_HEIGHT / 2 - 4, 0xFFFFFF, true);
        }
    }
}
