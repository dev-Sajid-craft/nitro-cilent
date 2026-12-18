package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Raises how far you can hit entities (normally 3 blocks) and optionally how far you can reach blocks.
 * Note: a server also checks distance on its own, so on a vanilla server hits much beyond about
 * 4 blocks are rejected. In your own world and on servers that allow it, larger values work.
 */
public class Reach extends Module {
    private final Setting entityRange = number("Hit range", 3.5, 3.0, 6.0, 0.1);
    private final Setting blockRange = number("Block range", 4.5, 4.5, 8.0, 0.5);

    private LocalPlayer lastPlayer;
    private double originalEntity = 3.0;
    private double originalBlock = 4.5;

    public Reach() {
        super("Reach", Category.COMBAT, "Increases how far you can hit entities (and reach blocks).");
    }

    @Override
    public void onEnable() {
        lastPlayer = null;
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player == lastPlayer) {
            set(mc.player, Attributes.ENTITY_INTERACTION_RANGE, originalEntity);
            set(mc.player, Attributes.BLOCK_INTERACTION_RANGE, originalBlock);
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
        set(p, Attributes.BLOCK_INTERACTION_RANGE, Math.max(blockRange.value(), originalBlock));
    }

    private static double base(LocalPlayer p, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = p.getAttribute(attribute);
        return instance == null ? fallback : instance.getBaseValue();
    }

    private static void set(LocalPlayer p, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance != null && Math.abs(instance.getBaseValue() - value) > 1.0E-6) {
            instance.setBaseValue(value);
        }
    }
}
