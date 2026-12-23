package dev.nitroclient.core;

import dev.nitroclient.mixin.MinecraftAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Small helpers shared by the modules. */
public final class Util {
    private static final Logger LOGGER = LoggerFactory.getLogger("NitroClient");

    private Util() {
    }

    public static Minecraft mc() {
        return Minecraft.getInstance();
    }

    public static boolean inGame(Minecraft mc) {
        return mc.player != null && mc.level != null;
    }

    public static void log(String message, Throwable t) {
        LOGGER.warn(message, t);
    }

    public static void log(String message) {
        LOGGER.info(message);
    }

    /** Prints a client-side chat line. Only the local player sees it. */
    public static void chat(String message) {
        Minecraft mc = mc();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("\u00a7b[NitroClient] \u00a7f" + message), false);
        }
    }

    /**
     * Direction (unit vector, y = 0) the movement keys are pointing in, relative to where the
     * player looks. Returns null when no movement key is held.
     */
    public static Vec3 moveDirection(Minecraft mc) {
        double forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        double strafe = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0);
        if (forward == 0 && strafe == 0) {
            return null;
        }
        double yaw = Math.toRadians(mc.player.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double x = fx * forward + rx * strafe;
        double z = fz * forward + rz * strafe;
        double len = Math.sqrt(x * x + z * z);
        return new Vec3(x / len, 0, z / len);
    }

    /** Presses the attack button the same way a real click does (respects vanilla checks). */
    public static boolean leftClick(Minecraft mc) {
        ((MinecraftAccessor) mc).nitroclient$startAttack();
        return true;
    }

    /** Points the game camera at the given entity. */
    public static boolean setCameraEntity(Entity entity) {
        mc().setCameraEntity(entity);
        return true;
    }

    /** Re-reads the physical keyboard state into every key binding (undoes setDown(false) tricks). */
    public static boolean resyncKeys() {
        KeyMapping.setAll();
        return true;
    }

    /** Sets the "previous tick" rotation so the camera does not smooth over a rotation jump. */
    public static void setOldRotation(Entity entity, float yaw, float pitch) {
        entity.yRotO = yaw;
        entity.xRotO = pitch;
    }

    /** Selects a hotbar slot (0-8). */
    public static boolean selectHotbar(Minecraft mc, int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        return true;
    }

    /** Tells the server the player is on the ground (used by No Fall). */
    public static boolean sendOnGround(Minecraft mc) {
        ClientPacketListener connection = mc.getConnection();
        if (connection == null) {
            return false;
        }
        connection.send(new ServerboundMovePlayerPacket.StatusOnly(true, false));
        return true;
    }
}
