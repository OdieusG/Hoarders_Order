package io.github.odieusg.hoardersorder.stack;

import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.SlotKind;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Called just before an item takes wear. Stacked gear has no durability, so the one being used becomes a normal
 * single item first (it takes the wear and stays where it is) and the rest of the stack moves to the holder's
 * inventory, or drops for a mob.
 */
public final class Wear {
    private Wear() {
    }

    public static void beforeDamage(ItemStack stack, LivingEntity holder) {
        Action action = Stacks.decide(stack, SlotKind.IN_USE);
        if (!action.changes()) {
            return;
        }
        if (action.extras() > 0 && holder == null) {
            // Nowhere to put the rest. Dispensers are split before they fire, so this is only reached from other
            // mods' machines; the stack stays as it is.
            return;
        }
        List<ItemStack> extras = Stacks.apply(stack, action);
        if (holder instanceof Player player) {
            Placement.give(player, extras);
        } else if (holder != null) {
            for (ItemStack extra : extras) {
                Placement.drop(holder, extra);
            }
        }
    }
}
