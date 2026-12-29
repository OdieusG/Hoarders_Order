package io.github.odieusg.hoardersorder.paper;

import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.Category;
import io.github.odieusg.hoardersorder.core.SlotKind;
import io.github.odieusg.hoardersorder.core.StackRules;
import io.github.odieusg.hoardersorder.core.StackSettings;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The Paper side of the rules: decides and applies on the live stack behind a Bukkit item. */
final class PaperStacks {
    private final Nms nms;
    private final StackSettings settings;

    PaperStacks(Nms nms, StackSettings settings) {
        this.nms = nms;
        this.settings = settings;
    }

    StackSettings settings() {
        return settings;
    }

    Nms nms() {
        return nms;
    }

    /**
     * Decides and applies in place on the live stack behind {@code item} (a stack read straight from an
     * inventory or equipment slot). Returns the stacks that must leave the slot, or null when nothing changed.
     */
    List<ItemStack> normalize(ItemStack item, SlotKind kind) {
        return normalize(item, kind, false);
    }

    /** As {@link #normalize(ItemStack, SlotKind)}; with {@code noExtras}, skips any change that would split. */
    List<ItemStack> normalize(ItemStack item, SlotKind kind, boolean noExtras) {
        Object handle = item == null ? null : nms.handle(item);
        if (handle == null) {
            return null;
        }
        Action action = StackRules.decide(nms.facts(handle), kind, settings);
        if (!action.changes() || (noExtras && action.extras() > 0)) {
            return null;
        }
        List<ItemStack> extras = new ArrayList<>();
        for (Object extra : nms.ops.apply(handle, action)) {
            extras.add(nms.toBukkit(extra));
        }
        return extras;
    }

    /** Which kind the item is, or NONE. */
    Category category(ItemStack item) {
        Object handle = item == null ? null : nms.handle(item);
        return handle == null ? Category.NONE : StackRules.category(nms.facts(handle), settings);
    }

    String describe(ItemStack item) {
        Object handle = item == null ? null : nms.handle(item);
        return handle == null ? "Hold an item to check it." : StackRules.describe(nms.facts(handle), settings);
    }

    /** Into the player's inventory, or at their feet. */
    static void give(Player player, List<ItemStack> extras) {
        for (ItemStack extra : extras) {
            for (ItemStack left : player.getInventory().addItem(extra).values()) {
                drop(player.getLocation(), left);
            }
        }
    }

    /** Into the inventory, then the player, then the ground. */
    static void intoInventory(Inventory inventory, Player player, List<ItemStack> extras) {
        for (ItemStack extra : extras) {
            Map<Integer, ItemStack> left = inventory.addItem(extra);
            give(player, new ArrayList<>(left.values()));
        }
    }

    static void drop(Location location, ItemStack item) {
        if (item != null && !item.getType().isAir() && location.getWorld() != null) {
            location.getWorld().dropItem(location, item);
        }
    }
}
