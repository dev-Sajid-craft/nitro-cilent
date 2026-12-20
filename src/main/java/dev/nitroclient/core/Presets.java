package dev.nitroclient.core;

import dev.nitroclient.modules.render.HudModule;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Profiles. Two are built in ("PvP" and "Building": they switch modules on and off), and there are three
 * save slots that remember which modules are on and every setting value.
 */
public final class Presets {
    public static final int SLOTS = 3;

    private static final Map<String, List<String>> BUILT_IN = Map.of(
            "PvP", List.of("auto_totem", "w_tap", "criticals", "auto_sprint", "hitbox", "health_bars", "fullbright"),
            "Building", List.of("fast_place", "auto_bridge", "no_fall", "auto_sprint", "fullbright"));

    private Presets() {
    }

    private static Path slotFile(int slot) {
        return FabricLoader.getInstance().getConfigDir().resolve("nitroclient-preset-" + slot + ".properties");
    }

    public static boolean slotExists(int slot) {
        return Files.exists(slotFile(slot));
    }

    /** Switches on exactly the modules listed for this built-in preset (the HUD is left alone). */
    public static void loadBuiltIn(String name) {
        List<String> on = BUILT_IN.get(name);
        if (on == null) {
            return;
        }
        for (Module m : ModuleManager.all()) {
            if (m instanceof HudModule) {
                continue;
            }
            m.setEnabled(on.contains(m.id()));
        }
        Config.save();
        Util.chat("Preset loaded: " + name);
    }

    public static void saveSlot(int slot) {
        Properties props = new Properties();
        for (Module m : ModuleManager.all()) {
            props.setProperty(m.id() + ".enabled", Boolean.toString(m.isEnabled()));
            for (Setting s : m.settings()) {
                props.setProperty(m.id() + "." + s.key(), Double.toString(s.value()));
            }
        }
        try (OutputStream out = Files.newOutputStream(slotFile(slot))) {
            props.store(out, "Nitro Client preset " + slot);
            Util.chat("Saved to slot " + slot);
        } catch (IOException e) {
            Util.log("Could not save preset", e);
            Util.chat("Could not save slot " + slot);
        }
    }

    public static void loadSlot(int slot) {
        if (!slotExists(slot)) {
            Util.chat("Slot " + slot + " is empty. Save something into it first.");
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(slotFile(slot))) {
            props.load(in);
        } catch (IOException e) {
            Util.log("Could not read preset", e);
            return;
        }
        for (Module m : ModuleManager.all()) {
            for (Setting s : m.settings()) {
                String raw = props.getProperty(m.id() + "." + s.key());
                if (raw != null) {
                    try {
                        s.set(Double.parseDouble(raw.trim()));
                    } catch (NumberFormatException ignored) {
                        // keep the current value
                    }
                }
            }
            String enabled = props.getProperty(m.id() + ".enabled");
            if (enabled != null) {
                m.setEnabled(Boolean.parseBoolean(enabled.trim()));
            }
        }
        Config.save();
        Util.chat("Loaded slot " + slot);
    }

    public static String[] builtInNames() {
        return new String[]{"PvP", "Building"};
    }
}
