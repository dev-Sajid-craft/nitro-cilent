package dev.nitroclient.modules.render;

import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Projector;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Outlines chests, barrels, ender chests and shulker boxes through walls. Reads only what the game already loaded. */
public class StorageEsp extends Module {
    private final Setting range = number("Range", 48, 16, 128, 16);
    private final Setting chests = toggleSetting("Chests", true);
    private final Setting barrels = toggleSetting("Barrels", true);
    private final Setting enderChests = toggleSetting("Ender chests", true);
    private final Setting shulkers = toggleSetting("Shulker boxes", true);
    private final Setting showDistance = toggleSetting("Show distance", false);

    private final List<Marker> markers = new ArrayList<>();
    private final Projector projector = new Projector();
    private final double[] point = new double[2];
    private int timer;

    private record Marker(int x, int y, int z, int rgb, double distSq) {
    }

    public StorageEsp() {
        super("Storage ESP", Category.RENDER, "Outlines chests, barrels and shulker boxes through walls.");
    }

    @Override
    public void onEnable() {
        markers.clear();
        timer = 0;
    }

    @Override
    public void onDisable() {
        markers.clear();
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (timer-- > 0) {
            return;
        }
        timer = 20;
        LocalPlayer p = mc.player;
        markers.clear();
        int radius = (int) range.value() / 16 + 1;
        int pcx = p.blockPosition().getX() >> 4;
        int pcz = p.blockPosition().getZ() >> 4;
        double maxSq = range.value() * range.value();

        for (int cx = pcx - radius; cx <= pcx + radius; cx++) {
            for (int cz = pcz - radius; cz <= pcz + radius; cz++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    int rgb = colorOf(be);
                    if (rgb == 0) {
                        continue;
                    }
                    BlockPos pos = be.getBlockPos();
                    double dx = pos.getX() + 0.5 - p.getX();
                    double dy = pos.getY() + 0.5 - p.getY();
                    double dz = pos.getZ() + 0.5 - p.getZ();
                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq <= maxSq) {
                        markers.add(new Marker(pos.getX(), pos.getY(), pos.getZ(), rgb, distSq));
                    }
                }
            }
        }
        markers.sort((a, b) -> Double.compare(a.distSq(), b.distSq()));
        while (markers.size() > 150) {
            markers.remove(markers.size() - 1);
        }
    }

    private int colorOf(BlockEntity be) {
        if (be instanceof EnderChestBlockEntity) {
            return enderChests.asBool() ? 0xB04CFF : 0;
        }
        if (be instanceof ChestBlockEntity) {
            return chests.asBool() ? 0xFFAA33 : 0;
        }
        if (be instanceof BarrelBlockEntity) {
            return barrels.asBool() ? 0xC08050 : 0;
        }
        if (be instanceof ShulkerBoxBlockEntity) {
            return shulkers.asBool() ? 0xFF66CC : 0;
        }
        return 0;
    }

    @Override
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
        if (markers.isEmpty()) {
            return;
        }
        projector.begin(mc, canvas.width(), canvas.height());
        for (Marker m : markers) {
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
            if (!ok || maxX < 0 || minX > canvas.width() || maxY < 0 || minY > canvas.height()) {
                continue;
            }
            int x1 = (int) Math.floor(minX);
            int y1 = (int) Math.floor(minY);
            int w = Math.max(3, (int) Math.ceil(maxX) - x1);
            int h = Math.max(3, (int) Math.ceil(maxY) - y1);
            canvas.fill(x1, y1, x1 + w, y1 + h, 0x28000000 | m.rgb());
            canvas.outline(x1, y1, w, h, 0xFF000000 | m.rgb());
            if (showDistance.asBool()) {
                canvas.text(String.format(Locale.ROOT, "%.0fm", Math.sqrt(m.distSq())), x1, y1 - 10, 0xFF000000 | m.rgb());
            }
        }
    }
}
