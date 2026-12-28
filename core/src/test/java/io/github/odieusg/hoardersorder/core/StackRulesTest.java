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
                "minecraft:dyed_color", "minecraft:custom_data", "minecraft:enchantments"}) {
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
    void emptyMinecartsStackButOccupiedCartsNeverDo() {
        ItemFacts cart = new ItemFacts("minecraft:minecart", 1, false, 1, 1, Set.of());
        assertEquals(16, StackRules.decide(cart, SlotKind.STORAGE, settings).maxStack());
        for (String id : new String[]{"minecraft:chest_minecart", "minecraft:hopper_minecart",
                "minecraft:tnt_minecart", "minecraft:furnace_minecart"}) {
            assertEquals(Category.NONE, StackRules.category(new ItemFacts(id, 1, false, 1, 1, Set.of()), settings));
        }
    }

    @Test
    void potionsAndAlreadyStackableItemsAreLeftAlone() {
        assertEquals(Category.NONE, StackRules.category(
                new ItemFacts("minecraft:potion", 1, false, 1, 1, Set.of("minecraft:potion_contents")), settings));
        assertEquals(Category.NONE, StackRules.category(
                new ItemFacts("minecraft:stone", 64, false, 1, 64, Set.of()), settings));
        assertEquals(Category.NONE, StackRules.category(
                new ItemFacts("minecraft:bundle", 1, false, 1, 1, Set.of()), settings));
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
    void matchingEnchantmentsStackOnlyWhenAllowedAndNeverAfterAnAnvil() throws Exception {
        ItemFacts enchanted = elytra(1, 1, StackRules.ENCHANTMENTS);
        assertEquals(NONE, StackRules.decide(enchanted, SlotKind.STORAGE, settings).kind());
        config.set("stacking.allow_matching_enchanted_stacking", "true");
        assertEquals(MAKE_STACKABLE, StackRules.decide(enchanted, SlotKind.STORAGE, settings).kind());
        assertFalse(StackRules.isPristine(elytra(1, 1, StackRules.ENCHANTMENTS, StackRules.REPAIR_COST), settings));
        Action anvilled = StackRules.decide(stackableElytra(4, StackRules.ENCHANTMENTS, StackRules.REPAIR_COST),
                SlotKind.STORAGE, settings);
        assertEquals(MAKE_NORMAL, anvilled.kind());
        assertFalse(anvilled.extrasKeepEnchantments());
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

    @Test
    void aHalfMadeStackableFormIsRepaired() {
        ItemFacts partial = elytra(2, 16, StackRules.MAX_STACK_SIZE);
        Action action = StackRules.decide(partial, SlotKind.STORAGE, settings);
        assertEquals(SET_MAX, action.kind());
        assertEquals(2, action.keep());
    }
}
