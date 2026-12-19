package dev.nitroclient.modules.render;

import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Projector;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Ore X-ray, built to be light on the game:
 * - It scans 16x16x16 sections, a few per tick, and skips any section whose block palette has no ore at all.
 * - Results are cached, so the per-frame work is only drawing the nearest few boxes.
 * It only reads block data the game already loaded and draws on your screen; it sends nothing to the server.
 */
public class XRay extends Module {
    private final Setting radius = number("Radius", 24, 8, 48, 8);
    private final Setting maxMarkers = number("Max markers", 100, 20, 300, 10);
    private final Setting scanSpeed = number("Scan speed", 4, 1, 16, 1);
    private final Setting showCoal = toggleSetting("Coal", true);
    private final Setting showIron = toggleSetting("Iron", true);
    private final Setting showCopper = toggleSetting("Copper", false);
    private final Setting showDistance = toggleSetting("Show distance", true);

    private static final int[] EMPTY = new int[0];

    private final Map<Block, Integer> colors = new IdentityHashMap<>();
    private final Map<Block, Integer> kinds = new IdentityHashMap<>();
    private final Map<Long, int[]> results = new HashMap<>();
    private final ArrayDeque<long[]> queue = new ArrayDeque<>();
    private final List<Marker> visible = new ArrayList<>();
    private final Projector projector = new Projector();
    private final double[] point = new double[2];

    private int cooldown;
    private int refreshTimer;
    private int lastMask;

    private record Marker(int x, int y, int z, int rgb, double distSq) {
    }

    public XRay() {
        super("X-Ray", Category.RENDER, "Highlights ores through walls (light on performance).");
    }

    @Override
    public void onEnable() {
        results.clear();
        queue.clear();
        visible.clear();
        cooldown = 0;
        refreshTimer = 0;
        lastMask = mask();
    }

    @Override
    public void onDisable() {
        results.clear();
        queue.clear();
        visible.clear();
    }

    // ---- scanning (a small amount of work per tick) -------------------------------------------

    @Override
    public void onEndTick(Minecraft mc) {
        if (mask() != lastMask) {
            lastMask = mask();
            results.clear();
            queue.clear();
        }

        if (queue.isEmpty()) {
            if (--cooldown <= 0) {
                rebuildQueue(mc);
                cooldown = 15;
            }
        } else {
            for (int n = 0; n < scanSpeed.asInt() && !queue.isEmpty(); n++) {
                scanOne(mc, queue.poll());
            }
            if (queue.isEmpty()) {
                refreshVisible(mc);
            }
        }
        if (++refreshTimer >= 40) {
            refreshTimer = 0;
            refreshVisible(mc);
        }
    }

    private void rebuildQueue(Minecraft mc) {
        LocalPlayer p = mc.player;
        int r = radius.asInt();
        int pcx = p.blockPosition().getX() >> 4;
        int pcz = p.blockPosition().getZ() >> 4;
        double py = p.getY();
        int rc = (r + 15) / 16;

        List<long[]> found = new ArrayList<>();
        Set<Long> keep = new HashSet<>();
        for (int cx = pcx - rc; cx <= pcx + rc; cx++) {
            for (int cz = pcz - rc; cz <= pcz + rc; cz++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                int minY = chunk.getMinY();
                int count = chunk.getSections().length;
                for (int i = 0; i < count; i++) {
                    int baseY = minY + i * 16;
                    if (baseY + 16 < py - r || baseY > py + r) {
                        continue;
                    }
                    double dx = (cx * 16 + 8) - p.getX();
                    double dy = (baseY + 8) - py;
                    double dz = (cz * 16 + 8) - p.getZ();
                    found.add(new long[]{(long) (dx * dx + dy * dy + dz * dz), cx, cz, i});
                    keep.add(key(cx, cz, i));
                }
            }
        }
        found.sort((a, b) -> Long.compare(a[0], b[0]));
        for (long[] f : found) {
            queue.add(new long[]{f[1], f[2], f[3]});
        }
        results.keySet().retainAll(keep);
    }

    private void scanOne(Minecraft mc, long[] entry) {
        int cx = (int) entry[0];
        int cz = (int) entry[1];
        int i = (int) entry[2];
        long key = key(cx, cz, i);
        LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
        if (chunk == null) {
            results.remove(key);
            return;
        }
        LevelChunkSection[] sections = chunk.getSections();
        if (i >= sections.length) {
            return;
        }
        int[] found = scanSection(sections[i], cx * 16, chunk.getMinY() + i * 16, cz * 16);
        if (found.length == 0) {
            results.remove(key);
        } else {
            results.put(key, found);
        }
    }

    private int[] scanSection(LevelChunkSection section, int baseX, int baseY, int baseZ) {
        // Fast exit: the section's palette is checked, not every block.
        if (section.hasOnlyAir() || !section.maybeHas(this::isOre)) {
            return EMPTY;
        }
        int[] buffer = new int[256];
        int n = 0;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int rgb = colorOf(section.getBlockState(x, y, z).getBlock());
                    if (rgb == 0) {
                        continue;
                    }
                    if (n + 4 > buffer.length) {
                        buffer = Arrays.copyOf(buffer, buffer.length * 2);
                    }
                    buffer[n++] = baseX + x;
                    buffer[n++] = baseY + y;
                    buffer[n++] = baseZ + z;
                    buffer[n++] = rgb;
                }
            }
        }
        return Arrays.copyOf(buffer, n);
    }

    private boolean isOre(BlockState state) {
        return colorOf(state.getBlock()) != 0;
    }

    private void refreshVisible(Minecraft mc) {
        LocalPlayer p = mc.player;
        double limit = radius.value() * 1.2;
        double limitSq = limit * limit;
        List<Marker> all = new ArrayList<>();
        for (int[] data : results.values()) {
            for (int i = 0; i + 3 < data.length; i += 4) {
                double dx = data[i] + 0.5 - p.getX();
                double dy = data[i + 1] + 0.5 - p.getY();
                double dz = data[i + 2] + 0.5 - p.getZ();
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 <= limitSq) {
                    all.add(new Marker(data[i], data[i + 1], data[i + 2], data[i + 3], d2));
                }
            }
        }
        all.sort((a, b) -> Double.compare(a.distSq(), b.distSq()));
        visible.clear();
        int cap = Math.min(maxMarkers.asInt(), all.size());
        visible.addAll(all.subList(0, cap));
    }

    private static long key(int cx, int cz, int section) {
        return ((long) cx & 0x3FFFFFFL) << 38 | ((long) cz & 0x3FFFFFFL) << 12 | (section & 0xFFFL);
    }

    private int colorOf(Block block) {
        int rgb = colors.computeIfAbsent(block, XRay::rawColor);
        if (rgb == 0) {
            return 0;
        }
        int kind = kinds.computeIfAbsent(block, XRay::kindOf);
        if ((kind == 1 && !showCoal.asBool()) || (kind == 2 && !showIron.asBool()) || (kind == 3 && !showCopper.asBool())) {
            return 0;
        }
        return rgb;
    }

    /** Which of the three common ores the user can switch off: 1 coal, 2 iron, 3 copper, 0 anything else. */
    private static int kindOf(Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (path.contains("coal_ore")) {
            return 1;
        }
        if (path.contains("iron_ore")) {
            return 2;
        }
        if (path.contains("copper_ore")) {
            return 3;
        }
        return 0;
    }

    private int mask() {
        return (showCoal.asBool() ? 1 : 0) | (showIron.asBool() ? 2 : 0) | (showCopper.asBool() ? 4 : 0);
    }

    private static int rawColor(Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (path.contains("diamond_ore")) return 0x33E6FF;
        if (path.contains("emerald_ore")) return 0x22DD55;
        if (path.contains("gold_ore")) return 0xFFD633;
        if (path.contains("iron_ore")) return 0xD8AF93;
        if (path.contains("coal_ore")) return 0x777777;
        if (path.contains("redstone_ore")) return 0xFF2222;
        if (path.contains("lapis_ore")) return 0x2255FF;
        if (path.contains("copper_ore")) return 0xE07A3A;
        if (path.contains("quartz_ore")) return 0xEEEEEE;
        if (path.equals("ancient_debris")) return 0xA0522D;
        return 0;
    }

    // ---- drawing (cheap: a few boxes per frame) -----------------------------------------------

    @Override
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
        if (visible.isEmpty()) {
            return;
        }
        int w = canvas.width();
        int h = canvas.height();
        projector.begin(mc, w, h);

        int labels = 0;
        for (Marker m : visible) {
            double cx = m.x() + 0.5;
            double cy = m.y() + 0.5;
            double cz = m.z() + 0.5;
            if (!projector.project(cx, cy, cz, point)) {
                continue;
            }
            double centerX = point[0];
            double centerY = point[1];
            if (centerX < -50 || centerX > w + 50 || centerY < -50 || centerY > h + 50) {
                continue;
            }

            int x1 = (int) centerX - 3;
            int y1 = (int) centerY - 3;
            int x2 = (int) centerX + 3;
            int y2 = (int) centerY + 3;
            if (projector.depth(cx, cy, cz) < 24.0) {
                double minX = Double.MAX_VALUE;
                double minY = Double.MAX_VALUE;
                double maxX = -Double.MAX_VALUE;
                double maxY = -Double.MAX_VALUE;
                boolean ok = true;
                for (int i = 0; i < 8; i++) {
                    if (!projector.project(m.x() + (i & 1), m.y() + ((i >> 1) & 1), m.z() + ((i >> 2) & 1), point)) {
                        ok = false;
                        break;
                    }
                    minX = Math.min(minX, point[0]);
                    maxX = Math.max(maxX, point[0]);
                    minY = Math.min(minY, point[1]);
                    maxY = Math.max(maxY, point[1]);
                }
                if (ok) {
                    x1 = (int) Math.floor(minX);
                    y1 = (int) Math.floor(minY);
                    x2 = Math.max(x1 + 3, (int) Math.ceil(maxX));
                    y2 = Math.max(y1 + 3, (int) Math.ceil(maxY));
                }
            }
            canvas.fill(x1, y1, x2, y2, 0x30000000 | m.rgb());
            canvas.outline(x1, y1, x2 - x1, y2 - y1, 0xFF000000 | m.rgb());

            if (showDistance.asBool() && labels < 12) {
                labels++;
                canvas.text(String.format(Locale.ROOT, "%.0fm", Math.sqrt(m.distSq())), x1, y1 - 10, 0xFF000000 | m.rgb());
            }
        }
    }
}
