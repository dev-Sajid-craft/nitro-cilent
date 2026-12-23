package larppvp;

import net.minecraft.*;

/** Per-tick logic: the key bindings and auto sprint. */
public final class Features {
    public static void tick(class_310 mc) {
        if (mc.field_1704 == null || mc.field_1690 == null || Keys.menu == null) return;
        Config.load(mc.field_1697);

        while (Keys.master.method_1436()) {
            Config.enabled = !Config.enabled;
            changed(mc, "LARP PVP", Config.enabled);
        }
        for (int i = 0; i < Keys.feature.length; i++) {
            while (Keys.feature[i].method_1436()) {
                Config.on[i] = !Config.on[i];
                changed(mc, Config.NAMES[i], Config.on[i]);
            }
        }
        while (Keys.menu.method_1436()) {
            if (mc.field_1755 == null && mc.field_1724 != null) mc.method_1507(new MenuScreen(mc));
        }

        class_746 p = mc.field_1724;
        if (p == null || p.field_3913 == null || !Config.active(Config.SPRINT) || mc.field_1755 != null) return;
        boolean enoughFood = p.method_7344().method_7586() > 6 || p.field_7503.field_7478;
        if (mc.field_1690.field_1894.method_1434() && p.field_3913.field_3905 >= 0.8f && enoughFood
                && !p.method_5715() && !p.field_5976 && !p.method_6115() && !p.method_6059(class_1294.field_5919)) {
            p.method_5728(true);
        }
    }

    private static void changed(class_310 mc, String name, boolean on) {
        Config.save(mc.field_1697);
        Hud.notice(name + (on ? ": ON" : ": OFF"));
    }
}
