package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Compat;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Targets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kill Aura attacks the nearest valid target around you automatically, without you aiming or clicking.
 * It turns to face the target at the start of the tick and attacks at the end of the same tick, so the
 * server already has your new position and direction when the hit arrives.
 * It only attacks when the target is inside your real hit range (3 blocks in vanilla, more with the Reach
 * module), because the server ignores hits from further away: the swing would show but deal no damage.
 */
public class KillAura extends Module {
    private final Setting range = number("Range", 4.0, 2.0, 6.0, 0.1);
    private final Setting playersOnly = toggleSetting("Players only", true);
    private final Setting faceTarget = toggleSetting("Face target", true);
    private final Setting waitForCooldown = toggleSetting("Wait for cooldown", true);
    private final Setting cps = number("CPS (if no cooldown)", 8, 1, 20, 1);

    private LivingEntity target;
    private int ticksSinceAttack;
    private boolean readyToHit;

    public KillAura() {
        super("Kill Aura", Category.COMBAT, "Automatically attacks the nearest target in reach (turn on Reach for more distance).");
    }

    /** The entity Kill Aura is currently attacking, or null. */
    public LivingEntity target() {
        return target;
    }

    @Override
    public void onEnable() {
        target = null;
        ticksSinceAttack = 100;
        readyToHit = false;
    }

    @Override
    public void onDisable() {
        target = null;
        readyToHit = false;
    }

    /** How far you can really hit right now: your range setting, but never more than the game allows. */
    private double reach(LocalPlayer p) {
        return Math.min(range.value(), p.entityInteractionRange());
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ticksSinceAttack++;
        readyToHit = false;
        if (mc.gui.screen() != null || p.isSpectator() || p.isDeadOrDying()) {
            target = null;
            return;
        }

        // Pick targets a little further than the reach (distances to the body centre), then check the exact reach before hitting.
        double pickRange = reach(p) + 0.8;
        if (!Targets.stillGood(mc, p, target, 1.0F, pickRange, 360.0, playersOnly.asBool(), 0.8)) {
            target = Targets.best(mc, 1.0F, pickRange, 360.0, playersOnly.asBool(), 0.8);
        }
        if (target == null) {
            return;
        }

        if (faceTarget.asBool()) {
            Targets.lookAt(p, p.getEyePosition(1.0F), Targets.aimPoint(target, 1.0F, 0.8), 1.0F, true);
        }

        if (waitForCooldown.asBool()) {
            readyToHit = p.getAttackStrengthScale(0.0F) >= 0.95F;
        } else {
            readyToHit = ticksSinceAttack >= Math.max(1, Math.round(20.0F / cps.asFloat()));
        }
    }

    @Override
    public void onEndTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (!readyToHit || target == null || !target.isAlive() || mc.gui.screen() != null) {
            return;
        }
        readyToHit = false;
        Vec3 eye = p.getEyePosition(1.0F);
        double reach = reach(p);
        if (target.getBoundingBox().distanceToSqr(eye) > reach * reach) {
            return;
        }
        mc.gameMode.attack(p, target);
        Compat.swing(p, InteractionHand.MAIN_HAND, p.getItemInHand(InteractionHand.MAIN_HAND));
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
