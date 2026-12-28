package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Turns on the game's own hitbox display (the same thing F3 + B does) while enabled.
 * Optionally also makes targets easier to hit by enlarging the box your crosshair tests against.
 */
public class Hitbox extends Module {
    private final Setting showBoxes = toggleSetting("Show hitboxes", true);
    private final Setting expand = number("Expand", 0.0, 0.0, 1.0, 0.05);
    private final Setting playersOnly = toggleSetting("Expand players only", true);

    /** True if this module switched the display on (so it only switches it off again if it did). */
    private boolean weTurnedItOn;

    private static boolean leftoverChecked;

    /**
     * Minecraft saves the hitbox display to disk, so closing the game with this module on left the boxes
     * showing next time. Once per game start, switch them off if the module is off.
     */
    public static void clearLeftover(Minecraft mc) {
        if (leftoverChecked || !Util.inGame(mc)) {
            return;
        }
        leftoverChecked = true;
        if (!ModuleManager.isEnabled(Hitbox.class)
                && mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)) {
            mc.debugEntries.toggleStatus(DebugScreenEntries.ENTITY_HITBOXES);
        }
    }

    public Hitbox() {
        super("Hitbox", Category.COMBAT, "Shows entity hitboxes (like F3+B). Optional: expand them.");
    }

    /** Called by the mixin. Returns null to leave the vanilla value alone. */
    public static Float radiusFor(Entity entity) {
        Hitbox module = ModuleManager.get(Hitbox.class);
        if (module == null || !module.isEnabled() || module.expand.value() <= 0.0) {
            return null;
        }
        if (entity == Minecraft.getInstance().player || !(entity instanceof LivingEntity)) {
            return null;
        }
        if (module.playersOnly.asBool() && !(entity instanceof Player)) {
            return null;
        }
        return module.expand.asFloat();
    }

    @Override
    public void onEnable() {
        weTurnedItOn = false;
        syncDisplay(Util.mc());
    }

    @Override
    public void onDisable() {
        Minecraft mc = Util.mc();
        if (weTurnedItOn && mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)) {
            mc.debugEntries.toggleStatus(DebugScreenEntries.ENTITY_HITBOXES);
        }
        weTurnedItOn = false;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        syncDisplay(mc);
    }

    /** Keeps the hitbox display matching the "Show hitboxes" setting while the module is on. */
    private void syncDisplay(Minecraft mc) {
        boolean shown = mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES);
        if (showBoxes.asBool() && !shown) {
            mc.debugEntries.toggleStatus(DebugScreenEntries.ENTITY_HITBOXES);
            weTurnedItOn = true;
        } else if (!showBoxes.asBool() && shown && weTurnedItOn) {
            mc.debugEntries.toggleStatus(DebugScreenEntries.ENTITY_HITBOXES);
            weTurnedItOn = false;
        }
    }
}
