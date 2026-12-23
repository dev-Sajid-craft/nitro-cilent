package nitro114;

import net.minecraft.*;

/** Target picking and aiming for Aim Assist and Kill Aura. */
public final class Targets {
    private static boolean valid(class_746 self, class_1297 e) {
        if (!(e instanceof class_1309) || e == self || !e.method_5805() || e instanceof class_1531) return false;
        if (e instanceof class_1657 && ((class_1657) e).method_7325()) return false; // spectator
        return !Settings.playersOnly || e instanceof class_1657;
    }

    private static double distance(class_746 p, class_1297 e) {
        double dx = e.field_5987 - p.field_5987;
        double dy = e.field_6010 + e.method_17682() * 0.8 - (p.field_6010 + p.method_17682() * 0.9);
        double dz = e.field_6035 - p.field_6035;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static class_1297 closest(class_310 mc, double range) {
        class_1297 best = null;
        double bestDistance = range;
        for (class_1297 e : mc.field_1687.method_18112()) {
            if (!valid(mc.field_1724, e)) continue;
            double d = distance(mc.field_1724, e);
            if (d <= bestDistance) {
                bestDistance = d;
                best = e;
            }
        }
        return best;
    }

    public static void lookAt(class_746 p, class_1297 e, float strength) {
        double dx = e.field_5987 - p.field_5987;
        double dy = e.field_6010 + e.method_17682() * 0.8 - (p.field_6010 + p.method_17682() * 0.9);
        double dz = e.field_6035 - p.field_6035;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float turn = (((yaw - p.field_6031) % 360f) + 540f) % 360f - 180f;
        p.field_6031 += turn * strength;
        p.field_5965 = Math.max(-90f, Math.min(90f, p.field_5965 + (pitch - p.field_5965) * strength));
        p.field_5982 = p.field_6031;
        p.field_6004 = p.field_5965;
    }
}
