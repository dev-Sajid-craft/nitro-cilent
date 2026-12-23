package larppvp;

import java.io.*;
import java.util.Properties;

/** Feature switches, saved to config/larppvp.properties. */
public final class Config {
    public static final String[] NAMES = {"Auto Sprint", "Low Fire", "Motion Blur", "FPS", "Coordinates", "Ping", "CPS", "Keystrokes"};
    private static final String[] KEYS = {"autoSprint", "lowFire", "motionBlur", "fps", "coords", "ping", "cps", "keystrokes"};
    public static final int SPRINT = 0, FIRE = 1, BLUR = 2, FPS = 3, COORDS = 4, PING = 5, CPS = 6, KEYSTROKES = 7;
    public static final boolean[] on = {true, true, false, true, true, true, true, true};
    public static boolean enabled = true; // whole mod on/off
    public static boolean active(int feature) { return enabled && on[feature]; }
    public static int blurLevel = 1;
    public static final float[] BLUR_AMOUNT = {0.35f, 0.55f, 0.72f};
    public static final String[] BLUR_NAME = {"Low", "Medium", "High"};
    private static boolean loaded;

    private static File file(File gameDir) { return new File(gameDir, "config/larppvp.properties"); }

    public static void load(File gameDir) {
        if (loaded) return;
        loaded = true;
        try (InputStream in = new FileInputStream(file(gameDir))) {
            Properties p = new Properties();
            p.load(in);
            for (int i = 0; i < KEYS.length; i++) on[i] = Boolean.parseBoolean(p.getProperty(KEYS[i], String.valueOf(on[i])));
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            blurLevel = Math.max(0, Math.min(2, Integer.parseInt(p.getProperty("blurLevel", "1"))));
        } catch (IOException | IllegalArgumentException e) {
            // no file yet, or a damaged one: keep the defaults
        }
    }

    public static void save(File gameDir) {
        Properties p = new Properties();
        for (int i = 0; i < KEYS.length; i++) p.setProperty(KEYS[i], String.valueOf(on[i]));
        p.setProperty("enabled", String.valueOf(enabled));
        p.setProperty("blurLevel", String.valueOf(blurLevel));
        file(gameDir).getParentFile().mkdirs();
        try (OutputStream out = new FileOutputStream(file(gameDir))) {
            p.store(out, "LARP PVP");
        } catch (IOException e) {
            System.err.println("[larppvp] could not save settings: " + e);
        }
    }
}
