# Ignem Ad Ferrum

**Version:** 0.1.0 | **License:** [Apache 2.0](LICENSE.md)

A medieval Minecraft mod with configurable mechanics and addon support.

---

## For Players

### What's Included

**Ores** — Tin, silver, and poor variants of iron, copper, and gold. Ores appear on all stone types including vanilla stones (stone, diorite, granite, andesite, tuff, deepslate, basalt, blackstone, netherrack, end_stone) and custom IAF stones (red slate, grey granite).

**Building Blocks** — Four stone families (red slate, alabaster, grey granite, autumn slate), each with:
- Natural stone with slabs, stairs, walls, buttons, and pressure plates
- Polished variants with slabs, stairs, and walls
- Bricks and tiles with slabs, stairs, and walls
- Mossy and cracked variants
- Columns with decorative side/end textures

**Wood** — Rotten log with full wood-derived shapes (slabs, stairs, fence, fence gate, buttons, pressure plates, doors, trapdoors).

**Items** — Medieval-style ingredients (ingots, plates, chains, springs, wire), weapons (Iron Messer, Steel Zweihander), and food (Cattail Root).

### Dependencies

- **Minecraft** 1.21.10 (NeoForge 26.1.2)
- **Java** 25
- **MagicUtils** 1.27.4+java25 — place this JAR in your `mods/` folder alongside IAF

### Configuration

Ore generation and other settings are configurable via MagicUtils. In-game, use:

- `/magicutils config` — view and edit configuration
- `/magicutils diagnostics` — check mod status

Config files are stored in `config/iaf/` (YAML format).

### Creative Tabs

The mod adds 5 creative tabs: Ores, Blocks, Ingredients, Food, and Combat.

### Interaction Timing

Opening chests, furnaces, crafting tables, and other blocks takes time. Hold right-click to start a progress ring around your crosshair. When the ring fills, the action completes. Release the button or look away to cancel.

**Configured blocks:** Chests, trapped chests, ender chests, barrels, shulker boxes, furnaces, crafting tables, anvils, and beds.

**Configuration:** Timing settings are in `config/iaf/timing.yml`. You can enable/disable the module, adjust durations per block, and set a global multiplier. Changes take effect after `/iaf interaction reload`.

**Commands:**
- `/iaf interaction status` — list all blocks with timers (paginated, 12 per page)
- `/iaf interaction reload` — reload timing configuration

If the module is disabled, blocks open instantly as in vanilla Minecraft.

---

## For Developers

### Build

```bash
gradlew.bat build
```

Output: `build/libs/iaf-0.1.0.jar`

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
}

configurations {
    embeddedRuntime
}

dependencies {
    // DataCraft — from IAF libs
    compileOnly files('../IAF/libs/datacraft-0.1.0.jar', '../IAF/libs/datacraft-neoforge-0.1.0.jar')
    add('embeddedRuntime', files('../IAF/libs/datacraft-0.1.0.jar', '../IAF/libs/datacraft-neoforge-0.1.0.jar'))

    // MagicUtils (compileOnly — as a separate mod)
    compileOnly 'dev.ua.theroer:magicutils-neoforge-bundle:1.27.4+java25'
}
```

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
license="Apache 2.0"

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

The mod uses MagicUtils for configuration. Configs are stored in `config/iaf/` and support YAML format.

To view configuration in-game, use the `/magicutils config` command.

## Diagnostics

To check the mod's status, use `/magicutils diagnostics`.

## Additional Resources

- NeoForge Documentation: https://docs.neoforged.net/
- NeoForged Discord: https://discord.neoforged.net/
- MagicUtils Documentation: https://magicutils.theroer.dev/docs
