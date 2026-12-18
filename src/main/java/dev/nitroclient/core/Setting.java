package dev.nitroclient.core;

import java.util.Locale;

/** A single user-adjustable value. Either an on/off toggle or a number in a range. */
public final class Setting {
    private final String name;
    private final boolean toggle;
    private final double min;
    private final double max;
    private final double step;
    private final double defaultValue;
    private double value;

    private Setting(String name, boolean toggle, double def, double min, double max, double step) {
        this.name = name;
        this.toggle = toggle;
        this.min = min;
        this.max = max;
        this.step = step;
        this.defaultValue = def;
        this.value = def;
    }

    public static Setting number(String name, double def, double min, double max, double step) {
        return new Setting(name, false, def, min, max, step);
    }

    public static Setting toggle(String name, boolean def) {
        return new Setting(name, true, def ? 1 : 0, 0, 1, 1);
    }

    public String name() {
        return name;
    }

    /** Stable key used in the config file. */
    public String key() {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_').replace("-", "_");
    }

    public boolean isToggle() {
        return toggle;
    }

    public double value() {
        return value;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public boolean asBool() {
        return value > 0.5;
    }

    public int asInt() {
        return (int) Math.round(value);
    }

    public float asFloat() {
        return (float) value;
    }

    public void set(double v) {
        if (toggle) {
            value = v > 0.5 ? 1 : 0;
            return;
        }
        double snapped = Math.round((v - min) / step) * step + min;
        snapped = Math.max(min, Math.min(max, snapped));
        value = Math.round(snapped * 10000.0) / 10000.0;
    }

    public void flip() {
        set(asBool() ? 0 : 1);
    }

    public void nudge(int direction) {
        set(value + direction * step);
    }

    /** Position of the value inside its range, 0.0 to 1.0 (used by the slider). */
    public double fraction() {
        if (max <= min) {
            return 0;
        }
        return (value - min) / (max - min);
    }

    public void setFraction(double f) {
        set(min + Math.max(0, Math.min(1, f)) * (max - min));
    }

    public void reset() {
        value = defaultValue;
    }

    public String display() {
        if (toggle) {
            return asBool() ? "ON" : "OFF";
        }
        if (step >= 1.0) {
            return Integer.toString(asInt());
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
