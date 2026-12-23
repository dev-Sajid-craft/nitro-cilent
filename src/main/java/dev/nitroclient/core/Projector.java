package dev.nitroclient.core;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Turns world positions into GUI screen coordinates, using the real game camera (so it works with Free Cam). */
public final class Projector {
    private double ex;
    private double ey;
    private double ez;
    private double fx;
    private double fy;
    private double fz;
    private double rx;
    private double rz;
    private double ux;
    private double uy;
    private double uz;
    private double tanHalf;
    private double aspect;
    private int width;
    private int height;

    public void begin(Minecraft mc, int guiWidth, int guiHeight) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 pos = camera.position();
        ex = pos.x;
        ey = pos.y;
        ez = pos.z;
        double yaw = Math.toRadians(camera.yRot());
        double pitch = Math.toRadians(camera.xRot());
        // Minecraft: yaw 0 looks toward +Z, positive pitch looks down.
        fx = -Math.sin(yaw) * Math.cos(pitch);
        fy = -Math.sin(pitch);
        fz = Math.cos(yaw) * Math.cos(pitch);
        rx = -Math.cos(yaw);
        rz = -Math.sin(yaw);
        // up = right x forward (right has no Y part)
        ux = -(rz * fy);
        uy = rz * fx - rx * fz;
        uz = rx * fy;
        double fov = ((Number) mc.options.fov().get()).doubleValue();
        tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
        width = guiWidth;
        height = guiHeight;
        aspect = (double) guiWidth / (double) guiHeight;
    }

    /** Distance in front of the camera, or a value <= 0 when the point is behind it. */
    public double depth(double x, double y, double z) {
        return (x - ex) * fx + (y - ey) * fy + (z - ez) * fz;
    }

    /** Writes GUI x/y into out[0], out[1]. Returns false if the point is behind the camera. */
    public boolean project(double x, double y, double z, double[] out) {
        double dx = x - ex;
        double dy = y - ey;
        double dz = z - ez;
        double depth = dx * fx + dy * fy + dz * fz;
        if (depth <= 0.05) {
            return false;
        }
        double sx = dx * rx + dz * rz;
        double sy = dx * ux + dy * uy + dz * uz;
        double ndcX = sx / (depth * tanHalf * aspect);
        double ndcY = sy / (depth * tanHalf);
        out[0] = (ndcX + 1.0) * 0.5 * width;
        out[1] = (1.0 - ndcY) * 0.5 * height;
        return true;
    }
}
