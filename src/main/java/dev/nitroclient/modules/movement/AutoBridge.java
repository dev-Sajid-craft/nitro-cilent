package dev.nitroclient.modules.movement;

import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import dev.nitroclient.core.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Places a block under your feet, and one step ahead of you in the direction you are moving,
 * whenever that spot is empty. Hold blocks (or let it pick a hotbar block) and walk off an edge.
 */
public class AutoBridge extends Module {
    private final Setting delay = number("Delay (ticks)", 1, 0, 5, 1);
    private final Setting lookAhead = number("Look ahead", 0.8, 0.4, 1.5, 0.1);
    private final Setting autoSwitch = toggleSetting("Auto switch to blocks", true);
    private final Setting sneakOnly = toggleSetting("Only while sneaking", false);

    private int cooldown;

    public AutoBridge() {
        super("Auto Bridge", Category.MOVEMENT, "Places blocks under and ahead of you as you walk.");
    }

    @Override
    public void onEnable() {
        cooldown = 0;
    }

    @Override
    public void onEndTick(Minecraft mc) {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LocalPlayer p = mc.player;
        if (mc.gui.screen() != null || p.isSpectator() || (sneakOnly.asBool() && !p.isShiftKeyDown())) {
            return;
        }

        BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.5, p.getZ());
        BlockPos target = null;
        if (isEmpty(mc, under)) {
            target = under;
        } else if (p.onGround()) {
            Vec3 dir = Util.moveDirection(mc);
            if (dir != null) {
                BlockPos ahead = BlockPos.containing(
                        p.getX() + dir.x * lookAhead.value(),
                        p.getY() - 0.5,
                        p.getZ() + dir.z * lookAhead.value());
                if (!ahead.equals(under) && isEmpty(mc, ahead)) {
                    target = ahead;
                }
            }
        }
        if (target == null) {
            return;
        }

        if (!(p.getMainHandItem().getItem() instanceof BlockItem)) {
            if (!autoSwitch.asBool() || !switchToBlock(mc)) {
                return;
            }
        }
        if (place(mc, target)) {
            cooldown = delay.asInt();
        }
    }

    private static boolean isEmpty(Minecraft mc, BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced();
    }

    private static boolean switchToBlock(Minecraft mc) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
                return Util.selectHotbar(mc, slot);
            }
        }
        return false;
    }

    /** Finds a solid neighbour of target and right-clicks its face, like a player would. */
    private static boolean place(Minecraft mc, BlockPos target) {
        for (Direction side : Direction.values()) {
            if (side == Direction.UP) {
                continue;
            }
            BlockPos neighbour = target.relative(side);
            BlockState state = mc.level.getBlockState(neighbour);
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                continue;
            }
            Direction face = side.getOpposite();
            Vec3 center = Vec3.atCenterOf(neighbour);
            Vec3 hit = new Vec3(
                    center.x + face.getStepX() * 0.5,
                    center.y + face.getStepY() * 0.5,
                    center.z + face.getStepZ() * 0.5);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, neighbour, false));
            mc.player.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        return false;
    }
}
