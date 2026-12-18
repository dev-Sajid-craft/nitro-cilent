package dev.nitroclient.core;

import dev.nitroclient.modules.combat.AimAssist;
import dev.nitroclient.modules.combat.AntiMissClick;
import dev.nitroclient.modules.combat.AutoClicker;
import dev.nitroclient.modules.combat.Hitbox;
import dev.nitroclient.modules.combat.NoHitDelay;
import dev.nitroclient.modules.combat.WTap;
import dev.nitroclient.modules.misc.Performance;
import dev.nitroclient.modules.movement.AutoBridge;
import dev.nitroclient.modules.movement.FreeCam;
import dev.nitroclient.modules.movement.NoFall;
import dev.nitroclient.modules.render.HudModule;
import dev.nitroclient.modules.render.XRay;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Owns every module and fans game events out to them. A crashing module is switched off, not the game. */
public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();
    private static final Map<Class<? extends Module>, Module> BY_CLASS = new HashMap<>();

    private ModuleManager() {
    }

    public static void init() {
        add(new HudModule());
        add(new FreeCam());
        add(new XRay());
        add(new AimAssist());
        add(new AutoClicker());
        add(new AntiMissClick());
        add(new NoHitDelay());
        add(new Hitbox());
        add(new WTap());
        add(new NoFall());
        add(new AutoBridge());
        add(new Performance());
    }

    private static void add(Module module) {
        MODULES.add(module);
        BY_CLASS.put(module.getClass(), module);
    }

    public static List<Module> all() {
        return Collections.unmodifiableList(MODULES);
    }

    public static <T extends Module> T get(Class<T> type) {
        return type.cast(BY_CLASS.get(type));
    }

    public static boolean isEnabled(Class<? extends Module> type) {
        Module m = BY_CLASS.get(type);
        return m != null && m.isEnabled();
    }

    // ---- event fan-out -----------------------------------------------------------------------

    public static void startTick(Minecraft mc) {
        if (!Util.inGame(mc)) {
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                guard(m, () -> m.onStartTick(mc));
            }
        }
    }

    public static void endTick(Minecraft mc) {
        if (!Util.inGame(mc)) {
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                guard(m, () -> m.onEndTick(mc));
            }
        }
    }

    public static void frame(Canvas canvas, Minecraft mc, float partialTick) {
        if (!Util.inGame(mc)) {
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                guard(m, () -> m.onFrame(mc, partialTick));
            }
        }
        if (mc.options.hideGui) {
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                guard(m, () -> m.onHud(canvas, mc, partialTick));
            }
        }
    }

    private static void guard(Module module, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            Util.log("Module " + module.name() + " crashed and was disabled", t);
            Util.chat(module.name() + " crashed and was turned off: " + t.getClass().getSimpleName());
            module.setEnabled(false);
        }
    }
}
