package dev.nitroclient.modules.render;

import dev.nitroclient.core.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Gives you a client-side night vision effect so everything is fully lit. Nothing is sent to the server. */
public class Fullbright extends Module {
    private boolean added;

    public Fullbright() {
        super("Fullbright", Category.RENDER, "See in the dark (client-side night vision).");
    }

    @Override
    public void onEnable() {
        added = false;
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (added && mc.player != null) {
            mc.player.removeEffect(MobEffects.NIGHT_VISION);
        }
        added = false;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (!mc.player.hasEffect(MobEffects.NIGHT_VISION)) {
            // Duration -1 means "infinite". ambient=false, visible=false keeps the potion icon off the screen.
            mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false));
            added = true;
        }
    }
}
