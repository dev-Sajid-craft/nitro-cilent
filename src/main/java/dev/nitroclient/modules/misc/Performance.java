package dev.nitroclient.modules.misc;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lowers expensive video options while enabled and puts your old values back when disabled.
 * Nothing is written to options.txt, so a crash never leaves you stuck on low settings.
 */
public class Performance extends Module {
    private final Setting renderDistance = number("Render distance", 8, 4, 16, 1);
    private final Setting simulationDistance = number("Simulation distance", 6, 5, 12, 1);
    private final Setting entityDistance = toggleSetting("Short entity distance", true);
    private final Setting minimalParticles = toggleSetting("Minimal particles", true);
    private final Setting noClouds = toggleSetting("No clouds", true);
    private final Setting fastGraphics = toggleSetting("Fast graphics", true);
    private final Setting noShadows = toggleSetting("No entity shadows", true);

    /** option name -> a restore action's previous value */
    private final Map<String, Object> saved = new LinkedHashMap<>();

    public Performance() {
        super("Performance", Category.MISC, "Temporarily lowers video settings to raise FPS.");
    }

    @Override
    public void onEnable() {
        Options o = Minecraft.getInstance().options;
        saved.clear();
        apply(o, "renderDistance", renderDistance.asInt());
        apply(o, "simulationDistance", simulationDistance.asInt());
        if (entityDistance.asBool()) {
            apply(o, "entityDistanceScaling", 0.5);
        }
        if (minimalParticles.asBool()) {
            apply(o, "particles", "MINIMAL");
        }
        if (noClouds.asBool()) {
            apply(o, "cloudStatus", "OFF");
        }
        if (fastGraphics.asBool()) {
            apply(o, "graphicsMode", "FAST");
        }
        if (noShadows.asBool()) {
            apply(o, "entityShadows", Boolean.FALSE);
        }
        Util.chat("Performance mode on (" + saved.size() + " options changed).");
    }

    @Override
    public void onDisable() {
        Options o = Minecraft.getInstance().options;
        for (Map.Entry<String, Object> entry : saved.entrySet()) {
            try {
                Object instance = Options.class.getMethod(entry.getKey()).invoke(o);
                Method set = instance.getClass().getMethod("set", Object.class);
                set.invoke(instance, entry.getValue());
            } catch (ReflectiveOperationException | RuntimeException e) {
                Util.log("Performance: could not restore " + entry.getKey());
            }
        }
        saved.clear();
    }

    private void apply(Options options, String name, Object desired) {
        try {
            Object instance = Options.class.getMethod(name).invoke(options);
            Method get = instance.getClass().getMethod("get");
            Method set = instance.getClass().getMethod("set", Object.class);
            Object current = get.invoke(instance);
            Object value = convert(current, desired);
            if (value == null) {
                return;
            }
            saved.putIfAbsent(name, current);
            set.invoke(instance, value);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Util.log("Performance: option " + name + " is not available in this version");
        }
    }

    private static Object convert(Object current, Object desired) {
        if (current instanceof Enum<?> e) {
            String want = desired instanceof Boolean b ? (b ? "ON" : "OFF") : String.valueOf(desired);
            Object[] constants = e.getDeclaringClass().getEnumConstants();
            for (Object c : constants) {
                if (((Enum<?>) c).name().equalsIgnoreCase(want)) {
                    return c;
                }
            }
            return null;
        }
        if (current instanceof Integer && desired instanceof Number n) {
            return n.intValue();
        }
        if (current instanceof Double && desired instanceof Number n) {
            return n.doubleValue();
        }
        if (current instanceof Boolean && desired instanceof Boolean) {
            return desired;
        }
        return null;
    }
}
