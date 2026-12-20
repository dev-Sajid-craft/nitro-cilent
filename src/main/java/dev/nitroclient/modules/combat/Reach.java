package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

/**
 * Raises how far you can hit entities (normally 3 blocks) and optionally how far you can reach blocks.
 * Note: a server also checks distance on its own, so on a vanilla server hits much beyond about
 * 4 blocks are rejected. In singleplayer the built-in server is updated too, so your hit range there
 * matches the slider exactly. On other servers the server's own limit decides.
 */
public class Reach extends Module {
    private final Setting entityRange = number("Hit range", 4.0, 3.0, 6.0, 0.1);
    private final Setting blockRange = number("Block range", 4.5, 4.5, 8.0, 0.5);

    private LocalPlayer lastPlayer;
    private double originalEntity = 3.0;
    private double originalBlock = 4.5;
    private int syncTimer;

    public Reach() {
        super("Reach", Category.COMBAT, "Increases how far you can hit entities (and reach blocks).");
    }

    @Override
    public void onEnable() {
        lastPlayer = null;
        syncTimer = 0;
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player == lastPlayer) {
            set(mc.player, Attributes.ENTITY_INTERACTION_RANGE, originalEntity);
            set(mc.player, Attributes.BLOCK_INTERACTION_RANGE, originalBlock);
            syncServer(mc, mc.player, originalEntity, originalBlock);
        }
        lastPlayer = null;
    }

    @Override
    public void onStartTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p != lastPlayer) {
            // New player object (joined a world or respawned): remember its normal values.
            lastPlayer = p;
            originalEntity = base(p, Attributes.ENTITY_INTERACTION_RANGE, 3.0);
            originalBlock = base(p, Attributes.BLOCK_INTERACTION_RANGE, 4.5);
        }
        set(p, Attributes.ENTITY_INTERACTION_RANGE, entityRange.value());
        double block = Math.max(blockRange.value(), originalBlock);
        set(p, Attributes.BLOCK_INTERACTION_RANGE, block);
        if (syncTimer-- <= 0) {
            syncTimer = 10;
            syncServer(mc, p, entityRange.value(), block);
        }
    }

    /** In singleplayer the integrated server has its own copy of the player; give it the same range. */
    private static void syncServer(Minecraft mc, LocalPlayer p, double entity, double block) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        UUID id = p.getUUID();
        server.execute(() -> {
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
            if (serverPlayer != null) {
                set(serverPlayer, Attributes.ENTITY_INTERACTION_RANGE, entity);
                set(serverPlayer, Attributes.BLOCK_INTERACTION_RANGE, block);
            }
        });
    }

    private static double base(LivingEntity p, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = p.getAttribute(attribute);
        return instance == null ? fallback : instance.getBaseValue();
    }

    private static void set(LivingEntity p, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance != null && Math.abs(instance.getBaseValue() - value) > 1.0E-6) {
            instance.setBaseValue(value);
        }
    }
}
