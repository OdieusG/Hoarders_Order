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
     * Inputs of an anvil, grindstone, smithing or enchanting table. Gear and enchanted books here are one normal
     * item, so an anvil never uses up or changes a whole stack at once.
     */
    WORKSTATION,
    /**
     * The item in a player's hand at the moment they use it (right-click). Items whose vanilla use replaces the
     * whole hand (powder snow bucket, book and quill) become one normal item first; the rest of the stack moves
     * to the inventory.
     */
    USE,
    /** A furnace, smoker or blast furnace fuel slot: one filled bucket at a time, so the empty bucket comes back. */
    FUEL,
    /**
     * Where gear gets worn or used up: armor and body slots, a held item at the moment it is used, anvil,
     * grindstone, smithing and enchanting inputs, and dispensers that are about to fire. Gear here is always a
     * normal single item, so durability, enchanting and repairs work exactly like vanilla.
     */
    IN_USE
}
