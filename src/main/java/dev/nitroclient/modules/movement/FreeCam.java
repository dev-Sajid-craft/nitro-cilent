package dev.nitroclient.modules.movement;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Detaches the camera from your body. Your player stays exactly where it is (no movement, looking or
 * attacking input reaches it) while the camera flies around. The camera itself is controlled by
 * CameraMixin, and mouse looking by EntityMixin.
 */
public class FreeCam extends Module {
    private final Setting speed = number("Speed", 1.0, 0.1, 5.0, 0.1);
    private final Setting fastWithSprint = toggleSetting("Sprint = 3x speed", true);
    private final Setting limitToChunks = toggleSetting("Stay inside loaded chunks", true);
    private final Setting maxDistance = number("Max distance", 160, 16, 256, 16);

    private boolean hasCamera;
    private double x;
    private double y;
    private double z;
    private double prevX;
    private double prevY;
    private double prevZ;
    private float yaw;
    private float pitch;

    public FreeCam() {
        super("Free Cam", Category.MOVEMENT, "Fly the camera around while your body stays put.");
    }

    public boolean hasCamera() {
        return hasCamera;
    }

    public double x(float partial) {
        return Mth.lerp(partial, prevX, x);
    }

    public double y(float partial) {
        return Mth.lerp(partial, prevY, y);
    }

    public double z(float partial) {
        return Mth.lerp(partial, prevZ, z);
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    /** Mouse movement, forwarded by EntityMixin while Free Cam is on. */
    public void turn(double yRotDelta, double xRotDelta) {
        yaw += (float) yRotDelta * 0.15F;
        pitch = Mth.clamp(pitch + (float) xRotDelta * 0.15F, -90.0F, 90.0F);
    }

    @Override
    public void onEnable() {
        Minecraft mc = Util.mc();
        if (!Util.inGame(mc)) {
            setEnabled(false);
            return;
        }
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 pos = camera.position();
        x = prevX = pos.x;
        y = prevY = pos.y;
        z = prevZ = pos.z;
        yaw = camera.yRot();
        pitch = camera.xRot();
        hasCamera = true;
        if (limitToChunks.asBool()) {
            Util.chat("Free Cam range: " + (int) limit(mc) + " blocks (your render distance; the server only sends chunks near your body)");
        }
    }

    /**
     * Chunks are only loaded around your real player, so a camera that flies further than the render
     * distance would look at empty space. This is how far the camera may go from the player.
     */
    private double limit(Minecraft mc) {
        double limit = maxDistance.value();
        if (limitToChunks.asBool()) {
            int chunks = ((Number) mc.options.renderDistance().get()).intValue();
            limit = Math.min(limit, Math.max(8.0, (chunks - 1) * 16.0));
        }
        return limit;
    }

    @Override
    public void onDisable() {
        hasCamera = false;
        Util.resyncKeys();
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (!hasCamera) {
            return;
        }

        boolean fwd = false;
        boolean back = false;
        boolean left = false;
        boolean right = false;
        boolean up = false;
        boolean down = false;
        boolean sprint = false;
        if (mc.gui.screen() == null) {
            // Read what the keyboard is really doing, then hide it from the player below.
            Util.resyncKeys();
            fwd = mc.options.keyUp.isDown();
            back = mc.options.keyDown.isDown();
            left = mc.options.keyLeft.isDown();
            right = mc.options.keyRight.isDown();
            up = mc.options.keyJump.isDown();
            down = mc.options.keyShift.isDown();
            sprint = mc.options.keySprint.isDown();
        }

        mc.options.keyUp.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keyShift.setDown(false);
        mc.options.keySprint.setDown(false);
        mc.options.keyAttack.setDown(false);
        mc.options.keyUse.setDown(false);
        while (mc.options.keyAttack.consumeClick()) {
            // swallow clicks so the real player does not attack
        }
        while (mc.options.keyUse.consumeClick()) {
            // swallow clicks so the real player does not place blocks or use items
        }

        double forward = (fwd ? 1 : 0) - (back ? 1 : 0);
        double strafe = (right ? 1 : 0) - (left ? 1 : 0);
        double vertical = (up ? 1 : 0) - (down ? 1 : 0);

        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double lookX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * Math.cos(pitchRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double mx = lookX * forward + rightX * strafe;
        double my = lookY * forward + vertical;
        double mz = lookZ * forward + rightZ * strafe;
        double len = Math.sqrt(mx * mx + my * my + mz * mz);
        if (len > 1.0) {
            mx /= len;
            my /= len;
            mz /= len;
        }
        double step = speed.value() * 0.5 * (sprint && fastWithSprint.asBool() ? 3.0 : 1.0);

        prevX = x;
        prevY = y;
        prevZ = z;
        x += mx * step;
        y += my * step;
        z += mz * step;

        // Keep the camera inside the area where chunks are actually loaded.
        double limit = limit(mc);
        double dx = x - mc.player.getX();
        double dz = z - mc.player.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat > limit) {
            x = mc.player.getX() + dx / flat * limit;
            z = mc.player.getZ() + dz / flat * limit;
        }
        y = Mth.clamp(y, mc.player.getY() - 256.0, mc.player.getY() + 256.0);
    }
}
