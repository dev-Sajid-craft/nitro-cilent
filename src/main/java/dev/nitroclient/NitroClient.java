package dev.nitroclient;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Compat;
import dev.nitroclient.core.Config;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Util;
import dev.nitroclient.modules.combat.Criticals;
import dev.nitroclient.modules.combat.WTap;
import dev.nitroclient.modules.render.Zoom;
import dev.nitroclient.ui.ClickGuiScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;

import java.util.LinkedHashMap;
import java.util.Map;

public class NitroClient implements ClientModInitializer {
    public static final String MOD_ID = "nitroclient";

    private static KeyMapping menuKey;
    private static KeyMapping zoomKey;
    private static final Map<Module, KeyMapping> TOGGLE_KEYS = new LinkedHashMap<>();

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();

        // ---- key bindings (Options > Controls > Key Binds > Nitro Client) ----
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        menuKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.nitroclient.menu", Compat.keyboard(), InputConstants.KEY_RSHIFT, category));

        zoomKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.nitroclient.zoom", Compat.keyboard(), InputConstants.KEY_C, category));

        for (Module module : ModuleManager.all()) {
            KeyMapping key = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.nitroclient.toggle." + module.id(), Compat.keyboard(),
                            InputConstants.UNKNOWN.getValue(), category));
            TOGGLE_KEYS.put(module, key);
        }

        // ---- tick events ----
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            handleKeys(client);
            ModuleManager.startTick(client);
        });
        ClientTickEvents.END_CLIENT_TICK.register(ModuleManager::endTick);

        // ---- HUD (runs every frame) ----
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "overlay"),
                (graphics, tracker) -> ModuleManager.frame(
                        new Canvas(graphics),
                        Minecraft.getInstance(),
                        tracker.getGameTimeDeltaPartialTick(false)));

        // ---- attack hook for W-Tap ----
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            Criticals criticals = ModuleManager.get(Criticals.class);
            if (criticals != null && criticals.isEnabled()) {
                criticals.onAttack(player, entity);
            }
            WTap wTap = ModuleManager.get(WTap.class);
            if (wTap != null && wTap.isEnabled()) {
                wTap.onAttack(player);
            }
            return InteractionResult.PASS;
        });

        Util.log("Nitro Client loaded with " + ModuleManager.all().size() + " modules");
    }

    private static void handleKeys(Minecraft client) {
        if (client.player == null || client.level == null) {
            return;
        }
        while (menuKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new ClickGuiScreen());
            }
        }
        Zoom zoom = ModuleManager.get(Zoom.class);
        if (zoom != null) {
            if (zoomKey.isDown() && client.gui.screen() == null) {
                if (!zoom.isEnabled()) {
                    zoom.setEnabled(true);
                    zoom.setHeldByKey(true);
                }
            } else if (zoom.heldByKey()) {
                zoom.setEnabled(false);
            }
        }
        for (Map.Entry<Module, KeyMapping> entry : TOGGLE_KEYS.entrySet()) {
            while (entry.getValue().consumeClick()) {
                entry.getKey().toggle();
                Util.chat(entry.getKey().name() + (entry.getKey().isEnabled() ? " \u00a7aon" : " \u00a7coff"));
            }
        }
    }
}
