package dev.nitroclient.modules.render;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.Minecraft;

/**
 * Zooms by lowering your field of view (the game's minimum is 30). Hold the Zoom key (C by default,
 * Options > Controls > Key Binds > Nitro Client) or switch it on in the menu. Your FOV and mouse
 * sensitivity are put back when it turns off.
 */
public class Zoom extends Module {
    private final Setting zoomFov = number("Zoom FOV", 30, 30, 60, 1);
    private final Setting lowerSensitivity = toggleSetting("Lower sensitivity", true);

    private Integer savedFov;
    private Double savedSensitivity;
    private boolean heldByKey;

    public Zoom() {
        super("Zoom", Category.RENDER, "Hold the Zoom key to zoom in (default: C).");
    }

    public boolean heldByKey() {
        return heldByKey;
    }

    public void setHeldByKey(boolean held) {
        heldByKey = held;
    }

    @Override
    public void onEnable() {
        Minecraft mc = Minecraft.getInstance();
        savedFov = ((Number) mc.options.fov().get()).intValue();
        savedSensitivity = ((Number) mc.options.sensitivity().get()).doubleValue();
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (savedFov != null) {
            mc.options.fov().set(savedFov);
        }
        if (savedSensitivity != null) {
            mc.options.sensitivity().set(savedSensitivity);
        }
        savedFov = null;
        savedSensitivity = null;
        heldByKey = false;
    }

    @Override
    public void onStartTick(Minecraft mc) {
        int target = zoomFov.asInt();
        if (((Number) mc.options.fov().get()).intValue() != target) {
            mc.options.fov().set(target);
        }
        if (lowerSensitivity.asBool() && savedSensitivity != null) {
            double scaled = Math.max(0.0, savedSensitivity * (target / 70.0));
            if (Math.abs(((Number) mc.options.sensitivity().get()).doubleValue() - scaled) > 1.0E-6) {
                mc.options.sensitivity().set(scaled);
            }
        }
    }
}
