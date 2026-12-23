package larppvp;

import net.minecraft.*;

/** Click a button to switch a feature. Esc or the menu key closes. */
public final class MenuScreen extends class_437 {
    private static final int W = 110, H = 20, GAP = 4;
    private final class_310 mc;

    public MenuScreen(class_310 mc) {
        super(new class_2585("LARP PVP"));
        this.mc = mc;
    }

    private int left() { return mc.field_1704.method_4486() / 2 - W - GAP / 2; }
    private int top() { return mc.field_1704.method_4502() / 2 - 60; }
    private int bx(int i) { return left() + (i % 2) * (W + GAP); }
    private int by(int i) { return top() + (i / 2) * (H + GAP); }

    private void button(int x, int y, int w, String label, int color, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + H;
        class_332.fill(x, y, x + w, y + H, hover ? 0xE0505050 : 0xC0202020);
        class_332.fill(x, y + H - 2, x + w, y + H, color);
        class_327 f = mc.field_1772;
        f.method_1720(label, x + (w - f.method_1727(label)) / 2, y + 6, 0xFFFFFFFF);
    }

    @Override
    public void render(int mx, int my, float delta) {
        class_332.fill(0, 0, mc.field_1704.method_4486(), mc.field_1704.method_4502(), 0x80000000);
        String title = "LARP PVP";
        mc.field_1772.method_1720(title, mc.field_1704.method_4486() / 2 - mc.field_1772.method_1727(title) / 2, top() - 16, 0xFF55FFFF);
        for (int i = 0; i < Config.NAMES.length; i++) {
            boolean on = Config.on[i];
            button(bx(i), by(i), W, Config.NAMES[i] + (on ? ": ON" : ": OFF"), on ? 0xFF33CC55 : 0xFFCC3333, mx, my);
        }
        button(left(), by(8), W * 2 + GAP, "Blur strength: " + Config.BLUR_NAME[Config.blurLevel], 0xFF3399FF, mx, my);
        button(left(), by(10), W * 2 + GAP, Config.enabled ? "Whole mod: ON" : "Whole mod: OFF", Config.enabled ? 0xFF33CC55 : 0xFFCC3333, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b != 0) {
            if (Keys.menu.method_1433(b)) { mc.method_1507(null); return true; }
            return false;
        }
        if (mx >= left() && mx < left() + W * 2 + GAP && my >= by(10) && my < by(10) + H) {
            Config.enabled = !Config.enabled;
            Config.save(mc.field_1697);
            return true;
        }
        for (int i = 0; i < Config.NAMES.length; i++) {
            if (mx >= bx(i) && mx < bx(i) + W && my >= by(i) && my < by(i) + H) {
                Config.on[i] = !Config.on[i];
                Config.save(mc.field_1697);
                return true;
            }
        }
        if (mx >= left() && mx < left() + W * 2 + GAP && my >= by(8) && my < by(8) + H) {
            Config.blurLevel = (Config.blurLevel + 1) % 3;
            Config.save(mc.field_1697);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 || Keys.menu.method_1417(key, scan)) { // Esc or the menu key
            mc.method_1507(null);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
