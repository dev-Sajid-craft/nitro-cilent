package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Makes hits count as critical hits while you stand on the ground, by telling the server about a tiny
 * hop just before the hit. For offline practice: servers with anti-cheat reject this movement.
 */
public class Criticals extends Module {
    private final Setting hop = number("Hop height", 0.0625, 0.03, 0.2, 0.01);
    private final Setting needsTarget = toggleSetting("Living targets only", true);

    public Criticals() {
        super("Criticals", Category.COMBAT, "Your hits count as critical hits (offline practice).");
    }

    /** Called from the attack event in NitroClient, before the hit is sent. */
    public void onAttack(Player player, Entity target) {
        Minecraft mc = Util.mc();
        if (player != mc.player || (needsTarget.asBool() && !(target instanceof LivingEntity))) {
            return;
        }
        if (!player.onGround() || player.isInWater() || player.onClimbable() || player.isPassenger()) {
            return;
        }
        ClientPacketListener connection = mc.getConnection();
        if (connection == null) {
            return;
        }
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        connection.send(new ServerboundMovePlayerPacket.Pos(x, y + hop.value(), z, false, false));
        connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, false, false));
    }
}
