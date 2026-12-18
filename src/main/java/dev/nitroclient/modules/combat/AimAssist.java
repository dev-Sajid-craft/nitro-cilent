package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Nudges your crosshair toward the closest target inside a view cone. */
public class AimAssist extends Module {
    private final Setting range = number("Range", 4.5, 1.0, 8.0, 0.5);
    private final Setting fov = number("FOV", 80, 10, 180, 5);
    private final Setting smoothing = number("Strength", 0.25, 0.05, 1.0, 0.05);
    private final Setting playersOnly = toggleSetting("Players only", true);
    private final Setting onlyWhileAttacking = toggleSetting("Only while attacking", true);
    private final Setting vertical = toggleSetting("Vertical", true);

    public AimAssist() {
        super("Aim Assist", Category.COMBAT, "Smoothly pulls your aim toward nearby targets.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (mc.gui.screen() != null) {
            return;
        }
        if (onlyWhileAttacking.asBool() && !mc.options.keyAttack.isDown()) {
            return;
        }

        Vec3 eye = p.getEyePosition();
        double maxAngle = fov.value() / 2.0;
        double bestAngle = Double.MAX_VALUE;
        float bestYawDiff = 0;
        float bestPitchDiff = 0;

        AABB area = p.getBoundingBox().inflate(range.value());
        for (LivingEntity target : mc.level.getEntitiesOfClass(LivingEntity.class, area, e -> isValid(p, e))) {
            Vec3 aim = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.65, target.getZ());
            double dx = aim.x - eye.x;
            double dy = aim.y - eye.y;
            double dz = aim.z - eye.z;
            if (Math.sqrt(dx * dx + dy * dy + dz * dz) > range.value()) {
                continue;
            }
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            float wantYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float wantPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
            float yawDiff = Mth.wrapDegrees(wantYaw - p.getYRot());
            float pitchDiff = wantPitch - p.getXRot();
            double angle = Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff);
            if (angle <= maxAngle && angle < bestAngle) {
                bestAngle = angle;
                bestYawDiff = yawDiff;
                bestPitchDiff = pitchDiff;
            }
        }

        if (bestAngle == Double.MAX_VALUE) {
            return;
        }
        float strength = smoothing.asFloat();
        p.setYRot(p.getYRot() + bestYawDiff * strength);
        if (vertical.asBool()) {
            p.setXRot(Mth.clamp(p.getXRot() + bestPitchDiff * strength, -90.0F, 90.0F));
        }
    }

    private boolean isValid(LocalPlayer self, LivingEntity e) {
        if (e == self || !e.isAlive() || e.isSpectator() || "armor_stand".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath())) {
            return false;
        }
        return !playersOnly.asBool() || e instanceof Player;
    }
}
