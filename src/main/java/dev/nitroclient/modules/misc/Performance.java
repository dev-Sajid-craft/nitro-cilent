package dev.nitroclient.modules.misc;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.util.ArrayList;
import java.util.List;

/** Temporarily lowers video settings, and puts your own values back when turned off. */
public class Performance extends Module {
    private final Setting renderDistance = number("Render distance", 8, 4, 16, 1);
    private final Setting simulationDistance = number("Simulation distance", 6, 5, 12, 1);
    private final Setting entityDistance = toggleSetting("Short entity distance", true);
    private final Setting minimalParticles = toggleSetting("Minimal particles", true);
    private final Setting noClouds = toggleSetting("No clouds", true);
    private final Setting noShadows = toggleSetting("No entity shadows", true);

    /** Actions that restore the values the player had before. */
    private final List<Runnable> restore = new ArrayList<>();

    public Performance() {
        super("Performance", Category.MISC, "Temporarily lowers video settings to raise FPS.");
    }

    @Override
    public void onEnable() {
        Options o = Minecraft.getInstance().options;
        restore.clear();
        apply(o.renderDistance(), renderDistance.asInt());
        apply(o.simulationDistance(), simulationDistance.asInt());
        if (entityDistance.asBool()) {
            apply(o.entityDistanceScaling(), 0.5);
        }
        if (minimalParticles.asBool()) {
            apply(o.particles(), ParticleStatus.MINIMAL);
        }
        if (noClouds.asBool()) {
            apply(o.cloudStatus(), CloudStatus.OFF);
        }
        if (noShadows.asBool()) {
            apply(o.entityShadows(), Boolean.FALSE);
        }
        Util.chat("Performance mode on (" + restore.size() + " options changed).");
    }

    @Override
    public void onDisable() {
        restore.forEach(Runnable::run);
        restore.clear();
    }

    private <T> void apply(OptionInstance<T> option, T value) {
        T before = option.get();
        restore.add(() -> option.set(before));
        option.set(value);
    }
}
