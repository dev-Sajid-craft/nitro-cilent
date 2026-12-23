package dev.nitroclient.modules.misc;

import dev.nitroclient.core.Module;
import dev.nitroclient.mixin.MinecraftAccessor;
import net.minecraft.client.Minecraft;

/**
 * Fast Place only removes the waiting time between block placements while you hold right-click, so
 * blocks are placed as fast as the game's tick allows. It does not place anything by itself (that is
 * what Auto Bridge is for).
 */
public class FastPlace extends Module {
    public FastPlace() {
        super("Fast Place", Category.MISC, "Hold right-click to place blocks faster. Nothing is automatic.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        removeDelay(mc);
    }

    @Override
    public void onEndTick(Minecraft mc) {
        // The game sets the delay again right after each placement; clear it at once so the next one is not held back.
        removeDelay(mc);
    }

    private static void removeDelay(Minecraft mc) {
        if (((MinecraftAccessor) mc).nitroclient$getRightClickDelay() > 0) {
            ((MinecraftAccessor) mc).nitroclient$setRightClickDelay(0);
        }
    }
}
