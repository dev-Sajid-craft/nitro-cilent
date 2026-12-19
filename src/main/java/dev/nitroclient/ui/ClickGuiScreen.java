package dev.nitroclient.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nitroclient.core.Config;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Presets;
import dev.nitroclient.core.Setting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Window-style menu: one draggable window per category (like Wurst).
 * - Click a module (left or right mouse button) to turn it on/off; its whole row turns blue while it is on.
 * - Click the small arrow at the right of a module (or use the middle button) to open its settings.
 * - Mouse wheel scrolls a window that is taller than the screen; drag a title bar to move it.
 * Windows are clamped to the screen and text is shortened to fit, so nothing is ever half cut off.
 */
public class ClickGuiScreen extends Screen {
    private static final int ACCENT = 0xFF3DDCFF;
    private static final int PANEL_BG = 0xD0101018;
    private static final int TITLE_BG = 0xFF0A0A12;
    private static final int ROW_HOVER = 0x30FFFFFF;
    private static final int ENABLED_BG = 0xFF1E64F0;
    private static final int ENABLED_BG_HOVER = 0xFF3D80FF;
    private static final int ARROW_ZONE = 14;
    private static final int TEXT = 0xFFD8D8D8;
    private static final int TEXT_DIM = 0xFF9A9AA6;
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;
    private static final int GAP = 6;
    private static final int MIN_PANEL_WIDTH = 86;
    private static final int MAX_PANEL_WIDTH = 126;
    private static final int BOTTOM_RESERVED = 40;

    // Remembered while the game is running, so the layout is the same the next time you open the menu.
    private static final Map<Module.Category, int[]> POSITIONS = new EnumMap<>(Module.Category.class);
    private static final Map<Module.Category, Integer> SCROLL = new EnumMap<>(Module.Category.class);
    private static final Set<Module> EXPANDED = new HashSet<>();
    private static final List<Module.Category> ORDER = new ArrayList<>(List.of(Module.Category.values()));

    private enum RowType { MODULE, TOGGLE, SLIDER, RESET, PRESET }

    private record Row(RowType type, Module module, Setting setting, String text, Runnable action) {
        Row(RowType type, Module module, Setting setting) {
            this(type, module, setting, null, null);
        }
    }

    private int panelWidth;
    private Module.Category draggingPanel;
    private int dragOffsetX;
    private int dragOffsetY;
    private Setting draggingSlider;
    private int sliderLeft;
    private int sliderWidth;

    public ClickGuiScreen() {
        super(Component.literal("Nitro Client"));
    }

    // ---- layout ---------------------------------------------------------------------------------

    private int rowHeight() {
        return this.font.lineHeight + 5;
    }

    private int titleHeight() {
        return rowHeight() + 2;
    }

    @Override
    protected void init() {
        Module.Category[] categories = Module.Category.values();
        int n = categories.length;
        panelWidth = Math.max(MIN_PANEL_WIDTH, Math.min(MAX_PANEL_WIDTH, (this.width - 16 - (n - 1) * GAP) / n));
        // If the panels do not fit side by side on a small screen, they wrap onto a second row.
        int perRow = Math.max(1, Math.min(n, (this.width - 8 + GAP) / (panelWidth + GAP)));
        int rowCount = (n + perRow - 1) / perRow;
        int total = perRow * panelWidth + (perRow - 1) * GAP;
        int startX = Math.max(0, (this.width - total) / 2);
        int usableHeight = Math.max(60, this.height - BOTTOM_RESERVED - 14);

        for (int i = 0; i < n; i++) {
            int[] pos = POSITIONS.get(categories[i]);
            if (pos == null) {
                int column = i % perRow;
                int line = i / perRow;
                pos = new int[]{startX + column * (panelWidth + GAP), 14 + line * (usableHeight / rowCount)};
                POSITIONS.put(categories[i], pos);
            }
            clampPosition(pos);
        }
    }

    private void clampPosition(int[] pos) {
        pos[0] = Math.max(0, Math.min(this.width - panelWidth, pos[0]));
        pos[1] = Math.max(12, Math.min(this.height - BOTTOM_RESERVED - titleHeight() - rowHeight() * 3, pos[1]));
    }

    private List<Row> presetRows() {
        List<Row> rows = new ArrayList<>();
        for (String name : Presets.builtInNames()) {
            rows.add(new Row(RowType.PRESET, null, null, "Load: " + name, () -> Presets.loadBuiltIn(name)));
        }
        for (int slot = 1; slot <= Presets.SLOTS; slot++) {
            final int n = slot;
            rows.add(new Row(RowType.PRESET, null, null,
                    "Load slot " + n + (Presets.slotExists(n) ? "" : " (empty)"), () -> Presets.loadSlot(n)));
            rows.add(new Row(RowType.PRESET, null, null, "Save slot " + n, () -> Presets.saveSlot(n)));
        }
        return rows;
    }

    private List<Row> rows(Module.Category category) {
        if (category == Module.Category.PRESETS) {
            return presetRows();
        }
        List<Row> rows = new ArrayList<>();
        for (Module module : ModuleManager.all()) {
            if (module.category() != category) {
                continue;
            }
            rows.add(new Row(RowType.MODULE, module, null));
            if (EXPANDED.contains(module)) {
                for (Setting setting : module.settings()) {
                    rows.add(new Row(setting.isToggle() ? RowType.TOGGLE : RowType.SLIDER, module, setting));
                }
                rows.add(new Row(RowType.RESET, module, null));
            }
        }
        return rows;
    }

    private int visibleRows(Module.Category category, int rowCount) {
        int available = this.height - BOTTOM_RESERVED - POSITIONS.get(category)[1] - titleHeight() - 2;
        return Math.max(1, Math.min(rowCount, available / rowHeight()));
    }

    private int scrollOf(Module.Category category, int rowCount, int visible) {
        int max = Math.max(0, rowCount - visible);
        int value = Math.max(0, Math.min(max, SCROLL.getOrDefault(category, 0)));
        SCROLL.put(category, value);
        return value;
    }

    private int panelHeight(Module.Category category) {
        List<Row> rows = rows(category);
        return titleHeight() + visibleRows(category, rows.size()) * rowHeight() + 2;
    }

    private String fit(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, Math.max(0, maxWidth - this.font.width(".."))) + "..";
    }

    private boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int resetAllX() {
        return this.width / 2 - 88;
    }

    private int closeX() {
        return this.width / 2 + 8;
    }

    private int buttonY() {
        return this.height - 20;
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        graphics.text(this.font, "Nitro Client", 4, 3, ACCENT, true);

        Module hovered = null;
        for (Module.Category category : ORDER) {
            Module h = drawPanel(graphics, category, mouseX, mouseY);
            if (h != null) {
                hovered = h;
            }
        }

        String hint = hovered != null
                ? hovered.description()
                : "Click: on/off    Arrow >: settings    Scroll: scroll    Drag title: move";
        graphics.text(this.font, fit(hint, this.width - 12), this.width / 2 - Math.min(this.font.width(hint), this.width - 12) / 2,
                this.height - 34, TEXT_DIM, true);

        drawButton(graphics, "Reset all settings", resetAllX(), buttonY(), 80, mouseX, mouseY);
        drawButton(graphics, "Close", closeX(), buttonY(), 80, mouseX, mouseY);
    }

    private void drawButton(GuiGraphicsExtractor graphics, String label, int x, int y, int w, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, 14);
        graphics.fill(x, y, x + w, y + 14, hover ? 0xFF2A2A3A : 0xFF16161F);
        graphics.outline(x, y, w, 14, hover ? ACCENT : 0xFF303040);
        String text = fit(label, w - 6);
        graphics.text(this.font, text, x + w / 2 - this.font.width(text) / 2, y + 3, TEXT, true);
    }

    /** Draws one window and returns the module under the mouse (for the description line), if any. */
    private Module drawPanel(GuiGraphicsExtractor graphics, Module.Category category, int mouseX, int mouseY) {
        int[] pos = POSITIONS.get(category);
        int x = pos[0];
        int y = pos[1];
        int w = panelWidth;
        List<Row> rows = rows(category);
        int visible = visibleRows(category, rows.size());
        int scroll = scrollOf(category, rows.size(), visible);
        int rh = rowHeight();
        int th = titleHeight();
        int h = th + visible * rh + 2;

        graphics.fill(x, y, x + w, y + h, PANEL_BG);
        graphics.fill(x, y, x + w, y + th, TITLE_BG);
        graphics.fill(x, y + th - 1, x + w, y + th, ACCENT);
        String title = category.label();
        graphics.text(this.font, title, x + w / 2 - this.font.width(title) / 2, y + (th - this.font.lineHeight) / 2, ACCENT, true);
        if (scroll > 0) {
            graphics.text(this.font, "^", x + w - 10, y + (th - this.font.lineHeight) / 2, TEXT_DIM, true);
        }
        if (scroll + visible < rows.size()) {
            graphics.text(this.font, "v", x + w - 10, y + h - this.font.lineHeight - 3, TEXT_DIM, true);
        }

        Module hovered = null;
        int ry = y + th;
        for (int i = scroll; i < scroll + visible && i < rows.size(); i++) {
            Row row = rows.get(i);
            boolean hover = inside(mouseX, mouseY, x, ry, w, rh);
            int ty = ry + (rh - this.font.lineHeight) / 2;
            if (row.type() == RowType.MODULE && row.module().isEnabled()) {
                graphics.fill(x, ry, x + w, ry + rh, hover ? ENABLED_BG_HOVER : ENABLED_BG);
            } else if (hover) {
                graphics.fill(x, ry, x + w, ry + rh, ROW_HOVER);
            }
            switch (row.type()) {
                case MODULE -> {
                    Module m = row.module();
                    boolean on = m.isEnabled();
                    boolean hasSettings = !m.settings().isEmpty();
                    int textWidth = w - 10 - (hasSettings ? ARROW_ZONE : 0);
                    graphics.text(this.font, fit(m.name(), textWidth), x + 6, ty, on ? 0xFFFFFFFF : TEXT, true);
                    if (hasSettings) {
                        graphics.fill(x + w - ARROW_ZONE, ry + 2, x + w - ARROW_ZONE + 1, ry + rh - 2, 0x40FFFFFF);
                        boolean overArrow = hover && mouseX >= x + w - ARROW_ZONE;
                        graphics.text(this.font, EXPANDED.contains(m) ? "v" : ">", x + w - ARROW_ZONE + 4, ty,
                                overArrow ? 0xFFFFFFFF : (on ? 0xFFDDE8FF : TEXT_DIM), true);
                    }
                    if (hover) {
                        hovered = m;
                    }
                }
                case TOGGLE -> {
                    Setting s = row.setting();
                    String state = s.asBool() ? "ON" : "OFF";
                    int stateWidth = this.font.width(state);
                    graphics.text(this.font, fit(s.name(), w - 18 - stateWidth), x + 10, ty, TEXT, true);
                    graphics.text(this.font, state, x + w - stateWidth - 5, ty, s.asBool() ? GREEN : RED, true);
                }
                case SLIDER -> {
                    Setting s = row.setting();
                    int barLeft = x + 6;
                    int barRight = x + w - 4;
                    graphics.fill(barLeft, ry + 1, barRight, ry + rh - 1, 0x40FFFFFF);
                    graphics.fill(barLeft, ry + 1, barLeft + (int) ((barRight - barLeft) * s.fraction()), ry + rh - 1, 0x803DDCFF);
                    String value = s.display();
                    int valueWidth = this.font.width(value);
                    graphics.text(this.font, fit(s.name(), w - 22 - valueWidth), barLeft + 3, ty, TEXT, true);
                    graphics.text(this.font, value, barRight - valueWidth - 3, ty, TEXT, true);
                }
                case PRESET -> {
                    boolean empty = row.text().endsWith("(empty)");
                    graphics.text(this.font, fit(row.text(), w - 12), x + 6, ty, empty ? TEXT_DIM : (hover ? 0xFFFFFFFF : TEXT), true);
                }
                case RESET -> {
                    String text = "Reset settings";
                    graphics.text(this.font, text, x + w / 2 - this.font.width(text) / 2, ty, hover ? TEXT : TEXT_DIM, true);
                }
            }
            ry += rh;
        }
        return hovered;
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();

        if (button <= 1 && inside(mx, my, resetAllX(), buttonY(), 80, 14)) {
            for (Module module : ModuleManager.all()) {
                module.resetSettings();
            }
            return true;
        }
        if (button <= 1 && inside(mx, my, closeX(), buttonY(), 80, 14)) {
            this.onClose();
            return true;
        }

        for (int i = ORDER.size() - 1; i >= 0; i--) {
            Module.Category category = ORDER.get(i);
            int[] pos = POSITIONS.get(category);
            if (!inside(mx, my, pos[0], pos[1], panelWidth, panelHeight(category))) {
                continue;
            }
            ORDER.remove(i);
            ORDER.add(category);

            if (my < pos[1] + titleHeight()) {
                if (button <= 1) {
                    draggingPanel = category;
                    dragOffsetX = (int) mx - pos[0];
                    dragOffsetY = (int) my - pos[1];
                }
                return true;
            }

            List<Row> rows = rows(category);
            int visible = visibleRows(category, rows.size());
            int scroll = scrollOf(category, rows.size(), visible);
            int index = scroll + (int) ((my - (pos[1] + titleHeight())) / rowHeight());
            if (index >= scroll && index < Math.min(rows.size(), scroll + visible)) {
                clickRow(rows.get(index), button, mx, pos[0]);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void clickRow(Row row, int button, double mx, int panelX) {
        switch (row.type()) {
            case MODULE -> {
                boolean hasSettings = !row.module().settings().isEmpty();
                boolean onArrow = hasSettings && mx >= panelX + panelWidth - ARROW_ZONE;
                if (hasSettings && (onArrow || button == 2)) {
                    if (!EXPANDED.remove(row.module())) {
                        EXPANDED.add(row.module());
                    }
                } else if (button <= 1) {
                    row.module().toggle();
                }
            }
            case TOGGLE -> {
                if (button <= 1) {
                    row.setting().flip();
                }
            }
            case SLIDER -> {
                if (button <= 1) {
                    draggingSlider = row.setting();
                    sliderLeft = panelX + 6;
                    sliderWidth = panelWidth - 10;
                    draggingSlider.setFraction((mx - sliderLeft) / sliderWidth);
                }
            }
            case RESET -> {
                if (button <= 1) {
                    row.module().resetSettings();
                }
            }
            case PRESET -> {
                if (button <= 1 && row.action() != null) {
                    row.action().run();
                }
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSlider != null) {
            draggingSlider.setFraction((event.x() - sliderLeft) / sliderWidth);
            return true;
        }
        if (draggingPanel != null) {
            int[] pos = POSITIONS.get(draggingPanel);
            pos[0] = (int) event.x() - dragOffsetX;
            pos[1] = (int) event.y() - dragOffsetY;
            clampPosition(pos);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean wasDragging = draggingPanel != null || draggingSlider != null;
        draggingPanel = null;
        draggingSlider = null;
        return wasDragging || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (int i = ORDER.size() - 1; i >= 0; i--) {
            Module.Category category = ORDER.get(i);
            int[] pos = POSITIONS.get(category);
            if (inside(mouseX, mouseY, pos[0], pos[1], panelWidth, panelHeight(category))) {
                SCROLL.put(category, SCROLL.getOrDefault(category, 0) - (int) Math.signum(scrollY));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RSHIFT) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Config.save();
        this.minecraft.gui.setScreen(null);
    }
}
