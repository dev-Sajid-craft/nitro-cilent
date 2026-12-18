package dev.nitroclient.modules.movement;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;

/** Holds the sprint key for you while you walk forward. */
public class AutoSprint extends Module {

    public AutoSprint() {
        super("Auto Sprint", Category.MOVEMENT, "Sprints automatically when you walk forward.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (ModuleManager.isEnabled(FreeCam.class)) {
            return;
        }
        if (mc.options.keyUp.isDown() && !mc.player.isShiftKeyDown()) {
            mc.options.keySprint.setDown(true);
        }
    }

    @Override
    public void onDisable() {
        Util.resyncKeys();
    }
}
