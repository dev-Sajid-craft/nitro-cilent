package dev.nitroclient.modules.misc;

import dev.nitroclient.NitroClient;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * While on, the duper key (Right Alt by default) copies the stack in your main hand.
 * In your own world it edits the inventory on the game's server. On someone else's server it can only
 * send /give, which that server allows for operators and refuses for everyone else.
 */
public class ItemDuper extends Module {
    private final Setting copies = number("Copies", 8, 1, 35, 1);
    private final Setting fullStacks = toggleSetting("Full stacks", true);

    public ItemDuper() {
        super("Item Duper", Category.MISC, "Press Right Alt to copy the held stack.");
    }

    @Override
    public void onEnable() {
        Util.chat("Item Duper on. Hold a stackable item and press "
                + NitroClient.dupeKey().getTranslatedKeyMessage().getString() + ".");
    }

    /** Copies the held stack once. Called when the duper key is pressed. */
    public void copy(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            giveByCommand(mc);
            return;
        }
        UUID id = mc.player.getUUID();
        int count = copies.asInt();
        boolean full = fullStacks.asBool();
        // Inventories belong to the server thread.
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                return;
            }
            ItemStack held = player.getMainHandItem();
            if (held.isEmpty() || !held.isStackable()) {
                mc.execute(() -> Util.chat("Hold a stackable item first."));
                return;
            }
            ItemStack template = held.copy();
            if (full) {
                template.setCount(template.getMaxStackSize());
            }
            int added = 0;
            for (int i = 0; i < count; i++) {
                ItemStack copy = template.copy();
                player.getInventory().add(copy);
                added += template.getCount() - copy.getCount();
                if (!copy.isEmpty()) {
                    break; // inventory is full
                }
            }
            player.containerMenu.broadcastChanges();
            int total = added;
            mc.execute(() -> Util.chat(total > 0 ? "Added " + total + " items." : "Your inventory is full."));
        });
    }

    private void giveByCommand(Minecraft mc) {
        ItemStack held = mc.player.getMainHandItem();
        if (held.isEmpty() || !held.isStackable()) {
            Util.chat("Hold a stackable item first.");
            return;
        }
        if (!held.getComponentsPatch().isEmpty()) {
            Util.chat("This item has custom data that /give would lose.");
            return;
        }
        int each = fullStacks.asBool() ? held.getMaxStackSize() : held.getCount();
        mc.player.connection.sendCommand("give @s " + BuiltInRegistries.ITEM.getKey(held.getItem()) + " " + each * copies.asInt());
        Util.chat("Sent /give. If nothing arrives, you need operator (op) on this server.");
    }
}
