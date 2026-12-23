package dev.nitroclient.modules.movement;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * While you fall, periodically tells the server you landed before the fall is long enough to hurt,
 * which resets the server's fall counter.
 */
public class NoFall extends Module {
    public NoFall() {
        super("No Fall", Category.MOVEMENT, "Cancels fall damage.");
    }

    @Override
    public void onEndTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p.isCreative() || p.isSpectator() || p.isFallFlying() || p.onGround()) {
            return;
        }
        double fallen = p.fallDistance;
        if (fallen > 2.0) {
            if (Util.sendOnGround(mc)) {
                p.fallDistance = 0;
            }
        }
    }
}
