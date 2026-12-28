package io.github.odieusg.hoardersorder.paper;

import io.github.odieusg.hoardersorder.core.Category;
import io.github.odieusg.hoardersorder.core.SlotKind;
import io.papermc.paper.event.block.BlockPreDispenseEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Paper can't hook the moment an item takes wear, so stacked gear is split one step earlier: when a player
 * clicks with it (mining, attacking, using), when a mob or wolf wearing it is hurt, and before a dispenser fires.
 */
final class PaperListener implements Listener {
    private static final int OFFHAND = 40;
    private static final Set<EquipmentSlot> ARMOR = Set.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY);

    private final PaperStacks stacks;

    PaperListener(PaperStacks stacks) {
        this.stacks = stacks;
    }

    /** Dropped items get the stackable form as they appear (mined shulker boxes, broken minecarts...). */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item entity = event.getEntity();
        ItemStack item = entity.getItemStack();
        if (stacks.normalize(item, SlotKind.ITEM_ENTITY, true) != null) {
            entity.setItemStack(item);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL || event.getHand() == null) {
            return;
        }
        splitHand(event.getPlayer(), event.getHand());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        splitHand(event.getPlayer(), event.getHand());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            splitHand(player, EquipmentSlot.HAND);
        }
    }

    /** Mobs, wolves and horses wearing stacked gear: one normal item before it takes wear, the rest drops. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity living) || living instanceof Player) {
            return;
        }
        EntityEquipment equipment = living.getEquipment();
        if (equipment == null) {
            return;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack item;
            try {
                item = equipment.getItem(slot);
            } catch (IllegalArgumentException unsupported) {
                continue;
            }
            List<ItemStack> extras = stacks.normalize(item, SlotKind.IN_USE);
            if (extras == null) {
                continue;
            }
            equipment.setItem(slot, item);
            for (ItemStack extra : extras) {
                PaperStacks.drop(living.getLocation(), extra);
            }
        }
    }

    /** Hoppers put filled buckets into a furnace's fuel slot one at a time, so every empty bucket comes back. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHopperMove(InventoryMoveItemEvent event) {
        Inventory destination = event.getDestination();
        InventoryType type = destination.getType();
        if (type != InventoryType.FURNACE && type != InventoryType.SMOKER && type != InventoryType.BLAST_FURNACE) {
            return;
        }
        ItemStack fuel = destination.getItem(1);
        if (fuel != null && !fuel.getType().isAir() && stacks.category(event.getItem()) == Category.BUCKET) {
            event.setCancelled(true);
        }
    }

    /** Stacked gear in a dispenser becomes normal single items before it fires, so shears and flint wear out. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreDispense(BlockPreDispenseEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.DISPENSER || !(block.getState(false) instanceof InventoryHolder holder)) {
            return;
        }
        Inventory inventory = holder.getInventory();
        List<ItemStack> singles = new ArrayList<>();
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            List<ItemStack> extras = stacks.normalize(item, SlotKind.IN_USE);
            if (extras == null) {
                continue;
            }
            inventory.setItem(i, item);
            for (ItemStack extra : extras) {
                Object handle = stacks.nms().handle(extra);
                for (int n = 0; n < extra.getAmount(); n++) {
                    Object single = stacks.nms().ops.copyWithCount(handle, 1);
                    stacks.nms().ops.toNormal(single);
                    singles.add(stacks.nms().toBukkit(single));
                }
            }
        }
        for (int i = 0; i < inventory.getSize() && !singles.isEmpty(); i++) {
            ItemStack there = inventory.getItem(i);
            if (there == null || there.getType().isAir()) {
                inventory.setItem(i, singles.remove(0));
            }
        }
        BlockFace facing = block.getBlockData() instanceof Directional directional
                ? directional.getFacing() : BlockFace.UP;
        Location front = block.getRelative(facing).getLocation().add(0.5, 0.5, 0.5);
        for (ItemStack single : singles) {
            PaperStacks.drop(front, single);
        }
    }

    /**
     * Using a stacked tool, weapon or shield: the one being used becomes a normal single item (so it takes
     * wear) and stays in the hand; the rest moves to the inventory. Armor and elytra are skipped: putting them
     * on is handled by the inventory pass, which leaves the rest of the stack in the hand.
     */
    private void splitHand(Player player, EquipmentSlot hand) {
        PlayerInventory inventory = player.getInventory();
        int slot = hand == EquipmentSlot.OFF_HAND ? OFFHAND : inventory.getHeldItemSlot();
        ItemStack item = inventory.getItem(slot);
        if (item == null || item.getType().isAir() || ARMOR.contains(item.getType().getEquipmentSlot())) {
            return;
        }
        // Gear splits before it can take wear; a few other items (powder snow bucket, book and quill) split
        // because their use replaces the whole hand.
        SlotKind kind = stacks.category(item) == Category.GEAR ? SlotKind.IN_USE : SlotKind.USE;
        List<ItemStack> extras = stacks.normalize(item, kind);
        if (extras == null) {
            return;
        }
        // Changed in place on the live stack: the game may already hold it for this attack or use, so it must
        // stay the same object to take the wear.
        PaperStacks.give(player, extras);
    }
}
