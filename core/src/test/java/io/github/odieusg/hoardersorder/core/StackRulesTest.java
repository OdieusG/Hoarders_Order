package io.github.odieusg.hoardersorder.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static io.github.odieusg.hoardersorder.core.Action.Kind.MAKE_NORMAL;
import static io.github.odieusg.hoardersorder.core.Action.Kind.MAKE_STACKABLE;
import static io.github.odieusg.hoardersorder.core.Action.Kind.NONE;
import static io.github.odieusg.hoardersorder.core.Action.Kind.SET_MAX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StackRulesTest {
    private static final Set<String> GEAR_MARKERS = Set.of(StackRules.MAX_STACK_SIZE, StackRules.NO_MAX_DAMAGE);
    private static final Set<String> MARKER = Set.of(StackRules.MAX_STACK_SIZE);

    @TempDir
    Path temporaryDirectory;
    private ConfigManager config;
    private StackSettings settings;

    @BeforeEach
    void setUp() {
        config = new ConfigManager(temporaryDirectory.resolve("hoardersorder.toml"));
        config.loadOrCreate();
        settings = new StackSettings(config);
    }

    private static ItemFacts elytra(int count, int maxStack, String... patch) {
        return new ItemFacts("minecraft:elytra", 1, true, count, maxStack, Set.of(patch));
    }

    private static ItemFacts stackableElytra(int count, String... extra) {
        Set<String> patch = new HashSet<>(GEAR_MARKERS);
        patch.addAll(Set.of(extra));
        return new ItemFacts("minecraft:elytra", 1, true, count, 16, patch);
    }

    private static ItemFacts shulker(String id, int count, int maxStack, Set<String> patch) {
        return new ItemFacts(id, 1, false, count, maxStack, patch);
    }

    @Test
    void twoPristineElytraBothTakeTheSameStackableFormSoTheyMerge() {
        Action first = StackRules.decide(elytra(1, 1), SlotKind.STORAGE, settings);
        Action second = StackRules.decide(elytra(1, 1), SlotKind.ITEM_ENTITY, settings);
        assertEquals(MAKE_STACKABLE, first.kind());
        assertEquals(16, first.maxStack());
        assertEquals(first, second);
        // Once both carry the same markers, a stack of two is valid and left alone.
        assertEquals(NONE, StackRules.decide(stackableElytra(2), SlotKind.STORAGE, settings).kind());
    }

    @Test
    void aDamagedElytraIsBlocked() {
        assertFalse(StackRules.isPristine(elytra(1, 1, "minecraft:damage"), settings));
        assertEquals(NONE, StackRules.decide(elytra(1, 1, "minecraft:damage"), SlotKind.STORAGE, settings).kind());
    }

    @Test
    void renamingOrRepairCostOrTrimBlocksGear() {
        for (String key : new String[]{"minecraft:custom_name", "minecraft:repair_cost", "minecraft:trim",
                "minecraft:dyed_color", "minecraft:custom_data"}) {
            assertFalse(StackRules.isPristine(elytra(1, 1, key), settings), key);
        }
    }

    @Test
    void aStackThatGetsDamagedOrRenamedSplitsOutOneChangedItemAndResetsTheRest() {
        Action action = StackRules.decide(stackableElytra(5, "minecraft:custom_name"), SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(1, action.keep());
        assertEquals(4, action.extras());
        assertTrue(action.extrasClean());
        assertEquals(Action.ExtrasForm.STACKABLE, action.extrasForm());
        assertEquals(16, action.maxStack());
    }

    @Test
    void twoEmptyShulkersOfOneColourStackButOneHoldingDirtDoesNot() {
        Action empty = StackRules.decide(shulker("minecraft:red_shulker_box", 1, 1, Set.of()), SlotKind.STORAGE, settings);
        assertEquals(MAKE_STACKABLE, empty.kind());
        assertEquals(64, empty.maxStack());
        assertEquals(Category.SHULKER,
                StackRules.category(shulker("minecraft:shulker_box", 1, 1, Set.of()), settings));

        ItemFacts withDirt = shulker("minecraft:red_shulker_box", 1, 1, Set.of("minecraft:container"));
        assertFalse(StackRules.isPristine(withDirt, settings));
        assertEquals(NONE, StackRules.decide(withDirt, SlotKind.STORAGE, settings).kind());
        assertFalse(StackRules.isPristine(
                shulker("minecraft:red_shulker_box", 1, 1, Set.of("minecraft:custom_name")), settings));
    }

    @Test
    void aFilledShulkerInAStackComesOutAsOneAndTheRestStayEmpty() {
        Set<String> patch = new HashSet<>(MARKER);
        patch.add("minecraft:container");
        Action action = StackRules.decide(shulker("minecraft:blue_shulker_box", 3, 64, patch), SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(1, action.keep());
        assertEquals(2, action.extras());
        assertTrue(action.extrasClean());
    }

    @Test
    void everyMinecartTypeStacksOnlyWithItsOwnType() {
        ItemFacts cart = new ItemFacts("minecraft:minecart", 1, false, 1, 1, Set.of());
        assertEquals(16, StackRules.decide(cart, SlotKind.STORAGE, settings).maxStack());
        for (String id : new String[]{"minecraft:chest_minecart", "minecraft:hopper_minecart",
                "minecraft:tnt_minecart", "minecraft:furnace_minecart"}) {
            assertEquals(Category.MINECART, StackRules.category(new ItemFacts(id, 1, false, 1, 1, Set.of()), settings));
        }
    }

    @Test
    void bundlesAndAlreadyStackableItemsAreLeftAlone() {
        assertEquals(Category.NONE, StackRules.category(
                new ItemFacts("minecraft:stone", 64, false, 1, 64, Set.of()), settings));
        assertEquals(Category.NONE, StackRules.category(
                new ItemFacts("minecraft:bundle", 1, false, 1, 1, Set.of()), settings));
        assertEquals(Category.NONE, StackRules.category(
                new ItemFacts("minecraft:honey_bottle", 16, false, 1, 16, Set.of()), settings));
    }

    @Test
    void wornOrUsedGearIsOneNormalItemAndTheRestStayStacked() {
        Action action = StackRules.decide(stackableElytra(4), SlotKind.IN_USE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(1, action.keep());
        assertEquals(3, action.extras());
        assertEquals(Action.ExtrasForm.SAME, action.extrasForm());
        assertFalse(action.extrasClean());
        // A single normal item being worn or used stays as it is.
        assertEquals(NONE, StackRules.decide(elytra(1, 1), SlotKind.IN_USE, settings).kind());
        // Shulker boxes aren't worn or used up, so the rule is only for gear.
        assertEquals(NONE, StackRules.decide(shulker("minecraft:shulker_box", 5, 64, MARKER), SlotKind.IN_USE,
                settings).kind());
    }

    @Test
    void handsKeepStacksButDontRestackASingleHeldItem() {
        assertEquals(NONE, StackRules.decide(stackableElytra(3), SlotKind.HAND, settings).kind());
        assertEquals(NONE, StackRules.decide(elytra(1, 1), SlotKind.HAND, settings).kind());
    }

    @Test
    void loweringTheStackSizeUpdatesStacksAndMovesTheOverflowOut() throws Exception {
        config.set("stacking.pristine_gear_max_stack", "8");
        Action action = StackRules.decide(stackableElytra(12), SlotKind.STORAGE, settings);
        assertEquals(SET_MAX, action.kind());
        assertEquals(8, action.maxStack());
        assertEquals(8, action.keep());
        assertEquals(4, action.extras());
    }

    @Test
    void turningAKindOffSplitsItsStacksIntoNormalSingles() throws Exception {
        config.set("stacking.enable_pristine_gear_stacking", "false");
        Action action = StackRules.decide(stackableElytra(3), SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(2, action.extras());
        assertEquals(Action.ExtrasForm.SINGLES, action.extrasForm());
        assertFalse(action.extrasClean());
        assertEquals(NONE, StackRules.decide(elytra(1, 1), SlotKind.STORAGE, settings).kind());
    }

    @Test
    void blacklistedItemsNeverStackAndExistingStacksSplit() throws Exception {
        config.set("stacking.blacklist_item_ids", "[\"minecraft:elytra\"]");
        assertEquals(NONE, StackRules.decide(elytra(1, 1), SlotKind.STORAGE, settings).kind());
        assertEquals(MAKE_NORMAL, StackRules.decide(stackableElytra(2), SlotKind.STORAGE, settings).kind());
    }

    @Test
    void matchingEnchantmentsStackByDefaultButNeverAfterAnAnvil() throws Exception {
        ItemFacts enchanted = elytra(1, 1, StackRules.ENCHANTMENTS);
        assertEquals(MAKE_STACKABLE, StackRules.decide(enchanted, SlotKind.STORAGE, settings).kind());
        config.set("stacking.allow_matching_enchanted_stacking", "false");
        assertEquals(NONE, StackRules.decide(enchanted, SlotKind.STORAGE, settings).kind());
        config.set("stacking.allow_matching_enchanted_stacking", "true");
        assertFalse(StackRules.isPristine(elytra(1, 1, StackRules.ENCHANTMENTS, StackRules.REPAIR_COST), settings));
        Action anvilled = StackRules.decide(stackableElytra(4, StackRules.ENCHANTMENTS, StackRules.REPAIR_COST),
                SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, anvilled.kind());
        assertFalse(anvilled.extrasKeep().contains(StackRules.ENCHANTMENTS));
    }

    @Test
    void anEnchantedStackSplitsOneForUseAndTheRestKeepTheirEnchantments() {
        Action use = StackRules.decide(stackableElytra(3, StackRules.ENCHANTMENTS), SlotKind.IN_USE, settings);
        assertEquals(MAKE_NORMAL, use.kind());
        assertEquals(1, use.keep());
        assertEquals(2, use.extras());
        assertEquals(Action.ExtrasForm.SAME, use.extrasForm());
        assertFalse(StackRules.isPristine(elytra(1, 1, StackRules.ENCHANTMENTS, "minecraft:damage"), settings));
        Action renamed = StackRules.decide(stackableElytra(4, StackRules.ENCHANTMENTS, "minecraft:custom_name"),
                SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, renamed.kind());
        assertTrue(renamed.extrasKeep().contains(StackRules.ENCHANTMENTS));
    }

    @Test
    void extraItemIdsStackLikeMinecarts() throws Exception {
        ItemFacts remote = new ItemFacts("somemod:remote", 1, false, 1, 1, Set.of());
        assertEquals(NONE, StackRules.decide(remote, SlotKind.STORAGE, settings).kind());
        config.set("stacking.extra_item_ids", "[\"somemod:remote\"]");
        assertEquals(16, StackRules.decide(remote, SlotKind.STORAGE, settings).maxStack());
        assertFalse(StackRules.isPristine(
                new ItemFacts("somemod:remote", 1, false, 1, 1, Set.of("minecraft:custom_data")), settings));
    }

    private static ItemFacts book(int count, int maxStack, String... patch) {
        return new ItemFacts("minecraft:enchanted_book", 1, false, count, maxStack, Set.of(patch));
    }

    @Test
    void identicalEnchantedBooksStackToSixteen() {
        Action action = StackRules.decide(book(1, 1, StackRules.STORED_ENCHANTMENTS), SlotKind.STORAGE, settings);
        assertEquals(MAKE_STACKABLE, action.kind());
        assertEquals(16, action.maxStack());
        assertEquals(Category.BOOK, StackRules.category(book(1, 1), settings));
        assertEquals(NONE, StackRules.decide(book(5, 16, StackRules.STORED_ENCHANTMENTS, StackRules.MAX_STACK_SIZE),
                SlotKind.STORAGE, settings).kind());
    }

    @Test
    void anvilMadeOrNamedBooksStaySingle() {
        assertFalse(StackRules.isPristine(book(1, 1, StackRules.STORED_ENCHANTMENTS, StackRules.REPAIR_COST), settings));
        assertFalse(StackRules.isPristine(book(1, 1, StackRules.STORED_ENCHANTMENTS, "minecraft:custom_name"), settings));
        Action action = StackRules.decide(book(4, 16, StackRules.STORED_ENCHANTMENTS, StackRules.MAX_STACK_SIZE,
                StackRules.REPAIR_COST), SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(3, action.extras());
        assertTrue(action.extrasClean());
    }

    @Test
    void anAnvilTakesOneBookFromAStackButHandsAndDispensersDont() {
        ItemFacts stack = book(6, 16, StackRules.STORED_ENCHANTMENTS, StackRules.MAX_STACK_SIZE);
        Action action = StackRules.decide(stack, SlotKind.WORKSTATION, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(5, action.extras());
        assertEquals(Action.ExtrasForm.SAME, action.extrasForm());
        assertEquals(NONE, StackRules.decide(stack, SlotKind.IN_USE, settings).kind());
        assertEquals(NONE, StackRules.decide(stack, SlotKind.HAND, settings).kind());
        // Gear in an anvil is split the same way.
        assertEquals(MAKE_NORMAL, StackRules.decide(stackableElytra(3), SlotKind.WORKSTATION, settings).kind());
    }

    @Test
    void turningBooksOffSplitsBookStacks() throws Exception {
        config.set("stacking.enable_enchanted_book_stacking", "false");
        Action action = StackRules.decide(book(3, 16, StackRules.STORED_ENCHANTMENTS, StackRules.MAX_STACK_SIZE),
                SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(Action.ExtrasForm.SINGLES, action.extrasForm());
        assertFalse(action.extrasClean());
    }

    @Test
    void enchantedGearStaysSingleWhenMatchingEnchantedStackingIsOff() throws Exception {
        config.set("stacking.allow_matching_enchanted_stacking", "false");
        assertFalse(StackRules.isPristine(elytra(1, 1, StackRules.ENCHANTMENTS), settings));
    }

    private static ItemFacts item(String id, int count, int maxStack, String... patch) {
        return new ItemFacts(id, 1, false, count, maxStack, Set.of(patch));
    }

    @Test
    void everyKindOnTheListStacksWhenPlain() {
        String[][] cases = {
                {"minecraft:potion", "POTION"}, {"minecraft:splash_potion", "POTION"},
                {"minecraft:lingering_potion", "POTION"}, {"minecraft:mushroom_stew", "STEW"},
                {"minecraft:suspicious_stew", "STEW"}, {"minecraft:beetroot_soup", "STEW"},
                {"minecraft:rabbit_stew", "STEW"}, {"minecraft:cake", "CAKE"},
                {"minecraft:water_bucket", "BUCKET"}, {"minecraft:lava_bucket", "BUCKET"},
                {"minecraft:milk_bucket", "BUCKET"}, {"minecraft:powder_snow_bucket", "BUCKET"},
                {"minecraft:axolotl_bucket", "BUCKET"}, {"minecraft:tadpole_bucket", "BUCKET"},
                {"minecraft:oak_boat", "BOAT"}, {"minecraft:cherry_chest_boat", "BOAT"},
                {"minecraft:bamboo_raft", "BOAT"}, {"minecraft:bamboo_chest_raft", "BOAT"},
                {"minecraft:chest_minecart", "MINECART"}, {"minecraft:tnt_minecart", "MINECART"},
                {"minecraft:command_block_minecart", "MINECART"}, {"minecraft:writable_book", "BOOK_AND_QUILL"},
                {"minecraft:saddle", "HORSE_GEAR"}, {"minecraft:diamond_horse_armor", "HORSE_GEAR"},
                {"minecraft:red_bed", "BED"}, {"minecraft:totem_of_undying", "TOTEM"},
                {"minecraft:music_disc_pigstep", "MUSIC_DISC"}, {"minecraft:music_disc_5", "MUSIC_DISC"},
                {"minecraft:goat_horn", "GOAT_HORN"}, {"minecraft:spyglass", "SPYGLASS"}};
        for (String[] c : cases) {
            ItemFacts facts = item(c[0], 1, 1);
            assertEquals(Category.valueOf(c[1]), StackRules.category(facts, settings), c[0]);
            Action action = StackRules.decide(facts, SlotKind.STORAGE, settings);
            assertEquals(MAKE_STACKABLE, action.kind(), c[0]);
            assertEquals(16, action.maxStack(), c[0]);
        }
        assertEquals(Category.NONE, StackRules.category(item("minecraft:bundle", 1, 1), settings));
        assertEquals(Category.NONE, StackRules.category(item("minecraft:written_book", 1, 1), settings));
    }

    @Test
    void potionsBucketsStewsAndHornsStackByWhatTheyHold() {
        assertTrue(StackRules.isPristine(item("minecraft:potion", 1, 1, "minecraft:potion_contents"), settings));
        assertTrue(StackRules.isPristine(item("minecraft:suspicious_stew", 1, 1, "minecraft:suspicious_stew_effects"),
                settings));
        assertTrue(StackRules.isPristine(item("minecraft:goat_horn", 1, 1, "minecraft:instrument"), settings));
        assertTrue(StackRules.isPristine(item("minecraft:axolotl_bucket", 1, 1, "minecraft:bucket_entity_data",
                "minecraft:axolotl/variant"), settings));
        // A name or custom data is a change, not what the item is.
        assertFalse(StackRules.isPristine(item("minecraft:potion", 1, 1, "minecraft:potion_contents",
                "minecraft:custom_name"), settings));
        assertFalse(StackRules.isPristine(item("minecraft:cake", 1, 1, "minecraft:custom_data"), settings));
        // Identity data belongs to its own kind only.
        assertFalse(StackRules.isPristine(item("minecraft:spyglass", 1, 1, "minecraft:potion_contents"), settings));
    }

    @Test
    void aWrittenBookAndQuillStaysSingle() {
        assertFalse(StackRules.isPristine(item("minecraft:writable_book", 1, 1, "minecraft:writable_book_content"),
                settings));
    }

    @Test
    void renamingAPotionStackKeepsThePotionOnTheRest() {
        Action action = StackRules.decide(item("minecraft:potion", 4, 16, StackRules.MAX_STACK_SIZE,
                "minecraft:potion_contents", "minecraft:custom_name"), SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(3, action.extras());
        assertTrue(action.extrasClean());
        assertEquals(Set.of("minecraft:potion_contents"), action.extrasKeep());
    }

    @Test
    void powderSnowAndBookAndQuillSplitOffOneWhenUsed() {
        Action snow = StackRules.decide(item("minecraft:powder_snow_bucket", 3, 16, StackRules.MAX_STACK_SIZE),
                SlotKind.USE, settings);
        assertEquals(MAKE_NORMAL, snow.kind());
        assertEquals(2, snow.extras());
        assertEquals(Action.ExtrasForm.SAME, snow.extrasForm());
        assertEquals(MAKE_NORMAL, StackRules.decide(item("minecraft:writable_book", 2, 16, StackRules.MAX_STACK_SIZE),
                SlotKind.USE, settings).kind());
        // Water buckets, potions and stews hand back the leftover themselves, so they stay stacked.
        assertEquals(NONE, StackRules.decide(item("minecraft:water_bucket", 3, 16, StackRules.MAX_STACK_SIZE),
                SlotKind.USE, settings).kind());
        assertEquals(NONE, StackRules.decide(item("minecraft:potion", 3, 16, StackRules.MAX_STACK_SIZE,
                "minecraft:potion_contents"), SlotKind.USE, settings).kind());
    }

    @Test
    void aFurnaceBurnsOneFilledBucketAtATime() {
        Action action = StackRules.decide(item("minecraft:lava_bucket", 5, 16, StackRules.MAX_STACK_SIZE),
                SlotKind.FUEL, settings);
        assertEquals(MAKE_NORMAL, action.kind());
        assertEquals(4, action.extras());
        assertEquals(NONE, StackRules.decide(item("minecraft:coal", 5, 64), SlotKind.FUEL, settings).kind());
    }

    @Test
    void eachKindHasItsOwnSwitchAndSize() throws Exception {
        config.set("stacking.enable_potion_stacking", "false");
        config.set("stacking.boat_max_stack", "4");
        assertEquals(NONE, StackRules.decide(item("minecraft:potion", 1, 1, "minecraft:potion_contents"),
                SlotKind.STORAGE, settings).kind());
        assertEquals(4, StackRules.decide(item("minecraft:oak_boat", 1, 1), SlotKind.STORAGE, settings).maxStack());
        assertEquals(16, StackRules.decide(item("minecraft:red_bed", 1, 1), SlotKind.STORAGE, settings).maxStack());
    }

    @Test
    void aHalfMadeStackableFormIsRepaired() {
        ItemFacts partial = elytra(2, 16, StackRules.MAX_STACK_SIZE);
        Action action = StackRules.decide(partial, SlotKind.STORAGE, settings);
        assertEquals(SET_MAX, action.kind());
        assertEquals(2, action.keep());
    }
}
