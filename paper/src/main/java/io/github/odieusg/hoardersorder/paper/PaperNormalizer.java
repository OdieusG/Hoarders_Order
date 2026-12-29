package io.github.odieusg.hoardersorder.paper;

import io.github.odieusg.hoardersorder.core.SlotKind;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Set;

/**
 * The inventory pass, run every check_interval_ticks: untouched items in player inventories and open storage get
 * the stackable form, changed ones go back to single items, worn gear and gear in an anvil, grindstone, smithing
 * or enchanting table becomes one normal item.
 */
final class PaperNormalizer implements Runnable {
    private static final int HOTBAR_AND_MAIN = 36;
    private static final int OFFHAND = 40;
    private static final Set<InventoryType> STORAGE = Set.of(InventoryType.CHEST, InventoryType.BARREL,
            InventoryType.SHULKER_BOX, InventoryType.ENDER_CHEST, InventoryType.HOPPER, InventoryType.DISPENSER,
            InventoryType.DROPPER);

    private final PaperStacks stacks;
    private final Server server;
    private long ticks;

    PaperNormalizer(PaperStacks stacks, Server server) {
        this.stacks = stacks;
        this.server = server;
    }

    @Override
    public void run() {
        if (++ticks % stacks.settings().checkIntervalTicks() != 0) {
            return;
        }
        for (Player player : server.getOnlinePlayers()) {
            player(player);
            openInventory(player);
        }
    }

    private void player(Player player) {
        PlayerInventory inventory = player.getInventory();
        int selected = inventory.getHeldItemSlot();
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            SlotKind kind = i < HOTBAR_AND_MAIN ? (i == selected ? SlotKind.HAND : SlotKind.STORAGE)
                    : i == OFFHAND ? SlotKind.HAND : SlotKind.IN_USE;
            List<ItemStack> extras = stacks.normalize(item, kind);
            if (extras == null) {
                continue;
            }
            inventory.setItem(i, item);
            if (kind == SlotKind.IN_USE && !extras.isEmpty() && isEmpty(inventory.getItem(selected))) {
                // Right-clicking a stack of armor or elytra puts the whole stack on; the rest goes back to the hand.
                inventory.setItem(selected, extras.remove(0));
            }
            PaperStacks.give(player, extras);
            if (kind == SlotKind.STORAGE) {
                consolidate(inventory, i, HOTBAR_AND_MAIN, selected);
            }
        }
    }

    /** Merges a changed slot into an earlier matching stack (slots below {@code limit}, skipping one). */
    private static void consolidate(Inventory inventory, int slot, int limit, int skip) {
        ItemStack item = inventory.getItem(slot);
        if (isEmpty(item)) {
            return;
        }
        for (int i = 0; i < limit && item.getAmount() > 0; i++) {
            ItemStack there = inventory.getItem(i);
            if (i == slot || i == skip || isEmpty(there) || !there.isSimilar(item)) {
                continue;
            }
            int moved = Math.min(there.getMaxStackSize() - there.getAmount(), item.getAmount());
            if (moved > 0) {
                there.setAmount(there.getAmount() + moved);
                inventory.setItem(i, there);
                item.setAmount(item.getAmount() - moved);
            }
        }
        inventory.setItem(slot, item.getAmount() > 0 ? item : null);
    }

    private void openInventory(Player player) {
        Inventory top = player.getOpenInventory().getTopInventory();
        InventoryType type = top.getType();
        if (type == InventoryType.FURNACE || type == InventoryType.SMOKER || type == InventoryType.BLAST_FURNACE) {
            // Filled buckets burn one at a time, so the empty bucket comes back for each.
            ItemStack fuel = top.getItem(1);
            List<ItemStack> extras = stacks.normalize(fuel, SlotKind.FUEL);
            if (extras != null) {
                top.setItem(1, fuel);
                PaperStacks.give(player, extras);
            }
            return;
        }
        int inputs = switch (type) {
            case ANVIL, GRINDSTONE -> 2;
            case SMITHING -> 3;
            case ENCHANTING -> 1;
            default -> 0;
        };
        if (inputs > 0) {
            for (int i = 0; i < inputs; i++) {
                ItemStack item = top.getItem(i);
                List<ItemStack> extras = stacks.normalize(item, SlotKind.WORKSTATION);
                if (extras != null) {
                    top.setItem(i, item);
                    PaperStacks.give(player, extras);
                }
            }
            return;
        }
        if (!STORAGE.contains(type) || top.getHolder() == player) {
            return;
        }
        for (int i = 0; i < top.getSize(); i++) {
            ItemStack item = top.getItem(i);
            List<ItemStack> extras = stacks.normalize(item, SlotKind.STORAGE);
            if (extras == null) {
                continue;
            }
            top.setItem(i, item);
            if (type == InventoryType.SHULKER_BOX) {
                PaperStacks.give(player, extras);
            } else {
                PaperStacks.intoInventory(top, player, extras);
            }
            consolidate(top, i, top.getSize(), -1);
        }
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }
}
