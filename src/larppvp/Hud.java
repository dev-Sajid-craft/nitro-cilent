package larppvp;

import java.util.ArrayDeque;
import net.minecraft.*;
import org.lwjgl.glfw.GLFW;

/** FPS, coordinates, ping, CPS and keystrokes. */
public final class Hud {
    private static final ArrayDeque<Long> frames = new ArrayDeque<>();
    private static final ArrayDeque<Long> left = new ArrayDeque<>();
    private static final ArrayDeque<Long> right = new ArrayDeque<>();
    private static final String[] DIRS = {"South", "West", "North", "East"};

    private static String notice;
    private static long noticeUntil;

    public static void notice(String text) {
        notice = text;
        noticeUntil = System.nanoTime() + 1_500_000_000L;
    }

    public static void click(int button) {
        if (button == 0) left.add(System.nanoTime());
        if (button == 1) right.add(System.nanoTime());
    }

    /** Number of events in the last second. */
    private static int lastSecond(ArrayDeque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peekFirst() > 1_000_000_000L) q.removeFirst();
        return q.size();
    }

    public static void render(class_310 mc) {
        class_746 p = mc.field_1724;
        if (p == null || mc.field_1704 == null) return;
        long now = System.nanoTime();
        frames.add(now);
        int fps = lastSecond(frames, now), l = lastSecond(left, now), r = lastSecond(right, now);

        if (notice != null && now < noticeUntil) {
            int x = (mc.field_1704.method_4486() - mc.field_1772.method_1727(notice)) / 2;
            mc.field_1772.method_1720(notice, x, mc.field_1704.method_4502() - 70, 0xFF55FFFF);
        }

        int y = 4;
        if (Config.active(Config.FPS)) y = line(mc, "FPS: " + fps, y);
        if (Config.active(Config.COORDS)) {
            int dir = (int) Math.floor(p.field_6031 / 90.0 + 0.5) & 3;
            y = line(mc, String.format("XYZ: %.1f / %.1f / %.1f (%s)", p.field_5987, p.field_6010, p.field_6035, DIRS[dir]), y);
        }
        if (Config.active(Config.PING)) {
            class_640 entry = mc.method_1562() == null ? null : mc.method_1562().method_2871(p.method_5667());
            y = line(mc, "Ping: " + (entry == null ? "-" : entry.method_2959() + " ms"), y);
        }
        if (Config.active(Config.CPS)) line(mc, "CPS: " + l + " | " + r, y);
        if (Config.active(Config.KEYSTROKES)) keys(mc, l, r);
    }

    private static int line(class_310 mc, String s, int y) {
        class_332.fill(2, y - 2, 6 + mc.field_1772.method_1727(s), y + 9, 0x70000000);
        mc.field_1772.method_1720(s, 4, y, 0xFFFFFFFF);
        return y + 11;
    }

    private static void box(class_310 mc, String s, int x, int y, int w, int h, boolean down) {
        class_332.fill(x, y, x + w, y + h, down ? 0xC0FFFFFF : 0x80000000);
        mc.field_1772.method_1720(s, x + (w - mc.field_1772.method_1727(s)) / 2, y + (h - 8) / 2, down ? 0xFF000000 : 0xFFFFFFFF);
    }

    private static void keys(class_310 mc, int l, int r) {
        class_315 o = mc.field_1690;
        long win = mc.field_1704.method_4490();
        boolean inGame = mc.field_1755 == null;
        boolean lmb = inGame && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean rmb = inGame && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        int x = 4, y = mc.field_1704.method_4502() / 2 - 32;
        box(mc, "W", x + 22, y, 20, 20, o.field_1894.method_1434());
        box(mc, "A", x, y + 22, 20, 20, o.field_1913.method_1434());
        box(mc, "S", x + 22, y + 22, 20, 20, o.field_1881.method_1434());
        box(mc, "D", x + 44, y + 22, 20, 20, o.field_1849.method_1434());
        box(mc, "LMB " + l, x, y + 44, 31, 20, lmb);
        box(mc, "RMB " + r, x + 33, y + 44, 31, 20, rmb);
        box(mc, "SPACE", x, y + 66, 64, 14, o.field_1903.method_1434());
    }
}
