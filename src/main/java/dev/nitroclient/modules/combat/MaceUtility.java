package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Compat;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Targets;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Mace smash helper: while you are falling with a mace and a target is in range, it hits automatically.
 * If you carry a mace in the hotbar it can switch to it for the hit and back afterwards.
 */
public class MaceUtility extends Module {
    private final Setting range = number("Range", 4.0, 2.0, 6.0, 0.5);
    private final Setting minFall = number("Min fall (blocks)", 1.5, 1.5, 10.0, 0.5);
    private final Setting switchToMace = toggleSetting("Switch to mace", true);
    private final Setting playersOnly = toggleSetting("Players only", true);
    private final Setting faceTarget = toggleSetting("Face target", true);

    private int previousSlot = -1;

    public MaceUtility() {
        super("Mace Utility", Category.COMBAT, "Auto-hits with a mace while you fall onto a target.");
    }

    @Override
    public void onDisable() {
        switchBack(Util.mc());
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (mc.gui.screen() != null || p.isSpectator() || p.isDeadOrDying()) {
            return;
        }
        if (p.onGround() || p.isInWater() || p.fallDistance < minFall.value()) {
            if (p.onGround()) {
                switchBack(mc);
            }
            return;
        }

        LivingEntity target = Targets.best(mc, 1.0F, range.value(), 360.0, playersOnly.asBool(), 0.8);
        if (target == null) {
            return;
        }

        if (p.getMainHandItem().getItem() != Items.MACE) {
            if (!switchToMace.asBool()) {
                return;
            }
            int slot = findMace(p);
            if (slot < 0) {
                return;
            }
            if (previousSlot < 0) {
                previousSlot = p.getInventory().getSelectedSlot();
            }
            Util.selectHotbar(mc, slot);
        }
        if (p.getMainHandItem().getItem() != Items.MACE || p.getAttackStrengthScale(0.0F) < 0.9F) {
            return;
        }

        if (faceTarget.asBool()) {
            Vec3 eye = p.getEyePosition(1.0F);
            Targets.lookAt(p, eye, Targets.aimPoint(target, 1.0F, 0.8), 1.0F, true);
        }
        mc.gameMode.attack(p, target);
        ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
        Compat.swing(p, InteractionHand.MAIN_HAND, held);
    }

    private void switchBack(Minecraft mc) {
        if (previousSlot >= 0 && mc != null && mc.player != null) {
            Util.selectHotbar(mc, previousSlot);
        }
        previousSlot = -1;
    }

    private static int findMace(LocalPlayer p) {
        for (int slot = 0; slot < 9; slot++) {
            if (p.getInventory().getItem(slot).getItem() == Items.MACE) {
                return slot;
            }
        }
        return -1;
    }
}
