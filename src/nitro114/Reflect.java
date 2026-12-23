package nitro114;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Access to private game members, by their runtime (intermediary) names. */
public final class Reflect {
    public static Field field(Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("Nitro Client: missing field " + name, e);
        }
    }

    public static void set(Object target, Field f, Object value) {
        try {
            f.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Object get(Object target, Field f) {
        try {
            return f.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void call(Object target, Class<?> c, String name) {
        try {
            Method m = c.getDeclaredMethod(name);
            m.setAccessible(true);
            m.invoke(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Nitro Client: could not call " + name, e);
        }
    }
}
