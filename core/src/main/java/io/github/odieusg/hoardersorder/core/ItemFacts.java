package io.github.odieusg.hoardersorder.core;

import java.util.Objects;
import java.util.Set;

/**
 * What the rules need to know about one item stack, read by the platform code.
 *
 * @param itemId              registry id, e.g. "minecraft:elytra"
 * @param prototypeMaxStack   the item's normal stack size (before any per-stack change)
 * @param prototypeDamageable the item normally has durability
 * @param count               stack count
 * @param maxStack            this stack's current stack size (with any per-stack change)
 * @param patch               the stack's component changes against its item's defaults: an id such as
 *                            "minecraft:custom_name" for a set or changed component, "!" plus the id for a
 *                            removed one
 */
public record ItemFacts(
        String itemId,
        int prototypeMaxStack,
        boolean prototypeDamageable,
        int count,
        int maxStack,
        Set<String> patch
) {
    public ItemFacts {
        Objects.requireNonNull(itemId, "itemId");
        patch = Set.copyOf(patch);
    }
}
