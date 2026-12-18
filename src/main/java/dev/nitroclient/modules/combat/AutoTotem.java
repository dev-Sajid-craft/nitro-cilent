package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** When your offhand is empty (for example right after a totem pops), moves another totem there. */
public class AutoTotem extends Module {
    private final Setting delay = number("Delay (ticks)", 2, 0, 10, 1);
    private final Setting replaceOffhand = toggleSetting("Replace other offhand items", false);

    private int wait;

    public AutoTotem() {
        super("Auto Totem", Category.COMBAT, "Refills your offhand with a totem after one pops.");
    }

    @Override
    public void onEnable() {
        wait = 0;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p.isSpectator() || p.containerMenu != p.inventoryMenu) {
            return;
        }
        ItemStack offhand = p.getOffhandItem();
        if (isTotem(offhand)) {
            wait = delay.asInt();
            return;
        }
        if (!offhand.isEmpty() && !replaceOffhand.asBool()) {
            return;
        }
        if (wait > 0) {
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
