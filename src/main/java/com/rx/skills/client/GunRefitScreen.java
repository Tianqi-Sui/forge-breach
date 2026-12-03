package com.rx.skills.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;

import com.rx.skills.gun.GunRefitNetworking;
import com.rx.skills.gun.GunRefitService;

import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 任意地点枪械改装界面（v1.6.11，默认 X 键打开）。
 * <p>
 * 左侧为枪械数据允许的六个改装槽位（瞄准镜/枪口/枪托/握把/激光/扩容弹匣），
 * 右侧分页显示「全部已注册且该枪械可安装」的配件图标：
 * <ul>
 *   <li>左键点击配件：直接安装（不消耗、也不要求背包内拥有该配件）；</li>
 *   <li>再次左键点击已安装的配件：卸下；</li>
 *   <li>绿色边框 = 当前已安装；橙色提示 = 枪械配件锁定（强制改装仍然生效）。</li>
 * </ul>
 * 列表与校验均由服务端 {@link GunRefitService} 权威下发/处理。
 */
public final class GunRefitScreen extends Screen {
    private static final int PANEL_W = 344;
    private static final int PANEL_H = 236;
    private static final int HEADER_H = 24;
    private static final int TAB_W = 86;
    private static final int TAB_H = 26;
    private static final int TAB_STEP = 30;
    private static final int CELL = 30;
    private static final int CELL_STEP = 34;
    private static final int COLS = 6;
    private static final int ROWS = 4;
    private static final int PAGE_SIZE = COLS * ROWS;

    // ===== 配色（与技能管理页保持同一浅色风格） =====
    private static final int COLOR_BG = 0xFFE8E8E8;
    private static final int COLOR_BORDER = 0xFF606060;
    private static final int COLOR_HEADER = 0xFF4488CC;
    private static final int COLOR_TAB_BG = 0x66FFF3C4;
    private static final int COLOR_TAB_SEL = 0x88FFD75F;
    private static final int COLOR_CELL_BG = 0xFFDCDCDC;
    private static final int COLOR_CELL_BORDER = 0xFF8A8A8A;
    private static final int COLOR_INSTALLED = 0xFF2E8B57;
    private static final int COLOR_TEXT = 0xFF202020;
    private static final int COLOR_MUTED = 0xFF606060;
    private static final int COLOR_WARN = 0xFFB06000;
    private static final int COLOR_OK = 0xFF2E7D32;
    private static final int COLOR_ERR = 0xFFB00020;

    private int x0;
    private int y0;

    private final List<Entry> entries = new ArrayList<>();
    private final EnumMap<AttachmentType, ResourceLocation> installed = new EnumMap<>(AttachmentType.class);
    private boolean hasGun;
    private boolean locked;
    private int allowedMask;
    private boolean received;

    private AttachmentType tab = AttachmentType.SCOPE;
    private int page;
    private long pendingUntil;
    private Component status;
    private int statusColor = COLOR_MUTED;

    public GunRefitScreen() {
        super(Component.translatable("gui.neoncmrx.refit.title"));
    }

    @Override
    protected void init() {
        x0 = (this.width - PANEL_W) / 2;
        y0 = (this.height - PANEL_H) / 2;
        GunRefitNetworking.CHANNEL.sendToServer(new GunRefitNetworking.RefitOpenPacket());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 服务端下发的配件列表。 */
    public void applyList(GunRefitNetworking.RefitListPacket packet) {
        entries.clear();
        installed.clear();
        installed.putAll(packet.installed);
        hasGun = packet.hasGun;
        locked = packet.locked;
        allowedMask = packet.allowedMask;
        received = true;
        page = 0;
        pendingUntil = 0;

        for (int i = 0; i < packet.ids.size() && i < packet.types.size(); i++) {
            ResourceLocation id = packet.ids.get(i);
            AttachmentType type = packet.types.get(i);
            ItemStack icon = AttachmentItemBuilder.create().setId(id).build();
            entries.add(new Entry(id, type, icon, icon.getHoverName().getString()));
        }
        entries.sort(Comparator.comparing((Entry e) -> e.name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(e -> e.id.toString()));

        if (!allowed(tab)) {
            for (AttachmentType type : GunRefitService.TYPES) {
                if (allowed(type)) {
                    tab = type;
                    break;
                }
            }
        }
        status = null;
    }

    /** 服务端返回的改装结果。 */
    public void applyResult(GunRefitNetworking.RefitResultPacket packet) {
        installed.clear();
        installed.putAll(packet.installed);
        hasGun = packet.hasGun;
        locked = packet.locked;
        pendingUntil = 0;
        status = packet.message;
        statusColor = packet.success ? COLOR_OK : COLOR_ERR;
    }

    private boolean allowed(AttachmentType type) {
        return (allowedMask & (1 << type.ordinal())) != 0;
    }

    private List<AttachmentType> tabTypes() {
        List<AttachmentType> list = new ArrayList<>();
        for (AttachmentType type : GunRefitService.TYPES) {
            if (allowed(type)) {
                list.add(type);
            }
        }
        return list;
    }

    private List<Entry> entriesFor(AttachmentType type) {
        List<Entry> list = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.type == type) {
                list.add(entry);
            }
        }
        return list;
    }

    private int pageCount(List<Entry> list) {
        return Math.max(1, (list.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    // ==================== 布局 ====================

    private int tabX() {
        return x0 + 8;
    }

    private int tabY(int index) {
        return y0 + HEADER_H + 8 + index * TAB_STEP;
    }

    private int gridX() {
        return x0 + TAB_W + 22;
    }

    private int gridY() {
        return y0 + HEADER_H + 8;
    }

    private int cellX(int col) {
        return gridX() + col * CELL_STEP;
    }

    private int cellY(int row) {
        return gridY() + row * CELL_STEP;
    }

    private int pagerY() {
        return gridY() + ROWS * CELL_STEP + 2;
    }

    // ==================== 渲染 ====================

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // 面板
        guiGraphics.fill(x0, y0, x0 + PANEL_W, y0 + PANEL_H, COLOR_BG);
        guiGraphics.fill(x0 - 1, y0 - 1, x0 + PANEL_W + 1, y0, COLOR_BORDER);
        guiGraphics.fill(x0 - 1, y0 + PANEL_H, x0 + PANEL_W + 1, y0 + PANEL_H + 1, COLOR_BORDER);
        guiGraphics.fill(x0 - 1, y0 - 1, x0, y0 + PANEL_H + 1, COLOR_BORDER);
        guiGraphics.fill(x0 + PANEL_W, y0 - 1, x0 + PANEL_W + 1, y0 + PANEL_H + 1, COLOR_BORDER);

        // 标题栏
        guiGraphics.fill(x0, y0, x0 + PANEL_W, y0 + HEADER_H, COLOR_HEADER);
        String heldName = heldGunName();
        String title = Component.translatable("gui.neoncmrx.refit.title").getString()
                + (heldName.isEmpty() ? "" : " · " + heldName);
        guiGraphics.drawString(this.font, fit(title, PANEL_W - 70), x0 + 8, y0 + 8, 0xFFFFFFFF, true);
        guiGraphics.drawString(this.font,
                Component.translatable("gui.neoncmrx.refit.mode").getString(),
                x0 + PANEL_W - 58, y0 + 8, 0xFFDDEBFF, false);

        if (!received) {
            drawCentered(guiGraphics, Component.translatable("gui.neoncmrx.refit.loading").getString(),
                    x0 + PANEL_W / 2, y0 + PANEL_H / 2, COLOR_MUTED);
            return;
        }
        if (!hasGun) {
            drawCentered(guiGraphics, Component.translatable("gui.neoncmrx.refit.no_gun").getString(),
                    x0 + PANEL_W / 2, y0 + PANEL_H / 2, COLOR_ERR);
            drawCentered(guiGraphics, Component.translatable("gui.neoncmrx.refit.hint").getString(),
                    x0 + PANEL_W / 2, y0 + PANEL_H / 2 + 16, COLOR_MUTED);
            return;
        }

        List<AttachmentType> tabs = tabTypes();
        for (int i = 0; i < tabs.size(); i++) {
            AttachmentType type = tabs.get(i);
            int tx = tabX();
            int ty = tabY(i);
            boolean selected = type == tab;
            boolean hover = inside(mouseX, mouseY, tx, ty, TAB_W, TAB_H);
            guiGraphics.fill(tx, ty, tx + TAB_W, ty + TAB_H,
                    selected ? COLOR_TAB_SEL : (hover ? 0xDDFFF3C4 : COLOR_TAB_BG));
            guiGraphics.fill(tx, ty, tx + 3, ty + TAB_H,
                    selected ? COLOR_BORDER : 0x44606060);
            String label = typeName(type).getString();
            guiGraphics.drawString(this.font, label, tx + 8, ty + 8, COLOR_TEXT, false);
            if (installed.containsKey(type)) {
                guiGraphics.fill(tx + TAB_W - 8, ty + TAB_H - 8, tx + TAB_W - 4, ty + TAB_H - 4, COLOR_INSTALLED);
            }
        }

        if (locked) {
            guiGraphics.drawString(this.font,
                    Component.translatable("gui.neoncmrx.refit.locked").getString(),
                    gridX(), y0 + PANEL_H - 28, COLOR_WARN, false);
        }

        List<Entry> list = entriesFor(tab);
        if (tabs.isEmpty() || list.isEmpty()) {
            drawCentered(guiGraphics, Component.translatable("gui.neoncmrx.refit.empty").getString(),
                    gridX() + COLS * CELL_STEP / 2, gridY() + ROWS * CELL_STEP / 2, COLOR_MUTED);
        } else {
            int start = page * PAGE_SIZE;
            int end = Math.min(list.size(), start + PAGE_SIZE);
            ResourceLocation installedId = installed.get(tab);
            Entry hovered = null;
            for (int i = start; i < end; i++) {
                int slot = i - start;
                int col = slot % COLS;
                int row = slot / COLS;
                int cx = cellX(col);
                int cy = cellY(row);
                Entry entry = list.get(i);
                boolean isInstalled = entry.id.equals(installedId);
                boolean hover = inside(mouseX, mouseY, cx, cy, CELL, CELL);
                guiGraphics.fill(cx, cy, cx + CELL, cy + CELL, COLOR_CELL_BG);
                int border = isInstalled ? COLOR_INSTALLED : (hover ? COLOR_HEADER : COLOR_CELL_BORDER);
                guiGraphics.fill(cx, cy, cx + CELL, cy + 1, border);
                guiGraphics.fill(cx, cy + CELL - 1, cx + CELL, cy + CELL, border);
                guiGraphics.fill(cx, cy, cx + 1, cy + CELL, border);
                guiGraphics.fill(cx + CELL - 1, cy, cx + CELL, cy + CELL, border);
                guiGraphics.renderItem(entry.icon, cx + 7, cy + 7, 0);
                if (isInstalled) {
                    guiGraphics.fill(cx + CELL - 7, cy + 1, cx + CELL - 1, cy + 7, COLOR_INSTALLED);
                }
                if (hover) {
                    hovered = entry;
                }
            }
            if (hovered != null) {
                guiGraphics.renderTooltip(this.font, hovered.icon, mouseX, mouseY);
            }

            int pages = pageCount(list);
            if (pages > 1) {
                String pageText = (page + 1) + " / " + pages;
                guiGraphics.drawString(this.font, "<", gridX(), pagerY(), page > 0 ? COLOR_TEXT : COLOR_MUTED, false);
                guiGraphics.drawString(this.font, pageText,
                        gridX() + COLS * CELL_STEP / 2 - this.font.width(pageText) / 2, pagerY(), COLOR_MUTED, false);
                guiGraphics.drawString(this.font, ">",
                        gridX() + COLS * CELL_STEP - 6, pagerY(), page < pages - 1 ? COLOR_TEXT : COLOR_MUTED, false);
            }
        }

        if (status != null) {
            guiGraphics.drawString(this.font, fit(status.getString(), PANEL_W - 116),
                    gridX(), y0 + PANEL_H - 42, statusColor, false);
        } else if (pendingUntil > System.currentTimeMillis()) {
            guiGraphics.drawString(this.font,
                    Component.translatable("gui.neoncmrx.refit.pending").getString(),
                    gridX(), y0 + PANEL_H - 42, COLOR_MUTED, false);
        }

        guiGraphics.drawString(this.font,
                Component.translatable("gui.neoncmrx.refit.hint").getString(),
                gridX(), y0 + PANEL_H - 14, COLOR_MUTED, false);
    }

    // ==================== 输入 ====================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || System.currentTimeMillis() < pendingUntil || !received || !hasGun) {
            return false;
        }
        List<AttachmentType> tabs = tabTypes();
        for (int i = 0; i < tabs.size(); i++) {
            if (inside(mouseX, mouseY, tabX(), tabY(i), TAB_W, TAB_H)) {
                if (tab != tabs.get(i)) {
                    tab = tabs.get(i);
                    page = 0;
                }
                return true;
            }
        }

        List<Entry> list = entriesFor(tab);
        int pages = pageCount(list);
        if (pages > 1) {
            if (inside(mouseX, mouseY, gridX() - 2, pagerY() - 2, 16, 14)) {
                page = Math.max(0, page - 1);
                return true;
            }
            if (inside(mouseX, mouseY, gridX() + COLS * CELL_STEP - 12, pagerY() - 2, 16, 14)) {
                page = Math.min(pages - 1, page + 1);
                return true;
            }
        }

        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            int index = page * PAGE_SIZE + slot;
            if (index >= list.size()) {
                break;
            }
            if (!inside(mouseX, mouseY, cellX(slot % COLS), cellY(slot / COLS), CELL, CELL)) {
                continue;
            }
            Entry entry = list.get(index);
            ResourceLocation installedId = installed.get(tab);
            boolean isInstalled = installedId != null && installedId.equals(entry.id);
            pendingUntil = System.currentTimeMillis() + 2000L;
            status = null;
            GunRefitNetworking.CHANNEL.sendToServer(new GunRefitNetworking.RefitActionPacket(
                    entry.id, tab, !isInstalled));
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 再次按 X 键直接关闭界面（与打开键一致）
        if (GunRefitClient.GunRefitKey.REFIT_KEY != null
                && GunRefitClient.GunRefitKey.REFIT_KEY.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        List<Entry> list = entriesFor(tab);
        int pages = pageCount(list);
        if (pages <= 1) {
            return super.mouseScrolled(mouseX, mouseY, delta);
        }
        if (delta < 0) {
            page = Math.min(pages - 1, page + 1);
        } else if (delta > 0) {
            page = Math.max(0, page - 1);
        }
        return true;
    }

    // ==================== 辅助 ====================

    private String heldGunName() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return "";
        }
        ItemStack stack = client.player.getMainHandItem();
        return stack.isEmpty() ? "" : stack.getHoverName().getString();
    }

    private Component typeName(AttachmentType type) {
        String key = switch (type) {
            case SCOPE -> "scope";
            case MUZZLE -> "muzzle";
            case STOCK -> "stock";
            case GRIP -> "grip";
            case LASER -> "laser";
            case EXTENDED_MAG -> "extended_mag";
            default -> "none";
        };
        return Component.translatable("gui.neoncmrx.refit.type." + key);
    }

    private void drawCentered(GuiGraphics guiGraphics, String text, int centerX, int y, int color) {
        guiGraphics.drawString(this.font, text, centerX - this.font.width(text) / 2, y, color, false);
    }

    private String fit(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && this.font.width(cut + "…") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    /** 一条「已注册配件」条目（图标为运行时构建的 TaCZ 配件物品）。 */
    private static final class Entry {
        final ResourceLocation id;
        final AttachmentType type;
        final ItemStack icon;
        final String name;

        Entry(ResourceLocation id, AttachmentType type, ItemStack icon, String name) {
            this.id = id;
            this.type = type;
            this.icon = icon;
            this.name = name;
        }
    }
}
