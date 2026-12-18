package dev.nitroclient.modules.movement;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Detaches the camera from your body. Your player stays where it is (no movement or rotation
 * input reaches it) while the camera flies around.
 */
public class FreeCam extends Module {
    private final Setting speed = number("Speed", 1.0, 0.1, 5.0, 0.1);

    private RemotePlayer camera;
    private float savedYaw;
    private float savedPitch;

    public FreeCam() {
        super("Free Cam", Category.MOVEMENT, "Fly the camera around while your body stays put.");
    }

    @Override
    public void onEnable() {
        Minecraft mc = Util.mc();
        if (!Util.inGame(mc)) {
            setEnabled(false);
            return;
        }
        Player p = mc.player;
        camera = new RemotePlayer(mc.level, p.getGameProfile());
        camera.setPos(p.getX(), p.getY(), p.getZ());
        camera.setYRot(p.getYRot());
        camera.setXRot(p.getXRot());
        camera.setOldPosAndRot();
        savedYaw = p.getYRot();
        savedPitch = p.getXRot();
        if (!Util.setCameraEntity(camera)) {
            Util.chat("Free Cam could not find Minecraft#setCameraEntity in this version.");
            camera = null;
            setEnabled(false);
        }
    }

    @Override
    public void onDisable() {
        Minecraft mc = Util.mc();
        if (camera != null && mc.player != null) {
            Util.setCameraEntity(mc.player);
            Util.resyncKeys();
        }
        camera = null;
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (camera == null) {
            return;
        }
        if (camera.level() != mc.level) {
            setEnabled(false);
            return;
        }

        // Read what the keyboard is really doing, then stop the player from seeing it.
        Util.resyncKeys();
        boolean fwd = mc.options.keyUp.isDown();
        boolean back = mc.options.keyDown.isDown();
        boolean left = mc.options.keyLeft.isDown();
        boolean right = mc.options.keyRight.isDown();
        boolean up = mc.options.keyJump.isDown();
        boolean down = mc.options.keyShift.isDown();

        mc.options.keyUp.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keyShift.setDown(false);
        mc.options.keySprint.setDown(false);
        while (mc.options.keyAttack.consumeClick()) {
            // swallow clicks so the real player does not attack
        }
        while (mc.options.keyUse.consumeClick()) {
            // swallow clicks so the real player does not place or use items
        }

        double forward = (fwd ? 1 : 0) - (back ? 1 : 0);
        double strafe = (right ? 1 : 0) - (left ? 1 : 0);
        double vertical = (up ? 1 : 0) - (down ? 1 : 0);

        Vec3 look = camera.getLookAngle();
        double yaw = Math.toRadians(camera.getYRot());
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);

        Vec3 move = new Vec3(
                look.x * forward + rx * strafe,
                look.y * forward + vertical,
                look.z * forward + rz * strafe);
        double len = move.length();
        if (len > 1.0) {
            move = move.scale(1.0 / len);
        }
        double blocksPerTick = speed.value() * 0.5;

        camera.setOldPosAndRot();
        camera.setPos(camera.getX() + move.x * blocksPerTick,
                camera.getY() + move.y * blocksPerTick,
                camera.getZ() + move.z * blocksPerTick);
    }

    /** Runs every frame so looking around feels instant instead of updating 20 times a second. */
    @Override
    public void onFrame(Minecraft mc, float partialTick) {
        if (camera == null || mc.player == null) {
            return;
        }
        Player p = mc.player;
        float dYaw = p.getYRot() - savedYaw;
        float dPitch = p.getXRot() - savedPitch;
        if (dYaw == 0 && dPitch == 0) {
            return;
        }
        float yaw = camera.getYRot() + dYaw;
        float pitch = Mth.clamp(camera.getXRot() + dPitch, -90.0F, 90.0F);
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        Util.setOldRotation(camera, yaw, pitch);

        p.setYRot(savedYaw);
        p.setXRot(savedPitch);
        Util.setOldRotation(p, savedYaw, savedPitch);
    }
}
