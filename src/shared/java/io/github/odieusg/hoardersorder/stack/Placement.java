package io.github.odieusg.hoardersorder.stack;

import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/** Puts items that had to leave a slot somewhere sensible, never deleting them. */
public final class Placement {
    private Placement() {
    }

    /** Into the player's inventory, or at their feet if it's full. */
    public static void give(Player player, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            give(player, stack);
        }
    }

    public static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            drop(player, stack);
        }
    }

    /** Into the container's matching or empty slots (skipping one slot), then the player, then the ground. */
    public static void intoContainer(Container container, int skipSlot, Player player, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            insert(container, skipSlot, stack, true);
            if (!stack.isEmpty()) {
                give(player, stack);
            }
        }
    }

    /** Moves as much as fits into the container; what's left stays in {@code stack}. */
    public static void insert(Container container, int skipSlot, ItemStack stack, boolean useEmptySlots) {
        for (int i = 0; i < container.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack there = container.getItem(i);
            if (i == skipSlot || there.isEmpty() || !ItemStack.isSameItemSameComponents(there, stack)) {
                continue;
            }
            int room = Math.min(there.getMaxStackSize(), container.getMaxStackSize()) - there.getCount();
            if (room > 0) {
                int moved = Math.min(room, stack.getCount());
                there.grow(moved);
                stack.shrink(moved);
                container.setChanged();
            }
        }
        for (int i = 0; useEmptySlots && i < container.getContainerSize() && !stack.isEmpty(); i++) {
            if (i == skipSlot || !container.getItem(i).isEmpty() || !container.canPlaceItem(i, stack)) {
                continue;
            }
            int moved = Math.min(Math.min(stack.getMaxStackSize(), container.getMaxStackSize()), stack.getCount());
            container.setItem(i, stack.split(moved));
        }
    }

    public static void drop(Entity near, ItemStack stack) {
        drop(near.level(), near.getX(), near.getY() + 0.5, near.getZ(), stack);
    }

    public static void drop(Level level, double x, double y, double z, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEntity entity = new ItemEntity(level, x, y, z, stack);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }
}
