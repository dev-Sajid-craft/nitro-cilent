package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Compat;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Makes your hits full-strength critical hits, using only normal gameplay (no special packets):
 * you aim at someone and hold the attack button. The hit is held back until you are falling and your
 * attack is fully charged, and then it lands as a critical. With "Auto jump" on, the module also jumps
 * for you when the attack is almost charged, so you only have to aim and hold the mouse button.
 */
public class Criticals extends Module {
    private final Setting autoJump = toggleSetting("Auto jump", true);
    private final Setting fullCharge = toggleSetting("Wait for full charge", true);

    public Criticals() {
        super("Criticals", Category.COMBAT, "Aim and hold attack: hits land as full-strength critical hits.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (mc.gui.screen() != null || p.isSpectator() || p.isDeadOrDying() || !canCrit(p)) {
            return;
        }
        if (!(mc.hitResult instanceof EntityHitResult hit) || mc.hitResult.getType() != HitResult.Type.ENTITY
                || !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()) {
            return;
        }

        // What the player is really holding down (other modules may have cleared the key state).
        Util.resyncKeys();
        boolean wantsToAttack = mc.options.keyAttack.isDown();
        if (!wantsToAttack) {
            return;
        }
        // We decide when the hit happens, so the normal click is swallowed.
        while (mc.options.keyAttack.consumeClick()) {
            // discard
        }
        mc.options.keyAttack.setDown(false);

        float charge = p.getAttackStrengthScale(0.0F);
        float needed = fullCharge.asBool() ? 0.9F : 0.0F;

        if (p.onGround()) {
            if (autoJump.asBool() && charge >= Math.min(0.45F, needed)) {
                mc.options.keyJump.setDown(true);
            }
            return;
        }
        boolean falling = p.fallDistance > 0.0 && p.getDeltaMovement().y < 0.0;
        if (falling && charge >= needed) {
            mc.gameMode.attack(p, target);
            Compat.swing(p, InteractionHand.MAIN_HAND, p.getItemInHand(InteractionHand.MAIN_HAND));
        }
    }

    /** A hit can only be a critical in normal air, so in water, on ladders and so on the game works as usual. */
    private static boolean canCrit(LocalPlayer p) {
        return !p.isInWater() && !p.isInLava() && !p.onClimbable() && !p.isPassenger() && !p.getAbilities().flying
                && !p.isFallFlying();
    }
}
