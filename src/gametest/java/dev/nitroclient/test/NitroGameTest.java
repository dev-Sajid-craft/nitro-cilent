package dev.nitroclient.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.core.Setting;
import dev.nitroclient.mixin.MinecraftAccessor;
import dev.nitroclient.modules.combat.*;
import dev.nitroclient.modules.misc.*;
import dev.nitroclient.modules.movement.*;
import dev.nitroclient.modules.render.*;
import dev.nitroclient.ui.ClickGuiScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@SuppressWarnings("UnstableApiUsage")
public class NitroGameTest implements FabricClientGameTest {
    private final List<String> failures = new ArrayList<>();
    private ClientGameTestContext ctx;
    private TestSingleplayerContext world;
    private double hx;
    private double hy;
    private double hz;

    private interface Check {
        void run();
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        ctx = context;
        try (TestSingleplayerContext w = context.worldBuilder().create()) {
            world = w;
            w.getClientWorld().waitForChunksRender();
            ctx.waitTicks(20);
            Vec3 home = ctx.computeOnClient(mc -> mc.player.position());
            hx = Math.floor(home.x) + 0.5;
            hy = home.y;
            hz = Math.floor(home.z) + 0.5;

            test("menu key and clicks", this::menu);
            test("every module stays on", this::smoke);
            test("Auto Totem", this::autoTotem);
            test("Kill Aura", this::killAura);
            test("Aim Assist", this::aimAssist);
            test("Auto Clicker", this::autoClicker);
            test("Reach", this::reach);
            test("Hitbox", this::hitbox);
            test("Velocity", this::velocity);
            test("No Hit Delay", this::noHitDelay);
            test("W-Tap", this::wTap);
            test("Mace Utility", this::mace);
            test("Fly", this::fly);
            test("No Fall", this::noFall);
            test("Auto Sprint", this::autoSprint);
            test("Auto Bridge", this::autoBridge);
            test("Fast Place", this::fastPlace);
            test("Free Cam", this::freeCam);
            test("Fullbright", this::fullbright);
            test("Performance", this::performance);
            test("visual modules", this::visuals);
        }
        System.out.println("NITRO-TEST SUMMARY failures=" + failures.size() + " " + failures);
        if (!failures.isEmpty()) {
            throw new AssertionError("Failed checks: " + failures);
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------

    private void test(String name, Check check) {
        try {
            reset();
            check.run();
        } catch (Throwable t) {
            t.printStackTrace();
            expect(name + " (threw " + t + ")", false, "");
        }
    }

    private void expect(String what, boolean ok, Object detail) {
        System.out.println("NITRO-TEST " + (ok ? "PASS " : "FAIL ") + what + " [" + detail + "]");
        if (!ok) {
            failures.add(what);
        }
    }

    private void cmd(String command) {
        world.getServer().runCommand(command);
    }

    private void reset() {
        ctx.getInput().releaseKey(o -> o.keyUp);
        ctx.getInput().releaseKey(o -> o.keyJump);
        ctx.getInput().releaseKey(o -> o.keyUse);
        ctx.runOnClient(mc -> {
            mc.setScreen(null);
            for (Module m : ModuleManager.all()) {
                if (!(m instanceof HudModule)) {
                    m.setEnabled(false);
                    m.resetSettings();
                }
            }
        });
        cmd("gamemode survival @a");
        cmd("kill @e[type=!minecraft:player]");
        cmd("clear @a");
        cmd("effect clear @a");
        tp(hx, hy, hz, 0, 0);
        cmd("effect give @a minecraft:instant_health 1 10");
        cmd("effect give @a minecraft:saturation 1 10 true");
        ctx.waitTicks(30);
        cmd("effect clear @a");
        ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        ctx.waitTicks(5);
    }

    private void tp(double x, double y, double z, float yaw, float pitch) {
        cmd(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    private <T extends Module> void on(Class<T> type) {
        ctx.runOnClient(mc -> ModuleManager.get(type).setEnabled(true));
    }

    private <T extends Module> void off(Class<T> type) {
        ctx.runOnClient(mc -> ModuleManager.get(type).setEnabled(false));
    }

    private <T extends Module> void set(Class<T> type, String setting, double value) {
        ctx.runOnClient(mc -> {
            for (Setting s : ModuleManager.get(type).settings()) {
                if (s.name().equals(setting)) {
                    s.set(value);
                    return;
                }
            }
            throw new IllegalStateException("No setting " + setting);
        });
    }

    private void husk(double dx, double dz) {
        cmd(String.format(Locale.ROOT, "summon minecraft:husk %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b}",
                hx + dx, hy, hz + dz));
        ctx.waitTicks(10);
    }

    private static LivingEntity findHusk(Minecraft mc) {
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof Husk h && h.isAlive()) {
                return h;
            }
        }
        return null;
    }

    private float huskHealth() {
        return ctx.computeOnClient(mc -> {
            LivingEntity h = findHusk(mc);
            return h == null ? 0f : h.getHealth();
        });
    }

    private float health() {
        return ctx.computeOnClient(mc -> mc.player.getHealth());
    }

    private Vec3 pos() {
        return ctx.computeOnClient(mc -> mc.player.position());
    }

    // ---- checks ----------------------------------------------------------------------------------

    private void clickGui(double x, double y) {
        double scale = ctx.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        ctx.getInput().setCursorPos(x * scale, y * scale);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(0);
        ctx.waitTicks(5);
    }

    private void menu() {
        ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
        ctx.waitTicks(10);
        expect("Right Shift does not open the menu", ctx.computeOnClient(mc -> mc.screen == null), "");
        ctx.getInput().pressKey(InputConstants.KEY_RCONTROL);
        ctx.waitTicks(20);
        expect("Right Ctrl opens the menu", ctx.computeOnClient(mc -> mc.screen instanceof ClickGuiScreen), "");
        ctx.takeScreenshot("menu");

        int[] size = ctx.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
        // Same layout numbers as ClickGuiScreen: find the first card.
        int winW = Math.min(size[0] - 8, 560);
        int winH = Math.min(size[1] - 8, 330);
        int winX = (size[0] - winW) / 2;
        int winY = (size[1] - winH) / 2;
        int sideW = Math.max(70, Math.min(100, winW / 5));
        int cx = winX + sideW + 6;
        int cy = winY + 30;
        int lw = winW - sideW - 12 - 11;
        int cols = Math.max(1, (lw + 4) / 122);
        int cardW = (lw - (cols - 1) * 4) / cols;

        clickGui(cx + 20, cy + 14);
        expect("clicking a card turns the module on", ctx.computeOnClient(mc -> ModuleManager.get(AimAssist.class).isEnabled()), "");
        clickGui(cx + 20, cy + 14);
        expect("clicking again turns it off", ctx.computeOnClient(mc -> !ModuleManager.get(AimAssist.class).isEnabled()), "");
        clickGui(cx + cardW - 10, cy + 14);
        expect("arrow does not toggle", ctx.computeOnClient(mc -> !ModuleManager.get(AimAssist.class).isEnabled()), "");
        ctx.takeScreenshot("settings");
        ctx.getInput().pressKey(InputConstants.KEY_RCONTROL);
        ctx.waitTicks(10);
        expect("Right Ctrl closes the menu", ctx.computeOnClient(mc -> mc.screen == null), "");
    }

    private void smoke() {
        List<String> names = ctx.computeOnClient(mc -> ModuleManager.all().stream().map(Module::name).toList());
        for (int i = 0; i < names.size(); i++) {
            int index = i;
            ctx.runOnClient(mc -> ModuleManager.all().get(index).setEnabled(true));
            ctx.waitTicks(30);
            boolean stillOn = ctx.computeOnClient(mc -> ModuleManager.all().get(index).isEnabled());
            expect("stays on: " + names.get(i), stillOn, "");
            ctx.runOnClient(mc -> {
                Module m = ModuleManager.all().get(index);
                if (!(m instanceof HudModule)) {
                    m.setEnabled(false);
                }
            });
            ctx.waitTicks(2);
        }
    }

    private void autoTotem() {
        cmd("item replace entity @a hotbar.3 with minecraft:totem_of_undying");
        ctx.waitTicks(10);
        on(AutoTotem.class);
        ctx.waitTicks(20);
        expect("totem moved to offhand", ctx.computeOnClient(mc -> mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)), "");
        cmd("item replace entity @a inventory.5 with minecraft:totem_of_undying");
        cmd("item replace entity @a weapon.offhand with minecraft:air");
        ctx.waitTicks(30);
        expect("offhand refilled after totem is gone", ctx.computeOnClient(mc -> mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)), "");
    }

    private void killAura() {
        cmd("item replace entity @a hotbar.0 with minecraft:iron_sword");
        husk(2.5, 0);
        float before = huskHealth();
        set(KillAura.class, "Players only", 0);
        on(KillAura.class);
        ctx.waitTicks(50);
        float after = huskHealth();
        expect("Kill Aura damages the target", after < before, before + " -> " + after);
    }

    private void aimAssist() {
        husk(3, 0);
        set(AimAssist.class, "Players only", 0);
        set(AimAssist.class, "Only while attacking", 0);
        on(AimAssist.class);
        ctx.waitTicks(10);
        float yaw = ctx.computeOnClient(mc -> net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()));
        expect("Aim Assist turns to the target", Math.abs(yaw + 90) < 5, "yaw=" + yaw);
    }

    private void autoClicker() {
        husk(0, 2);
        tp(hx, hy, hz, 0, 20);
        ctx.waitTicks(10);
        float before = huskHealth();
        set(AutoClicker.class, "Only while holding attack", 0);
        on(AutoClicker.class);
        ctx.waitTicks(40);
        float after = huskHealth();
        expect("Auto Clicker attacks what you look at", after < before, before + " -> " + after);
    }

    private void reach() {
        double before = ctx.computeOnClient(mc -> mc.player.entityInteractionRange());
        on(Reach.class);
        ctx.waitTicks(30);
        double after = ctx.computeOnClient(mc -> mc.player.entityInteractionRange());
        double server = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0)
                .getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        expect("Reach raises the hit range on client and server", after > 3.9 && server > 3.9, before + " -> " + after + " server=" + server);
        off(Reach.class);
        ctx.waitTicks(20);
        double restored = ctx.computeOnClient(mc -> mc.player.entityInteractionRange());
        expect("Reach restores the range", Math.abs(restored - before) < 0.01, restored);
    }

    private void hitbox() {
        husk(3, 0);
        set(Hitbox.class, "Expand", 0.5);
        set(Hitbox.class, "Expand players only", 0);
        on(Hitbox.class);
        ctx.waitTicks(10);
        float radius = ctx.computeOnClient(mc -> findHusk(mc).getPickRadius());
        expect("Hitbox expands the target", radius > 0.4f, radius);
        ctx.takeScreenshot("hitbox");
        off(Hitbox.class);
    }

    private double knockback() {
        husk(2, 0);
        Vec3 before = pos();
        cmd("damage @p 1 minecraft:mob_attack by @e[type=minecraft:husk,limit=1]");
        ctx.waitTicks(20);
        return Math.abs(pos().x - before.x);
    }

    private void velocity() {
        double normal = knockback();
        reset();
        on(Velocity.class);
        double reduced = knockback();
        expect("Velocity removes knockback", normal > 0.3 && reduced < normal * 0.3, "normal=" + normal + " with=" + reduced);
    }

    private void noHitDelay() {
        on(NoHitDelay.class);
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> ((MinecraftAccessor) mc).nitroclient$setMissTime(10));
        ctx.waitTicks(2);
        int miss = ctx.computeOnClient(mc -> mc.missTime);
        expect("No Hit Delay clears the delay", miss == 0, miss);
    }

    private void wTap() {
        husk(0, 8);
        on(WTap.class);
        set(WTap.class, "Only while sprinting", 0);
        ctx.getInput().holdKey(o -> o.keyUp);
        ctx.waitTicks(3);
        boolean released = ctx.computeOnClient(mc -> {
            mc.gameMode.attack(mc.player, findHusk(mc));
            return !mc.options.keyUp.isDown();
        });
        ctx.waitTicks(10);
        boolean back = ctx.computeOnClient(mc -> mc.options.keyUp.isDown());
        ctx.getInput().releaseKey(o -> o.keyUp);
        expect("W-Tap releases forward after a hit, then presses it again", released && back, released + "/" + back);
    }

    private void mace() {
        cmd("item replace entity @a hotbar.2 with minecraft:mace");
        husk(0, 1.5);
        set(MaceUtility.class, "Players only", 0);
        on(MaceUtility.class);
        float before = huskHealth();
        tp(hx, hy + 8, hz, 0, 0);
        ctx.waitTicks(40);
        float after = huskHealth();
        expect("Mace Utility hits while falling", after < before, before + " -> " + after);
    }

    private void fly() {
        on(Fly.class);
        ctx.getInput().holdKey(o -> o.keyJump);
        ctx.waitTicks(20);
        double up = pos().y - hy;
        ctx.getInput().releaseKey(o -> o.keyJump);
        expect("Fly goes up", up > 3, up);
    }

    private void noFall() {
        tp(hx, hy + 12, hz, 0, 0);
        ctx.waitTicks(60);
        float without = health();
        reset();
        on(NoFall.class);
        tp(hx, hy + 12, hz, 0, 0);
        ctx.waitTicks(60);
        float with = health();
        expect("No Fall prevents fall damage", without < 19 && with > 19.5, "without=" + without + " with=" + with);
    }

    private void autoSprint() {
        on(AutoSprint.class);
        ctx.getInput().holdKey(o -> o.keyUp);
        ctx.waitTicks(10);
        boolean sprinting = ctx.computeOnClient(mc -> mc.player.isSprinting());
        ctx.getInput().releaseKey(o -> o.keyUp);
        expect("Auto Sprint sprints", sprinting, sprinting);
    }

    private void autoBridge() {
        cmd(String.format(Locale.ROOT, "setblock %.0f %.0f %.0f minecraft:stone", Math.floor(hx), hy + 5, Math.floor(hz)));
        tp(hx, hy + 6, hz, 0, 0);
        cmd("item replace entity @a hotbar.0 with minecraft:stone 64");
        on(AutoBridge.class);
        ctx.waitTicks(10);
        ctx.getInput().holdKey(o -> o.keyUp);
        ctx.waitTicks(20);
        ctx.getInput().releaseKey(o -> o.keyUp);
        ctx.waitTicks(10);
        double y = pos().y;
        int left = ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getCount());
        ctx.takeScreenshot("bridge");
        expect("Auto Bridge places blocks and keeps you up", left < 64 && y > hy + 5.5, "blocks left=" + left + " height=" + (y - hy));
    }

    private void fastPlace() {
        cmd("item replace entity @a hotbar.0 with minecraft:stone 64");
        tp(hx, hy, hz, 0, 50);
        on(FastPlace.class);
        ctx.waitTicks(10);
        ctx.getInput().holdKey(o -> o.keyUse);
        ctx.waitTicks(3);
        int delay = ctx.computeOnClient(mc -> ((MinecraftAccessor) mc).nitroclient$getRightClickDelay());
        ctx.getInput().releaseKey(o -> o.keyUse);
        int left = ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getCount());
        expect("Fast Place removes the delay", delay == 0 && left < 64, "delay=" + delay + " blocks left=" + left);
    }

    private void freeCam() {
        Vec3 body = pos();
        on(FreeCam.class);
        ctx.getInput().holdKey(o -> o.keyUp);
        ctx.waitTicks(20);
        ctx.getInput().releaseKey(o -> o.keyUp);
        ctx.waitTicks(3);
        double moved = pos().distanceTo(body);
        double camera = ctx.computeOnClient(mc -> mc.gameRenderer.getMainCamera().position().distanceTo(mc.player.position()));
        expect("Free Cam moves the camera, not the player", moved < 0.2 && camera > 4, "player=" + moved + " camera=" + camera);
        off(FreeCam.class);
    }

    private void fullbright() {
        on(Fullbright.class);
        ctx.waitTicks(5);
        expect("Fullbright on", ctx.computeOnClient(mc -> mc.player.hasEffect(MobEffects.NIGHT_VISION)), "");
        off(Fullbright.class);
        ctx.waitTicks(5);
        expect("Fullbright off", ctx.computeOnClient(mc -> !mc.player.hasEffect(MobEffects.NIGHT_VISION)), "");
    }

    private void performance() {
        ctx.runOnClient(mc -> mc.options.renderDistance().set(10));
        on(Performance.class);
        ctx.waitTicks(5);
        int during = ctx.computeOnClient(mc -> mc.options.renderDistance().get());
        off(Performance.class);
        ctx.waitTicks(5);
        int after = ctx.computeOnClient(mc -> mc.options.renderDistance().get());
        expect("Performance lowers and restores settings", during == 8 && after == 10, during + " then " + after);
    }

    private void visuals() {
        cmd(String.format(Locale.ROOT, "setblock %.0f %.0f %.0f minecraft:chest", Math.floor(hx) - 2, hy, Math.floor(hz) + 6));
        cmd(String.format(Locale.ROOT, "setblock %.0f %.0f %.0f minecraft:iron_ore", Math.floor(hx) + 2, hy, Math.floor(hz) + 6));
        husk(0, 6);
        set(Esp.class, "Mobs", 1);
        set(HealthBars.class, "Mobs too", 1);
        on(Esp.class);
        on(HealthBars.class);
        on(StorageEsp.class);
        on(XRay.class);
        tp(hx, hy + 1, hz, 0, 10);
        ctx.waitTicks(80);
        ctx.takeScreenshot("visuals");
    }
}
