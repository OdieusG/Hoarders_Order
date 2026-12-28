package io.github.odieusg.hoardersorder.stack;

import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.ItemFacts;
import io.github.odieusg.hoardersorder.core.SlotKind;
import io.github.odieusg.hoardersorder.core.StackRules;
import io.github.odieusg.hoardersorder.core.StackOps;
import io.github.odieusg.hoardersorder.core.StackSettings;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads a Minecraft item stack for the rules, and switches it between its normal and stackable forms. */
public final class Stacks {
    private Stacks() {
    }

    public static ItemFacts facts(ItemStack stack) {
        DataComponentMap prototype = stack.getPrototype();
        Set<String> patch = new HashSet<>();
        // split() is the one way to list a patch that every version from 1.21.1 to 26.x has.
        DataComponentPatch.SplitResult split = stack.getComponentsPatch().split();
        for (DataComponentType<?> type : split.added().keySet()) {
            patch.add(String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type)));
        }
        for (DataComponentType<?> type : split.removed()) {
            patch.add("!" + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type));
        }
        return new ItemFacts(
                String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                prototype.getOrDefault(DataComponents.MAX_STACK_SIZE, 1),
                prototype.has(DataComponents.MAX_DAMAGE),
                stack.getCount(),
                stack.getMaxStackSize(),
                patch
        );
    }

    /** What to do with this stack in a slot of the given kind (nothing when the config isn't loaded). */
    public static Action decide(ItemStack stack, SlotKind slot) {
        if (stack.isEmpty() || !StackRuntime.ready()) {
            return Action.NONE;
        }
        return StackRules.decide(facts(stack), slot, StackRuntime.settings());
    }

    /**
     * Applies an action to the stack in place and returns what has to move out of the slot. The caller puts the
     * returned stacks somewhere (inventory, container, ground).
     */
    public static List<ItemStack> apply(ItemStack stack, Action action) {
        return OPS.apply(stack, action);
    }

    private static final StackOps<ItemStack> OPS = new StackOps<>() {
        @Override
        public ItemStack copyWithCount(ItemStack stack, int count) {
            return stack.copyWithCount(count);
        }

        @Override
        public void setCount(ItemStack stack, int count) {
            stack.setCount(count);
        }

        @Override
        public void toStackable(ItemStack stack, int maxStack) {
            Stacks.toStackable(stack, isGear(stack), maxStack);
        }

        @Override
        public void toNormal(ItemStack stack) {
            Stacks.toNormal(stack);
        }

        @Override
        public void clean(ItemStack stack, boolean keepEnchantments) {
            Stacks.clean(stack, keepEnchantments);
        }
    };

    /** Gives the stack this mod's stackable form. Idempotent. */
    public static void toStackable(ItemStack stack, boolean gear, int maxStack) {
        stack.set(DataComponents.MAX_STACK_SIZE, maxStack);
        if (gear) {
            // Minecraft won't save an item that has durability and stacks, so the stackable form has none.
            stack.remove(DataComponents.MAX_DAMAGE);
        }
    }

    /** Puts back the item's own stack size and durability. */
    public static void toNormal(ItemStack stack) {
        reset(stack, DataComponents.MAX_STACK_SIZE);
        reset(stack, DataComponents.MAX_DAMAGE);
    }

    /** Resets every change except this mod's markers (and enchantments when asked), leaving an untouched item. */
    private static void clean(ItemStack stack, boolean keepEnchantments) {
        DataComponentPatch.SplitResult split = stack.getComponentsPatch().split();
        List<DataComponentType<?>> types = new ArrayList<>(split.added().keySet());
        types.addAll(split.removed());
        for (DataComponentType<?> type : types) {
            if (type == DataComponents.MAX_STACK_SIZE || type == DataComponents.MAX_DAMAGE) {
                continue;
            }
            if (keepEnchantments && type == DataComponents.ENCHANTMENTS) {
                continue;
            }
            reset(stack, type);
        }
    }

    /** Sets a component back to the item's default (removes the stack's own change to it). */
    private static <T> void reset(ItemStack stack, DataComponentType<T> type) {
        stack.set(type, stack.getPrototype().get(type));
    }

    /** One line for /hoardersorder check. */
    public static String describe(ItemStack stack, StackSettings settings) {
        return stack.isEmpty() ? "Hold an item to check it." : StackRules.describe(facts(stack), settings);
    }

    static boolean isGear(ItemStack stack) {
        return stack.getPrototype().has(DataComponents.MAX_DAMAGE);
    }
}
