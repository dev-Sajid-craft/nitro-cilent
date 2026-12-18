package dev.nitroclient.modules.render;

import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Ore X-ray. Scans the loaded blocks around you for ores and draws a box on your screen at each
 * one, visible through walls. It reads block data only; it does not change how terrain renders.
 */
public class XRay extends Module {
    private final Setting radius = number("Radius", 24, 8, 32, 4);
    private final Setting maxMarkers = number("Max markers", 150, 20, 400, 10);
    private final Setting showDistance = toggleSetting("Show distance", true);

    private final Map<Block, Integer> colorCache = new IdentityHashMap<>();
    private final List<Marker> markers = new ArrayList<>();
    private int scanTimer;

    private record Marker(int x, int y, int z, int rgb, double distSq) {
    }

    public XRay() {
        super("X-Ray", Category.RENDER, "Highlights ores through walls.");
    }

    @Override
    public void onEnable() {
        scanTimer = 0;
        markers.clear();
    }

    @Override
    public void onDisable() {
        markers.clear();
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (--scanTimer > 0) {
            return;
        }
        scanTimer = 20;
        scan(mc);
    }

    private void scan(Minecraft mc) {
        List<Marker> found = new ArrayList<>();
        BlockPos center = mc.player.blockPosition();
        int r = radius.asInt();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = mc.level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    int rgb = colorFor(state.getBlock());
                    if (rgb != 0) {
                        found.add(new Marker(pos.getX(), pos.getY(), pos.getZ(), rgb, (double) dx * dx + dy * dy + dz * dz));
                    }
                }
            }
        }
        found.sort((a, b) -> Double.compare(a.distSq(), b.distSq()));
        int cap = maxMarkers.asInt();
        markers.clear();
        markers.addAll(found.size() > cap ? found.subList(0, cap) : found);
    }

    private int colorFor(Block block) {
        return colorCache.computeIfAbsent(block, b -> {
            String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
            if (path.contains("diamond_ore")) return 0x33E6FF;
            if (path.contains("emerald_ore")) return 0x22DD55;
            if (path.contains("gold_ore")) return 0xFFD633;
            if (path.contains("iron_ore")) return 0xD8AF93;
            if (path.contains("coal_ore")) return 0x555555;
            if (path.contains("redstone_ore")) return 0xFF2222;
            if (path.contains("lapis_ore")) return 0x2255FF;
            if (path.contains("copper_ore")) return 0xE07A3A;
            if (path.contains("quartz_ore")) return 0xEEEEEE;
            if (path.equals("ancient_debris")) return 0xA0522D;
            return 0;
        });
    }

    @Override
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
        Entity camera = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        Vec3 eye = camera.getEyePosition(partialTick);
        double yaw = Math.toRadians(camera.getViewYRot(partialTick));
        double pitch = Math.toRadians(camera.getViewXRot(partialTick));

        // Camera basis. Minecraft: yaw 0 looks toward +Z, positive pitch looks down.
        Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);

        int w = canvas.width();
        int h = canvas.height();
        double fov = ((Number) mc.options.fov().get()).doubleValue();
        double tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
        double aspect = (double) w / (double) h;

        int labels = 0;
        for (Marker m : markers) {
            double[] c = project(m.x() + 0.5, m.y() + 0.5, m.z() + 0.5, eye, forward, right, up, tanHalf, aspect, w, h);
            if (c == null) {
                continue;
            }
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            boolean ok = true;
            for (int i = 0; i < 8; i++) {
                double[] p = project(m.x() + (i & 1), m.y() + ((i >> 1) & 1), m.z() + ((i >> 2) & 1),
                        eye, forward, right, up, tanHalf, aspect, w, h);
                if (p == null) {
                    ok = false;
                    break;
                }
                minX = Math.min(minX, p[0]);
                minY = Math.min(minY, p[1]);
                maxX = Math.max(maxX, p[0]);
                maxY = Math.max(maxY, p[1]);
            }
            if (!ok) {
                minX = c[0] - 4;
                maxX = c[0] + 4;
                minY = c[1] - 4;
                maxY = c[1] + 4;
            }
            if (maxX < 0 || minX > w || maxY < 0 || minY > h) {
                continue;
            }
            int x1 = (int) Math.floor(minX);
            int y1 = (int) Math.floor(minY);
            int x2 = Math.max(x1 + 3, (int) Math.ceil(maxX));
            int y2 = Math.max(y1 + 3, (int) Math.ceil(maxY));
            canvas.fill(x1, y1, x2, y2, 0x33000000 | m.rgb());
            canvas.outline(x1, y1, x2 - x1, y2 - y1, 0xFF000000 | m.rgb());

            if (showDistance.asBool() && labels < 25) {
                labels++;
                String text = String.format(Locale.ROOT, "%.0fm", Math.sqrt(m.distSq()));
                canvas.text(text, x1, y1 - 10, 0xFF000000 | m.rgb());
            }
        }
    }

    /** Projects a world point to GUI coordinates, or null if it is behind the camera. */
    private static double[] project(double px, double py, double pz, Vec3 eye, Vec3 forward, Vec3 right, Vec3 up,
                                    double tanHalf, double aspect, int w, int h) {
        double dx = px - eye.x;
        double dy = py - eye.y;
        double dz = pz - eye.z;
        double depth = dx * forward.x + dy * forward.y + dz * forward.z;
        if (depth <= 0.05) {
            return null;
        }
        double sx = dx * right.x + dy * right.y + dz * right.z;
        double sy = dx * up.x + dy * up.y + dz * up.z;
        double ndcX = sx / (depth * tanHalf * aspect);
        double ndcY = sy / (depth * tanHalf);
        return new double[]{(ndcX + 1.0) * 0.5 * w, (1.0 - ndcY) * 0.5 * h};
    }
}
