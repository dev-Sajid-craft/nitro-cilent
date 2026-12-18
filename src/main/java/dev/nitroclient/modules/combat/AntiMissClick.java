package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;

/** Throws away attack clicks that would only swing at air, so a miss never costs you the cooldown. */
public class AntiMissClick extends Module {

    public AntiMissClick() {
        super("Anti Miss Click", Category.COMBAT, "Cancels left clicks that would hit nothing.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (mc.gui.screen() != null) {
            return;
        }
        HitResult hit = mc.hitResult;
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            while (mc.options.keyAttack.consumeClick()) {
                // discard the click before the game acts on it
            }
        }
    }
}
