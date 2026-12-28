package io.github.odieusg.hoardersorder.core;

/** Where a stack sits, which decides what may happen to it. */
public enum SlotKind {
    /** Player inventory (not the hands), chests, barrels, hoppers and other storage. Stacks form here. */
    STORAGE,
    /** A dropped item on the ground. Stacks form here too. */
    ITEM_ENTITY,
    /** A player's hands. Stacks may sit here, but a single unstacked item is not stacked again while held. */
    HAND,
    /**
     * Where gear gets worn or used up: armor and body slots, a held item at the moment it is used, anvil,
     * grindstone, smithing and enchanting inputs, and dispensers that are about to fire. Gear here is always a
     * normal single item, so durability, enchanting and repairs work exactly like vanilla.
     */
    IN_USE
}
