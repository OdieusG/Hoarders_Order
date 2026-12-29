package io.github.odieusg.hoardersorder.stack;

import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.Category;
import io.github.odieusg.hoardersorder.core.SlotKind;
import io.github.odieusg.hoardersorder.core.StackRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Right before a player uses the item in a hand, and before a furnace takes fuel from a hopper. */
public final class Uses {
    private static final int FUEL_SLOT = 1;

    private Uses() {
    }

    /**
     * Some vanilla uses replace the whole hand with one item (a powder snow bucket becomes one empty bucket,
     * signing a book and quill makes one written book). For those, the one being used is split off first; it
     * stays in the hand and the rest of the stack moves to the inventory.
     */
    public static void beforeUse(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Action action = Stacks.decide(stack, SlotKind.USE);
        if (!action.changes()) {
            return;
        }
        List<ItemStack> extras = Stacks.apply(stack, action);
        player.setItemInHand(hand, stack);
        Placement.give(player, extras);
    }

    /**
     * A furnace hands back the empty bucket only when it burns the last filled bucket in its fuel slot, so a
     * hopper may only put a filled bucket into an empty fuel slot.
     */
    public static boolean blocksFuel(Container furnace, int slot, ItemStack stack) {
        if (slot != FUEL_SLOT || furnace.getItem(FUEL_SLOT).isEmpty() || stack.isEmpty() || !StackRuntime.ready()) {
            return false;
        }
        return StackRules.category(Stacks.facts(stack), StackRuntime.settings()) == Category.BUCKET;
    }
}
