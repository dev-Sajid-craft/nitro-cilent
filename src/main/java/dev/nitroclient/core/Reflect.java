package dev.nitroclient.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Reflection helpers for game internals that are private or that Mojang tends to rename.
 * Everything here fails softly: a missing field or method returns false/null instead of crashing.
 */
public final class Reflect {
    private static final Map<String, Optional<Field>> FIELDS = new HashMap<>();
    private static final Map<String, Optional<Method>> METHODS = new HashMap<>();

    private Reflect() {
    }

    public static Field field(Class<?> type, String... names) {
        String key = type.getName() + "#" + String.join("|", names);
        return FIELDS.computeIfAbsent(key, k -> {
            for (String n : names) {
                Class<?> t = type;
                while (t != null) {
                    try {
                        Field f = t.getDeclaredField(n);
                        f.setAccessible(true);
                        return Optional.of(f);
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                        t = t.getSuperclass();
                    }
                }
            }
            return Optional.empty();
        }).orElse(null);
    }

    public static Method method(Class<?> type, String name, Class<?>... params) {
        StringBuilder sb = new StringBuilder(type.getName()).append('#').append(name);
        for (Class<?> p : params) {
            sb.append(',').append(p.getName());
        }
        return METHODS.computeIfAbsent(sb.toString(), k -> {
            Class<?> t = type;
            while (t != null) {
                try {
                    Method m = t.getDeclaredMethod(name, params);
                    m.setAccessible(true);
                    return Optional.of(m);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    t = t.getSuperclass();
                }
            }
            return Optional.empty();
        }).orElse(null);
    }

    /** Sets an int/float/double field to the given number. Returns false if no field matched. */
    public static boolean setNumber(Object target, Number value, String... names) {
        Field f = field(target.getClass(), names);
        if (f == null) {
            return false;
        }
        try {
            Class<?> t = f.getType();
            if (t == int.class) {
                f.setInt(target, value.intValue());
            } else if (t == float.class) {
                f.setFloat(target, value.floatValue());
            } else if (t == double.class) {
                f.setDouble(target, value.doubleValue());
            } else {
                return false;
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Reads an int/float/double field. Returns NaN if no field matched. */
    public static double getNumber(Object target, String... names) {
        Field f = field(target.getClass(), names);
        if (f == null) {
            return Double.NaN;
        }
        try {
            Object v = f.get(target);
            return v instanceof Number n ? n.doubleValue() : Double.NaN;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Double.NaN;
        }
    }
}
