# Hoarder's Order

A Minecraft mod for Paper, Fabric, NeoForge and Forge (Minecraft 1.21.1 to 26.4.1). Normally unstackable items
stack while they are pristine, empty and unchanged: spare elytra, armor and tools, empty shulker boxes, empty
minecarts. The moment one gains wear, contents, enchantments or a name, it is a single item again.

On a server, players don't need to install anything. The Fabric, NeoForge and Forge builds can also be installed
on the client for single-player worlds.

## What stacks

| Kind | Stacks when | Stays single when | Default stack |
|---|---|---|---|
| Gear: anything with durability (tools, weapons, armor, elytra, shields, bows, tridents...) | undamaged, no name, no repair cost, no enchantments, no trim, dye, lore or custom data | any of those changes | 16 |
| Shulker boxes | empty, no name; only the same colour stacks together | anything inside, a name, a lock or loot table | 64 |
| Empty minecarts | plain minecart, untouched | chest, hopper, TNT, furnace and command block minecarts never stack | 16 |
| Items in `extra_item_ids` | untouched (for unlinked redstone parts and remotes from other mods) | any stored link, coordinates, frequency or custom data | 16 (minecart setting) |

Potions, suspicious stews, bundles and everything else that is normally unstackable are left alone.

How it behaves in play:

- **Equip and use:** right-clicking a stack of 3 elytra puts 1 on and leaves 2 in your hand. Using a stacked tool,
  weapon or shield (mining, attacking, shooting, shearing) uses one: it takes the wear and stays in your hand, and
  the rest of the stack moves to your inventory.
- **Changes split off one item:** renaming, enchanting or damaging a stack (even by command) leaves one changed item;
  the others stay stacked and untouched, so nothing is duplicated.
- **Anvil, grindstone, smithing and enchanting tables** take one item from a stack and give the rest back, so a
  repair or enchant never covers a whole stack.
- **Shulker boxes:** placing one from a stack uses one. Mining an empty one gives the stackable kind back; mining a
  filled one gives a single box with everything inside.
- **Hoppers, droppers and dispensers** move and place one at a time (a dispenser above a rail places one minecart
  from a stack). Stacked gear in a dispenser becomes normal single items before it fires, so shears and flint and
  steel wear out normally. Comparators read stacked items against their new stack size, as vanilla does.
- **Existing items:** items made before the mod was added become stackable as they're picked up, sit in a player's
  inventory, or are seen in a chest, barrel, shulker box, hopper or dispenser that a player opens.

## Configuration

Fabric, NeoForge and Forge create `config/hoardersorder.toml`. Paper creates `plugins/HoardersOrder/config.toml`.
Operators can change any value in game with `/hoardersorder set stacking.<key> <value>` (saved to the file) and
reload the file with `/hoardersorder reload`. `/hoardersorder check` describes the item in your hand.

| Key | Default | Meaning |
|---|---|---|
| `enable_pristine_gear_stacking` | `true` | Let pristine gear stack |
| `pristine_gear_max_stack` | `16` | Stack size for gear (1 to 99) |
| `allow_matching_enchanted_stacking` | `false` | Also stack gear with exactly matching enchantments (never after an anvil) |
| `enable_empty_shulker_stacking` | `true` | Let empty shulker boxes stack |
| `empty_shulker_max_stack` | `64` | Stack size for empty shulker boxes |
| `enable_empty_minecart_stacking` | `true` | Let empty minecarts (and `extra_item_ids`) stack |
| `empty_minecart_max_stack` | `16` | Stack size for minecarts and `extra_item_ids` |
| `blacklist_item_ids` | `[]` | Item ids that never stack |
| `extra_item_ids` | `[]` | Other unstackable item ids that stack while untouched |
| `check_interval_ticks` | `1` | Ticks between inventory checks (raise it on very busy servers) |

Turning a kind off, lowering a stack size or blacklisting an item splits existing stacks as they're next touched.

**Before removing the mod:** stacked gear has no durability while it's stacked (Minecraft refuses to save an item
that both stacks and wears). Set the `enable_*` keys to `false` and let players open their inventories and storage
first, so stacks go back to normal items; otherwise leftover stacks keep no durability.

## How it works

The rules live in `core` (`StackRules`, `StackSettings`, `StackOps`) and use no Minecraft classes, so the same code
runs on every platform and can move into a bigger mod unchanged. The name and id are set once in
`gradle.properties`.

A stack is made stackable per item stack, server-side: it gets the `minecraft:max_stack_size` data component, and
gear also has its `minecraft:max_damage` removed. Vanilla clients read that component, so they show and move
stacks correctly with nothing installed. The hooks:

| Hook | Fabric, NeoForge, Forge (shared mixins in `src/shared`) | Paper (`paper/`) |
|---|---|---|
| Inventory pass (players, open storage, worn gear, anvil inputs) | `MinecraftServerTickMixin` -> `Normalizer` | scheduler task -> `PaperNormalizer` |
| Dropped items become stackable | `ItemEntityMixin` (`ItemEntity.setItem`) | `ItemSpawnEvent` |
| One item splits off just before it takes wear | `ItemStackWearMixin` (`ItemStack.hurtAndBreak`) | interact, attack and mob-hurt events, one step earlier |
| Dispensers split stacked gear before firing | `DispenserBlockMixin` | `BlockPreDispenseEvent` |

Paper's API can't remove a component on every version, so `Nms` reaches Minecraft's item stacks by their Mojang
names (Paper runs with them since 1.20.5). If that ever fails on a new Paper build, the plugin logs it and turns
stacking off rather than guessing.

## Expected conflicts with storage and automation mods

These follow from how each mod stores items; they have not been tested in game.

- **AE2:** stores items by item and components, so a stackable and a normal copy of the same pristine item show
  as two entries in a terminal. Taking either out works; the inventory pass makes them one kind again.
  Patterns that ask for exact components may need both.
- **Functional Storage:** a drawer locks to the exact item it first holds, so stackable and normal copies need
  separate drawers. Capacity follows the item's stack size, so stacked gear gets small drawers.
- **Sophisticated Storage and Backpacks:** their own screens aren't part of the inventory pass, so items keep the
  form they went in with. Stack upgrades multiply the new stack size.
- **Create:** deployers using stacked tools split one off like a player; the rest goes to the deployer's overflow
  and is pushed out. Filters set to match components treat the two forms as different items.
- **Any mod** that compares items by their components sees a stackable and a normal copy as different items until
  one of them is normalised (picked up, opened in a chest, dropped).

Hoppers moving a normal item into a chest of stacked ones don't merge them until a player opens that chest.

## Downloads

Every jar is attached to the [GitHub releases](https://github.com/OdieusG/Hoarders_Order/releases). Pick the one for
your server type and Minecraft version; each jar's name says both, for example
`hoardersorder-paper-0.1.0+1.21.1-26.4.1.jar` or `hoardersorder-fabric-0.1.0+26.4-26.4.1.jar`. Each release also has
a zip per server type and one with every jar, each with a readme saying which jar fits which version.

- **Paper:** put the jar in the server's `plugins` folder (one jar covers 1.21.1 to 26.4.1).
- **Fabric:** put the jar in `mods`, together with Fabric API for the same Minecraft version. Needs Fabric Loader
  0.20.1 or newer.
- **NeoForge / Forge:** put the jar in `mods`.

Minecraft 1.21.x servers run on Java 21; 26.x servers need Java 25.

## Building and testing

`./gradlew release` builds every jar into `build/release` (needs Java 21 and 25). `./gradlew :core:test` runs the
rule tests. `testing/` holds the server checks: `testing/matrix.sh fabric 1.21.1 26.4.1` starts each test server,
checks dropped items, mined shulker boxes, dispensers and config commands over RCON, and on versions mineflayer
supports has a bot player check merging, equipping, mining, attacking, renaming, chests and shulker placement.
