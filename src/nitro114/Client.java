package nitro114;

import java.util.Random;
import net.minecraft.*;

/** All module behaviour. */
public final class Client {
    private static final Random random = new Random();
    private static boolean loaded, fullbrightAdded, auraReady;
    private static class_1297 auraTarget;
    private static double clicks, cps = 10;
    private static int sinceAttack, previousSlot = -1, shieldIdle, totemWait, wtapTicks;

    private static class_310 mc;

    private static boolean playing() {
        return mc != null && mc.field_1724 != null && mc.field_1687 != null && mc.field_1755 == null;
    }

    public static void startTick(class_310 client) {
        mc = client;
        auraReady = false;
        if (mc.field_1690 == null || Keys.keys == null) return;
        if (!loaded) {
            Settings.load(mc.field_1697);
            loaded = true;
        }
        class_746 p = mc.field_1724;
        if (p == null) return;
        Module[] modules = Module.values();
        for (int i = 0; i < modules.length; i++) {
            while (Keys.keys[i].method_1436()) toggle(modules[i]);
        }
        while (Keys.menu.method_1436()) {
            if (mc.field_1755 == null) mc.method_1507(new MenuScreen(mc));
        }
        sinceAttack++;
        if (wtapTicks > 0) forward(false);
        if (Module.NO_HIT_DELAY.on) setInt("field_1771", 0);
        if (Module.FAST_PLACE.on) setInt("field_1752", 0);
        if (!playing() || p.method_7325() || !p.method_5805()) return;

        if (Module.KILL_AURA.on) {
            double reach = Math.min(Settings.auraRange, 3.0); // the server ignores hits from further away
            auraTarget = Targets.closest(mc, reach);
            if (auraTarget != null) {
                Targets.lookAt(p, auraTarget, 1f);
                auraReady = p.method_7261(0f) >= 0.95f;
            }
        } else {
            auraTarget = null;
        }
        if (Module.SHIELD_BREAKER.on) shieldBreaker(p);
        if (Module.FLY.on && !p.field_7503.field_7479) fly(p);
    }

    public static void endTick(class_310 client) {
        mc = client;
        if (mc.field_1724 == null) return;
        class_746 p = mc.field_1724;
        if (wtapTicks > 0 && --wtapTicks == 0) class_304.method_1424(); // re-read the real keyboard
        if (Module.FAST_PLACE.on) setInt("field_1752", 0);
        if (Module.FULLBRIGHT.on && !p.method_6059(class_1294.field_5925)) {
            p.method_6092(new class_1293(class_1294.field_5925, 1_000_000, 0, false, false));
            fullbrightAdded = true;
        }
        if (!playing() || p.method_7325() || !p.method_5805()) return;

        if (auraReady && auraTarget != null && auraTarget.method_5805()) {
            mc.field_1761.method_2918(p, auraTarget);
            p.method_6104(class_1268.field_5808);
            sinceAttack = 0;
        }
        if (Module.AUTO_CLICKER.on) autoClick(p);
        if (Module.AUTO_TOTEM.on) autoTotem(p);
        if (Module.NO_FALL.on && !p.method_7337() && !p.field_5952 && p.field_6017 > 2.0f && mc.method_1562() != null) {
            mc.method_1562().method_2883(new class_2828(true));
            p.field_6017 = 0f;
        }
    }

    public static void frame() {
        if (Module.AIM_ASSIST.on && playing() && mc.field_1690.field_1886.method_1434()) {
            class_1297 target = Targets.closest(mc, Settings.aimRange);
            if (target != null) Targets.lookAt(mc.field_1724, target, (float) Math.max(0, Math.min(1, Settings.aimStrength)));
        }
    }

    public static void attacked(class_1657 player) {
        if (!Module.W_TAP.on || mc == null || player != mc.field_1724 || wtapTicks > 0) return;
        if (!mc.field_1690.field_1894.method_1434()) return;
        wtapTicks = 2;
        forward(false);
    }

    public static void velocity(int entityId) {
        class_746 p = mc == null ? null : mc.field_1724;
        if (!Module.VELOCITY.on || p == null || entityId != p.method_5628()) return;
        if (random.nextDouble() * 100 >= Settings.velocityChance) return;
        class_243 v = p.method_18798();
        double h = Settings.velocityHorizontal / 100.0;
        p.method_18800(v.field_1352 * h, v.field_1351 * Settings.velocityVertical / 100.0, v.field_1350 * h);
    }

    static void toggle(Module m) {
        m.on = !m.on;
        if (m == Module.FULLBRIGHT && !m.on && fullbrightAdded) {
            mc.field_1724.method_6016(class_1294.field_5925);
            fullbrightAdded = false;
        }
        mc.field_1724.method_7353(new class_2585(m.title + (m.on ? ": ON" : ": OFF")), true);
    }

    private static void setInt(String name, int value) {
        Reflect.set(mc, Reflect.field(class_310.class, name), value);
    }

    private static void forward(boolean down) {
        Reflect.set(mc.field_1690.field_1894, Reflect.field(class_304.class, "field_1653"), down);
    }

    private static void fly(class_746 p) {
        float forward = p.field_3913.field_3905, side = p.field_3913.field_3907;
        double length = Math.sqrt(forward * forward + side * side), x = 0, z = 0, y = 0;
        if (length > 0) {
            double yaw = Math.toRadians(p.field_6031), speed = Settings.flySpeed / length;
            x = (side * Math.cos(yaw) - forward * Math.sin(yaw)) * speed;
            z = (forward * Math.cos(yaw) + side * Math.sin(yaw)) * speed;
        }
        if (p.field_3913.field_3904) y += Settings.flyVertical;
        if (p.field_3913.field_3903) y -= Settings.flyVertical;
        p.method_18800(x, y, z);
        p.field_6017 = 0f;
    }

    private static void autoClick(class_746 p) {
        if (!mc.field_1690.field_1886.method_1434() || !(mc.field_1765 instanceof class_3966)) {
            clicks = 0;
            return;
        }
        clicks = Math.min(clicks + cps / 20.0, 1.0);
        if (clicks < 1.0 || p.method_7261(0f) < 0.9f) return;
        clicks = 0;
        double low = Math.min(Settings.minCps, Settings.maxCps), high = Math.max(Settings.minCps, Settings.maxCps);
        cps = low + random.nextDouble() * (high - low);
        Reflect.call(mc, class_310.class, "method_1536"); // MinecraftClient.doAttack
    }

    private static boolean isAxe(class_1799 stack) {
        return !stack.method_7960() && stack.method_7909() instanceof class_1743;
    }

    private static void shieldBreaker(class_746 p) {
        class_1297 target = auraTarget;
        if (target == null && mc.field_1765 instanceof class_3966) target = ((class_3966) mc.field_1765).method_17782();
        if (target instanceof class_1309 && ((class_1309) target).method_6039()) {
            shieldIdle = 0;
            if (isAxe(p.method_6047())) return;
            for (int slot = 0; slot < 9; slot++) {
                if (isAxe(p.field_7514.method_5438(slot))) {
                    if (previousSlot < 0) previousSlot = p.field_7514.field_7545;
                    p.field_7514.field_7545 = slot;
                    return;
                }
            }
        } else if (previousSlot >= 0 && ++shieldIdle >= 6) {
            p.field_7514.field_7545 = previousSlot;
            previousSlot = -1;
        }
    }

    private static boolean isTotem(class_1799 stack) {
        return !stack.method_7960() && stack.method_7909().method_7876().equals("item.minecraft.totem_of_undying");
    }

    private static void autoTotem(class_746 p) {
        if (p.field_7512 != p.field_7498) return; // a chest or other container is open
        if (!p.method_6079().method_7960()) {
            totemWait = 2;
            return;
        }
        if (totemWait > 0) {
            totemWait--;
            return;
        }
        for (int slot = 0; slot < 36; slot++) {
            if (!isTotem(p.field_7514.method_5438(slot))) continue;
            int id = p.field_7498.field_7763;
            // inventory screen slots: hotbar 36-44, main 9-35, offhand 45
            mc.field_1761.method_2906(id, slot < 9 ? slot + 36 : slot, 0, class_1713.field_7790, p);
            mc.field_1761.method_2906(id, 45, 0, class_1713.field_7790, p);
            totemWait = 2;
            return;
        }
    }
}
