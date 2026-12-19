package dev.nitroclient.modules.render;

import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Projector;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Targets;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/** Health bar above other players' heads (never your own), visible through walls. */
public class HealthBars extends Module {
    private final Setting range = number("Range", 48, 16, 128, 16);
    private final Setting showNumber = toggleSetting("Show hearts number", true);
    private final Setting mobs = toggleSetting("Mobs too", false);

    private final Projector projector = new Projector();
    private final double[] point = new double[2];

    public HealthBars() {
        super("Health Bars", Category.RENDER, "Shows other players' health above their heads.");
    }

    @Override
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
        projector.begin(mc, canvas.width(), canvas.height());
        double maxSq = range.value() * range.value();
        int drawn = 0;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (drawn >= 40) {
                break;
            }
            if (e == mc.player || !Targets.valid(mc.player, e, !mobs.asBool())) {
                continue;
            }
            if (!(e instanceof Player) && !mobs.asBool()) {
                continue;
            }
            LivingEntity living = (LivingEntity) e;
            if (living.distanceToSqr(mc.player) > maxSq) {
                continue;
            }
            var pos = living.getPosition(partialTick);
            if (!projector.project(pos.x, pos.y + living.getBbHeight() + 0.35, pos.z, point)) {
                continue;
            }
            double depth = projector.depth(pos.x, pos.y + living.getBbHeight(), pos.z);
            int w = Mth.clamp((int) (200.0 / Math.max(depth, 1.0)), 26, 64);
            int h = 4;
            int x = (int) point[0] - w / 2;
            int y = (int) point[1] - h;
            if (x + w < 0 || x > canvas.width() || y + h < 0 || y > canvas.height()) {
                continue;
            }

            float max = Math.max(1.0F, living.getMaxHealth());
            float health = Math.max(0.0F, living.getHealth());
            float fraction = Mth.clamp(health / max, 0.0F, 1.0F);
            int color = fraction > 0.6F ? 0xFF55FF55 : (fraction > 0.3F ? 0xFFFFDD33 : 0xFFFF4444);

            canvas.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xB0000000);
            canvas.fill(x, y, x + (int) (w * fraction), y + h, color);
            float absorption = living.getAbsorptionAmount();
            if (absorption > 0.0F) {
                canvas.fill(x, y - 2, x + (int) (w * Mth.clamp(absorption / max, 0.0F, 1.0F)), y - 1, 0xFFFFCC00);
            }
            if (showNumber.asBool()) {
                String text = String.format(Locale.ROOT, "%.1f", (health + absorption) / 2.0F) + " \u2764";
                canvas.text(text, x + w / 2 - canvas.textWidth(text) / 2, y - 11, 0xFFFFFFFF);
            }
            drawn++;
        }
    }
}
