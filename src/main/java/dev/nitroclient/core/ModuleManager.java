package dev.nitroclient.core;

import dev.nitroclient.modules.combat.AimAssist;
import dev.nitroclient.modules.combat.AutoClicker;
import dev.nitroclient.modules.combat.AutoTotem;
import dev.nitroclient.modules.combat.Hitbox;
import dev.nitroclient.modules.combat.KillAura;
import dev.nitroclient.modules.combat.MaceUtility;
import dev.nitroclient.modules.combat.NoHitDelay;
import dev.nitroclient.modules.combat.Reach;
import dev.nitroclient.modules.combat.ShieldBreaker;
import dev.nitroclient.modules.combat.Velocity;
import dev.nitroclient.modules.combat.WTap;
import dev.nitroclient.modules.misc.AntiAfk;
import dev.nitroclient.modules.misc.FastPlace;
import dev.nitroclient.modules.misc.ItemDuper;
import dev.nitroclient.modules.misc.Performance;
import dev.nitroclient.modules.movement.AutoBridge;
import dev.nitroclient.modules.movement.AutoSprint;
import dev.nitroclient.modules.movement.FreeCam;
import dev.nitroclient.modules.movement.Fly;
import dev.nitroclient.modules.movement.NoFall;
import dev.nitroclient.modules.render.Esp;
import dev.nitroclient.modules.render.Fullbright;
import dev.nitroclient.modules.render.HealthBars;
import dev.nitroclient.modules.render.HudModule;
import dev.nitroclient.modules.render.StorageEsp;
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
        // Combat (Shield Breaker runs before Kill Aura so it can swap to an axe first)
        add(new AimAssist());
        add(new AutoClicker());
        add(new ShieldBreaker());
        add(new KillAura());
        add(new AutoTotem());
        add(new Reach());
        add(new Hitbox());
        add(new NoHitDelay());
        add(new WTap());
        add(new Velocity());
        add(new MaceUtility());
        // Movement
        add(new Fly());
        add(new FreeCam());
        add(new AutoSprint());
        add(new NoFall());
        add(new AutoBridge());
        // Render
        add(new HudModule());
        add(new XRay());
        add(new Esp());
        add(new Fullbright());
        add(new StorageEsp());
        add(new HealthBars());
        // Misc
        add(new Performance());
        add(new FastPlace());
        add(new AntiAfk());
        add(new ItemDuper());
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

    /** Called by the camera mixin once per frame, just before the camera is positioned. */
    public static void preRender(Minecraft mc, float partialTick) {
        if (!Util.inGame(mc)) {
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                guard(m, () -> m.onPreRender(mc, partialTick));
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
