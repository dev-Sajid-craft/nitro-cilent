package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Targets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Turns your character toward the closest target. With the defaults (360 degree field of view,
 * strength 1.0) it locks straight onto the target and keeps following it every frame.
 */
public class AimAssist extends Module {
    private final Setting range = number("Range", 4.5, 1.0, 8.0, 0.5);
    private final Setting fov = number("FOV", 360, 10, 360, 10);
    private final Setting strength = number("Strength", 1.0, 0.05, 1.0, 0.05);
    private final Setting aimHeight = number("Aim height", 0.85, 0.1, 1.0, 0.05);
    private final Setting playersOnly = toggleSetting("Players only", true);
    private final Setting onlyWhileAttacking = toggleSetting("Only while attacking", true);
    private final Setting vertical = toggleSetting("Vertical", true);
    private final Setting sticky = toggleSetting("Stick to target", true);

    private LivingEntity target;

    public AimAssist() {
        super("Aim Assist", Category.COMBAT, "Locks your aim onto nearby targets (360 degrees by default).");
    }

    @Override
    public void onDisable() {
        target = null;
    }

    @Override
    public void onPreRender(Minecraft mc, float partialTick) {
        LocalPlayer p = mc.player;
        if (mc.gui.screen() != null || p.isSpectator() || p.isDeadOrDying()) {
            return;
        }
        if (onlyWhileAttacking.asBool() && !mc.options.keyAttack.isDown()) {
            target = null;
            return;
        }

        boolean keep = sticky.asBool() && Targets.stillGood(mc, p, target, partialTick,
                range.value(), fov.value(), playersOnly.asBool(), aimHeight.value());
        if (!keep) {
            target = Targets.best(mc, partialTick, range.value(), fov.value(), playersOnly.asBool(), aimHeight.value());
        }
        if (target == null) {
            return;
        }

        Vec3 eye = p.getEyePosition(partialTick);
        Vec3 aim = Targets.aimPoint(target, partialTick, aimHeight.value());
        Targets.lookAt(p, eye, aim, strength.asFloat(), vertical.asBool());
    }
}
