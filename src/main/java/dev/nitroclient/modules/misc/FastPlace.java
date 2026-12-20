package dev.nitroclient.modules.misc;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Reflect;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;

/** Removes (or shortens) the delay between placing blocks and using items, so bridging is quicker. */
public class FastPlace extends Module {
    private final Setting delay = number("Delay (ticks)", 0, 0, 4, 1);

    public FastPlace() {
        super("Fast Place", Category.MISC, "Places blocks faster when you hold right-click.");
    }

    @Override
    public void onStartTick(Minecraft mc) {
        if (mc.gui.screen() != null) {
            return;
        }
        double current = Reflect.getNumber(mc, "rightClickDelay");
        if (current > delay.asInt()) {
            Reflect.setNumber(mc, delay.asInt(), "rightClickDelay");
        }
    }
}
