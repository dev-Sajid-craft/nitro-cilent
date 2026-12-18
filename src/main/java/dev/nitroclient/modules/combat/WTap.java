package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * After you hit something while sprinting, releases the forward key for a moment so the next hit
 * starts from a fresh sprint (extra knockback).
 */
public class WTap extends Module {
    private final Setting releaseTicks = number("Release ticks", 2, 1, 4, 1);
    private final Setting sprintOnly = toggleSetting("Only while sprinting", true);

    private int remaining;
    private boolean warned;

    public WTap() {
        super("W-Tap", Category.COMBAT, "Resets your sprint after each hit.");
    }

    /** Called from the attack event in NitroClient. */
    public void onAttack(Player player) {
        Minecraft mc = Util.mc();
        if (player != mc.player || remaining > 0) {
            return;
        }
        if (sprintOnly.asBool() && !player.isSprinting()) {
            return;
        }
        if (!mc.options.keyUp.isDown()) {
            return;
        }
        remaining = releaseTicks.asInt();
        mc.options.keyUp.setDown(false);
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (remaining > 0) {
            mc.options.keyUp.setDown(false);
        }
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (remaining > 0 && --remaining == 0) {
            restore();
        }
    }

    @Override
    public void onDisable() {
        if (remaining > 0) {
            remaining = 0;
            restore();
        }
    }

    private void restore() {
        if (!Util.resyncKeys() && !warned) {
            warned = true;
            Util.chat("W-Tap: could not re-sync keys in this version; tap W again after a hit.");
        }
    }
}
