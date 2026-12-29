package io.github.odieusg.hoardersorder.stack;

import io.github.odieusg.hoardersorder.compat.Compat;
import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.SlotKind;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The inventory pass. Untouched items in a player's inventory or in an open chest, barrel, shulker box, hopper or
 * dispenser get the stackable form (this is also the migration for items made before the mod was added); changed
 * ones go back to single items; worn gear, and gear or enchanted books in an anvil, grindstone, smithing table or
 * enchanting table, become one normal item so they wear, enchant and repair like vanilla.
 */
public final class Normalizer {
    private static final int HOTBAR_AND_MAIN = 36;
    private static final int OFFHAND = 40;
    private static int ticks;

    private Normalizer() {
    }

    public static void tick(MinecraftServer server) {
        if (!StackRuntime.ready()) {
            return;
        }
        if (++ticks % StackRuntime.settings().checkIntervalTicks() != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player(player);
            openMenu(player);
        }
    }

    /** Checks every slot of a player's inventory. */
    public static void player(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int selected = Compat.selectedSlot(inventory);
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            SlotKind kind = i < HOTBAR_AND_MAIN ? (i == selected ? SlotKind.HAND : SlotKind.STORAGE)
                    : i == OFFHAND ? SlotKind.HAND : SlotKind.IN_USE;
            Action action = Stacks.decide(stack, kind);
            if (!action.changes()) {
                continue;
            }
            List<ItemStack> extras = Stacks.apply(stack, action);
            inventory.setItem(i, stack);
            if (kind == SlotKind.IN_USE && !extras.isEmpty() && inventory.getItem(selected).isEmpty()) {
                // Right-clicking a stack of armor or elytra puts the whole stack on; the rest goes back to the hand.
                inventory.setItem(selected, extras.remove(0));
            }
            Placement.give(player, extras);
            if (action.kind() == Action.Kind.MAKE_STACKABLE && kind == SlotKind.STORAGE) {
                consolidate(inventory, i, selected);
            }
        }
    }

    /** Merges a newly stackable slot into an earlier matching stack in the main inventory. */
    private static void consolidate(Inventory inventory, int slot, int selected) {
        ItemStack stack = inventory.getItem(slot);
        for (int i = 0; i < HOTBAR_AND_MAIN && !stack.isEmpty(); i++) {
            if (i == slot || i == selected) {
                continue;
            }
            ItemStack there = inventory.getItem(i);
            if (there.isEmpty() || !ItemStack.isSameItemSameComponents(there, stack)) {
                continue;
            }
            int moved = Math.min(there.getMaxStackSize() - there.getCount(), stack.getCount());
            if (moved > 0) {
                there.grow(moved);
                stack.shrink(moved);
            }
        }
        inventory.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack);
    }

    /** Checks the container a player has open. */
    private static void openMenu(ServerPlayer player) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null || menu == player.inventoryMenu) {
            return;
        }
        if (menu instanceof AbstractFurnaceMenu) {
            // Filled buckets burn one at a time, so the empty bucket comes back for each.
            Slot fuel = menu.slots.get(1);
            ItemStack stack = fuel.getItem();
            Action action = Stacks.decide(stack, SlotKind.FUEL);
            if (action.changes()) {
                List<ItemStack> extras = Stacks.apply(stack, action);
                fuel.set(stack);
                Placement.give(player, extras);
            }
            return;
        }
        int inputs = workstationInputs(menu);
        if (inputs > 0) {
            for (int i = 0; i < inputs && i < menu.slots.size(); i++) {
                Slot slot = menu.slots.get(i);
                ItemStack stack = slot.getItem();
                Action action = Stacks.decide(stack, SlotKind.WORKSTATION);
                if (action.changes()) {
                    List<ItemStack> extras = Stacks.apply(stack, action);
                    slot.set(stack);
                    Placement.give(player, extras);
                }
            }
            return;
        }
        if (!(menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof HopperMenu
                || menu instanceof DispenserMenu)) {
            return;
        }
        for (Slot slot : menu.slots) {
            Container container = slot.container;
            if (container instanceof Inventory) {
                continue;
            }
            ItemStack stack = slot.getItem();
            Action action = Stacks.decide(stack, SlotKind.STORAGE);
            if (!action.changes()) {
                continue;
            }
            List<ItemStack> extras = Stacks.apply(stack, action);
            slot.set(stack);
            int index = slot.getContainerSlot();
            Placement.intoContainer(container, index, player, extras);
            if (action.kind() == Action.Kind.MAKE_STACKABLE) {
                ItemStack moving = container.getItem(index);
                Placement.insert(container, index, moving, false);
                container.setItem(index, moving.isEmpty() ? ItemStack.EMPTY : moving);
            }
        }
    }

    /** Input slots of the menus where gear is worked on (anvil, grindstone, smithing, enchanting), else 0. */
    private static int workstationInputs(AbstractContainerMenu menu) {
        if (menu instanceof AnvilMenu || menu instanceof GrindstoneMenu) {
            return 2;
        }
        if (menu instanceof SmithingMenu) {
            return 3;
        }
        if (menu instanceof EnchantmentMenu) {
            return 1;
        }
        return 0;
    }
}
