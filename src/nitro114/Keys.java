package nitro114;

import java.util.*;
import net.minecraft.class_304;
import net.minecraft.class_315;

/** Adds the "Nitro Client" section to Options > Controls. Every key starts unbound. */
public final class Keys {
    private static final String CATEGORY = "Nitro Client";
    public static class_304[] keys;
    public static class_304 menu;

    @SuppressWarnings("unchecked")
    public static void register(class_315 options) {
        if (keys != null) return;
        Map<String, Integer> order = (Map<String, Integer>) Reflect.get(null, Reflect.field(class_304.class, "field_1656"));
        if (!order.containsKey(CATEGORY)) order.put(CATEGORY, Collections.max(order.values()) + 1);
        Module[] modules = Module.values();
        keys = new class_304[modules.length];
        for (int i = 0; i < keys.length; i++) keys[i] = new class_304("Nitro " + modules[i].title, -1, CATEGORY);
        java.lang.reflect.Field all = Reflect.field(class_315.class, "field_1839");
        class_304[] before = (class_304[]) Reflect.get(options, all);
        class_304[] after = Arrays.copyOf(before, before.length + keys.length + 1);
        menu = new class_304("Open Nitro Menu", 344, CATEGORY); // Right Shift by default
        after[before.length + keys.length] = menu;
        System.arraycopy(keys, 0, after, before.length, keys.length);
        Reflect.set(options, all, after);
    }
}
