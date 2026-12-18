package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;

import java.util.Random;

/** Clicks for you while the attack button is held. */
public class AutoClicker extends Module {
    private final Setting minCps = number("Min CPS", 8, 1, 20, 1);
    private final Setting maxCps = number("Max CPS", 12, 1, 20, 1);
    private final Setting holdOnly = toggleSetting("Only while holding attack", true);
    private final Setting entitiesOnly = toggleSetting("Entities only", true);
    private final Setting respectCooldown = toggleSetting("Respect attack cooldown", true);

    private final Random random = new Random();
    private double accumulator;
    private double currentCps = 10;
    private boolean warned;

    public AutoClicker() {
        super("Auto Clicker", Category.COMBAT, "Repeats left clicks while you hold the attack button.");
    }

    @Override
    public void onEnable() {
        accumulator = 0;
        warned = false;
        rollCps();
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (mc.gui.screen() != null || (holdOnly.asBool() && !mc.options.keyAttack.isDown())) {
            accumulator = 0;
            return;
        }
        LocalPlayer p = mc.player;
        accumulator += currentCps / 20.0;

        int guard = 0;
        while (accumulator >= 1.0 && guard++ < 3) {
            accumulator -= 1.0;
            rollCps();
            if (!canClick(mc, p)) {
                continue;
            }
            if (!Util.leftClick(mc) && !warned) {
                warned = true;
                Util.chat("Auto Clicker: Minecraft#startAttack was not found in this version.");
            }
        }
        accumulator = Math.min(accumulator, 1.0);
    }

    private boolean canClick(Minecraft mc, LocalPlayer p) {
        HitResult hit = mc.hitResult;
        boolean onEntity = hit != null && hit.getType() == HitResult.Type.ENTITY;
        if (entitiesOnly.asBool() && !onEntity) {
            return false;
        }
        if (ModuleManager.isEnabled(AntiMissClick.class) && (hit == null || hit.getType() == HitResult.Type.MISS)) {
            return false;
        }
        return !(respectCooldown.asBool() && onEntity && p.getAttackStrengthScale(0.0F) < 0.9F);
    }

    private void rollCps() {
        double lo = Math.min(minCps.value(), maxCps.value());
        double hi = Math.max(minCps.value(), maxCps.value());
        currentCps = lo + random.nextDouble() * (hi - lo);
    }
}
