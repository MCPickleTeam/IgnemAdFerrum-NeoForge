# Ignem Ad Ferrum

**Version:** 0.5.80 | **License:** [Pickle License](LICENSE.md) — code by Pickle.jar, the World of Terrumbra by Lyhvyn Maryn

A Renaissance-era survival mod for Minecraft (NeoForge 26.1.2). Think Kingdom Come: Deliverance-ish combat and smithing,
done in the world instead of crafting windows. Almost everything can be turned off if it's too much for you.

---

## For Players

### What's in it

**Combat** — KCD-style: directional blows, guard, stamina, armour in layers (shirt, mail, plate...), body parts,
wounds and bleeding, skills and perks, bandits on the roads.

**Smithing, in the world**
- bloomery for ore → bloom, forge with a bellows, tongs for hot stuff, anvil and hammer, quench tub (or any water cauldron)
- the anvil's grade follows *your* aim: hit the mark, keep the rhythm. a master hammering anywhere makes junk
- plates, rods, nails, wire, guards, blades, heads; re-forge a bad part with a couple of nuggets
- alloys in crucibles (bronze, brass, bell bronze, billon, sterling silver) in proper proportions
- forge bed of coal over ash, dig it out with a shovel; coal smoulders down, it doesn't just die

**Modular tools and weapons** — on the assembly bench: a head (pick, axe, hatchet, broad axe, hammer, war hammer, shovel, hoe,
swords, dagger, spear, mace...), a handle you carve yourself (short grip / handle / haft), a guard on blades, a binding
(wedge, rivets, twine) and a wrap. every part keeps its own quality; mix anything (a long sword on a haft? sure).
swords look LOTR-ish and have proper lengths; in hand they use large 32px sheets.
to start, before a forge: flint heads (axe, pick, hoe, hammer) knapped on the same bench, lashed onto a carved handle.
vanilla tools, weapons and armour are gone.

**Armour** — mail per metal, plate armour three ways (shaped at the anvil, riveted coat of plates, Moremian), fittings
(mail at the joints, lining) you can see on it. old armour is stripped at the bench and burnt back to its parts in the forge.

**Rust** — bandits and mobs carry rusty modular junk; take it apart, re-forge the blade, the rust's gone.

**The bench** — left half is a plain workbench (Tab at the bench switches workbench / assembly), right half assembles.
the bench is crafted 2x2 in the inventory's crafting tab; the vanilla crafting table is gone.

**For modpacks and addons** — vanilla changes can be switched off (`vanilla_changes: false`), the KCD fight too; [CHANGELOG.md](CHANGELOG.md).

**Inventory** — what you carry is limited (hands + a pouch). modes change only the slots: Hard 5+7, Standard 9+9, Casual 9+9+9.

### Settings

`N` opens the IAF menu → Settings (or Mods → Ignem Ad Ferrum → Config). Three tabs:
- **Map** and **Look** — yours only (map style, HUD, station camera lean, grade gleam, dirt on clothes, smoke)
- **Server** — gameplay switches (stamina, wounds, dirt, carrying, skills, knowledge, aiming at the anvil, cooling metal, weapon
  blood, directional combat, body-part aiming, layer rules, map fog), inventory size, interaction timing.
  only the world's owner or an operator can change these

Every world has its own gameplay settings: `<world>/serverconfig/ignemadferrum/gameplay.yml`, `timing.yml`.
A new world copies them once from `config/ignemadferrum/`, so modpacks put their defaults there.
For the whole game, only in `config/ignemadferrum/`: `ores.yml` and in `gameplay.yml` `vanilla_changes`, `vanilla_substitutes`,
`block_stack_size`, `hearth_light`, food tints.

### Interaction timing

Opening chests, working at stations etc takes a moment: hold right-click till the ring fills.
`/iaf interaction status`; `/iaf interaction reload` and `/iaf config reload` (ops) re-read this world's timing.yml and gameplay.yml.

### Dependencies

- **Minecraft** 26.1.2 (NeoForge 26.1.2)
- **Java** 25
- **MagicUtils** 1.27.4+java25 — comes inside the IAF jar, nothing to install

---

## For Developers

### Build

```bash
gradlew.bat build
```

Output: `build/libs/iaf-0.5.67.jar`

On a release: bump `mod_version` in `gradle.properties` and add the version to `update.json` (the launcher update check reads it from GitHub).

### Creating Addons

Ignem Ad Ferrum uses **DataCraft** — a library for declarative block and item catalog descriptions. Addons need only textures and simple enum catalogs; DataCraft automatically generates blockstates, recipes, loot tables, and creative tabs.

### Addon Structure

```
myaddon/
├── build.gradle
├── src/main/
│   ├── java/net/example/myaddon/
│   │   ├── MyAddon.java              # main mod class
│   │   └── catalog/
│   │       ├── MyBlocks.java         # block catalog (enum)
│   │       ├── MyOres.java           # ore catalog (enum)
│   │       └── MyItems.java          # item catalog (enum)
│   └── resources/
│       ├── assets/myaddon/
│       │   ├── lang/en_us.json       # localizations
│       │   └── textures/
│       │       ├── block/            # block textures
│       │       └── item/             # item textures
│       └── META-INF/neoforge.mods.toml
```

**Note:** You do NOT need to write blockstates, recipes, or loot tables — DataCraft generates them automatically.

### Addon build.gradle

```groovy
plugins {
    id 'java-library'
    id 'net.neoforged.moddev' version '2.0.148'
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

repositories {
    mavenCentral()
    maven { url 'https://maven.theroer.dev/releases' }
    // DataCraft from the IAF checkout (its in-project maven repo)
    maven { url = file('../IAF/libs/maven'); metadataSources { artifact() } }
}

dependencies {
    // DataCraft ships inside IAF as a nested jar (jarJar). compiling against it is enough; if you want your addon to
    // carry it too, jarJar it with a range - NeoForge keeps one copy, the newest, so there is no clash
    compileOnly "dev.theroer:datacraft:0.1.6"
    compileOnly "dev.theroer:datacraft-neoforge:0.1.6"
    // jarJar("dev.theroer:datacraft") { version { strictly "[0.1.6,0.2)"; prefer "0.1.6" } }

    // IAF itself (its API: timer bindings, events in net.picklejar.ignemadferrum.api)
    compileOnly files('../IAF/build/libs/iaf-0.5.67.jar')

    // MagicUtils comes nested inside IAF too (jarJar); compile against it only if you use it
    compileOnly 'dev.ua.theroer:magicutils-neoforge-bundle:1.27.4+java25'
}
```

and in your `neoforge.mods.toml` depend on IAF (`modId="iaf"`, `type="required"`), so it's loaded first.

### Step 1: Block Catalog

```java
package net.example.myaddon.catalog;

import dev.theroer.datacraft.common.catalog.blocks.BlockCatalogEntry;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockType;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import java.util.List;

public final class MyBlocks {

    private static final CreativeTabEntry TAB = new CreativeTabEntry("myaddon:myaddon_blocks");
    private static final List<CreativeTabEntry> TABS = List.of(TAB);

    public enum Entry implements BlockCatalogEntry.Data {
        // Natural stone with ore host — ores will appear on it
        MY_STONE("my_stone", BlockType.NATURAL_STONE, true),

        // Artificial stone (bricks) — no ore host
        MY_BRICKS("my_bricks", BlockType.ARTIFICIAL_STONE, "minecraft:stone_bricks"),

        // Wooden planks — full wood-derived shapes
        MY_WOOD("my_wood", BlockType.PLANKS, "minecraft:oak_planks"),

        // Simple block — no derived shapes
        MY_DIRT("my_dirt", BlockType.SIMPLE, "minecraft:dirt");

        private final String id;
        private final BlockType type;
        private final String baseBlock;
        private final boolean isOreHost;

        Entry(String id, BlockType type) {
            this(id, type, type.defaultBaseBlock(), false);
        }

        Entry(String id, BlockType type, String baseBlock) {
            this(id, type, baseBlock, false);
        }

        Entry(String id, BlockType type, boolean isOreHost) {
            this(id, type, type.defaultBaseBlock(), isOreHost);
        }

        Entry(String id, BlockType type, String baseBlock, boolean isOreHost) {
            this.id = id;
            this.type = type;
            this.baseBlock = baseBlock;
            this.isOreHost = isOreHost;
        }

        @Override public String id() { return id; }
        @Override public BlockType type() { return type; }
        @Override public String baseBlock() { return baseBlock; }
        @Override public boolean isOreHost() { return isOreHost; }

        public BlockEntry toEntry() {
            return BlockCatalogEntry.build(this, TABS);
        }
    }
}
```

### Step 2: Ore Catalog

Ores automatically expand onto all registered ore hosts (vanilla + custom from all mods):

```java
package net.example.myaddon.catalog;

import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import java.util.List;

public final class MyOres {

    private static final CreativeTabEntry TAB = new CreativeTabEntry("myaddon:myaddon_ores");
    private static final List<CreativeTabEntry> TABS = List.of(TAB);

    public enum Entry {
        MY_ORE("my_ore", "myaddon:my_ingot", 0.7f, 200, 100);

        private final String id;
        private final String smeltResult;
        private final float exp;
        private final int smeltTime;
        private final int blastTime;

        Entry(String id, String smeltResult, float exp, int smeltTime, int blastTime) {
            this.id = id;
            this.smeltResult = smeltResult;
            this.exp = exp;
            this.smeltTime = smeltTime;
            this.blastTime = blastTime;
        }

        public BlockEntry toEntry() {
            return BlockPresets.ore(id)
                    .creativeTabs(TABS)
                    .smelting(id, smeltResult, exp, smeltTime, blastTime)
                    .build();
        }
    }
}
```

**Note:** `BlockPresets.ore(id)` without explicit hosts means "expand onto ALL registered ore hosts." This includes vanilla stones, IAF custom stones (red_slate, grey_granite), and any custom stones from other addons.

### Step 3: Item Catalog

```java
package net.example.myaddon.catalog;

import dev.theroer.datacraft.common.catalog.items.ItemCatalogEntry;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ItemType;
import dev.theroer.datacraft.common.spec.ToolTier;
import java.util.List;

public final class MyItems {

    private static final CreativeTabEntry TAB = new CreativeTabEntry("myaddon:myaddon_items");
    private static final List<CreativeTabEntry> TABS = List.of(TAB);

    public enum Entry implements ItemCatalogEntry.Data {
        MY_INGOT("my_ingot", ItemType.MATERIAL),
        MY_SWORD("my_sword", ItemType.WEAPON, ToolTier.IRON, 3.0f, -2.4f);

        private final String id;
        private final ItemType type;
        private final ToolTier tier;
        private final float attackDamage;
        private final float attackSpeed;

        Entry(String id, ItemType type) {
            this(id, type, ToolTier.NONE, 0.0f, 0.0f);
        }

        Entry(String id, ItemType type, ToolTier tier, float attackDamage, float attackSpeed) {
            this.id = id;
            this.type = type;
            this.tier = tier;
            this.attackDamage = attackDamage;
            this.attackSpeed = attackSpeed;
        }

        @Override public String id() { return id; }
        @Override public ItemType type() { return type; }
        @Override public ToolTier tier() { return tier; }
        @Override public float attackDamage() { return attackDamage; }
        @Override public float attackSpeed() { return attackSpeed; }

        public ItemEntry toItemEntry() {
            return ItemCatalogEntry.build(this, TABS);
        }
    }
}
```

### Step 4: Main Mod Class

```java
package net.example.myaddon;

import dev.theroer.datacraft.neoforge.api.DataCraftAddon;
import net.example.myaddon.catalog.MyBlocks;
import net.example.myaddon.catalog.MyOres;
import net.example.myaddon.catalog.MyItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("myaddon")
public class MyAddon {

    private static final DataCraftAddon ADDON = new DataCraftAddon("myaddon");

    public MyAddon(IEventBus modEventBus) {
        // Register all blocks
        for (MyBlocks.Entry entry : MyBlocks.Entry.values()) {
            ADDON.registerBlock(entry.toEntry());
        }
        // Register all ores
        for (MyOres.Entry entry : MyOres.Entry.values()) {
            ADDON.registerBlock(entry.toEntry());
        }
        // Register all items
        for (MyItems.Entry entry : MyItems.Entry.values()) {
            ADDON.registerItem(entry.toItemEntry());
        }
        // Register with NeoForge event bus
        ADDON.register(modEventBus);
    }
}
```

### Step 5: Textures

Add textures to `src/main/resources/assets/myaddon/textures/`:

```
assets/myaddon/textures/
├── block/
│   ├── my_stone.png
│   ├── my_bricks.png
│   ├── my_wood.png
│   ├── my_ore.png          # transparent overlay texture for ores
│   └── ...
└── item/
    ├── my_ingot.png
    └── my_sword.png
```

**For ores:** you only need one transparent overlay texture. DataCraft automatically generates all stone variants by layering your ore texture on top of the base stone texture.

### Step 6: Localizations

`src/main/resources/assets/myaddon/lang/en_us.json`:

```json
{
  "block.myaddon.my_stone": "My Stone",
  "block.myaddon.my_stone_slab": "My Stone Slab",
  "block.myaddon.my_stone_stairs": "My Stone Stairs",
  "block.myaddon.my_stone_wall": "My Stone Wall",
  "block.myaddon.my_stone_button": "My Stone Button",
  "block.myaddon.my_stone_pressure_plate": "My Stone Pressure Plate",
  "block.myaddon.my_bricks": "My Bricks",
  "block.myaddon.my_wood": "My Wood",
  "block.myaddon.my_ore": "My Ore",
  "item.myaddon.my_ingot": "My Ingot",
  "item.myaddon.my_sword": "My Sword",
  "creativetab.myaddon.myaddon_blocks": "My Addon Blocks",
  "creativetab.myaddon.myaddon_ores": "My Addon Ores",
  "creativetab.myaddon.myaddon_items": "My Addon Items"
}
```

### Step 7: neoforge.mods.toml

```toml
modLoader="javafml"
loaderVersion="[4,)"
license="MIT"   # your addon, your license (Pickle License A2: addons may copy IAF code freely)

[[mods]]
modId="myaddon"
version="1.0.0"
displayName="My Addon"
description="An addon for Ignem Ad Ferrum"

[[dependencies.myaddon]]
modId="magicutils"
mandatory=true
versionRange="[1.27.4,)"
ordering="NONE"
side="BOTH"
```

---

## API Reference

### `DataCraftAddon(String modId)`
Main entry point for addons. Handles block/item registration and NeoForge event integration.

```java
DataCraftAddon addon = new DataCraftAddon("myaddon");
addon.registerBlock(entry);
addon.registerItem(entry);
addon.register(modEventBus);
```

### `BlockCatalogEntry.Data`
Interface for block enum data. Implement this in your enum and call `BlockCatalogEntry.build(data, tabs)`.

### `ItemCatalogEntry.Data`
Interface for item enum data. Implement this in your enum and call `ItemCatalogEntry.build(data, tabs)`.

### `BlockType`
Enum that determines derived shapes: `NATURAL_STONE`, `ARTIFICIAL_STONE`, `PLANKS`, `LOG`, `COLUMN`, `SIMPLE`, `ORE`.

### `OreHostRegistry`
- `getAll()` — all registered ore hosts
- `register(OverlayHostSpec)` — add a custom ore host
- `scanForOreHosts()` — scan BlockRegistry for `isOreHost` blocks
- `getOreVariants(String oreId)` — get all variant IDs for an ore

### `BlockPresets`
- `ore(String id)` — ore that expands onto all registered hosts
- `baseNaturalStone(id, baseBlock, tier, hardness, resistance)` — base stone with ore host
- `naturalStone(id, baseBlock, tier, hardness, resistance)` — decorative stone without ore host
- `artificialStone(id, baseBlock, tier, hardness, resistance)` — bricks/tiles
- `DEFAULT_ORE_HOSTS` — pre-registered vanilla stone hosts

### `ItemPresets`
- `material(id, tabs)` — material item (ingot, plate)
- `weapon(id, tier, damage, speed, tabs)` — weapon
- `food(id, nutrition, saturation, isMeat, tabs)` — food

## Configuration

The mod uses MagicUtils for configuration. Configs are YAML: defaults in `config/ignemadferrum/`, each world's own in `<world>/serverconfig/ignemadferrum/`.

To view configuration in-game, use the `/magicutils config` command.

## Diagnostics

To check the mod's status, use `/magicutils diagnostics`.

## Additional Resources

- NeoForge Documentation: https://docs.neoforged.net/
- NeoForged Discord: https://discord.neoforged.net/
- MagicUtils Documentation: https://magicutils.theroer.dev/docs

## How it's made

We don't hide it: an AI agent, Claude (Claude Code by Anthropic), helped make this mod, working under the team's
direction and review. It did the most work where a person would drown in volume: the universal generators (worldgen,
textures, data packs) and crunching huge amounts of data. Everything it made was checked and tested in game by us.

The world of Terrumbra, the idea, the game design, the rules, the lore, the names and the art direction are ours.

We know some players are put off by AI being used at all. That's exactly why we say it openly: we'd rather you judge
the mod by its world and its idea, by what it means and how it feels, than by whether AI touched it.

## License

[Pickle License 1.0](LICENSE.md), in short:
- **code and assets** (Pickle.jar, DataCraft too): read, learn, use in modpacks (free to download), fork and build
  your own (not sold, marked unofficial). donations, Patreon, platform rewards and ads are fine everywhere. **Addons** may copy any of it freely, no strings
- **the World of Terrumbra** (Lyhvyn Maryn): fan works welcome (non-commercial, credited, not presented as canon);
  canon is the author's call
- **third-party parts** stay their authors' under their own licenses: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
