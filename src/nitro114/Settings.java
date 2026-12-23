package nitro114;

import java.io.*;
import java.util.Properties;

/** Numbers you can change in config/nitroclient.properties (read when the game starts). */
public final class Settings {
    public static double aimRange = 5.0, aimStrength = 1.0, auraRange = 3.0, minCps = 8, maxCps = 12,
            velocityHorizontal = 0, velocityVertical = 100, velocityChance = 100, flySpeed = 0.6, flyVertical = 0.5;
    public static boolean playersOnly = true;

    public static void load(File gameDir) {
        File file = new File(gameDir, "config/nitroclient.properties");
        Properties p = new Properties();
        if (file.isFile()) {
            try (InputStream in = new FileInputStream(file)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("[nitroclient] could not read settings: " + e);
                return;
            }
        }
        try {
            for (java.lang.reflect.Field f : Settings.class.getFields()) {
                String v = p.getProperty(f.getName());
                if (v != null) {
                    if (f.getType() == boolean.class) f.setBoolean(null, Boolean.parseBoolean(v.trim()));
                    else f.setDouble(null, Double.parseDouble(v.trim()));
                }
                p.setProperty(f.getName(), String.valueOf(f.get(null)));
            }
            if (!file.isFile()) {
                file.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(file)) {
                    p.store(out, "Nitro Client settings");
                }
            }
        } catch (IOException | ReflectiveOperationException | NumberFormatException e) {
            System.err.println("[nitroclient] bad settings: " + e);
        }
    }
}
