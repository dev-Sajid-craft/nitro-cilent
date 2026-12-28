package dev.nitroclient.modules.misc;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import dev.nitroclient.modules.movement.FreeCam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.util.concurrent.ThreadLocalRandom;

/**
 * When you have not moved or looked around for a while, takes a short step forward and walks back.
 * Any input of your own restarts the countdown.
 */
public class AntiAfk extends Module {
    private final Setting interval = number("Every (seconds)", 120, 30, 600, 30);
    private final Setting distance = number("Distance (blocks)", 1.0, 0.5, 3.0, 0.5);
    private final Setting sneak = toggleSetting("Sneak (stops falls)", true);

    /** Safety limit for one direction, so a wall never keeps a key held. */
    private static final int MAX_STEP_TICKS = 60;

    private enum Phase { WAIT, FORWARD, PAUSE, BACK }

    private Phase phase = Phase.WAIT;
    private int ticks;
    private int target;
    private double startX;
    private double startZ;
    private float yaw;
    private float pitch;

    public AntiAfk() {
        super("Anti AFK", Category.MISC, "Takes a small step and returns so you are not idle.");
    }

    @Override
    public void onEnable() {
        phase = Phase.WAIT;
        ticks = 0;
        target = nextWait();
        remember(Minecraft.getInstance().player);
    }

    @Override
    public void onDisable() {
        if (phase != Phase.WAIT) {
            release(Minecraft.getInstance());
            phase = Phase.WAIT;
        }
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        boolean turned = Math.abs(p.getYRot() - yaw) > 0.5f || Math.abs(p.getXRot() - pitch) > 0.5f;
        boolean keys = mc.options.keyLeft.isDown() || mc.options.keyRight.isDown() || mc.options.keyJump.isDown()
                || (phase == Phase.WAIT && (mc.options.keyUp.isDown() || mc.options.keyDown.isDown()));
        if (turned || keys || p.isPassenger() || ModuleManager.isEnabled(FreeCam.class)) {
            // You are playing (or the body cannot walk right now): start counting again.
            if (phase != Phase.WAIT) {
                release(mc);
                phase = Phase.WAIT;
            }
            ticks = 0;
            remember(p);
            return;
        }

        ticks++;
        double moved = Math.hypot(p.getX() - startX, p.getZ() - startZ);
        switch (phase) {
            case WAIT -> {
                if (ticks >= target) {
                    startX = p.getX();
                    startZ = p.getZ();
                    next(Phase.FORWARD);
                }
            }
            case FORWARD -> {
                hold(mc, true, false);
                if (moved >= distance.value() - 0.15 || ticks >= MAX_STEP_TICKS) {
                    release(mc);
                    next(Phase.PAUSE);
                }
            }
            case PAUSE -> {
                if (ticks >= 8) {
                    next(Phase.BACK);
                }
            }
            case BACK -> {
                hold(mc, false, true);
                // How far in front of the starting point we still are, along the look direction.
                double rad = Math.toRadians(yaw);
                double ahead = (p.getX() - startX) * -Math.sin(rad) + (p.getZ() - startZ) * Math.cos(rad);
                if (ahead <= 0.15 || ticks >= MAX_STEP_TICKS) {
                    release(mc);
                    target = nextWait();
                    next(Phase.WAIT);
                }
            }
        }
    }

    private void next(Phase value) {
        phase = value;
        ticks = 0;
    }

    private void remember(LocalPlayer p) {
        if (p != null) {
            yaw = p.getYRot();
            pitch = p.getXRot();
        }
    }

    /** The chosen interval, a few seconds early or late so it does not look like a metronome. */
    private int nextWait() {
        return interval.asInt() * 20 + ThreadLocalRandom.current().nextInt(-100, 101);
    }

    private void hold(Minecraft mc, boolean forward, boolean back) {
        mc.options.keyUp.setDown(forward);
        mc.options.keyDown.setDown(back);
        if (sneak.asBool()) {
            mc.options.keyShift.setDown(true);
        }
    }

    private void release(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keyDown.setDown(false);
        if (sneak.asBool()) {
            mc.options.keyShift.setDown(false);
        }
    }
}
