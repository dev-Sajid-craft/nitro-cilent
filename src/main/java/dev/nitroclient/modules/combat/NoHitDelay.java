package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Reflect;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;

/** Removes the short click lockout the game applies after a swing that hits nothing. */
public class NoHitDelay extends Module {
    private boolean warned;

    public NoHitDelay() {
        super("No Hit Delay", Category.COMBAT, "Removes the delay after missed swings.");
    }

    @Override
    public void onEnable() {
        warned = false;
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (!Reflect.setNumber(mc, 0, "missTime") && !warned) {
            warned = true;
            Util.chat("No Hit Delay: the missTime field was not found in this version.");
        }
    }
}
