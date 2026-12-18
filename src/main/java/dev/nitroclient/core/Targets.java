package dev.nitroclient.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared target picking and aiming math for Aim Assist, Kill Aura and Shield Breaker. */
public final class Targets {
    private Targets() {
    }

    public static boolean valid(LocalPlayer self, Entity e, boolean playersOnly) {
        if (!(e instanceof LivingEntity living) || e == self || !living.isAlive() || living.isSpectator()) {
            return false;
        }
        if ("armor_stand".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath())) {
            return false;
        }
        return !playersOnly || e instanceof Player;
    }

    /** A point on the target's body. heightFrac 0 = feet, 0.9 = head height, 1 = top of the head. */
    public static Vec3 aimPoint(Entity e, float partialTick, double heightFrac) {
        Vec3 p = e.getPosition(partialTick);
        return new Vec3(p.x, p.y + e.getBbHeight() * heightFrac, p.z);
    }

    /** {yaw, pitch} in Minecraft's convention that look from one point at another. */
    public static float[] yawPitch(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    /** Angle in degrees between where the player looks and the given point. */
    public static double angleTo(LocalPlayer p, Vec3 eye, Vec3 point) {
        float[] yp = yawPitch(eye, point);
        float dyaw = Mth.wrapDegrees(yp[0] - p.getYRot());
        float dpitch = yp[1] - p.getXRot();
        return Math.sqrt(dyaw * dyaw + dpitch * dpitch);
    }

    public static boolean stillGood(Minecraft mc, LocalPlayer p, LivingEntity target, float partialTick,
                                    double range, double fov, boolean playersOnly, double heightFrac) {
        if (target == null || !valid(p, target, playersOnly) || target.level() != mc.level) {
            return false;
        }
        Vec3 eye = p.getEyePosition(partialTick);
        Vec3 aim = aimPoint(target, partialTick, heightFrac);
        if (eye.distanceTo(aim) > range) {
            return false;
        }
        return fov >= 360.0 || angleTo(p, eye, aim) <= fov / 2.0;
    }

    /**
     * Best target in range. With a full 360 degree field of view the closest one wins; otherwise the
     * one closest to your crosshair wins.
     */
    public static LivingEntity best(Minecraft mc, float partialTick, double range, double fov,
                                    boolean playersOnly, double heightFrac) {
        LocalPlayer p = mc.player;
        Vec3 eye = p.getEyePosition(partialTick);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(range + 1.0), x -> valid(p, x, playersOnly))) {
            Vec3 aim = aimPoint(e, partialTick, heightFrac);
            double dist = eye.distanceTo(aim);
            if (dist > range) {
                continue;
            }
            double angle = angleTo(p, eye, aim);
            if (fov < 360.0 && angle > fov / 2.0) {
                continue;
            }
            double score = fov >= 360.0 ? dist : angle;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    /** Turns the player to look at a point, with strength 1.0 = instant lock. */
    public static void lookAt(LocalPlayer p, Vec3 eye, Vec3 point, float strength, boolean vertical) {
        float[] yp = yawPitch(eye, point);
        float dyaw = Mth.wrapDegrees(yp[0] - p.getYRot());
        float dpitch = yp[1] - p.getXRot();
        float yaw = p.getYRot() + dyaw * strength;
        float pitch = vertical ? Mth.clamp(p.getXRot() + dpitch * strength, -90.0F, 90.0F) : p.getXRot();
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yRotO = yaw;
        p.xRotO = pitch;
    }
}
