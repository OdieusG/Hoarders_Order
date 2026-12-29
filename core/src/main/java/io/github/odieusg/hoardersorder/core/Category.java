package io.github.odieusg.hoardersorder.core;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * The kinds of normally unstackable item this mod lets stack. Each has its own on/off and stack size setting
 * (extra_item_ids share the minecart ones), and a set of identity components: data that says which kind of
 * item it is (a potion's contents, a book's enchantments, a fish bucket's fish). Identity data never blocks
 * stacking; only items with exactly the same identity merge, because Minecraft only merges identical stacks.
 * Any other change (a name, damage, contents, custom data) keeps an item single.
 */
public enum Category {
    /** Anything with durability: tools, weapons, armor, elytra, shields, bows, tridents, wolf armor... */
    GEAR("enable_pristine_gear_stacking", "pristine_gear_max_stack"),
    /** Shulker boxes of any colour, empty. */
    SHULKER("enable_empty_shulker_stacking", "empty_shulker_max_stack"),
    /** Enchanted books: same stored enchantments and levels. */
    BOOK("enable_enchanted_book_stacking", "enchanted_book_max_stack", "minecraft:stored_enchantments"),
    /** Book and quill, blank only (written text is something the book holds). */
    BOOK_AND_QUILL("enable_book_and_quill_stacking", "book_and_quill_max_stack"),
    /** Potions, splash and lingering potions: same potion and effects. */
    POTION("enable_potion_stacking", "potion_max_stack", "minecraft:potion_contents"),
    /** Mushroom stew, beetroot soup, rabbit stew, suspicious stew (same effects). */
    STEW("enable_stew_stacking", "stew_max_stack", "minecraft:suspicious_stew_effects"),
    /** Cake. */
    CAKE("enable_cake_stacking", "cake_max_stack"),
    /** Water, lava, milk, powder snow and mob buckets: same contents, same fish. */
    BUCKET("enable_filled_bucket_stacking", "filled_bucket_max_stack", "minecraft:bucket_entity_data"),
    /** Boats, rafts and chest boats of the same wood. */
    BOAT("enable_boat_stacking", "boat_max_stack"),
    /** Minecarts of every type (plain, chest, hopper, TNT, furnace, command block); each type stacks with its own. */
    MINECART("enable_empty_minecart_stacking", "empty_minecart_max_stack"),
    /** Saddles and horse armor (dyed leather horse armor stacks with the same dye). */
    HORSE_GEAR("enable_horse_gear_stacking", "horse_gear_max_stack", "minecraft:dyed_color"),
    /** Beds of the same colour. */
    BED("enable_bed_stacking", "bed_max_stack"),
    /** Totems of undying. */
    TOTEM("enable_totem_stacking", "totem_max_stack"),
    /** Music discs of the same song. */
    MUSIC_DISC("enable_music_disc_stacking", "music_disc_max_stack"),
    /** Goat horns with the same sound. */
    GOAT_HORN("enable_goat_horn_stacking", "goat_horn_max_stack", "minecraft:instrument"),
    /** Spyglasses. */
    SPYGLASS("enable_spyglass_stacking", "spyglass_max_stack"),
    /** Items listed in extra_item_ids (for example unlinked redstone parts from mods); uses the minecart settings. */
    EXTRA("enable_empty_minecart_stacking", "empty_minecart_max_stack"),
    /** Everything else: left alone. */
    NONE(null, null);

    /** Entity variant components on mob buckets since 1.21.5, e.g. minecraft:axolotl/variant. */
    private static final Pattern VARIANT = Pattern.compile("minecraft:[a-z_]+/[a-z_]+");

    private final String enableKey;
    private final String maxStackKey;
    private final Set<String> identity;

    Category(String enableKey, String maxStackKey, String... identity) {
        this.enableKey = enableKey;
        this.maxStackKey = maxStackKey;
        this.identity = Set.of(identity);
    }

    /** Config key (without the section) that turns this kind on or off. */
    public String enableKey() {
        return enableKey;
    }

    /** Config key (without the section) for this kind's stack size. */
    public String maxStackKey() {
        return maxStackKey;
    }

    /** The component says which kind of item this is, rather than being a change to it. */
    public boolean isIdentity(String componentKey) {
        return identity.contains(componentKey) || (this == BUCKET && VARIANT.matcher(componentKey).matches());
    }
}
