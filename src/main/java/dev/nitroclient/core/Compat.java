package dev.nitroclient.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;

/**
 * The few things that are named differently in Minecraft 26.2 and 26.3. They are looked up when the game
 * runs, so one jar works on both versions.
 */
public final class Compat {
    private static final InputConstants.Type KEYBOARD = findKeyboard();
    private static final Method SWING_NEW = findSwing(3);
    private static final Method SWING_OLD = findSwing(2);
    private static final Method ATTACK_ANIMATION = findAttackAnimation();

    private Compat() {
    }

    /** The keyboard key type (called KEYBOARD in 26.3 and KEYSYM in 26.2). */
    public static InputConstants.Type keyboard() {
        return KEYBOARD;
    }

    /** Swings the arm, with the animation of the held item where the game has one. */
    public static void swing(LivingEntity entity, InteractionHand hand, ItemStack held) {
        try {
            if (SWING_NEW != null && ATTACK_ANIMATION != null) {
                SWING_NEW.invoke(entity, hand, ATTACK_ANIMATION.invoke(held), true);
            } else if (SWING_OLD != null) {
                SWING_OLD.invoke(entity, hand, true);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // A missed arm swing is only cosmetic.
        }
    }

    private static InputConstants.Type findKeyboard() {
        for (String name : new String[]{"KEYBOARD", "KEYSYM"}) {
            try {
                return InputConstants.Type.valueOf(name);
            } catch (IllegalArgumentException ignored) {
                // try the next name
            }
        }
        throw new IllegalStateException("No keyboard key type found in this Minecraft version");
    }

    private static Method findSwing(int parameters) {
        for (Method m : LivingEntity.class.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (!m.getName().equals("swing") || p.length != parameters || p[0] != InteractionHand.class
                    || p[parameters - 1] != boolean.class) {
                continue;
            }
            return m;
        }
        return null;
    }

    private static Method findAttackAnimation() {
        try {
            return ItemStack.class.getMethod("getAttackAnimation");
        } catch (NoSuchMethodException e) {
            return null;
        }
    }
}
