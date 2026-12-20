package dev.nitroclient.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nitroclient.core.Config;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Presets;
import dev.nitroclient.core.Setting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One window in the middle of the screen: a category list on the left, a search bar on top, module cards
 * in the middle and a Presets tab. Click a card to turn the module on (it turns blue), click the small
 * arrow on a card for its settings. Everything is sized from the screen, so nothing is cut off.
 */
public class ClickGuiScreen extends Screen {
    private static final int BG = 0xF0101018;
    private static final int HEADER = 0xFF0B0B14;
    private static final int SIDE = 0xFF0D0D17;
    private static final int CARD = 0xFF1B1B28;
    private static final int CARD_HOVER = 0xFF282840;
    private static final int ON = 0xFF1E64F0;
    private static final int ON_HOVER = 0xFF3A7BFF;
    private static final int ACCENT = 0xFF3DDCFF;
    private static final int TEXT = 0xFFE4E4EC;
    private static final int DIM = 0xFF8E8E9C;
    private static final int LINE = 0xFF2A2A3A;
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;
    private static final int GAP = 4;
    private static final int MIN_CARD_WIDTH = 118;

    // Remembered while the game runs, so the menu opens where you left it.
    private static int tab;
    private static Module openModule;
    private static String query = "";
    private static final Map<String, Integer> SCROLL = new HashMap<>();

    private EditBox search;
    private Setting draggingSlider;
    private int sliderLeft;
    private int sliderWidth;

    // layout (computed in layout())
    private int winX;
    private int winY;
    private int winW;
    private int winH;
    private int headerH;
    private int sideW;
    private int footerH;
    private int cx;
    private int cy;
    private int cw;
    private int ch;

    public ClickGuiScreen() {
        super(Component.literal("Nitro Client"));
    }

    // ---- layout ---------------------------------------------------------------------------------

    private int lineH() {
        return this.font.lineHeight;
    }

    private int rowH() {
        return lineH() + 8;
    }

    private void layout() {
        winW = Math.min(this.width - 8, 560);
        winH = Math.min(this.height - 8, 330);
        winX = (this.width - winW) / 2;
        winY = (this.height - winH) / 2;
        headerH = 26;
        footerH = lineH() + 6;
        sideW = Math.max(70, Math.min(100, winW / 5));
        cx = winX + sideW + 6;
        cy = winY + headerH + 4;
        cw = winW - sideW - 12;
        ch = winH - headerH - footerH - 8;
    }

    @Override
    protected void init() {
        layout();
        int boxW = Math.min(170, Math.max(80, winW / 3));
        int boxX = winX + winW - 22 - boxW;
        search = new EditBox(this.font, boxX + 5, winY + 9, boxW - 10, lineH(), Component.literal("Search"));
        search.setBordered(false);
        search.setMaxLength(32);
        search.setHint(Component.literal("Search modules..."));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            openModule = null;
            SCROLL.put("search", 0);
        });
        this.addWidget(search);
        this.setInitialFocus(search);
    }

    private String tabLabel(int index) {
        return index == 0 ? "All" : Module.Category.values()[index - 1].label();
    }

    private int tabCount() {
        return Module.Category.values().length + 1;
    }

    private boolean searching() {
        return !query.trim().isEmpty();
    }

    private boolean presetsTab() {
        return !searching() && tab > 0 && Module.Category.values()[tab - 1] == Module.Category.PRESETS;
    }

    private String scrollKey() {
        if (searching()) {
            return "search";
        }
        if (openModule != null) {
            return "module:" + openModule.id();
        }
        return "tab:" + tab;
    }

    private int scrollFor(int maxScroll) {
        int value = Math.max(0, Math.min(Math.max(0, maxScroll), SCROLL.getOrDefault(scrollKey(), 0)));
        SCROLL.put(scrollKey(), value);
        return value;
    }

    private List<Module> visibleModules() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        Module.Category category = tab > 0 ? Module.Category.values()[tab - 1] : null;
        List<Module> list = new ArrayList<>();
        for (Module m : ModuleManager.all()) {
            if (!q.isEmpty()) {
                if (m.name().toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q)) {
                    list.add(m);
                }
            } else if (category == null || m.category() == category) {
                list.add(m);
            }
        }
        return list;
    }

    private boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private String fit(String text, int maxWidth) {
        if (maxWidth <= 0) {
            return "";
        }
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, Math.max(0, maxWidth - this.font.width(".."))) + "..";
    }

    // grid geometry
    private int cols() {
        return Math.max(1, (cw + GAP) / (MIN_CARD_WIDTH + GAP));
    }

    private int cardW() {
        int c = cols();
        return (cw - (c - 1) * GAP) / c;
    }

    private int cardH() {
        return lineH() * 2 + 10;
    }

    private int gridVisibleRows() {
        return Math.max(1, (ch + GAP) / (cardH() + GAP));
    }

    // list geometry (settings and presets)
    private int listRowH() {
        return rowH() + 2;
    }

    private int listTop() {
        return cy + rowH() + GAP;
    }

    private int listVisibleRows() {
        return Math.max(1, (cy + ch - listTop() + 2) / listRowH());
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0x88000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        layout();
        this.extractBackground(graphics, mouseX, mouseY, delta);

        // window
        graphics.fill(winX, winY, winX + winW, winY + winH, BG);
        graphics.outline(winX, winY, winW, winH, LINE);
        graphics.fill(winX, winY, winX + winW, winY + headerH, HEADER);
        graphics.fill(winX, winY + headerH - 1, winX + winW, winY + headerH, ACCENT);
        graphics.text(this.font, "Nitro Client", winX + 8, winY + (headerH - lineH()) / 2, ACCENT, true);

        // search box
        int boxW = Math.min(170, Math.max(80, winW / 3));
        int boxX = winX + winW - 22 - boxW;
        graphics.fill(boxX, winY + 5, boxX + boxW, winY + headerH - 6, 0xFF181824);
        graphics.outline(boxX, winY + 5, boxW, headerH - 11, search.isFocused() ? ACCENT : LINE);
        search.extractRenderState(graphics, mouseX, mouseY, delta);

        // close button
        boolean overClose = inside(mouseX, mouseY, winX + winW - 18, winY + 5, 14, 14);
        graphics.fill(winX + winW - 18, winY + 5, winX + winW - 4, winY + 19, overClose ? 0xFFAA3333 : 0xFF2A1A1A);
        graphics.text(this.font, "x", winX + winW - 14, winY + 5 + (14 - lineH()) / 2, TEXT, true);

        drawSidebar(graphics, mouseX, mouseY);

        String hint = "Click a card to turn it on. Click > for its settings. Type to search.";
        if (searching() || !presetsTab() && openModule == null) {
            Module hovered = drawGrid(graphics, mouseX, mouseY);
            if (hovered != null) {
                hint = hovered.description();
            }
        } else if (presetsTab()) {
            drawPresets(graphics, mouseX, mouseY);
            hint = "Load a ready-made setup, or save your own into a slot.";
        } else {
            drawSettings(graphics, mouseX, mouseY);
            hint = openModule.description();
        }

        // footer
        graphics.text(this.font, fit(hint, cw), cx, winY + winH - footerH + 1, DIM, true);
    }

    private void drawSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(winX, winY + headerH, winX + sideW, winY + winH, SIDE);
        int y = winY + headerH + 6;
        int th = rowH() + 2;
        for (int i = 0; i < tabCount(); i++) {
            boolean selected = i == tab && !searching();
            boolean hover = inside(mouseX, mouseY, winX + 4, y, sideW - 8, th);
            if (selected) {
                graphics.fill(winX + 4, y, winX + sideW - 4, y + th, ON);
            } else if (hover) {
                graphics.fill(winX + 4, y, winX + sideW - 4, y + th, CARD_HOVER);
            }
            graphics.text(this.font, fit(tabLabel(i), sideW - 20), winX + 10, y + (th - lineH()) / 2, selected ? 0xFFFFFFFF : TEXT, true);
            y += th + 2;
        }
        // reset all
        int by = winY + winH - footerH - 18;
        boolean hover = inside(mouseX, mouseY, winX + 4, by, sideW - 8, 16);
        graphics.fill(winX + 4, by, winX + sideW - 4, by + 16, hover ? 0xFF3A2020 : 0xFF241818);
        String label = fit("Reset all", sideW - 16);
        graphics.text(this.font, label, winX + sideW / 2 - this.font.width(label) / 2, by + (16 - lineH()) / 2, 0xFFFF9999, true);
    }

    /** Module cards. Returns the module under the mouse (for the description line). */
    private Module drawGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<Module> mods = visibleModules();
        int cols = cols();
        int cwid = cardW();
        int chgt = cardH();
        int visible = gridVisibleRows();
        int totalRows = (mods.size() + cols - 1) / cols;
        int scroll = scrollFor(totalRows - visible);

        if (mods.isEmpty()) {
            graphics.text(this.font, "No module found.", cx + 4, cy + 4, DIM, true);
            return null;
        }
        Module hovered = null;
        for (int r = 0; r < visible; r++) {
            for (int c = 0; c < cols; c++) {
                int index = (scroll + r) * cols + c;
                if (index >= mods.size()) {
                    break;
                }
                Module m = mods.get(index);
                int x = cx + c * (cwid + GAP);
                int y = cy + r * (chgt + GAP);
                boolean hover = inside(mouseX, mouseY, x, y, cwid, chgt);
                boolean on = m.isEnabled();
                graphics.fill(x, y, x + cwid, y + chgt, on ? (hover ? ON_HOVER : ON) : (hover ? CARD_HOVER : CARD));
                boolean hasSettings = !m.settings().isEmpty();
                int textW = cwid - 12 - (hasSettings ? 14 : 0);
                graphics.text(this.font, fit(m.name(), textW), x + 6, y + 4, 0xFFFFFFFF, true);
                graphics.text(this.font, fit(on ? "ON" : "OFF", textW), x + 6, y + 5 + lineH(), on ? 0xFFDDFFDD : DIM, true);
                if (hasSettings) {
                    boolean overArrow = hover && mouseX >= x + cwid - 16;
                    graphics.fill(x + cwid - 16, y + 2, x + cwid - 15, y + chgt - 2, 0x40FFFFFF);
                    graphics.text(this.font, ">", x + cwid - 11, y + (chgt - lineH()) / 2, overArrow ? 0xFFFFFFFF : 0xFFBBBBCC, true);
                }
                if (hover) {
                    hovered = m;
                }
            }
        }
        if (scroll > 0) {
            graphics.text(this.font, "^", cx + cw - 8, cy - 1, DIM, true);
        }
        if (scroll + visible < totalRows) {
            graphics.text(this.font, "v", cx + cw - 8, cy + ch - lineH(), DIM, true);
        }
        return hovered;
    }

    private void drawSettings(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Module m = openModule;
        int rh = rowH();
        // top bar: back, name, on/off, reset
        drawSmallButton(graphics, "< Back", cx, cy, 44, rh, mouseX, mouseY, false);
        graphics.text(this.font, fit(m.name(), cw - 44 - 56 - 56 - 20), cx + 52, cy + (rh - lineH()) / 2, ACCENT, true);
        drawSmallButton(graphics, m.isEnabled() ? "ON" : "OFF", cx + cw - 112, cy, 52, rh, mouseX, mouseY, m.isEnabled());
        drawSmallButton(graphics, "Reset", cx + cw - 56, cy, 56, rh, mouseX, mouseY, false);

        List<Setting> settings = m.settings();
        int visible = listVisibleRows();
        int scroll = scrollFor(settings.size() - visible);
        int y = listTop();
        if (settings.isEmpty()) {
            graphics.text(this.font, "This module has no settings.", cx + 4, y + 2, DIM, true);
        }
        for (int i = scroll; i < settings.size() && i < scroll + visible; i++) {
            Setting s = settings.get(i);
            boolean hover = inside(mouseX, mouseY, cx, y, cw, listRowH() - 2);
            graphics.fill(cx, y, cx + cw, y + listRowH() - 2, hover ? CARD_HOVER : CARD);
            int ty = y + (listRowH() - 2 - lineH()) / 2;
            if (s.isToggle()) {
                String state = s.asBool() ? "ON" : "OFF";
                int sw = this.font.width(state);
                graphics.text(this.font, fit(s.name(), cw - sw - 20), cx + 6, ty, TEXT, true);
                graphics.text(this.font, state, cx + cw - sw - 6, ty, s.asBool() ? GREEN : RED, true);
            } else {
                int fill = (int) (cw * s.fraction());
                graphics.fill(cx, y, cx + fill, y + listRowH() - 2, 0x803D7BFF);
                String value = s.display();
                int vw = this.font.width(value);
                graphics.text(this.font, fit(s.name(), cw - vw - 20), cx + 6, ty, TEXT, true);
                graphics.text(this.font, value, cx + cw - vw - 6, ty, TEXT, true);
            }
            y += listRowH();
        }
    }

    private void drawPresets(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int rh = rowH();
        graphics.text(this.font, "Presets", cx, cy + (rh - lineH()) / 2, ACCENT, true);
        List<String> labels = presetLabels();
        int visible = listVisibleRows();
        int scroll = scrollFor(labels.size() - visible);
        int y = listTop();
        for (int i = scroll; i < labels.size() && i < scroll + visible; i++) {
            boolean builtIn = i < Presets.builtInNames().length;
            boolean hover = inside(mouseX, mouseY, cx, y, cw, listRowH() - 2);
            graphics.fill(cx, y, cx + cw, y + listRowH() - 2, hover ? CARD_HOVER : CARD);
            graphics.text(this.font, fit(labels.get(i), cw - 110), cx + 6, y + (listRowH() - 2 - lineH()) / 2, TEXT, true);
            int bh = listRowH() - 4;
            drawSmallButton(graphics, "Load", cx + cw - 52, y + 1, 48, bh, mouseX, mouseY, false);
            if (!builtIn) {
                drawSmallButton(graphics, "Save", cx + cw - 104, y + 1, 48, bh, mouseX, mouseY, false);
            }
            y += listRowH();
        }
    }

    private List<String> presetLabels() {
        List<String> labels = new ArrayList<>(List.of(Presets.builtInNames()));
        for (int slot = 1; slot <= Presets.SLOTS; slot++) {
            labels.add("Slot " + slot + (Presets.slotExists(slot) ? "" : " (empty)"));
        }
        return labels;
    }

    private void drawSmallButton(GuiGraphicsExtractor graphics, String label, int x, int y, int w, int h,
                                 int mouseX, int mouseY, boolean active) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        graphics.fill(x, y, x + w, y + h, active ? (hover ? ON_HOVER : ON) : (hover ? CARD_HOVER : CARD));
        graphics.outline(x, y, w, h, hover ? ACCENT : LINE);
        String text = fit(label, w - 6);
        graphics.text(this.font, text, x + w / 2 - this.font.width(text) / 2, y + (h - lineH()) / 2, TEXT, true);
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        layout();
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        if (button > 2) {
            return super.mouseClicked(event, doubleClick);
        }

        // close
        if (inside(mx, my, winX + winW - 18, winY + 5, 14, 14)) {
            this.onClose();
            return true;
        }
        // search box (focus it)
        int boxW = Math.min(170, Math.max(80, winW / 3));
        int boxX = winX + winW - 22 - boxW;
        if (inside(mx, my, boxX, winY + 5, boxW, headerH - 11)) {
            this.setFocused(search);
            search.setFocused(true);
            return super.mouseClicked(event, doubleClick);
        }
        search.setFocused(false);

        // category tabs
        int y = winY + headerH + 6;
        int th = rowH() + 2;
        for (int i = 0; i < tabCount(); i++) {
            if (inside(mx, my, winX + 4, y, sideW - 8, th)) {
                tab = i;
                openModule = null;
                query = "";
                search.setValue("");
                return true;
            }
            y += th + 2;
        }
        // reset all
        if (inside(mx, my, winX + 4, winY + winH - footerH - 18, sideW - 8, 16)) {
            for (Module m : ModuleManager.all()) {
                m.resetSettings();
            }
            return true;
        }

        if (searching() || !presetsTab() && openModule == null) {
            return clickGrid(mx, my, button);
        }
        if (presetsTab()) {
            return clickPresets(mx, my);
        }
        return clickSettings(mx, my);
    }

    private boolean clickGrid(double mx, double my, int button) {
        List<Module> mods = visibleModules();
        int cols = cols();
        int cwid = cardW();
        int chgt = cardH();
        int visible = gridVisibleRows();
        int totalRows = (mods.size() + cols - 1) / cols;
        int scroll = scrollFor(totalRows - visible);
        for (int r = 0; r < visible; r++) {
            for (int c = 0; c < cols; c++) {
                int index = (scroll + r) * cols + c;
                if (index >= mods.size()) {
                    return true;
                }
                int x = cx + c * (cwid + GAP);
                int y = cy + r * (chgt + GAP);
                if (!inside(mx, my, x, y, cwid, chgt)) {
                    continue;
                }
                Module m = mods.get(index);
                boolean hasSettings = !m.settings().isEmpty();
                // Left or right button both toggle; the arrow (or the middle button) opens the settings.
                if (hasSettings && (mx >= x + cwid - 16 || button == 2)) {
                    openModule = m;
                    query = "";
                    search.setValue("");
                } else if (button <= 1) {
                    m.toggle();
                }
                return true;
            }
        }
        return true;
    }

    private boolean clickSettings(double mx, double my) {
        Module m = openModule;
        int rh = rowH();
        if (inside(mx, my, cx, cy, 44, rh)) {
            openModule = null;
            return true;
        }
        if (inside(mx, my, cx + cw - 112, cy, 52, rh)) {
            m.toggle();
            return true;
        }
        if (inside(mx, my, cx + cw - 56, cy, 56, rh)) {
            m.resetSettings();
            return true;
        }
        List<Setting> settings = m.settings();
        int visible = listVisibleRows();
        int scroll = scrollFor(settings.size() - visible);
        int y = listTop();
        for (int i = scroll; i < settings.size() && i < scroll + visible; i++) {
            if (inside(mx, my, cx, y, cw, listRowH() - 2)) {
                Setting s = settings.get(i);
                if (s.isToggle()) {
                    s.flip();
                } else {
                    draggingSlider = s;
                    sliderLeft = cx;
                    sliderWidth = cw;
                    s.setFraction((mx - sliderLeft) / sliderWidth);
                }
                return true;
            }
            y += listRowH();
        }
        return true;
    }

    private boolean clickPresets(double mx, double my) {
        List<String> labels = presetLabels();
        int visible = listVisibleRows();
        int scroll = scrollFor(labels.size() - visible);
        int builtIn = Presets.builtInNames().length;
        int y = listTop();
        for (int i = scroll; i < labels.size() && i < scroll + visible; i++) {
            int bh = listRowH() - 4;
            if (inside(mx, my, cx + cw - 52, y + 1, 48, bh)) {
                if (i < builtIn) {
                    Presets.loadBuiltIn(Presets.builtInNames()[i]);
                } else {
                    Presets.loadSlot(i - builtIn + 1);
                }
                return true;
            }
            if (i >= builtIn && inside(mx, my, cx + cw - 104, y + 1, 48, bh)) {
                Presets.saveSlot(i - builtIn + 1);
                return true;
            }
            y += listRowH();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSlider != null) {
            draggingSlider.setFraction((event.x() - sliderLeft) / sliderWidth);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean wasDragging = draggingSlider != null;
        draggingSlider = null;
        return wasDragging || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inside(mouseX, mouseY, cx, cy, cw, ch)) {
            String key = scrollKey();
            SCROLL.put(key, SCROLL.getOrDefault(key, 0) - (int) Math.signum(scrollY));
            return true;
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
