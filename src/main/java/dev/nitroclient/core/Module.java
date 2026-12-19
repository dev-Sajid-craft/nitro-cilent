package dev.nitroclient.core;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Base class for every feature. Override only the hooks you need. */
public abstract class Module {

    public enum Category {
        COMBAT("Combat"),
        MOVEMENT("Movement"),
        RENDER("Render"),
        MISC("Misc"),
        PRESETS("Presets");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final String name;
    private final Category category;
    private final String description;
    private final List<Setting> settings = new ArrayList<>();
    private boolean enabled;

    protected Module(String name, Category category, String description) {
        this.name = name;
        this.category = category;
        this.description = description;
    }

    public final String name() {
        return name;
    }

    public final Category category() {
        return category;
    }

    public final String description() {
        return description;
    }

    public final List<Setting> settings() {
        return settings;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    /** Stable id used for config keys and key binding translation keys. */
    public final String id() {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_').replace("-", "_");
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    public final void setEnabled(boolean value) {
        if (value == enabled) {
            return;
        }
        enabled = value;
        try {
            if (value) {
                onEnable();
            } else {
                onDisable();
            }
        } catch (Throwable t) {
            enabled = false;
            Util.log("Module " + name + " failed while " + (value ? "enabling" : "disabling"), t);
            Util.chat(name + " failed and was turned off: " + t.getClass().getSimpleName());
        }
    }

    /** Used by the config loader, so enabling does not run hooks before a world exists. */
    protected final void setEnabledSilently(boolean value) {
        enabled = value;
    }

    /** Puts every setting of this module back to its default value. */
    public final void resetSettings() {
        for (Setting s : settings) {
            s.reset();
        }
    }

    protected final Setting number(String settingName, double def, double min, double max, double step) {
        Setting s = Setting.number(settingName, def, min, max, step);
        settings.add(s);
        return s;
    }

    protected final Setting toggleSetting(String settingName, boolean def) {
        Setting s = Setting.toggle(settingName, def);
        settings.add(s);
        return s;
    }

    // ---- hooks -------------------------------------------------------------------------------

    public void onEnable() {
    }

    public void onDisable() {
    }

    /** Start of every client tick, before the game reads input. */
    public void onStartTick(Minecraft mc) {
    }

    /** End of every client tick. */
    public void onEndTick(Minecraft mc) {
    }

    /** Once per frame, right before the camera is set up (best place to change where you look). */
    public void onPreRender(Minecraft mc, float partialTick) {
    }

    /** Once per rendered frame, even when the HUD is hidden. */
    public void onFrame(Minecraft mc, float partialTick) {
    }

    /** Once per rendered frame while the HUD is visible. */
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
    }
}
