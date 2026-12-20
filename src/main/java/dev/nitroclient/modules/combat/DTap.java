package dev.nitroclient.modules.combat;

import dev.nitroclient.core.Compat;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * D-Tap (double tap) is a crystal PvP combo: hit a player with your sword, then place and break an end
 * crystal before the hit's damage immunity (about 10 ticks) ends, then place and break a second crystal
 * right after. The first blast adds damage on top of the sword hit and the second one comes in the next
 * damage window, which is how it kills players who are holding a totem.
 *
 * This module runs the combo for you after you hit a player: you need end crystals in your hotbar and
 * obsidian or bedrock close to the target. For offline practice and PvP bots.
 */
public class DTap extends Module {
    private final Setting range = number("Range", 4.5, 3.0, 6.0, 0.5);
    private final Setting gap = number("Delay between crystals (ticks)", 9, 3, 14, 1);
    private final Setting switchBack = toggleSetting("Switch back to weapon", true);

    private enum Stage { IDLE, PLACE_FIRST, BREAK_FIRST, PLACE_SECOND, BREAK_SECOND }

    private Stage stage = Stage.IDLE;
    private Player target;
    private BlockPos spot;
    private int previousSlot = -1;
    private int timer;
    private int tries;

    public DTap() {
        super("D-Tap", Category.COMBAT, "After you hit a player, places and breaks two end crystals (crystal PvP double tap).");
    }

    @Override
    public void onDisable() {
        finish(Util.mc());
    }

    /** Called from the attack event in NitroClient when you hit something. */
    public void onAttack(Player player, Entity entity) {
        Minecraft mc = Util.mc();
        if (player != mc.player || stage != Stage.IDLE || !(entity instanceof Player victim)) {
            return;
        }
        if (player.getMainHandItem().getItem() == Items.END_CRYSTAL || findCrystalSlot(mc.player) < 0) {
            return;
        }
        target = victim;
        previousSlot = mc.player.getInventory().getSelectedSlot();
        stage = Stage.PLACE_FIRST;
        timer = 0;
        tries = 0;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (stage == Stage.IDLE) {
            return;
        }
        LocalPlayer p = mc.player;
        if (mc.gui.screen() != null || p.isDeadOrDying() || target == null || !target.isAlive()) {
            finish(mc);
            return;
        }
        if (timer > 0) {
            timer--;
            return;
        }

        switch (stage) {
            case PLACE_FIRST, PLACE_SECOND -> {
                if (!placeCrystal(mc, p)) {
                    finish(mc);
                    return;
                }
                tries = 0;
                stage = stage == Stage.PLACE_FIRST ? Stage.BREAK_FIRST : Stage.BREAK_SECOND;
                timer = 1;
            }
            case BREAK_FIRST, BREAK_SECOND -> {
                EndCrystal crystal = crystalAt(mc, spot);
                if (crystal == null) {
                    if (++tries > 6) {
                        finish(mc);
                    }
                    return;
                }
                mc.gameMode.attack(p, crystal);
                Compat.swing(p, InteractionHand.MAIN_HAND, p.getMainHandItem());
                if (stage == Stage.BREAK_FIRST) {
                    timer = Math.max(1, gap.asInt() - 2);
                    stage = Stage.PLACE_SECOND;
                } else {
                    finish(mc);
                }
            }
            default -> finish(mc);
        }
    }

    private boolean placeCrystal(Minecraft mc, LocalPlayer p) {
        int slot = findCrystalSlot(p);
        if (slot < 0) {
            return false;
        }
        spot = findSpot(mc, p);
        if (spot == null) {
            return false;
        }
        Util.selectHotbar(mc, slot);
        Vec3 top = new Vec3(spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5);
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(top, Direction.UP, spot, false));
        Compat.swing(p, InteractionHand.MAIN_HAND, p.getMainHandItem());
        return true;
    }

    /** Obsidian or bedrock with two free blocks above it, close to the target and inside your reach. */
    private BlockPos findSpot(Minecraft mc, LocalPlayer p) {
        BlockPos center = target.blockPosition();
        Vec3 eye = p.getEyePosition(1.0F);
        double maxSq = range.value() * range.value();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= 0; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    Block block = mc.level.getBlockState(pos).getBlock();
                    if (block != Blocks.OBSIDIAN && block != Blocks.BEDROCK) {
                        continue;
                    }
                    if (!mc.level.getBlockState(pos.above()).isAir() || !mc.level.getBlockState(pos.above(2)).isAir()) {
                        continue;
                    }
                    Vec3 top = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    if (top.distanceToSqr(eye) > maxSq || !mc.level.getEntitiesOfClass(EndCrystal.class, new AABB(pos.above())).isEmpty()) {
                        continue;
                    }
                    double score = top.distanceToSqr(target.position());
                    if (score < bestScore) {
                        bestScore = score;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private static EndCrystal crystalAt(Minecraft mc, BlockPos pos) {
        if (pos == null) {
            return null;
        }
        List<EndCrystal> crystals = mc.level.getEntitiesOfClass(EndCrystal.class, new AABB(pos.above()).inflate(0.6));
        return crystals.isEmpty() ? null : crystals.get(0);
    }

    private static int findCrystalSlot(LocalPlayer p) {
        for (int slot = 0; slot < 9; slot++) {
            if (p.getInventory().getItem(slot).getItem() == Items.END_CRYSTAL) {
                return slot;
            }
        }
        return -1;
    }

    private void finish(Minecraft mc) {
        if (switchBack.asBool() && previousSlot >= 0 && mc != null && mc.player != null) {
            Util.selectHotbar(mc, previousSlot);
        }
        stage = Stage.IDLE;
        target = null;
        spot = null;
        previousSlot = -1;
    }
}
