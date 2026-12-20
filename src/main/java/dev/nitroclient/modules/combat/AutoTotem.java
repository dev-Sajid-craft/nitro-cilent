package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Keeps a totem of undying in your offhand:
 * - Low health: when your health drops to the chosen number of hearts and your offhand is not a totem,
 *   a totem from your inventory or hotbar is swapped into the offhand straight away (even if the
 *   offhand holds something else, for example a shield).
 * - After a pop: when the offhand is empty (a totem was just used), another totem is moved in.
 */
public class AutoTotem extends Module {
    private final Setting lowHealth = toggleSetting("Swap on low health", false);
    private final Setting hearts = number("Health (hearts)", 4.0, 0.5, 10.0, 0.5);
    private final Setting refillAfterPop = toggleSetting("Refill after a pop", true);
    private final Setting replaceOffhand = toggleSetting("Always replace offhand item", false);
    private final Setting delay = number("Delay (ticks)", 2, 0, 10, 1);

    private int wait;

    public AutoTotem() {
        super("Auto Totem", Category.COMBAT, "Moves a totem to your offhand when you are low or one pops.");
    }

    @Override
    public void onEnable() {
        wait = 0;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p.isSpectator() || p.isDeadOrDying() || p.containerMenu != p.inventoryMenu) {
            return;
        }
        ItemStack offhand = p.getOffhandItem();
        if (isTotem(offhand)) {
            wait = delay.asInt();
            return;
        }

        boolean low = lowHealth.asBool() && p.getHealth() + p.getAbsorptionAmount() <= hearts.value() * 2.0;
        boolean popped = refillAfterPop.asBool() && offhand.isEmpty();
        boolean replace = replaceOffhand.asBool();
        if (!low && !popped && !replace) {
            return;
        }
        // When you are about to die there is no waiting.
        if (!low && wait > 0) {
            wait--;
            return;
        }

        int slot = findTotemSlot(p.getInventory());
        if (slot < 0) {
            return;
        }
        // Slot numbers of the player inventory menu: hotbar 36-44, main inventory 9-35.
        int menuSlot = slot < 9 ? slot + 36 : slot;
        // SWAP with button 40 swaps that slot with the offhand, same as pressing the offhand key over it.
        mc.gameMode.handleContainerInput(p.inventoryMenu.containerId, menuSlot, 40, ContainerInput.SWAP, p);
        wait = delay.asInt();
    }

    private static boolean isTotem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == Items.TOTEM_OF_UNDYING;
    }

    /** Index in the player inventory: 0-8 hotbar, 9-35 main inventory. */
    private static int findTotemSlot(Inventory inv) {
        for (int slot = 0; slot < 36; slot++) {
            if (isTotem(inv.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }
}
