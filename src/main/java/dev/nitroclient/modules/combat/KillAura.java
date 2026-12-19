package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Compat;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Targets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Kill Aura attacks the nearest valid target around you automatically, without you aiming or clicking.
 * This version is deliberately plain: it waits for your attack cooldown, stays inside the range you set,
 * and (optionally) turns to face the target.
 */
public class KillAura extends Module {
    private final Setting range = number("Range", 3.0, 2.0, 6.0, 0.1);
    private final Setting playersOnly = toggleSetting("Players only", true);
    private final Setting faceTarget = toggleSetting("Face target", true);
    private final Setting waitForCooldown = toggleSetting("Wait for cooldown", true);
    private final Setting cps = number("CPS (if no cooldown)", 8, 1, 20, 1);

    private LivingEntity target;
    private int ticksSinceAttack;

    public KillAura() {
        super("Kill Aura", Category.COMBAT, "Automatically attacks the nearest target in range.");
    }

    /** The entity Kill Aura is currently attacking, or null. */
    public LivingEntity target() {
        return target;
    }

    @Override
    public void onEnable() {
        target = null;
        ticksSinceAttack = 100;
    }

    @Override
    public void onDisable() {
        target = null;
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ticksSinceAttack++;
        if (mc.gui.screen() != null || p.isSpectator() || p.isDeadOrDying()) {
            target = null;
            return;
        }

        if (!Targets.stillGood(mc, p, target, 1.0F, range.value(), 360.0, playersOnly.asBool(), 0.8)) {
            target = Targets.best(mc, 1.0F, range.value(), 360.0, playersOnly.asBool(), 0.8);
        }
        if (target == null) {
            return;
        }

        boolean ready;
        if (waitForCooldown.asBool()) {
            ready = p.getAttackStrengthScale(0.0F) >= 0.95F;
        } else {
            ready = ticksSinceAttack >= Math.max(1, Math.round(20.0F / cps.asFloat()));
        }
        if (!ready) {
            return;
        }

        if (faceTarget.asBool()) {
            Targets.lookAt(p, p.getEyePosition(1.0F), Targets.aimPoint(target, 1.0F, 0.8), 1.0F, true);
        }
        mc.gameMode.attack(p, target);
        ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
        Compat.swing(p, InteractionHand.MAIN_HAND, held);
        ticksSinceAttack = 0;
    }

    @Override
    public void onPreRender(Minecraft mc, float partialTick) {
        if (target == null || !faceTarget.asBool() || mc.gui.screen() != null) {
            return;
        }
        LocalPlayer p = mc.player;
        Vec3 eye = p.getEyePosition(partialTick);
        Targets.lookAt(p, eye, Targets.aimPoint(target, partialTick, 0.8), 1.0F, true);
    }
}
