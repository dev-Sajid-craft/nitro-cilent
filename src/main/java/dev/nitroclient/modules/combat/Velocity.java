package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Knockback control. When the server pushes you after a hit, the push is scaled by these percentages
 * (0 = no knockback, 100 = normal). It also has a chance setting so you can practise against partial
 * knockback. The hook that calls apply() is ClientPacketListenerMixin.
 * It only changes what your own game does, so servers with anti-cheat may still move you back.
 */
public class Velocity extends Module {
    private final Setting horizontal = number("Horizontal %", 0, 0, 100, 5);
    private final Setting vertical = number("Vertical %", 100, 0, 100, 5);
    private final Setting chance = number("Chance %", 100, 0, 100, 5);

    private int lastHurtTime;
    private int hurtWindow;

    public Velocity() {
        super("Velocity", Category.COMBAT, "Reduces the knockback you take (horizontal and vertical).");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        // The hit event and the push can arrive in different ticks, so keep a short window after a new hit.
        if (p.hurtTime > 0 && lastHurtTime == 0) {
            hurtWindow = 4;
        } else if (hurtWindow > 0) {
            hurtWindow--;
        }
        lastHurtTime = p.hurtTime;
    }

    public void apply(LocalPlayer player) {
        if (player.hurtTime <= 0 && hurtWindow <= 0) {
            return;
        }
        if (chance.value() < 100.0 && player.getRandom().nextDouble() * 100.0 >= chance.value()) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double h = horizontal.value() / 100.0;
        double v = vertical.value() / 100.0;
        player.setDeltaMovement(motion.x * h, motion.y * v, motion.z * h);
    }
}
