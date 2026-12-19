package dev.nitroclient.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The few things that are named differently in Minecraft 26.2 (this copy is used for 26.2 builds). */
public final class Compat {
    private Compat() {
    }

    public static InputConstants.Type keyboard() {
        return InputConstants.Type.KEYSYM;
    }

    /** Swings the arm. */
    public static void swing(LivingEntity entity, InteractionHand hand, ItemStack held) {
        entity.swing(hand, true);
    }
}
