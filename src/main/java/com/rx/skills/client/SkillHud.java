package com.rx.skills.client;

import java.util.List;

import com.rx.skills.ArmedSkill;
import com.rx.skills.ClaymoreSkill;
import com.rx.skills.RxSkillsMod;
import com.rx.skills.Scp173Skill;
import com.rx.skills.SentryTurretSkill;
import com.rx.skills.Skill;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 技能 HUD 图层（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 由 {@code RenderGuiEvent.Post} 事件驱动（见 RxSkillsClient），渲染当前玩家已分配技能槽：
 * <ul>
 *   <li>位于原版物品栏上方 20px 处水平居中，技能图标整体居中；</li>
 *   <li>每个技能图标左上角小字号按键提示（当前实际绑定键）；</li>
 *   <li>冷却期间盖灰色半透明图层 + 缩小版倒计时数字；</li>
 *   <li>位置黑入心流状态：黑色方块 + “心流状态”图标自上而下渐隐；</li>
 *   <li>技能管理面板打开时隐藏本 HUD（技能池在面板内展示）。</li>
 * </ul>
 */
public final class SkillHud {
    /** 技能管理面板是否打开：打开时隐藏正常 HUD 技能图标（技能池与 HUD 分离展示，v1.0.8） */
    private static boolean panelOpen = false;

    /** 设置技能管理面板开关状态（打开面板隐藏 HUD 技能图标，关闭后恢复显示）。 */
    public static void setPanelOpen(boolean open) {
        panelOpen = open;
    }

    // ---------- 位置黑入心流状态（v1.0.9；v1.1.3 起按技能 id 跟踪） ----------

    /** 当前处于心流的技能 id（null 表示无） */
    private static String flowSkillId = null;
    /** 心流开始时间戳（毫秒） */
    private static long flowStartMillis = 0L;
    /** 心流持续时长（毫秒），10 秒 */
    private static final long FLOW_DURATION_MS = 10_000L;
    /** 心流状态图标（healing_gru.png） */
    private static final ResourceLocation FLOW_ICON =
            new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/healing_gru.png");

    // ---------- 隐身斗篷倒计时状态（v1.5.0） ----------

    /** 当前处于隐身斗篷倒计时的技能 id（null 表示无） */
    private static String invisibilitySkillId = null;
    /** 隐身斗篷开始时间戳（毫秒） */
    private static long invisibilityStartMillis = 0L;
    /** 隐身斗篷持续时长（毫秒），13 秒 */
    private static final long INVISIBILITY_DURATION_MS = 13_000L;
    /** 隐身斗篷倒计时图标（special_invisible.png） */
    private static final ResourceLocation INVISIBILITY_ICON =
            new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/special_invisible.png");

    /** 开始心流状态（S2C 心流开始包驱动）：该技能槽绘制黑色方块 + “心流状态”图标渐隐。 */
    public static void startFlow(String skillId) {
        flowSkillId = skillId;
        flowStartMillis = System.currentTimeMillis();
    }

    /** 结束心流状态（S2C 心流结束包驱动，或 10 秒自然到期）：恢复技能图标。 */
    public static void endFlow(String skillId) {
        if (skillId == null || skillId.equals(flowSkillId)) {
            flowSkillId = null;
        }
    }

    // ---------- 隐身斗篷倒计时状态（v1.5.0） ----------

    /** 开始隐身斗篷倒计时（S2C 开始包驱动）：该技能槽绘制黑色方块 + special_invisible.png 渐隐。 */
    public static void startInvisibility(String skillId) {
        invisibilitySkillId = skillId;
        invisibilityStartMillis = System.currentTimeMillis();
    }

    /** 结束隐身斗篷倒计时（S2C 结束包驱动，或 13 秒自然到期）：恢复技能图标。 */
    public static void endInvisibility(String skillId) {
        if (skillId == null || skillId.equals(invisibilitySkillId)) {
            invisibilitySkillId = null;
        }
    }

    /** 当前是否处于隐身斗篷倒计时（客户端左键取消监听用）。 */
    public static boolean isInvisibilityActive() {
        return invisibilitySkillId != null
                && System.currentTimeMillis() - invisibilityStartMillis < INVISIBILITY_DURATION_MS;
    }

    // ---------- SCP-173 被动激活图标状态（v1.1.x） ----------

    /** SCP-173 被动激活态（已锁定目标）：true 时该槽位绘制新图标并 2.4 秒从上到下渐隐 */
    private static boolean scp173Active = false;
    /** SCP-173 激活态开始时间戳（毫秒） */
    private static long scp173StartMillis = 0L;
    /** 激活态图标渐隐持续时长（毫秒），2.4 秒 = 48 tick */
    private static final long SCP173_ACTIVE_DURATION_MS = 2_400L;
    /** 激活态图标（scp_076_stance_rage 素材，已复制为 scp173_active.png） */
    private static final ResourceLocation SCP173_ACTIVE_ICON =
            new ResourceLocation(RxSkillsMod.MOD_ID, "textures/skill/scp173_active.png");

    /** 设置 SCP-173 被动激活态（S2C 图标状态包驱动）：激活时记录开始时间，关闭时恢复原图标。 */
    public static void setScp173Active(boolean active) {
        scp173Active = active;
        if (active) {
            scp173StartMillis = System.currentTimeMillis();
        }
    }

    /** 查询 SCP-173 被动激活态（已锁定目标）：客户端据此在锁定期间禁用移动按键。 */
    public static boolean isScp173Active() {
        return scp173Active;
    }

    /** 技能图标边长（像素） */
    private static final int ICON_SIZE = 16;
    /** 技能图标之间的间距（像素） */
    private static final int ICON_GAP = 4;

    /** 按键提示文字缩放（小字号） */
    private static final float KEY_LABEL_SCALE = 0.7F;
    /** 冷却倒计时数字缩放（比按键提示再小一些，避免遮挡图标） */
    private static final float COOLDOWN_TEXT_SCALE = 0.6F;
    /** 按键提示文字左上角内边距（像素） */
    private static final int KEY_LABEL_PADDING = 1;

    private SkillHud() {
    }

    /** HUD 渲染入口（RenderGuiEvent.Post 回调，Forge 客户端）。 */
    public static void render(GuiGraphics guiGraphics, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.options == null) {
            return;
        }
        // F1 隐藏 HUD 时同步隐藏技能图层
        if (client.options.hideGui) {
            return;
        }

        // 技能管理面板打开时隐藏正常 HUD 技能图标（技能池在面板内展示，v1.0.8 分离展示）
        if (panelOpen) {
            return;
        }

        List<Skill> skills = ClientSkillManager.getInstance().getLocalSkills();
        if (skills.isEmpty()) {
            return;
        }

        int scaledWidth = guiGraphics.guiWidth();
        int scaledHeight = guiGraphics.guiHeight();

        // 整体宽度 = 图标数 * 16 + (图标数-1) * 间距，整体居中
        int totalWidth = skills.size() * ICON_SIZE + (skills.size() - 1) * ICON_GAP;
        int startX = scaledWidth / 2 - totalWidth / 2;

        // v1.0.8：恢复原版物品栏上方 20px 处水平居中
        // 原版物品栏（含热键栏）整体顶部约在 scaledHeight-82，其上方 20px 为技能图标垂直参考线
        int y = scaledHeight - 82 - 20 - ICON_SIZE / 2;

        for (int i = 0; i < skills.size(); i++) {
            Skill skill = skills.get(i);
            int x = startX + i * (ICON_SIZE + ICON_GAP);

            // 槽位背景（半透明黑底 + 内衬），保证图标在任意场景下清晰可见
            guiGraphics.fill(x - 1, y - 1, x + ICON_SIZE + 1, y + ICON_SIZE + 1, 0xAA000000);
            guiGraphics.fill(x, y, x + ICON_SIZE, y + ICON_SIZE, 0x55222222);

            // SCP-173 被动激活态（v1.1.x）：新图标 + 30% 灰色图层 + 2.4 秒从上到下渐隐
            if (Scp173Skill.SKILL_ID.equals(skill.getId()) && scp173Active) {
                drawScp173ActiveOverlay(guiGraphics, client, x, y);
            } else if (invisibilitySkillId != null && invisibilitySkillId.equals(skill.getId())) {
                // 隐身斗篷倒计时（v1.5.0）：黑色方块 + special_invisible.png 从上往下渐隐
                drawInvisibilityOverlay(guiGraphics, client, x, y);
            } else if (flowSkillId != null && flowSkillId.equals(skill.getId())) {
                // 位置黑入心流状态（v1.1.3 按技能 id 匹配，删除前移后仍正确命中）：该槽位绘制黑色方块 + 渐隐
                drawFlowOverlay(guiGraphics, client, x, y);
            } else {
                // 绘制技能图标（整图 16x16）
                guiGraphics.blit(skill.getIcon(),
                        x, y, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            }

            // 冷却状态：灰色半透明图层 + MC 原版字体倒计时数字（按技能 id）
            drawCooldownOverlay(guiGraphics, client, x, y, skill.getId());

            // v1.2.1 武装技能：右上角剩余次数角标；0 次禁用（图标不隐藏）且盖灰色 15% 透明图层
            if (ArmedSkill.SKILL_ID.equals(skill.getId())) {
                drawArmedCharges(guiGraphics, client, x, y);
            }

            // v1.2.7 哨戒炮台技能：右上角剩余次数角标；0 次禁用（图标不隐藏）且盖灰色 15% 透明图层
            if (SentryTurretSkill.SKILL_ID.equals(skill.getId())) {
                drawSentryCharges(guiGraphics, client, x, y);
            }

            // v1.3.1 诡雷技能：右上角剩余次数角标；0 次禁用（图标不隐藏）且盖灰色 15% 透明图层
            if (ClaymoreSkill.SKILL_ID.equals(skill.getId())) {
                drawClaymoreCharges(guiGraphics, client, x, y);
            }

            // 图标左上角按键提示（v1.1.3：槽位=连续列表索引 i+1，删除前移后键位随之更新）
            drawKeyLabel(guiGraphics, client, x, y, i + 1);
        }
    }

    /**
     * 绘制技能冷却图层：灰色半透明覆盖 + 缩小版原版字体倒计时数字（居中）。
     * 倒计时结束（剩余秒数归零）后自动不再绘制，技能恢复可用。
     */
    private static void drawCooldownOverlay(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY, String skillId) {
        long remainSec = ClientCooldownManager.getInstance().remainingSeconds(skillId);
        if (remainSec <= 0) {
            return;
        }
        // 灰色半透明图层盖住技能图标
        guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0x80383838);
        // 缩小的原版字体倒计时数字（居中，剩余秒数向上取整，每秒递减）
        String text = String.valueOf(remainSec);
        float scale = COOLDOWN_TEXT_SCALE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE / 2f, iconY + ICON_SIZE / 2f, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = client.font.width(text);
        guiGraphics.drawString(client.font, Component.literal(text), -textWidth / 2, -4, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 绘制武装技能（v1.2.1）右上角剩余次数角标；剩余次数为 0 时技能禁用：
     * 图标不隐藏，整体盖一层灰色 15% 透明图层（alpha 38），角标仍显示 0。
     * 次数由服务端激活/同步包驱动 {@link ClientArmedManager} 缓存。
     */
    private static void drawArmedCharges(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY) {
        int charges = ClientArmedManager.getInstance().getCharges();
        // 0 次禁用：灰色 15% 透明图层覆盖图标（约 0x26 透明度，灰色）
        if (charges <= 0) {
            guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0x26C8C8C8);
        }
        // 右上角次数数字（小字号，带阴影）：0 次仍显示，与灰层叠加表示禁用
        String text = String.valueOf(Math.max(0, charges));
        float scale = KEY_LABEL_SCALE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE, iconY + KEY_LABEL_PADDING, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = client.font.width(text);
        guiGraphics.drawString(client.font, Component.literal(text), -textWidth, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 绘制诡雷技能（v1.3.1）右上角剩余次数角标；剩余次数为 0 时技能禁用：
     * 图标不隐藏，整体盖一层灰色 15% 透明图层（alpha 38），角标仍显示 0。
     * 次数由服务端激活/回收/同步包驱动 {@link ClientClaymoreManager} 缓存。
     */
    private static void drawClaymoreCharges(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY) {
        int charges = ClientClaymoreManager.getInstance().getCharges();
        // 0 次禁用：灰色 15% 透明图层覆盖图标（约 0x26 透明度，灰色）
        if (charges <= 0) {
            guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0x26C8C8C8);
        }
        // 右上角次数数字（小字号，带阴影）：0 次仍显示，与灰层叠加表示禁用
        String text = String.valueOf(Math.max(0, charges));
        float scale = KEY_LABEL_SCALE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE, iconY + KEY_LABEL_PADDING, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = client.font.width(text);
        guiGraphics.drawString(client.font, Component.literal(text), -textWidth, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 绘制哨戒炮台技能（v1.2.7）右上角剩余次数角标；剩余次数为 0 时技能禁用：
     * 图标不隐藏，整体盖一层灰色 15% 透明图层（alpha 38），角标仍显示 0。
     * 次数由服务端激活/拾取/同步包驱动 {@link ClientSentryTurretManager} 缓存。
     */
    private static void drawSentryCharges(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY) {
        int charges = ClientSentryTurretManager.getInstance().getCharges();
        // 0 次禁用：灰色 15% 透明图层覆盖图标（约 0x26 透明度，灰色）
        if (charges <= 0) {
            guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0x26C8C8C8);
        }
        // 右上角次数数字（小字号，带阴影）：0 次仍显示，与灰层叠加表示禁用
        String text = String.valueOf(Math.max(0, charges));
        float scale = KEY_LABEL_SCALE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE, iconY + KEY_LABEL_PADDING, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = client.font.width(text);
        guiGraphics.drawString(client.font, Component.literal(text), -textWidth, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 在图标左上角绘制按键提示文字，缩放至小字号，带阴影提高可读性。
     * 提示文字取自该技能槽当前实际绑定的按键（改键后会同步变化）。
     */
    private static void drawKeyLabel(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY, int slot) {
        String label = SkillKeybinds.boundKeyLabel(slot);
        if (label == null || label.isEmpty()) {
            return;
        }
        // 按键名过长时缩小并截断，保证不盖住整个图标
        float scale;
        if (label.length() <= 2) {
            scale = KEY_LABEL_SCALE;
        } else if (label.length() <= 4) {
            scale = KEY_LABEL_SCALE * 0.78F;
        } else {
            scale = KEY_LABEL_SCALE * 0.62F;
            label = label.substring(0, 4);
        }
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + KEY_LABEL_PADDING, iconY + KEY_LABEL_PADDING, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawString(client.font, Component.literal(label), 0, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 绘制 SCP-173 被动激活态（v1.1.x）：
     * 图标换成 scp173_active.png 并附一层同尺寸 30% 透明度灰色图层（0x4D808080）；
     * 2.4 秒内图标从上到下渐显（顶部先出现、逐渐向下完整显示，裁剪渐显），灰色图层同步覆盖已显示部分；
     * 2.4 秒渐显完成后图标完整显示（此时可右键瞬移秒杀），期间持续保持完整显示直到被动关闭；
     * 激活态期间图标右上角按键提示为 "mR"，左上角仍保持原绑定键（由外层 drawKeyLabel 绘制）；
     * 关闭被动时由 S2C 状态包恢复原图标。
     */
    private static void drawScp173ActiveOverlay(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY) {
        long elapsed = System.currentTimeMillis() - scp173StartMillis;
        float progress = (float) elapsed / SCP173_ACTIVE_DURATION_MS;
        // 从上到下渐显：progress 0->1 只绘制图标顶部 h 像素（顶部先出现、向下扩展），2.4 秒后 h=16 完整显示
        int h = (int) (ICON_SIZE * Math.min(1.0F, progress));
        if (h > 0) {
            // 新图标（scp173_active.png），顶部 srcY=0 起向下绘制 h 像素
            guiGraphics.blit(SCP173_ACTIVE_ICON, iconX, iconY, 0, 0, ICON_SIZE, h, ICON_SIZE, ICON_SIZE);
            // 30% 透明度灰色图层：覆盖已显示部分
            guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + h, 0x4D808080);
        }
        // 右上角按键提示 "mR"（激活态专属，渐显期间与完整显示后均显示）
        drawKeyLabelTopRight(guiGraphics, client, iconX, iconY, "mR");
    }

    /**
     * 在图标右上角绘制小字号按键提示（SCP-173 激活态 "mR"，右对齐），带阴影提高可读性。
     */
    private static void drawKeyLabelTopRight(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY, String label) {
        if (label == null || label.isEmpty()) {
            return;
        }
        float scale = KEY_LABEL_SCALE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE, iconY + KEY_LABEL_PADDING, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = client.font.width(label);
        guiGraphics.drawString(client.font, Component.literal(label), -textWidth, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 绘制位置黑入心流状态（v1.0.9）：
     * 在技能槽位上绘制与图标同大的黑色方块，方块上叠加“心流状态”图标（healing_gru.png）；
     * 心流图标从**上往下逐渐消失**（裁剪渐隐，顶部先消失），共 10 秒，
     * 10 秒一到图标正好完全消失，随后删除黑色方块与心流图标、恢复技能图标
     * （40 秒冷却由服务端心流结束后下发的 S2C 冷却开始包驱动 HUD 倒计时）。
     */
    private static void drawFlowOverlay(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY) {
        long elapsed = System.currentTimeMillis() - flowStartMillis;
        // 10 秒自然到期：清除心流状态，恢复技能图标（黑色方块随之不再绘制）
        if (elapsed >= FLOW_DURATION_MS) {
            flowSkillId = null;
            return;
        }
        // 黑色方块：与技能图标同大（16x16），盖住技能槽
        guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0xFF000000);

        // “心流状态”图标：从上往下逐渐消失（10 秒线性裁剪渐隐，顶部先消失、底部最后消失）
        float progress = (float) elapsed / FLOW_DURATION_MS;
        int h = (int) (ICON_SIZE * (1.0F - progress));
        if (h > 0) {
            int v = ICON_SIZE - h;
            int drawY = iconY + (ICON_SIZE - h);
            guiGraphics.blit(FLOW_ICON, iconX, drawY, 0, v, ICON_SIZE, h, ICON_SIZE, ICON_SIZE);
        }

        // “心流状态”名称：图标下方小字标注（10 秒心流期间显示）
        String flowName = "心流状态";
        float scale = 0.6F;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE / 2f, iconY + ICON_SIZE + 8, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int textWidth = client.font.width(flowName);
        guiGraphics.drawString(client.font, Component.literal(flowName), -textWidth / 2, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }

    /**
     * 绘制隐身斗篷倒计时（v1.5.0）：
     * 黑色方块 + special_invisible.png 从上往下逐渐消失，共 13 秒；
     * 右上角显示剩余秒数，图标下方标注“隐身斗篷”。
     */
    private static void drawInvisibilityOverlay(GuiGraphics guiGraphics, Minecraft client, int iconX, int iconY) {
        long elapsed = System.currentTimeMillis() - invisibilityStartMillis;
        if (elapsed >= INVISIBILITY_DURATION_MS) {
            invisibilitySkillId = null;
            return;
        }
        guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0xFF000000);

        float progress = (float) elapsed / INVISIBILITY_DURATION_MS;
        int h = (int) (ICON_SIZE * (1.0F - progress));
        if (h > 0) {
            int v = ICON_SIZE - h;
            int drawY = iconY + (ICON_SIZE - h);
            guiGraphics.blit(INVISIBILITY_ICON, iconX, drawY, 0, v, ICON_SIZE, h, ICON_SIZE, ICON_SIZE);
        }

        // 右上角剩余秒数（13 → 1），小字号带阴影
        int remainSec = (int) Math.ceil((INVISIBILITY_DURATION_MS - elapsed) / 1000.0D);
        String text = String.valueOf(Math.max(1, remainSec));
        float numScale = 0.6F;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE, iconY + KEY_LABEL_PADDING, 0);
        guiGraphics.pose().scale(numScale, numScale, 1.0F);
        int textWidth = client.font.width(text);
        guiGraphics.drawString(client.font, Component.literal(text), -textWidth, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();

        String label = "隐身斗篷";
        float scale = 0.6F;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(iconX + ICON_SIZE / 2f, iconY + ICON_SIZE + 8, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        int labelWidth = client.font.width(label);
        guiGraphics.drawString(client.font, Component.literal(label), -labelWidth / 2, 0, 0xFFFFFF, true);
        guiGraphics.pose().popPose();
    }
}
