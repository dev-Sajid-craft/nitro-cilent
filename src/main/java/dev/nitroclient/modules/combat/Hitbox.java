package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Makes other entities easier to target by enlarging the box your crosshair tests against.
 * The actual change is in EntityMixin (getPickRadius). F3 + B still shows the real hitboxes.
 */
public class Hitbox extends Module {
    private final Setting size = number("Expand", 0.2, 0.0, 1.0, 0.05);
    private final Setting playersOnly = toggleSetting("Players only", true);

    private int hookCalls;
    private int nearTicks;
    private boolean warned;

    public Hitbox() {
        super("Hitbox", Category.COMBAT, "Expands target hitboxes for your crosshair.");
    }

    /** Called by the mixin. Returns null to leave the vanilla value alone. */
    public static Float radiusFor(Entity entity) {
        Hitbox module = ModuleManager.get(Hitbox.class);
        if (module == null || !module.isEnabled()) {
            return null;
        }
        if (entity == Minecraft.getInstance().player || !(entity instanceof LivingEntity)) {
            return null;
        }
        if (module.playersOnly.asBool() && !(entity instanceof Player)) {
            return null;
        }
        module.hookCalls++;
        return module.size.asFloat();
    }

    @Override
    public void onEnable() {
        hookCalls = 0;
        nearTicks = 0;
        warned = false;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (warned || hookCalls > 0) {
            return;
        }
        boolean someoneNear = !mc.level.getEntitiesOfClass(LivingEntity.class,
                mc.player.getBoundingBox().inflate(6.0), e -> e != mc.player).isEmpty();
        nearTicks = someoneNear ? nearTicks + 1 : 0;
        if (nearTicks >= 80) {
            warned = true;
            Util.chat("Hitbox: the game never asked for pick radius, so the hook did not apply in this version.");
        }
    }
}
