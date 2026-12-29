package io.github.odieusg.hoardersorder.core;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * The eligibility predicate and the decisions built on it. No Minecraft classes here, so the same rules run on
 * Paper, Fabric, NeoForge and Forge, and can move into a bigger mod unchanged.
 *
 * <p>The stackable form of an item is its normal form plus a per-stack {@code minecraft:max_stack_size}. Gear
 * also has its {@code minecraft:max_damage} removed, because Minecraft refuses to save an item that both has
 * durability and stacks. Gear in the stackable form takes no wear, so it goes back to the normal form (one item)
 * before it can be worn, used, enchanted or repaired.
 */
public final class StackRules {
    public static final String MAX_STACK_SIZE = "minecraft:max_stack_size";
    public static final String MAX_DAMAGE = "minecraft:max_damage";
    public static final String NO_MAX_DAMAGE = "!" + MAX_DAMAGE;
    public static final String ENCHANTMENTS = "minecraft:enchantments";
    public static final String STORED_ENCHANTMENTS = "minecraft:stored_enchantments";
    public static final String REPAIR_COST = "minecraft:repair_cost";
    public static final String MINECART = "minecraft:minecart";
    public static final String ENCHANTED_BOOK = "minecraft:enchanted_book";

    private static final Pattern SHULKER = Pattern.compile("minecraft:([a-z_]+_)?shulker_box");
    private static final Pattern BOAT = Pattern.compile("minecraft:[a-z_]+_(boat|raft)");
    private static final Pattern BED = Pattern.compile("minecraft:[a-z_]+_bed");
    private static final Pattern MUSIC_DISC = Pattern.compile("minecraft:music_disc_[a-z0-9_]+");
    private static final Pattern HORSE_ARMOR = Pattern.compile("minecraft:[a-z_]+_horse_armor");
    private static final Set<String> MINECARTS = Set.of(MINECART, "minecraft:chest_minecart",
            "minecraft:hopper_minecart", "minecraft:tnt_minecart", "minecraft:furnace_minecart",
            "minecraft:command_block_minecart");
    private static final Set<String> POTIONS = Set.of("minecraft:potion", "minecraft:splash_potion",
            "minecraft:lingering_potion");
    private static final Set<String> STEWS = Set.of("minecraft:mushroom_stew", "minecraft:beetroot_soup",
            "minecraft:rabbit_stew", "minecraft:suspicious_stew");
    private static final Set<String> BUCKETS = Set.of("minecraft:water_bucket", "minecraft:lava_bucket",
            "minecraft:milk_bucket", "minecraft:powder_snow_bucket", "minecraft:pufferfish_bucket",
            "minecraft:salmon_bucket", "minecraft:cod_bucket", "minecraft:tropical_fish_bucket",
            "minecraft:axolotl_bucket", "minecraft:tadpole_bucket");
    /**
     * Items whose vanilla use replaces whatever is in the hand (a powder snow bucket becomes one empty bucket;
     * signing a book and quill makes one written book), so the one being used is split off first.
     */
    private static final Set<String> SPLIT_ON_USE = Set.of("minecraft:powder_snow_bucket", "minecraft:writable_book");

    private StackRules() {
    }

    public static Category category(ItemFacts facts, StackSettings settings) {
        if (facts.prototypeMaxStack() != 1) {
            return Category.NONE;
        }
        String id = facts.itemId();
        if (settings.blacklist().contains(id)) {
            return Category.NONE;
        }
        if (facts.prototypeDamageable()) {
            return Category.GEAR;
        }
        if (SHULKER.matcher(id).matches()) {
            return Category.SHULKER;
        }
        if (ENCHANTED_BOOK.equals(id)) {
            return Category.BOOK;
        }
        if (id.equals("minecraft:writable_book")) {
            return Category.BOOK_AND_QUILL;
        }
        if (POTIONS.contains(id)) {
            return Category.POTION;
        }
        if (STEWS.contains(id)) {
            return Category.STEW;
        }
        if (id.equals("minecraft:cake")) {
            return Category.CAKE;
        }
        if (BUCKETS.contains(id)) {
            return Category.BUCKET;
        }
        if (BOAT.matcher(id).matches()) {
            return Category.BOAT;
        }
        if (MINECARTS.contains(id)) {
            return Category.MINECART;
        }
        if (id.equals("minecraft:saddle") || HORSE_ARMOR.matcher(id).matches()) {
            return Category.HORSE_GEAR;
        }
        if (BED.matcher(id).matches()) {
            return Category.BED;
        }
        if (id.equals("minecraft:totem_of_undying")) {
            return Category.TOTEM;
        }
        if (MUSIC_DISC.matcher(id).matches()) {
            return Category.MUSIC_DISC;
        }
        if (id.equals("minecraft:goat_horn")) {
            return Category.GOAT_HORN;
        }
        if (id.equals("minecraft:spyglass")) {
            return Category.SPYGLASS;
        }
        if (settings.extraItems().contains(id)) {
            return Category.EXTRA;
        }
        return Category.NONE;
    }

    /** The stack size for a category, or 1 when stacking is off for it. */
    public static int maxStack(Category category, StackSettings settings) {
        if (category == Category.NONE || !settings.enabled(category)) {
            return 1;
        }
        return settings.maxStack(category);
    }

    /** The stack carries this mod's per-stack stack size (the item is normally unstackable). */
    public static boolean isStackable(ItemFacts facts) {
        return facts.prototypeMaxStack() == 1 && facts.patch().contains(MAX_STACK_SIZE);
    }

    /** The component changes this mod makes for the stackable form of a category. */
    public static Set<String> markers(Category category) {
        return category == Category.GEAR ? Set.of(MAX_STACK_SIZE, NO_MAX_DAMAGE) : Set.of(MAX_STACK_SIZE);
    }

    /**
     * The predicate: the item is untouched apart from this mod's own markers. That means no damage, no name, no
     * repair cost, no contents, no dye, trim, lore or custom data; only matching enchantments when that setting
     * is on. Works on both the normal and the stackable form.
     */
    public static boolean isPristine(ItemFacts facts, StackSettings settings) {
        Category category = category(facts, settings);
        if (category == Category.NONE) {
            return false;
        }
        Set<String> markers = markers(category);
        boolean enchantmentsAllowed = category == Category.GEAR && settings.allowEnchanted();
        for (String key : facts.patch()) {
            if (markers.contains(key)) {
                continue;
            }
            if (category.isIdentity(key)) {
                // What the item is (a potion's contents, a book's enchantments); only identical ones merge.
                continue;
            }
            if (enchantmentsAllowed && key.equals(ENCHANTMENTS)) {
                continue;
            }
            return false;
        }
        return true;
    }

    /** The stackable form is complete (gear has its durability removed, not just a stack size). */
    private static boolean hasAllMarkers(ItemFacts facts, Category category) {
        return facts.patch().containsAll(markers(category));
    }

    /** Decides what to do with a stack sitting in a slot of the given kind. */
    public static Action decide(ItemFacts facts, SlotKind slot, StackSettings settings) {
        if (facts.count() <= 0) {
            return Action.NONE;
        }
        Category category = category(facts, settings);
        boolean stackable = isStackable(facts);
        boolean pristine = isPristine(facts, settings);
        int max = maxStack(category, settings);
        boolean inUse = switch (slot) {
            case IN_USE -> category == Category.GEAR;
            case WORKSTATION -> category == Category.GEAR || category == Category.BOOK;
            case USE -> SPLIT_ON_USE.contains(facts.itemId());
            case FUEL -> category == Category.BUCKET;
            default -> false;
        };

        if (stackable) {
            if (!pristine || max <= 1) {
                // Changed (renamed, enchanted, filled...), blacklisted, or its kind was turned off: back to normal.
                // When the whole stack was changed at once, only one keeps the change; the rest are reset so
                // nothing is duplicated.
                boolean changed = !pristine && category != Category.NONE;
                int extras = facts.count() - 1;
                Action.ExtrasForm form = max > 1 ? Action.ExtrasForm.STACKABLE : Action.ExtrasForm.SINGLES;
                return new Action(Action.Kind.MAKE_NORMAL, max, 1, extras, form, changed,
                        keepOnExtras(category, facts, settings));
            }
            if (inUse) {
                // Worn, used, or in an anvil: exactly one item, in its normal form; the rest stay stacked.
                return new Action(Action.Kind.MAKE_NORMAL, max, 1, facts.count() - 1, Action.ExtrasForm.SAME,
                        false, Set.of());
            }
            if (facts.maxStack() != max || !hasAllMarkers(facts, category)) {
                int keep = Math.min(facts.count(), max);
                return new Action(Action.Kind.SET_MAX, max, keep, facts.count() - keep, Action.ExtrasForm.SAME,
                        false, Set.of());
            }
            return Action.NONE;
        }

        if (pristine && max > 1 && (slot == SlotKind.STORAGE || slot == SlotKind.ITEM_ENTITY)) {
            int keep = Math.min(facts.count(), max);
            return new Action(Action.Kind.MAKE_STACKABLE, max, keep, facts.count() - keep, Action.ExtrasForm.SAME,
                    false, Set.of());
        }
        return Action.NONE;
    }

    /** What stays on the other items when one item of a changed stack keeps the change. */
    private static Set<String> keepOnExtras(Category category, ItemFacts facts, StackSettings settings) {
        Set<String> keep = new java.util.HashSet<>();
        for (String key : facts.patch()) {
            if (category.isIdentity(key)) {
                keep.add(key);
            }
        }
        // Enchantments that came from an anvil (repair cost) are the change itself, so they don't stay.
        if (category == Category.GEAR && settings.allowEnchanted() && !facts.patch().contains(REPAIR_COST)) {
            keep.add(ENCHANTMENTS);
        }
        return keep;
    }

    /** One line describing an item, for the check command. */
    public static String describe(ItemFacts facts, StackSettings settings) {
        Category category = category(facts, settings);
        if (category == Category.NONE) {
            return facts.itemId() + ": not handled by " + HoardersOrder.MOD_NAME + ".";
        }
        boolean pristine = isPristine(facts, settings);
        int max = maxStack(category, settings);
        String form = isStackable(facts) ? "stackable form" : "normal form";
        String verdict;
        if (!pristine) {
            java.util.List<String> changed = new java.util.ArrayList<>();
            for (String key : facts.patch()) {
                if (!markers(category).contains(key)) {
                    changed.add(key);
                }
            }
            java.util.Collections.sort(changed);
            verdict = "changed, stays single (" + String.join(", ", changed) + ")";
        } else {
            verdict = max > 1 ? "stacks to " + max : "stacking is off for this kind";
        }
        return facts.itemId() + " (" + category.name().toLowerCase(java.util.Locale.ROOT) + ", " + form + "): "
                + verdict;
    }
}
