package dev.nitroclient.ui;

import dev.nitroclient.NitroClient;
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
 * in the middle and a Presets tab. Click a card to turn the module on (it turns blue), click the arrow
 * button on a card for its settings. The window fades in, cards and buttons glow smoothly, scrolling is
 * eased and there is a scrollbar like the creative inventory (drag the handle or click the track).
 */
public class ClickGuiScreen extends Screen {
    private static final int BG = 0xF2101018;
    private static final int BG_BOTTOM = 0xF20B0B14;
    private static final int HEADER_TOP = 0xFF1A1A30;
    private static final int HEADER_BOTTOM = 0xFF0B0B14;
    private static final int SIDE = 0xFF0D0D17;
    private static final int CARD = 0xFF1B1B28;
    private static final int CARD_HOVER = 0xFF282842;
    private static final int ON_TOP = 0xFF3A86FF;
    private static final int ON_BOTTOM = 0xFF1450C8;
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
    private static final int GEAR_W = 20;
    private static final int SB = 8; // scrollbar width

    // Remembered while the game runs, so the menu opens where you left it.
    private static int tab;
    private static Module openModule;
    private static String query = "";
    private static final Map<String, Float> SCROLL = new HashMap<>();

    private EditBox search;
    private Setting draggingSlider;
    private int sliderLeft;
    private int sliderWidth;

    // scrollbar dragging
    private boolean draggingBar;
    private double grabY;
    private float grabScroll;

    // animation state
    private final Map<String, Float> anim = new HashMap<>();
    private long lastNanos = System.nanoTime();
    private float dt = 0.016f;
    private float open;
    private float ga = 1f;
    private float scrollCur;
    private String scrollCurKey = "";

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
    private int lw; // width of the content without the scrollbar

    public ClickGuiScreen() {
        super(Component.literal("Nitro Client"));
    }

    // ---- small helpers ---------------------------------------------------------------------------

    private int lineH() {
        return this.font.lineHeight;
    }

    private int rowH() {
        return lineH() + 8;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int lerp(int a, int b, float t) {
        t = clamp(t, 0f, 1f);
        int out = 0;
        for (int shift = 24; shift >= 0; shift -= 8) {
            int ca = (a >>> shift) & 0xFF;
            int cb = (b >>> shift) & 0xFF;
            out |= (Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return out;
    }

    /** Applies the window fade-in to a colour. */
    private int c(int color) {
        int alpha = Math.max(4, Math.round(((color >>> 24) & 0xFF) * ga));
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    /** Moves a stored value smoothly toward the target; call once per drawn element per frame. */
    private float ease(String key, float target) {
        float v = anim.getOrDefault(key, target);
        v += (target - v) * (1f - (float) Math.exp(-dt * 16f));
        if (Math.abs(target - v) < 0.002f) {
            v = target;
        }
        anim.put(key, v);
        return v;
    }

    private void rect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, c(color));
    }

    private void gradient(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int top, int bottom) {
        g.fillGradient(x1, y1, x2, y2, c(top), c(bottom));
    }

    private void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.outline(x, y, w, h, c(color));
    }

    private void txt(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        g.text(this.font, text, x, y, c(color), true);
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

    // ---- layout ---------------------------------------------------------------------------------

    private void layout() {
        winW = Math.min(this.width - 8, 560);
        winH = Math.min(this.height - 8, 330);
        winX = (this.width - winW) / 2;
        winY = (this.height - winH) / 2 + Math.round((1f - open) * 10f);
        headerH = 26;
        footerH = lineH() + 6;
        sideW = Math.max(70, Math.min(100, winW / 5));
        cx = winX + sideW + 6;
        cy = winY + headerH + 4;
        cw = winW - sideW - 12;
        ch = winH - headerH - footerH - 8;
        lw = cw - SB - 3;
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
            // Typing a search leaves the settings view. Clearing the box (done by the menu itself when it
            // opens a module) must NOT close it, otherwise settings could never be opened.
            if (!value.isEmpty()) {
                openModule = null;
            }
            SCROLL.put("search", 0f);
        });
        this.addWidget(search);
        this.setInitialFocus(search);
    }

    private void clearSearch() {
        query = "";
        if (!search.getValue().isEmpty()) {
            search.setValue("");
        }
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

    /** 0 = module cards, 1 = settings of one module, 2 = presets. */
    private int mode() {
        if (searching() || !presetsTab() && openModule == null) {
            return 0;
        }
        return presetsTab() ? 2 : 1;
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

    // grid geometry
    private int cols() {
        return Math.max(1, (lw + GAP) / (MIN_CARD_WIDTH + GAP));
    }

    private int cardW() {
        int cols = cols();
        return (lw - (cols - 1) * GAP) / cols;
    }

    private int cardH() {
        return lineH() * 2 + 10;
    }

    // list geometry (settings and presets)
    private int listRowH() {
        return rowH() + 2;
    }

    private int listTop() {
        return cy + rowH() + GAP;
    }

    private List<String> presetLabels() {
        List<String> labels = new ArrayList<>(List.of(Presets.builtInNames()));
        for (int slot = 1; slot <= Presets.SLOTS; slot++) {
            labels.add("Slot " + slot + (Presets.slotExists(slot) ? "" : " (empty)"));
        }
        return labels;
    }

    // scrolling
    private int viewTop() {
        return mode() == 0 ? cy : listTop();
    }

    private int viewH() {
        return cy + ch - viewTop();
    }

    private int contentH() {
        switch (mode()) {
            case 0: {
                int rows = (visibleModules().size() + cols() - 1) / cols();
                return Math.max(0, rows * (cardH() + GAP) - GAP);
            }
            case 1:
                return openModule.settings().size() * listRowH();
            default:
                return presetLabels().size() * listRowH();
        }
    }

    private float maxScroll() {
        return Math.max(0, contentH() - viewH());
    }

    private float scrollTarget() {
        float target = clamp(SCROLL.getOrDefault(scrollKey(), 0f), 0f, maxScroll());
        SCROLL.put(scrollKey(), target);
        return target;
    }

    /** Scroll offset in pixels as currently drawn. */
    private int scrollPx() {
        String key = scrollKey();
        if (!key.equals(scrollCurKey)) {
            scrollCurKey = key;
            scrollCur = scrollTarget();
        }
        return Math.round(scrollCur);
    }

    private void stepScroll() {
        String key = scrollKey();
        float target = scrollTarget();
        if (!key.equals(scrollCurKey)) {
            scrollCurKey = key;
            scrollCur = target;
            return;
        }
        scrollCur += (target - scrollCur) * (1f - (float) Math.exp(-dt * 20f));
        if (Math.abs(target - scrollCur) < 0.3f) {
            scrollCur = target;
        }
    }

    private int handleH() {
        int track = viewH();
        float content = Math.max(1, contentH());
        return Math.max(16, Math.min(track, Math.round(track * (track / content))));
    }

    private int handleY() {
        float max = maxScroll();
        int travel = viewH() - handleH();
        if (max <= 0 || travel <= 0) {
            return viewTop();
        }
        return viewTop() + Math.round(travel * (clamp(scrollCur, 0f, max) / max));
    }

    private boolean overTrack(double mx, double my) {
        return maxScroll() > 0 && inside(mx, my, cx + cw - SB - 1, viewTop(), SB + 2, viewH());
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, c(0x99000000));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        dt = clamp((now - lastNanos) / 1_000_000_000f, 0.001f, 0.05f);
        lastNanos = now;
        open += (1f - open) * (1f - (float) Math.exp(-dt * 14f));
        if (open > 0.995f) {
            open = 1f;
        }
        ga = open;

        layout();
        stepScroll();
        this.extractBackground(graphics, mouseX, mouseY, delta);

        // window with a soft shadow
        rect(graphics, winX - 2, winY - 2, winX + winW + 2, winY + winH + 2, 0x30000000);
        rect(graphics, winX - 1, winY - 1, winX + winW + 1, winY + winH + 1, 0x40000000);
        gradient(graphics, winX, winY, winX + winW, winY + winH, BG, BG_BOTTOM);
        box(graphics, winX, winY, winW, winH, LINE);
        gradient(graphics, winX, winY, winX + winW, winY + headerH, HEADER_TOP, HEADER_BOTTOM);
        rect(graphics, winX, winY + headerH - 1, winX + winW, winY + headerH, ACCENT);
        txt(graphics, "Nitro Client", winX + 8, winY + (headerH - lineH()) / 2, ACCENT);

        // search box
        int boxW = Math.min(170, Math.max(80, winW / 3));
        int boxX = winX + winW - 22 - boxW;
        float focus = ease("search", search.isFocused() ? 1f : 0f);
        rect(graphics, boxX, winY + 5, boxX + boxW, winY + headerH - 6, 0xFF181824);
        box(graphics, boxX, winY + 5, boxW, headerH - 11, lerp(LINE, ACCENT, focus));
        search.extractRenderState(graphics, mouseX, mouseY, delta);

        // close button
        boolean overClose = inside(mouseX, mouseY, winX + winW - 18, winY + 5, 14, 14);
        float closeAnim = ease("close", overClose ? 1f : 0f);
        rect(graphics, winX + winW - 18, winY + 5, winX + winW - 4, winY + 19, lerp(0xFF2A1A1A, 0xFFCC3333, closeAnim));
        txt(graphics, "x", winX + winW - 14, winY + 5 + (14 - lineH()) / 2, TEXT);

        drawSidebar(graphics, mouseX, mouseY);

        String hint = "Click a card to turn it on. Click > for its settings. Type to search.";
        switch (mode()) {
            case 0: {
                Module hovered = drawGrid(graphics, mouseX, mouseY);
                if (hovered != null) {
                    hint = hovered.description();
                }
                break;
            }
            case 2:
                drawPresets(graphics, mouseX, mouseY);
                hint = "Load a ready-made setup, or save your own into a slot.";
                break;
            default:
                drawSettings(graphics, mouseX, mouseY);
                hint = openModule.description();
                break;
        }
        drawScrollbar(graphics, mouseX, mouseY);

        txt(graphics, fit(hint, cw), cx, winY + winH - footerH + 1, DIM);
    }

    private void drawSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        rect(graphics, winX, winY + headerH, winX + sideW, winY + winH, SIDE);
        rect(graphics, winX + sideW - 1, winY + headerH, winX + sideW, winY + winH, LINE);
        int y = winY + headerH + 6;
        int th = rowH() + 2;
        for (int i = 0; i < tabCount(); i++) {
            boolean selected = i == tab && !searching();
            boolean hover = inside(mouseX, mouseY, winX + 4, y, sideW - 9, th);
            float sel = ease("tabsel" + i, selected ? 1f : 0f);
            float hov = ease("tabhov" + i, hover ? 1f : 0f);
            int bg = lerp(lerp(SIDE, CARD_HOVER, hov), ON, sel);
            gradient(graphics, winX + 4, y, winX + sideW - 5, y + th, lerp(bg, 0xFFFFFFFF, sel * 0.12f), bg);
            rect(graphics, winX + 4, y, winX + 4 + Math.round(2 * sel), y + th, ACCENT);
            int nudge = Math.round(2 * Math.max(sel, hov));
            txt(graphics, fit(tabLabel(i), sideW - 22), winX + 10 + nudge, y + (th - lineH()) / 2,
                    lerp(TEXT, 0xFFFFFFFF, sel));
            y += th + 2;
        }
        // reset all
        int by = winY + winH - footerH - 18;
        boolean hover = inside(mouseX, mouseY, winX + 4, by, sideW - 9, 16);
        float hov = ease("resetall", hover ? 1f : 0f);
        rect(graphics, winX + 4, by, winX + sideW - 5, by + 16, lerp(0xFF241818, 0xFF4A2424, hov));
        String label = fit("Reset all", sideW - 18);
        txt(graphics, label, winX + sideW / 2 - this.font.width(label) / 2, by + (16 - lineH()) / 2, 0xFFFF9999);
    }

    /** Module cards. Returns the module under the mouse (for the description line). */
    private Module drawGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<Module> mods = visibleModules();
        if (mods.isEmpty()) {
            txt(graphics, "No module found.", cx + 4, cy + 4, DIM);
            return null;
        }
        int cols = cols();
        int cwid = cardW();
        int chgt = cardH();
        int scroll = scrollPx();
        boolean mouseInView = inside(mouseX, mouseY, cx, cy, lw, ch);

        Module hovered = null;
        graphics.enableScissor(cx, cy, cx + lw, cy + ch);
        for (int index = 0; index < mods.size(); index++) {
            int x = cx + (index % cols) * (cwid + GAP);
            int y = cy + (index / cols) * (chgt + GAP) - scroll;
            if (y + chgt < cy || y > cy + ch) {
                continue;
            }
            Module m = mods.get(index);
            String id = m.id();
            boolean hover = mouseInView && inside(mouseX, mouseY, x, y, cwid, chgt);
            boolean on = m.isEnabled();
            boolean hasSettings = !m.settings().isEmpty();
            float hov = ease("h:" + id, hover ? 1f : 0f);
            float onA = ease("o:" + id, on ? 1f : 0f);

            int base = lerp(CARD, CARD_HOVER, hov);
            int top = lerp(base, lerp(ON_TOP, 0xFFFFFFFF, hov * 0.15f), onA);
            int bottom = lerp(base, lerp(ON_BOTTOM, ON_HOVER, hov * 0.35f), onA);
            gradient(graphics, x, y, x + cwid, y + chgt, top, bottom);
            box(graphics, x, y, cwid, chgt, lerp(LINE, ACCENT, Math.max(hov * 0.6f, onA * 0.5f)));
            rect(graphics, x, y, x + 2, y + chgt, lerp(0x00000000, ACCENT, onA));

            int textW = cwid - 12 - (hasSettings ? GEAR_W : 0);
            txt(graphics, fit(m.name(), textW), x + 6, y + 4, 0xFFFFFFFF);
            txt(graphics, fit(on ? "ON" : "OFF", textW), x + 6, y + 5 + lineH(), lerp(DIM, 0xFFC8FFC8, onA));
            if (hasSettings) {
                boolean overGear = hover && mouseX >= x + cwid - GEAR_W;
                float gear = ease("g:" + id, overGear ? 1f : 0f);
                int gx = x + cwid - GEAR_W;
                rect(graphics, gx, y + 3, x + cwid - 3, y + chgt - 3, lerp(0x30FFFFFF, 0x70FFFFFF, gear));
                txt(graphics, ">", gx + (GEAR_W - 3 - this.font.width(">")) / 2, y + (chgt - lineH()) / 2,
                        lerp(0xFFD0D0E0, 0xFFFFFFFF, gear));
            }
            if (hover) {
                hovered = m;
            }
        }
        graphics.disableScissor();
        return hovered;
    }

    private void drawSwitch(GuiGraphicsExtractor graphics, int x, int y, float t) {
        int w = 18;
        int h = 8;
        rect(graphics, x, y, x + w, y + h, lerp(0xFF3A3A4A, ON, t));
        box(graphics, x, y, w, h, lerp(LINE, ACCENT, t));
        int kx = x + 1 + Math.round((w - 2 - 6) * t);
        rect(graphics, kx, y + 1, kx + 6, y + h - 1, lerp(0xFFB0B0C0, 0xFFFFFFFF, t));
    }

    private void drawSettings(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Module m = openModule;
        int rh = rowH();
        // top bar: back, name, on/off, reset
        drawSmallButton(graphics, "< Back", cx, cy, 44, rh, mouseX, mouseY, false, "back");
        txt(graphics, fit(m.name(), cw - 44 - 56 - 56 - 20), cx + 52, cy + (rh - lineH()) / 2, ACCENT);
        drawSmallButton(graphics, m.isEnabled() ? "ON" : "OFF", cx + cw - 112, cy, 52, rh, mouseX, mouseY, m.isEnabled(), "toggle");
        drawSmallButton(graphics, "Reset", cx + cw - 56, cy, 56, rh, mouseX, mouseY, false, "reset");

        List<Setting> settings = m.settings();
        int top = listTop();
        int viewH = viewH();
        int scroll = scrollPx();
        if (settings.isEmpty()) {
            txt(graphics, "This module has no settings.", cx + 4, top + 2, DIM);
        }
        boolean mouseInView = inside(mouseX, mouseY, cx, top, lw, viewH);
        graphics.enableScissor(cx, top, cx + lw, top + viewH);
        for (int i = 0; i < settings.size(); i++) {
            int y = top + i * listRowH() - scroll;
            if (y + listRowH() < top || y > top + viewH) {
                continue;
            }
            Setting s = settings.get(i);
            String key = m.id() + ":" + s.name();
            int rowH = listRowH() - 2;
            boolean hover = mouseInView && inside(mouseX, mouseY, cx, y, lw, rowH);
            float hov = ease("sh:" + key, hover ? 1f : 0f);
            rect(graphics, cx, y, cx + lw, y + rowH, lerp(CARD, CARD_HOVER, hov));
            int ty = y + (rowH - lineH()) / 2;
            if (s.isToggle()) {
                float t = ease("st:" + key, s.asBool() ? 1f : 0f);
                txt(graphics, fit(s.name(), lw - 18 - 24), cx + 6, ty, TEXT);
                drawSwitch(graphics, cx + lw - 18 - 6, y + (rowH - 8) / 2, t);
            } else {
                float f = ease("sf:" + key, (float) s.fraction());
                int fill = Math.round(lw * f);
                gradient(graphics, cx, y, cx + fill, y + rowH, 0xA05A9BFF, 0xA02A62E0);
                rect(graphics, cx + Math.max(0, fill - 1), y, cx + fill, y + rowH, ACCENT);
                String value = s.display();
                int vw = this.font.width(value);
                txt(graphics, fit(s.name(), lw - vw - 20), cx + 6, ty, TEXT);
                txt(graphics, value, cx + lw - vw - 6, ty, TEXT);
            }
        }
        graphics.disableScissor();
    }

    private void drawPresets(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int rh = rowH();
        txt(graphics, "Presets", cx, cy + (rh - lineH()) / 2, ACCENT);
        List<String> labels = presetLabels();
        int top = listTop();
        int viewH = viewH();
        int scroll = scrollPx();
        boolean mouseInView = inside(mouseX, mouseY, cx, top, lw, viewH);
        graphics.enableScissor(cx, top, cx + lw, top + viewH);
        for (int i = 0; i < labels.size(); i++) {
            int y = top + i * listRowH() - scroll;
            if (y + listRowH() < top || y > top + viewH) {
                continue;
            }
            boolean builtIn = i < Presets.builtInNames().length;
            int rowH = listRowH() - 2;
            boolean hover = mouseInView && inside(mouseX, mouseY, cx, y, lw, rowH);
            float hov = ease("ph:" + i, hover ? 1f : 0f);
            rect(graphics, cx, y, cx + lw, y + rowH, lerp(CARD, CARD_HOVER, hov));
            txt(graphics, fit(labels.get(i), lw - 110), cx + 6, y + (rowH - lineH()) / 2, TEXT);
            int bh = listRowH() - 4;
            drawSmallButton(graphics, "Load", cx + lw - 52, y + 1, 48, bh, mouseX, mouseY, false, null);
            if (!builtIn) {
                drawSmallButton(graphics, "Save", cx + lw - 104, y + 1, 48, bh, mouseX, mouseY, false, null);
            }
        }
        graphics.disableScissor();
    }

    /** Creative-inventory style scrollbar: dark track, draggable handle. */
    private void drawScrollbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int tx = cx + cw - SB;
        int ty = viewTop();
        int th = viewH();
        rect(graphics, tx, ty, tx + SB, ty + th, 0xFF08080E);
        box(graphics, tx, ty, SB, th, LINE);
        if (maxScroll() <= 0) {
            return;
        }
        int hy = handleY();
        int hh = handleH();
        boolean overHandle = inside(mouseX, mouseY, tx, hy, SB, hh);
        float glow = ease("bar", draggingBar || overHandle ? 1f : 0f);
        gradient(graphics, tx + 1, hy + 1, tx + SB - 1, hy + hh - 1,
                lerp(0xFF6A7088, 0xFF8FD8FF, glow), lerp(0xFF454A60, ON, glow));
        rect(graphics, tx + 1, hy + 1, tx + SB - 1, hy + 2, lerp(0xFF9AA0B8, 0xFFFFFFFF, glow));
    }

    private void drawSmallButton(GuiGraphicsExtractor graphics, String label, int x, int y, int w, int h,
                                 int mouseX, int mouseY, boolean active, String animKey) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float hov = animKey == null ? (hover ? 1f : 0f) : ease("btn:" + animKey, hover ? 1f : 0f);
        int base = active ? lerp(ON, ON_HOVER, hov) : lerp(CARD, CARD_HOVER, hov);
        gradient(graphics, x, y, x + w, y + h, lerp(base, 0xFFFFFFFF, 0.08f), base);
        box(graphics, x, y, w, h, lerp(LINE, ACCENT, hov));
        String text = fit(label, w - 6);
        txt(graphics, text, x + w / 2 - this.font.width(text) / 2, y + (h - lineH()) / 2, TEXT);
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
            if (inside(mx, my, winX + 4, y, sideW - 9, th)) {
                tab = i;
                openModule = null;
                clearSearch();
                return true;
            }
            y += th + 2;
        }
        // reset all
        if (inside(mx, my, winX + 4, winY + winH - footerH - 18, sideW - 9, 16)) {
            for (Module m : ModuleManager.all()) {
                m.resetSettings();
            }
            return true;
        }

        // scrollbar: drag the handle, or click the track to jump there
        if (overTrack(mx, my)) {
            int hy = handleY();
            int hh = handleH();
            scrollPx();
            if (!inside(mx, my, cx + cw - SB, hy, SB, hh)) {
                int travel = viewH() - hh;
                if (travel > 0) {
                    float fraction = clamp((float) (my - viewTop() - hh / 2.0) / travel, 0f, 1f);
                    SCROLL.put(scrollKey(), fraction * maxScroll());
                    scrollCur = scrollTarget();
                }
            }
            draggingBar = true;
            grabY = my;
            grabScroll = scrollTarget();
            return true;
        }

        switch (mode()) {
            case 0:
                return clickGrid(mx, my, button);
            case 2:
                return clickPresets(mx, my);
            default:
                return clickSettings(mx, my);
        }
    }

    private boolean clickGrid(double mx, double my, int button) {
        if (!inside(mx, my, cx, cy, lw, ch)) {
            return true;
        }
        List<Module> mods = visibleModules();
        int cols = cols();
        int cwid = cardW();
        int chgt = cardH();
        int scroll = scrollPx();
        int col = (int) ((mx - cx) / (cwid + GAP));
        int row = (int) ((my - cy + scroll) / (chgt + GAP));
        if (col < 0 || col >= cols || row < 0) {
            return true;
        }
        int index = row * cols + col;
        if (index >= mods.size()) {
            return true;
        }
        int x = cx + col * (cwid + GAP);
        int y = cy + row * (chgt + GAP) - scroll;
        if (!inside(mx, my, x, y, cwid, chgt)) {
            return true;
        }
        Module m = mods.get(index);
        boolean hasSettings = !m.settings().isEmpty();
        // Left or right button both toggle; the arrow button (or the middle mouse button) opens the settings.
        if (hasSettings && (mx >= x + cwid - GEAR_W || button == 2)) {
            clearSearch();
            openModule = m;
        } else if (button <= 1) {
            m.toggle();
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
        int top = listTop();
        if (!inside(mx, my, cx, top, lw, viewH())) {
            return true;
        }
        int scroll = scrollPx();
        List<Setting> settings = m.settings();
        for (int i = 0; i < settings.size(); i++) {
            int y = top + i * listRowH() - scroll;
            if (inside(mx, my, cx, y, lw, listRowH() - 2)) {
                Setting s = settings.get(i);
                if (s.isToggle()) {
                    s.flip();
                } else {
                    draggingSlider = s;
                    sliderLeft = cx;
                    sliderWidth = lw;
                    s.setFraction((mx - sliderLeft) / sliderWidth);
                }
                return true;
            }
        }
        return true;
    }

    private boolean clickPresets(double mx, double my) {
        int top = listTop();
        if (!inside(mx, my, cx, top, lw, viewH())) {
            return true;
        }
        List<String> labels = presetLabels();
        int scroll = scrollPx();
        int builtIn = Presets.builtInNames().length;
        for (int i = 0; i < labels.size(); i++) {
            int y = top + i * listRowH() - scroll;
            int bh = listRowH() - 4;
            if (inside(mx, my, cx + lw - 52, y + 1, 48, bh)) {
                if (i < builtIn) {
                    Presets.loadBuiltIn(Presets.builtInNames()[i]);
                } else {
                    Presets.loadSlot(i - builtIn + 1);
                }
                return true;
            }
            if (i >= builtIn && inside(mx, my, cx + lw - 104, y + 1, 48, bh)) {
                Presets.saveSlot(i - builtIn + 1);
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingBar) {
            int travel = viewH() - handleH();
            if (travel > 0) {
                float target = grabScroll + (float) ((event.y() - grabY) * maxScroll() / travel);
                SCROLL.put(scrollKey(), clamp(target, 0f, maxScroll()));
                scrollCur = scrollTarget();
            }
            return true;
        }
        if (draggingSlider != null) {
            draggingSlider.setFraction((event.x() - sliderLeft) / sliderWidth);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean wasDragging = draggingSlider != null || draggingBar;
        draggingSlider = null;
        draggingBar = false;
        return wasDragging || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inside(mouseX, mouseY, cx, cy, cw, ch)) {
            String key = scrollKey();
            float target = SCROLL.getOrDefault(key, 0f) - (float) Math.signum(scrollY) * 30f;
            SCROLL.put(key, clamp(target, 0f, maxScroll()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Close with the same key that opens the menu (set in Options > Controls).
        if (NitroClient.menuKey().matches(event)) {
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
