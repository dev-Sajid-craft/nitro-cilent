package nitro114;

import net.minecraft.*;

/** Click a module to turn it on or off. Esc or the menu key closes. */
public final class MenuScreen extends class_437 {
    private static final int W = 100, H = 16, GAP = 4;
    private static final String[] TITLES = {"Combat", "Movement", "Other"};
    private static final Module[][] COLUMNS = {
        {Module.AIM_ASSIST, Module.AUTO_CLICKER, Module.KILL_AURA, Module.SHIELD_BREAKER,
         Module.AUTO_TOTEM, Module.NO_HIT_DELAY, Module.W_TAP, Module.VELOCITY},
        {Module.FLY, Module.NO_FALL},
        {Module.FAST_PLACE, Module.FULLBRIGHT}
    };
    private final class_310 mc;

    public MenuScreen(class_310 mc) {
        super(new class_2585("Nitro Client"));
        this.mc = mc;
    }

    private int x(int column) { return mc.field_1704.method_4486() / 2 - (3 * W + 2 * GAP) / 2 + column * (W + GAP); }
    private int y(int row) { return mc.field_1704.method_4502() / 2 - 70 + row * (H + 2); }

    private void center(String text, int x, int y, int color) {
        mc.field_1772.method_1720(text, x - mc.field_1772.method_1727(text) / 2, y, color);
    }

    @Override
    public void render(int mx, int my, float delta) {
        class_332.fill(0, 0, mc.field_1704.method_4486(), mc.field_1704.method_4502(), 0x90000000);
        center("Nitro Client", mc.field_1704.method_4486() / 2, y(0) - 32, 0xFF55AAFF);
        for (int c = 0; c < COLUMNS.length; c++) {
            center(TITLES[c], x(c) + W / 2, y(0) - 12, 0xFFFFFFFF);
            for (int r = 0; r < COLUMNS[c].length; r++) {
                Module m = COLUMNS[c][r];
                boolean hover = mx >= x(c) && mx < x(c) + W && my >= y(r) && my < y(r) + H;
                int color = m.on ? (hover ? 0xF03A86E0 : 0xE02B6CC4) : (hover ? 0xE0505050 : 0xC0202020);
                class_332.fill(x(c), y(r), x(c) + W, y(r) + H, color);
                center(m.title, x(c) + W / 2, y(r) + 4, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) {
            if (!Keys.menu.method_1433(button)) return false;
            mc.method_1507(null);
            return true;
        }
        for (int c = 0; c < COLUMNS.length; c++) {
            for (int r = 0; r < COLUMNS[c].length; r++) {
                if (mx >= x(c) && mx < x(c) + W && my >= y(r) && my < y(r) + H) {
                    Client.toggle(COLUMNS[c][r]);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (Keys.menu.method_1417(key, scan)) {
            mc.method_1507(null);
            return true;
        }
        return super.keyPressed(key, scan, mods); // Esc
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
