package dev.nitroclient.modules.combat;

import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Axe hits can disable a raised shield. When the target you are fighting (the one under your crosshair,
 * or Kill Aura's target) is blocking, this swaps to an axe from your hotbar, and swaps back afterwards.
 */
public class ShieldBreaker extends Module {
    private final Setting switchBack = toggleSetting("Switch back", true);
    private final Setting backDelay = number("Switch back delay (ticks)", 6, 1, 20, 1);

    private int previousSlot = -1;
    private int idleTicks;

    public ShieldBreaker() {
        super("Shield Breaker", Category.COMBAT, "Swaps to an axe when your target is blocking with a shield.");
    }

    @Override
    public void onEnable() {
        previousSlot = -1;
        idleTicks = 0;
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            restore(mc.player);
        }
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        Inventory inv = p.getInventory();

        Entity target = currentTarget(mc);
        boolean blocking = target instanceof LivingEntity living && living.isBlocking();

        if (blocking) {
            idleTicks = 0;
            if (!isAxe(p.getMainHandItem())) {
                int axe = findAxeSlot(inv);
                if (axe >= 0) {
                    if (previousSlot < 0) {
                        previousSlot = inv.getSelectedSlot();
                    }
                    inv.setSelectedSlot(axe);
                }
            }
        } else if (previousSlot >= 0) {
            idleTicks++;
            if (switchBack.asBool() && idleTicks >= backDelay.asInt()) {
                restore(p);
            }
        }
    }

    private void restore(LocalPlayer p) {
        if (previousSlot >= 0 && previousSlot < 9) {
            p.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
        idleTicks = 0;
    }

    private static Entity currentTarget(Minecraft mc) {
        KillAura aura = ModuleManager.get(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.target() != null) {
            return aura.target();
        }
        if (mc.hitResult instanceof EntityHitResult hit) {
            return hit.getEntity();
        }
        return null;
    }

    private static boolean isAxe(ItemStack stack) {
        return !stack.isEmpty() && stack.is(holder -> holder.is(ItemTags.AXES));
    }

    private static int findAxeSlot(Inventory inv) {
        for (int slot = 0; slot < 9; slot++) {
            if (isAxe(inv.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }
}
