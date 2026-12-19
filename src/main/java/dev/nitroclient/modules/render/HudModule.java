package dev.nitroclient.modules.render;

import dev.nitroclient.core.Canvas;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Watermark, coordinates, FPS and a list of the active modules. */
public class HudModule extends Module {
    private final Setting showCoords = toggleSetting("Coordinates", true);
    private final Setting showFps = toggleSetting("FPS", true);
    private final Setting showPing = toggleSetting("Ping", true);
    private final Setting showList = toggleSetting("Module list", true);

    private static final String VERSION = FabricLoader.getInstance().getModContainer("nitroclient")
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");

    private long windowStart = System.nanoTime();
    private int frames;
    private int fps;

    public HudModule() {
        super("HUD", Category.RENDER, "Shows coordinates, FPS, ping and the list of active modules.");
        setEnabledSilently(true);
    }

    private static String pingText(Minecraft mc) {
        ClientPacketListener connection = mc.getConnection();
        if (connection == null) {
            return "Ping -";
        }
        PlayerInfo info = connection.getPlayerInfo(mc.player.getUUID());
        if (info == null) {
            return "Ping -";
        }
        return "Ping " + info.getLatency() + " ms" + (mc.isLocalServer() ? " (local)" : "");
    }

    @Override
    public void onHud(Canvas canvas, Minecraft mc, float partialTick) {
        frames++;
        long now = System.nanoTime();
        if (now - windowStart >= 1_000_000_000L) {
            fps = frames;
            frames = 0;
            windowStart = now;
        }

        int y = 4;
        canvas.text("Nitro Client " + VERSION, 4, y, 0xFF55FFFF);
        y += 11;

        if (showCoords.asBool()) {
            String xyz = String.format(Locale.ROOT, "XYZ %.1f / %.1f / %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
            canvas.text(xyz, 4, y, 0xFFFFFFFF);
            y += 11;
        }
        if (showFps.asBool()) {
            canvas.text("FPS " + fps, 4, y, 0xFFFFFFFF);
            y += 11;
        }
        if (showPing.asBool()) {
            canvas.text(pingText(mc), 4, y, 0xFFFFFFFF);
        }

        if (showList.asBool()) {
            List<String> names = new ArrayList<>();
            for (Module m : ModuleManager.all()) {
                if (m.isEnabled() && m != this) {
                    names.add(m.name());
                }
            }
            names.sort((a, b) -> Integer.compare(canvas.textWidth(b), canvas.textWidth(a)));
            int ry = 4;
            for (String name : names) {
                int w = canvas.textWidth(name);
                int x = canvas.width() - w - 4;
                canvas.fill(x - 2, ry - 1, canvas.width(), ry + 10, 0x80000000);
                canvas.fill(canvas.width() - 1, ry - 1, canvas.width(), ry + 10, 0xFF55FFFF);
                canvas.text(name, x, ry, 0xFF55FFFF);
                ry += 11;
            }
        }
    }
}
