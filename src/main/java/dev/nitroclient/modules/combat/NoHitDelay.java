package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.mixin.MinecraftAccessor;
import net.minecraft.client.Minecraft;

/** Removes the short click lockout the game applies after a swing that hits nothing. */
public class NoHitDelay extends Module {
    public NoHitDelay() {
        super("No Hit Delay", Category.COMBAT, "Removes the delay after missed swings.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        ((MinecraftAccessor) mc).nitroclient$setMissTime(0);
    }
}
