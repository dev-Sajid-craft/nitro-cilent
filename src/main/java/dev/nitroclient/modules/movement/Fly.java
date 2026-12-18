package dev.nitroclient.modules.movement;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Lets you fly in any game mode: WASD to move, Space to go up, Shift to go down, and you hover when no key is held.
 * Singleplayer and servers that allow flight accept this; most public servers kick for it.
 */
public class Fly extends Module {
    private final Setting speed = number("Speed", 0.6, 0.1, 3.0, 0.1);
    private final Setting verticalSpeed = number("Vertical speed", 0.5, 0.1, 3.0, 0.1);

    public Fly() {
        super("Fly", Category.MOVEMENT, "Fly with WASD, Space (up) and Shift (down).");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p.isSpectator() || p.isFallFlying() || p.getAbilities().flying || ModuleManager.isEnabled(FreeCam.class)) {
            return;
        }

        Vec3 dir = Util.moveDirection(mc);
        double vx = dir == null ? 0 : dir.x * speed.value();
        double vz = dir == null ? 0 : dir.z * speed.value();
        double vy = 0;
        if (mc.options.keyJump.isDown()) {
            vy += verticalSpeed.value();
        }
        if (mc.options.keyShift.isDown()) {
            vy -= verticalSpeed.value();
        }
        p.setDeltaMovement(vx, vy, vz);
        p.fallDistance = 0.0;
    }
}
