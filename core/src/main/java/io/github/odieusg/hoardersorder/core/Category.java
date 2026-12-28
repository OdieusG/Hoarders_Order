package io.github.odieusg.hoardersorder.core;

/** The kinds of normally unstackable item this mod lets stack. */
public enum Category {
    /** Anything with durability: tools, weapons, armor, elytra, shields, bows, tridents... */
    GEAR,
    /** Shulker boxes of any colour. */
    SHULKER,
    /** The plain empty minecart. */
    MINECART,
    /** Items listed in extra_item_ids (for example unlinked redstone parts from mods). */
    EXTRA,
    /** Everything else: left alone. */
    NONE
}
