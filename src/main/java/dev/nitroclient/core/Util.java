package dev.nitroclient.core;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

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
            mc.player.sendSystemMessage(Component.literal("\u00a7b[NitroClient] \u00a7f" + message));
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
        Method m = Reflect.method(Minecraft.class, "startAttack");
        if (m == null) {
            return false;
        }
        try {
            m.invoke(mc);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Points the game camera at the given entity. Returns false if the method was not found. */
    public static boolean setCameraEntity(Entity entity) {
        Method m = Reflect.method(Minecraft.class, "setCameraEntity", Entity.class);
        if (m == null) {
            return false;
        }
        try {
            m.invoke(mc(), entity);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Re-reads the physical keyboard state into every key binding (undoes setDown(false) tricks). */
    public static boolean resyncKeys() {
        Method m = Reflect.method(KeyMapping.class, "setAll");
        if (m == null) {
            return false;
        }
        try {
            m.invoke(null);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Sets the "previous tick" rotation so the camera does not smooth over a rotation jump. */
    public static void setOldRotation(Entity entity, float yaw, float pitch) {
        Reflect.setNumber(entity, yaw, "yRotO");
        Reflect.setNumber(entity, pitch, "xRotO");
    }

    /** Selects a hotbar slot (0-8). */
    public static boolean selectHotbar(Minecraft mc, int slot) {
        Object inventory = mc.player.getInventory();
        Method m = Reflect.method(inventory.getClass(), "setSelectedSlot", int.class);
        try {
            if (m != null) {
                m.invoke(inventory, slot);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // fall through to the field
        }
        return Reflect.setNumber(inventory, slot, "selected");
    }

    /** Tells the server the player is on the ground (used by No Fall). */
    public static boolean sendOnGround(Minecraft mc) {
        ClientPacketListener connection = mc.getConnection();
        if (connection == null) {
            return false;
        }
        try {
            Class<?> type = Class.forName("net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$StatusOnly");
            Object packet = null;
            for (Constructor<?> c : type.getConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length == 2 && p[0] == boolean.class && p[1] == boolean.class) {
                    packet = c.newInstance(true, false);
                    break;
                }
                if (p.length == 1 && p[0] == boolean.class) {
                    packet = c.newInstance(true);
                    break;
                }
            }
            if (packet == null) {
                return false;
            }
            connection.send((Packet<?>) packet);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
