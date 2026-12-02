package com.rx.skills.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.rx.skills.GiveItemRegistry;
import com.rx.skills.PlayerRoleManager;
import com.rx.skills.RoleRegistry;
import com.rx.skills.Skill;
import com.rx.skills.SkillRegistry;
import com.rx.skills.SoundPlayRegistry;
import com.rx.skills.net.SkillsNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/**
 * 技能管理页面（M 键开关，v1.1.6 左侧显示，Forge 1.20.1 移植版）。
 * <p>
 * 面板整体在屏幕左侧：顶部蓝条标题栏；左1 在线玩家列表；左2 大选项折叠列表
 * （「可选技能」「给予物品」「广播管理」「修改角色」，前三者点击后展开/跳转，广播管理
 * 打开独立广播管理页；「修改角色」展开后显示四阵营角色列表）；
 * 右大块显示所选玩家已有技能（右键删除）与角色名。
 * 技能分配与角色均由服务端权威保存并 S2C 广播同步，客户端经
 * {@link ClientSkillManager} / {@link ClientRoleManager} 实时反映。
 * 打开面板时隐藏正常 HUD 技能图标（{@link SkillHud#setPanelOpen(boolean)}），关闭后恢复。
 */
public class SkillManageScreen extends Screen {
    /** 面板宽度（300px：前两列各 100px，右大块 100px） */
    private static final int PANEL_W = 300;
    /** 面板高度（230px，为前两格滚动区提供足够空间） */
    private static final int PANEL_H = 230;
    /** 顶部蓝条标题栏高度 */
    private static final int TOP_AREA_H = 22;
    /** 主区域左1列（在线玩家）分隔线 X 偏移 */
    private static final int COL1_OFF = 100;
    /** 主区域左2列（大选项/展开子项）分隔线 X 偏移 */
    private static final int COL2_OFF = 200;
    private static final int ICON_SIZE = 16;
    private static final int ICON_STEP = 20;
    /** 玩家名/角色名最大显示长度 */
    private static final int NAME_MAX_LEN = 16;
    /** 滚动区行高 */
    private static final int ROW_H = 11;

    // ===== 配色 =====
    /** 面板背景：白色带点灰 */
    private static final int COLOR_BG = 0xFFE8E8E8;
    /** 面板边框/分隔线：深灰 */
    private static final int COLOR_BORDER = 0xFF606060;
    /** 顶部蓝条：蓝色 */
    private static final int COLOR_POOL_BG = 0xFF4488CC;
    /** 选项按钮（在线玩家项/大选项）：很淡的黄色 */
    private static final int COLOR_BTN_BG = 0x66FFF3C4;
    /** 选中玩家高亮：略深一点的黄色 */
    private static final int COLOR_BTN_SELECTED = 0x88FFD75F;
    /** 展开子项行背景：更淡的黄色 */
    private static final int COLOR_SUB_BG = 0x44FFF3C4;
    /** 分组标题（阵营）行背景：浅灰蓝 */
    private static final int COLOR_GROUP_BG = 0xFFB8C8D8;
    /** 滚动条轨道：浅灰 */
    private static final int COLOR_SCROLL_TRACK = 0xFFCCCCCC;
    /** 滚动条滑块：中灰 */
    private static final int COLOR_SCROLL_THUMB = 0xFF808080;
    /** 主区域文字：深色（适配浅色背景） */
    private static final int COLOR_TEXT = 0xFF202020;
    /** 标题文字：深色加粗（浅背景上用深色） */
    private static final int COLOR_TITLE = 0xFF102030;

    private int x0;
    private int y0;

    private UUID selectedPlayerUuid;
    private String selectedPlayerName;
    private String statusText = "";

    /** 左1 在线玩家滚动行偏移 */
    private int scrollPlayers;
    /** 左2 大选项/子项滚动行偏移 */
    private int scrollOptions;
    /** 当前展开的大选项：null=无；"skills"=可选技能；"items"=给予物品；"roles"=修改角色（默认全部折叠） */
    private String expandedOption;

    private final List<PlayerInfo> onlinePlayers = new ArrayList<>();

    /** 左2 行类型 */
    private enum RowKind { TOGGLE, SKILL, ROLE, FACTION, ITEM, SUPPORT, SOUND }

    /** 左2 行数据 */
    private static final class OptionRow {
        final RowKind kind;
        final String text;
        final String payload;

        OptionRow(RowKind kind, String text, String payload) {
            this.kind = kind;
            this.text = text;
            this.payload = payload;
        }
    }

    public SkillManageScreen() {
        super(Component.literal("技能管理"));
        // 打开面板：隐藏玩家正常 HUD 技能图标（技能池与 HUD 分离展示，v1.0.8）
        SkillHud.setPanelOpen(true);
        expandedOption = null;
    }

    @Override
    public void onClose() {
        // 关闭面板：恢复显示玩家正常 HUD 技能图标（v1.0.8）
        SkillHud.setPanelOpen(false);
        super.onClose();
    }

    @Override
    protected void init() {
        // 控制面板整体改到左侧显示（固定贴左，垂直居中）
        x0 = 6;
        y0 = (this.height - PANEL_H) / 2;
        selectedPlayerUuid = null;
        selectedPlayerName = null;
        scrollPlayers = 0;
        scrollOptions = 0;
        // 打开时拉取最新技能分配与角色（服务端权威数据）
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.RequestSyncPacket());
    }

    /** 左1/左2 滚动区顶部（内容第一行 y） */
    private int listTop() {
        return y0 + TOP_AREA_H + 15;
    }

    /** 左1/左2 滚动区底部（状态行之上） */
    private int listBottom() {
        return y0 + PANEL_H - 14;
    }

    private int visibleRows() {
        return Math.max(1, (listBottom() - listTop()) / ROW_H);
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

        // ===== 顶部蓝条标题栏 =====
        guiGraphics.fill(x0, y0, x0 + PANEL_W, y0 + TOP_AREA_H, COLOR_POOL_BG);
        guiGraphics.fill(x0, y0 + TOP_AREA_H - 1, x0 + PANEL_W, y0 + TOP_AREA_H, COLOR_BORDER);
        guiGraphics.drawString(client.font, Component.literal("技能管理 · 左侧控制面板"), x0 + 4, y0 + 5, 0xFFFFFFFF, true);
        guiGraphics.drawString(client.font, Component.literal("M/ESC 关闭"), x0 + PANEL_W - 54, y0 + 5, 0xFFFFFFFF, true);

        // ===== 主区域边界分隔线（左1/左2、左/右） =====
        int mainTop = y0 + TOP_AREA_H;
        int col1 = x0 + COL1_OFF;
        int col2 = x0 + COL2_OFF;
        guiGraphics.fill(col1 - 1, mainTop, col1, y0 + PANEL_H, COLOR_BORDER);
        guiGraphics.fill(col2 - 1, mainTop, col2, y0 + PANEL_H, COLOR_BORDER);
        guiGraphics.fill(x0, mainTop, x0 + PANEL_W, mainTop + 1, COLOR_BORDER);

        // ===== 左1：在线玩家列表（带滚动条，支持鼠标滚轮） =====
        guiGraphics.drawString(client.font, Component.literal("在线玩家"), x0 + 3, mainTop + 3, COLOR_TITLE, true);
        refreshPlayers();
        int playerRows = onlinePlayers.size();
        scrollPlayers = clamp(scrollPlayers, 0, Math.max(0, playerRows - visibleRows()));
        int visible = visibleRows();
        for (int i = 0; i < visible; i++) {
            int idx = scrollPlayers + i;
            if (idx >= onlinePlayers.size()) {
                break;
            }
            PlayerInfo entry = onlinePlayers.get(idx);
            String name = entry.getProfile().getName();
            boolean selected = entry.getProfile().getId().equals(selectedPlayerUuid);
            int lineY = listTop() + i * ROW_H;
            guiGraphics.fill(x0 + 2, lineY, col1 - 3, lineY + ROW_H - 1,
                    selected ? COLOR_BTN_SELECTED : COLOR_BTN_BG);
            guiGraphics.drawString(client.font,
                    Component.literal(name.length() > NAME_MAX_LEN ? name.substring(0, NAME_MAX_LEN) : name),
                    x0 + 4, lineY + 1, selected ? 0xFF7A4A00 : COLOR_TEXT, true);
        }
        drawScrollBar(guiGraphics, col1 - 3, listTop(), listBottom(), playerRows, visible, scrollPlayers);

        // ===== 左2：大选项列表（折叠式；可选技能/修改角色，默认折叠；带滚动条） =====
        guiGraphics.drawString(client.font, Component.literal("选项"), col1 + 3, mainTop + 3, COLOR_TITLE, true);
        List<OptionRow> rows = buildOptionRows();
        int optionRows = rows.size();
        scrollOptions = clamp(scrollOptions, 0, Math.max(0, optionRows - visibleRows()));
        for (int i = 0; i < visible; i++) {
            int idx = scrollOptions + i;
            if (idx >= rows.size()) {
                break;
            }
            OptionRow row = rows.get(idx);
            int lineY = listTop() + i * ROW_H;
            switch (row.kind) {
                case TOGGLE -> {
                    guiGraphics.fill(col1 + 2, lineY, col2 - 3, lineY + ROW_H - 1, COLOR_BTN_BG);
                    guiGraphics.drawString(client.font, Component.literal(row.text),
                            col1 + 4, lineY + 1, COLOR_TEXT, true);
                }
                case SKILL, ROLE, ITEM, SUPPORT, SOUND -> {
                    guiGraphics.fill(col1 + 2, lineY, col2 - 3, lineY + ROW_H - 1, COLOR_SUB_BG);
                    String label = row.text.length() > NAME_MAX_LEN ? row.text.substring(0, NAME_MAX_LEN) : row.text;
                    guiGraphics.drawString(client.font, Component.literal(label),
                            col1 + 6, lineY + 1, COLOR_TEXT, true);
                }
                case FACTION -> {
                    guiGraphics.fill(col1 + 2, lineY, col2 - 3, lineY + ROW_H - 1, COLOR_GROUP_BG);
                    guiGraphics.drawString(client.font, Component.literal("—— " + row.text + " ——"),
                            col1 + 4, lineY + 1, 0xFF102030, true);
                }
            }
        }
        drawScrollBar(guiGraphics, col2 - 3, listTop(), listBottom(), optionRows, visible, scrollOptions);

        // ===== 右大块：所选玩家已有技能（右键删除）+ 角色名 =====
        guiGraphics.drawString(client.font, Component.literal(selectedPlayerName == null
                        ? "已有技能（先选择玩家）" : "已有技能·" + selectedPlayerName + "（右键删除）"),
                col2 + 3, mainTop + 3, COLOR_TITLE, true);
        if (selectedPlayerName != null) {
            String role = ClientRoleManager.getInstance().getRoleOf(selectedPlayerUuid);
            guiGraphics.drawString(client.font, Component.literal("角色：" + role), col2 + 3, mainTop + 14, 0xFF004488, true);
        }
        List<Skill> owned = selectedPlayerUuid == null
                ? List.of() : ClientSkillManager.getInstance().getSkillsOf(selectedPlayerUuid);
        int iconX = col2 + 4;
        int iconY = mainTop + 26;
        for (Skill skill : owned) {
            guiGraphics.fill(iconX - 1, iconY - 1, iconX + ICON_SIZE + 1, iconY + ICON_SIZE + 1, 0xFF000000);
            guiGraphics.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, 0x55222222);
            guiGraphics.blit(skill.getIcon(), iconX, iconY, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            // 右键删除标记：图标右上角红色小点（v1.1.0）
            guiGraphics.fill(iconX + ICON_SIZE - 3, iconY, iconX + ICON_SIZE, iconY + 3, 0xFFCC2222);
            iconX += ICON_STEP;
        }

        // 底部操作提示
        if (!statusText.isEmpty()) {
            guiGraphics.drawCenteredString(client.font, Component.literal(statusText),
                    x0 + PANEL_W / 2, y0 + PANEL_H - 12, 0xFF202020);
        }
    }

    /**
     * 构建左2 大选项行列表（同级重排）：
     * 所有大选项均为同级 TOGGLE 行；展开的大选项连同其子项紧随其后，未展开的大选项排在最后。
     * 因此「修改角色」始终作为同级大选项排在列表最底部，不会被挤进「可选技能」展开后的技能列表内部；
     * 展开状态互斥（同一时间只展开一个大选项），再次点击即可折叠。
     */
    private List<OptionRow> buildOptionRows() {
        List<OptionRow> rows = new ArrayList<>();
        boolean skillsOpen = "skills".equals(expandedOption);
        boolean itemsOpen = "items".equals(expandedOption);
        boolean rolesOpen = "roles".equals(expandedOption);
        boolean supportOpen = "support".equals(expandedOption);
        boolean soundOpen = "sound".equals(expandedOption);

        if (skillsOpen) {
            rows.add(new OptionRow(RowKind.TOGGLE, "▼ 可选技能", "skills"));
            for (Skill skill : SkillRegistry.getInstance().getSkills()) {
                rows.add(new OptionRow(RowKind.SKILL, skill.getName(), skill.getId()));
            }
        } else {
            rows.add(new OptionRow(RowKind.TOGGLE, "▶ 可选技能", "skills"));
        }
        if (itemsOpen) {
            rows.add(new OptionRow(RowKind.TOGGLE, "▼ 给予物品", "items"));
            for (GiveItemRegistry.GiveItem item : GiveItemRegistry.getItems()) {
                rows.add(new OptionRow(RowKind.ITEM, item.name(), item.name()));
            }
        } else {
            rows.add(new OptionRow(RowKind.TOGGLE, "▶ 给予物品", "items"));
        }
        // v1.3.6：广播管理入口（点击后展开独立广播管理页，不占用展开子项区）
        rows.add(new OptionRow(RowKind.TOGGLE, "▶ 广播管理", "broadcast"));
        // v1.6.9：音效播放只使用左列玩家，不再显示 @p/@s/@a/@e 目标选择器。
        if (soundOpen) {
            rows.add(new OptionRow(RowKind.TOGGLE, "▼ 音效播放", "sound"));
            rows.add(new OptionRow(RowKind.FACTION, "播放音效", ""));
            for (SoundPlayRegistry.SoundEntry sound : SoundPlayRegistry.getSounds()) {
                rows.add(new OptionRow(RowKind.SOUND, sound.label(), sound.id()));
            }
        } else {
            rows.add(new OptionRow(RowKind.TOGGLE, "▶ 音效播放", "sound"));
        }
        // v1.6.0：支援刷新大选项（CI / GOC 编队）
        if (supportOpen) {
            rows.add(new OptionRow(RowKind.TOGGLE, "▼ 支援刷新", "support"));
            rows.add(new OptionRow(RowKind.SUPPORT, "CI突袭部队", "ci"));
            rows.add(new OptionRow(RowKind.SUPPORT, "GOC攻击小组", "goc"));
        } else {
            rows.add(new OptionRow(RowKind.TOGGLE, "▶ 支援刷新", "support"));
        }
        if (rolesOpen) {
            rows.add(new OptionRow(RowKind.TOGGLE, "▼ 修改角色", "roles"));
            for (String faction : RoleRegistry.getFactions()) {
                rows.add(new OptionRow(RowKind.FACTION, faction, faction));
                for (String role : RoleRegistry.getRolesOfFaction(faction)) {
                    rows.add(new OptionRow(RowKind.ROLE, role, role));
                }
            }
        } else {
            rows.add(new OptionRow(RowKind.TOGGLE, "▶ 修改角色", "roles"));
        }
        return rows;
    }

    /** 绘制竖向滚动条（轨道 + 滑块），x 为滚动条右侧边界。 */
    private void drawScrollBar(GuiGraphics guiGraphics, int x, int top, int bottom, int total, int visible, int offset) {
        if (total <= visible) {
            return;
        }
        int trackH = bottom - top;
        guiGraphics.fill(x - 2, top, x, bottom, COLOR_SCROLL_TRACK);
        int thumbH = Math.max(10, trackH * visible / total);
        int maxOffset = Math.max(1, total - visible);
        int thumbY = top + (trackH - thumbH) * offset / maxOffset;
        guiGraphics.fill(x - 2, thumbY, x, thumbY + thumbH, COLOR_SCROLL_THUMB);
    }

    private void refreshPlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null) {
            return;
        }
        Collection<PlayerInfo> list = client.getConnection().getOnlinePlayers();
        onlinePlayers.clear();
        onlinePlayers.addAll(list);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mainTop = y0 + TOP_AREA_H;
        int col1 = x0 + COL1_OFF;
        int col2 = x0 + COL2_OFF;

        if (button == 0) {
            // 左1：选择玩家
            int lineY = listTop();
            for (int i = 0; i < visibleRows(); i++) {
                int idx = scrollPlayers + i;
                if (idx >= onlinePlayers.size()) {
                    break;
                }
                PlayerInfo entry = onlinePlayers.get(idx);
                if (mouseX >= x0 + 2 && mouseX <= col1 - 3 && mouseY >= lineY && mouseY <= lineY + ROW_H) {
                    selectedPlayerUuid = entry.getProfile().getId();
                    selectedPlayerName = entry.getProfile().getName();
                    statusText = "已选择玩家: " + selectedPlayerName;
                    return true;
                }
                lineY += ROW_H;
            }

            // 左1 滚动条轨道点击：跳转滚动位置
            if (mouseX >= col1 - 2 && mouseX <= col1 && mouseY >= listTop() && mouseY <= listBottom()
                    && onlinePlayers.size() > visibleRows()) {
                int total = onlinePlayers.size();
                int maxOffset = total - visibleRows();
                int pos = (int) ((mouseY - listTop()) * (maxOffset + 1) / (listBottom() - listTop()));
                scrollPlayers = clamp(pos, 0, maxOffset);
                return true;
            }

            // 左2：大选项 toggle / 子项操作
            List<OptionRow> rows = buildOptionRows();
            lineY = listTop();
            for (int i = 0; i < visibleRows(); i++) {
                int idx = scrollOptions + i;
                if (idx >= rows.size()) {
                    break;
                }
                OptionRow row = rows.get(idx);
                if (mouseX >= col1 + 2 && mouseX <= col2 - 3 && mouseY >= lineY && mouseY <= lineY + ROW_H) {
                    switch (row.kind) {
                        case TOGGLE -> {
                            // 点击大选项：展开/再次点击折叠（互斥处理，同一时间只展开一个大选项）
                            if ("skills".equals(row.payload)) {
                                expandedOption = "skills".equals(expandedOption) ? null : "skills";
                            } else if ("items".equals(row.payload)) {
                                expandedOption = "items".equals(expandedOption) ? null : "items";
                            } else if ("roles".equals(row.payload)) {
                                expandedOption = "roles".equals(expandedOption) ? null : "roles";
                            } else if ("support".equals(row.payload)) {
                                expandedOption = "support".equals(expandedOption) ? null : "support";
                            } else if ("sound".equals(row.payload)) {
                                expandedOption = "sound".equals(expandedOption) ? null : "sound";
                            } else if ("broadcast".equals(row.payload)) {
                                // v1.3.6：广播管理入口 → 打开独立广播管理页
                                Minecraft.getInstance().setScreen(new BroadcastManageScreen());
                                return true;
                            }
                            scrollOptions = 0;
                            return true;
                        }
                        case SKILL -> {
                            addSkillToSelected(row.payload);
                            return true;
                        }
                        case ITEM -> {
                            giveItemToSelected(row.payload);
                            return true;
                        }
                        case ROLE -> {
                            setRoleToSelected(row.payload);
                            return true;
                        }
                        case SUPPORT -> {
                            requestSupportRefresh(row.payload);
                            return true;
                        }
                        case SOUND -> {
                            playSoundToSelected(row.payload);
                            return true;
                        }
                        case FACTION -> {
                            return true;
                        }
                    }
                }
                lineY += ROW_H;
            }

            // 左2 滚动条轨道点击：跳转滚动位置
            if (mouseX >= col2 - 2 && mouseX <= col2 && mouseY >= listTop() && mouseY <= listBottom()
                    && rows.size() > visibleRows()) {
                int maxOffset = rows.size() - visibleRows();
                int pos = (int) ((mouseY - listTop()) * (maxOffset + 1) / (listBottom() - listTop()));
                scrollOptions = clamp(pos, 0, maxOffset);
                return true;
            }
        } else if (button == 1) {
            // 右大块：右键删除所选玩家的已有技能
            if (selectedPlayerName != null) {
                List<Skill> owned = ClientSkillManager.getInstance().getSkillsOf(selectedPlayerUuid);
                int iconX = col2 + 4;
                int iconY = mainTop + 26;
                int slotIdx = 1;
                for (Skill skill : owned) {
                    if (mouseX >= iconX - 1 && mouseX <= iconX + ICON_SIZE + 1
                            && mouseY >= iconY - 1 && mouseY <= iconY + ICON_SIZE + 1) {
                        // 删除以“当前连续槽位”为准（owned 顺序即新槽位顺序，删除后后续技能自动前移）
                        removeSkillFromSelected(slotIdx);
                        return true;
                    }
                    slotIdx++;
                    iconX += ICON_STEP;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        int col1 = x0 + COL1_OFF;
        int col2 = x0 + COL2_OFF;
        int step = amount > 0 ? -1 : 1;
        // 左1：在线玩家列表滚动
        if (mouseX >= x0 + 2 && mouseX <= col1 - 3 && mouseY >= listTop() && mouseY <= listBottom()) {
            scrollPlayers = clamp(scrollPlayers + step, 0, Math.max(0, onlinePlayers.size() - visibleRows()));
            return true;
        }
        // 左2：大选项/展开子项列表滚动
        if (mouseX >= col1 + 2 && mouseX <= col2 - 3 && mouseY >= listTop() && mouseY <= listBottom()) {
            int total = buildOptionRows().size();
            scrollOptions = clamp(scrollOptions + step, 0, Math.max(0, total - visibleRows()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    private void addSkillToSelected(String skillId) {
        if (selectedPlayerName == null) {
            statusText = "请先在左侧选择一名在线玩家";
            return;
        }
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.AddSkillPacket(selectedPlayerName, skillId));
        statusText = "已请求为 " + selectedPlayerName + " 添加技能: " + skillId;
    }

    /** 请求服务端为所选玩家设置角色（大选项“修改角色”展开后选择）。 */
    private void setRoleToSelected(String role) {
        if (selectedPlayerName == null) {
            statusText = "请先在左侧选择一名在线玩家";
            return;
        }
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.SetRolePacket(selectedPlayerName, role));
        statusText = "已请求为 " + selectedPlayerName + " 设置角色: " + role;
    }

    /** 请求服务端移除所选玩家指定技能槽（右键删除，后续技能前移补位）。 */
    private void removeSkillFromSelected(int slot) {
        if (selectedPlayerName == null) {
            statusText = "请先在左侧选择一名在线玩家";
            return;
        }
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.RemoveSkillPacket(selectedPlayerName, slot));
        statusText = "已请求为 " + selectedPlayerName + " 移除技能槽 " + slot + "（后续技能前移补位）";
    }

    /** 请求服务端向左侧选中的玩家播放音效。 */
    private void playSoundToSelected(String soundId) {
        if (selectedPlayerName == null) {
            statusText = "请先在左侧选择一名在线玩家";
            return;
        }
        String label = SoundPlayRegistry.getById(soundId)
                .map(SoundPlayRegistry.SoundEntry::label).orElse(soundId);
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.SoundPlayPacket(soundId, selectedPlayerName));
        statusText = "已请求播放（实时跟随目标）: " + label + " → " + selectedPlayerName;
    }

    /** 请求服务端刷新支援编队（仅旁观模式的观察者会被分配角色）。 */
    private void requestSupportRefresh(String squadId) {
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.SupportRefreshPacket(squadId));
        statusText = "已请求支援刷新: " + ("ci".equals(squadId) ? "CI突袭部队" : "GOC攻击小组");
    }

    /** 请求服务端为所选玩家给予物品（大选项“给予物品”展开后选择）。 */
    private void giveItemToSelected(String itemName) {
        if (selectedPlayerName == null) {
            statusText = "请先在左侧选择一名在线玩家";
            return;
        }
        SkillsNetworking.CHANNEL.sendToServer(new SkillsNetworking.GiveItemPacket(selectedPlayerName, itemName));
        statusText = "已请求为 " + selectedPlayerName + " 给予物品: " + itemName;
    }
}
