package larppvp;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import net.minecraft.class_304;
import net.minecraft.class_315;

/** Adds the "LARP PVP" section to Options > Controls. Every key starts unbound. */
public final class Keys {
    private static final String CATEGORY = "LARP PVP";
    private static final int UNBOUND = -1;

    public static class_304 menu, master;
    public static final class_304[] feature = new class_304[Config.NAMES.length];

    @SuppressWarnings("unchecked")
    public static void register(class_315 options) {
        if (menu != null) return;
        try {
            // the Controls screen sorts by category, so ours needs a place in the order (KeyBinding.categoryOrderMap)
            Field order = class_304.class.getDeclaredField("field_1656");
            order.setAccessible(true);
            Map<String, Integer> categories = (Map<String, Integer>) order.get(null);
            if (!categories.containsKey(CATEGORY)) categories.put(CATEGORY, Collections.max(categories.values()) + 1);

            // names must not contain ':' because options.txt uses it as a separator
            menu = new class_304("Open LARP PVP Menu", UNBOUND, CATEGORY);
            master = new class_304("Toggle LARP PVP", UNBOUND, CATEGORY);
            for (int i = 0; i < feature.length; i++) feature[i] = new class_304("Toggle " + Config.NAMES[i], UNBOUND, CATEGORY);

            // GameOptions.keysAll
            Field all = class_315.class.getDeclaredField("field_1839");
            all.setAccessible(true);
            class_304[] before = (class_304[]) all.get(options);
            class_304[] after = Arrays.copyOf(before, before.length + 2 + feature.length);
            after[before.length] = menu;
            after[before.length + 1] = master;
            System.arraycopy(feature, 0, after, before.length + 2, feature.length);
            all.set(options, after);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("LARP PVP could not add its key bindings", e);
        }
    }
}
