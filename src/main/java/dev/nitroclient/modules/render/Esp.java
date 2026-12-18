package dev.nitroclient.modules.render;

import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Projector;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Targets;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Draws a box (and optionally a name) around players and mobs, visible through walls. */
public class Esp extends Module {
    private final Setting range = number("Range", 64, 16, 128, 16);
    private final Setting players = toggleSetting("Players", true);
    private final Setting mobs = toggleSetting("Mobs", false);
    private final Setting names = toggleSetting("Names", true);

    private final Projector projector = new Projector();
    private final double[] point = new double[2];

    public Esp() {
        super("ESP", Category.RENDER, "Boxes around players and mobs, visible through walls.");
    }

    @Override
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
        projector.begin(mc, canvas.width(), canvas.height());
        double maxSq = range.value() * range.value();
        int drawn = 0;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (drawn >= 80) {
                break;
            }
            if (!Targets.valid(mc.player, e, false)) {
                continue;
            }
            boolean isPlayer = e instanceof Player;
            if (isPlayer ? !players.asBool() : !mobs.asBool()) {
                continue;
            }
            if (e.distanceToSqr(mc.player) > maxSq) {
                continue;
            }

            AABB box = e.getBoundingBox();
            Vec3 shift = e.getPosition(partialTick).subtract(e.position());
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            boolean ok = true;
            for (int i = 0; i < 8 && ok; i++) {
                double wx = ((i & 1) == 0 ? box.minX : box.maxX) + shift.x;
                double wy = ((i & 2) == 0 ? box.minY : box.maxY) + shift.y;
                double wz = ((i & 4) == 0 ? box.minZ : box.maxZ) + shift.z;
                if (!projector.project(wx, wy, wz, point)) {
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

            int color = isPlayer ? 0xFF55FFFF : 0xFFFFAA00;
            int x1 = (int) Math.floor(minX);
            int y1 = (int) Math.floor(minY);
            int w = Math.max(2, (int) Math.ceil(maxX) - x1);
            int h = Math.max(2, (int) Math.ceil(maxY) - y1);
            canvas.outline(x1, y1, w, h, color);

            if (names.asBool()) {
                String label = e.getName().getString() + String.format(Locale.ROOT, " %.0fm", Math.sqrt(e.distanceToSqr(mc.player)));
                canvas.text(label, x1 + w / 2 - canvas.textWidth(label) / 2, y1 - 10, color);
            }
            drawn++;
        }
    }
}
