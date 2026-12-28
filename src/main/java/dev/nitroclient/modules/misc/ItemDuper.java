package dev.nitroclient.modules.misc;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Copies the stack in your main hand, once per switch-on. It edits the inventory on the game's own server,
 * so it works in singleplayer and in a LAN world you host, and nowhere else.
 */
public class ItemDuper extends Module {
    private final Setting copies = number("Copies", 8, 1, 35, 1);
    private final Setting fullStacks = toggleSetting("Full stacks", true);

    public ItemDuper() {
        super("Item Duper", Category.MISC, "Copies the held stack. Your own world only.");
    }

    @Override
    public void onEnable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            duplicate(mc);
        }
        setEnabled(false);
    }

    private void duplicate(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            Util.chat("Item Duper only works in singleplayer or a LAN world you host.");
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
}
