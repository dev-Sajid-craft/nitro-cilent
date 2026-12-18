package dev.nitroclient.core;

import dev.nitroclient.modules.render.HudModule;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Saves module settings to config/nitroclient.properties. Only the HUD remembers being on. */
public final class Config {
    private Config() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nitroclient.properties");
    }

    public static void load() {
        Path path = file();
        if (!Files.exists(path)) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
        } catch (IOException e) {
            Util.log("Could not read config", e);
            return;
        }
        for (Module m : ModuleManager.all()) {
            for (Setting s : m.settings()) {
                String raw = props.getProperty(m.id() + "." + s.key());
                if (raw != null) {
                    try {
                        s.set(Double.parseDouble(raw.trim()));
                    } catch (NumberFormatException ignored) {
                        // keep the default
                    }
                }
            }
            if (m instanceof HudModule) {
                String raw = props.getProperty(m.id() + ".enabled");
                if (raw != null) {
                    m.setEnabledSilently(Boolean.parseBoolean(raw.trim()));
                }
            }
        }
    }

    public static void save() {
        Properties props = new Properties();
        for (Module m : ModuleManager.all()) {
            for (Setting s : m.settings()) {
                props.setProperty(m.id() + "." + s.key(), Double.toString(s.value()));
            }
            if (m instanceof HudModule) {
                props.setProperty(m.id() + ".enabled", Boolean.toString(m.isEnabled()));
            }
        }
        try (OutputStream out = Files.newOutputStream(file())) {
            props.store(out, "Nitro Client settings");
        } catch (IOException e) {
            Util.log("Could not write config", e);
        }
    }
}
