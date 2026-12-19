package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Knockback control. When the server pushes you after a hit, the push is scaled by these percentages
 * (0 = no knockback, 100 = normal). The hook that calls apply() is ClientPacketListenerMixin.
 * For offline practice: it only changes what your own game does, so servers may still move you.
 */
public class Velocity extends Module {
    private final Setting horizontal = number("Horizontal %", 0, 0, 100, 5);
    private final Setting vertical = number("Vertical %", 100, 0, 100, 5);

    public Velocity() {
        super("Velocity", Category.COMBAT, "Reduces the knockback you take (offline practice).");
    }

    public void apply(LocalPlayer player) {
        if (player.hurtTime <= 0) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double h = horizontal.value() / 100.0;
        double v = vertical.value() / 100.0;
        player.setDeltaMovement(motion.x * h, motion.y * v, motion.z * h);
    }
}
