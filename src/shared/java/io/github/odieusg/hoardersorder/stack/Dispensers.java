package io.github.odieusg.hoardersorder.stack;

import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.SlotKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Dispensers use up gear (shears, flint and steel, armor put on mobs). Gear in the stackable form takes no
 * wear, so before a dispenser fires its stacked gear is split into normal single items: one stays in its slot,
 * the rest fill empty slots, and anything that doesn't fit drops in front. Minecarts and shulker boxes stay
 * stacked; the dispenser places one at a time.
 */
public final class Dispensers {
    private Dispensers() {
    }

    public static void beforeDispense(ServerLevel level, BlockState state, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof DispenserBlockEntity dispenser) || blockEntity instanceof DropperBlockEntity) {
            return;
        }
        List<ItemStack> extras = new ArrayList<>();
        for (int i = 0; i < dispenser.getContainerSize(); i++) {
            ItemStack stack = dispenser.getItem(i);
            Action action = Stacks.decide(stack, SlotKind.IN_USE);
            if (action.changes()) {
                extras.addAll(Stacks.apply(stack, action));
                dispenser.setItem(i, stack);
            }
        }
        if (extras.isEmpty()) {
            return;
        }
        List<ItemStack> singles = new ArrayList<>();
        for (ItemStack extra : extras) {
            while (!extra.isEmpty()) {
                ItemStack single = extra.split(1);
                Stacks.toNormal(single);
                singles.add(single);
            }
        }
        for (int i = 0; i < dispenser.getContainerSize() && !singles.isEmpty(); i++) {
            if (dispenser.getItem(i).isEmpty()) {
                dispenser.setItem(i, singles.remove(0));
            }
        }
        Direction facing = state.getValue(DispenserBlock.FACING);
        BlockPos front = pos.relative(facing);
        for (ItemStack single : singles) {
            Placement.drop(level, front.getX() + 0.5, front.getY() + 0.5, front.getZ() + 0.5, single);
        }
    }
}
