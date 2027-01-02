# Configs and addons

To start an addon, take [Epos: Addon template](https://github.com/MCPickleTeam/Epos-Addon-Template).

## Configs

Each world keeps its own `gameplay.yml`, `timing.yml` and `ores.yml` in `<world>/serverconfig/epos/`, copied from
`config/epos/` when the world is made. Modpacks put their defaults there. The play style a player picks in the main menu writes over some of them. In `gameplay.yml`
`vanilla_changes`, `terrumbra`, `vanilla_substitutes`, `block_stack_size`, `hearth_light` and the food tints, are read only from `config/`.

`/epos config reload` and `/epos interaction reload` read the world's files again.
`/epos settlements locate` finds the nearest settlement, `reveal` puts every settlement and road of the seed on your map, `conceal` takes them off.

`/epos ores locate` finds the nearest ore deposit, `reveal` puts the ones within 6000 blocks on your map, `conceal` takes them off.
`/epos ores strip` removes everything but ore and bedrock from the 3×3 chunks around you. There is no undo.

## Data

Metals, tool parts, anvil forms, bench work, knowledge, quests and hints are data: see `src/main/resources/data/epos/`.
A datapack can add its own the same way.

A tool part is `smithing/modules/<name>.json`, its material `smithing/tool_materials/<name>.json`, a kind of head `smithing/kinds/<name>.json`,
a place on the tool `smithing/slots/<name>.json` (`"by_hand": true` keeps it off the bench, like a bowstring). A part that names something that is not there gets a line in the log with its file.
`holds` in a kind says how the head sits: `eye`, `tang` or a word of your own. A part with the same `holds` fits it, a part with `any` fits every head.
`"edge": true` in a kind gives a metal head an edge that dulls and is sharpened on the grinding wheel; blades and axes have it without asking. `"hammer": true` in a kind lets the tool work at the anvil and the benches. A hammer that is not assembled goes into the item tag `c:tools/hammer`.
A part looks on the tool like its own item, put where ours are: draw a head 16×16 in the corner of the tool, a blade 32×32. `"look": "<addon>:<name>"` takes the item model `assets/<addon>/items/<name>.json` instead,
and `key` of a part Epos has borrows its look.
`kinds` in a slot says which kinds of head have that place: `["bow"]` only bows, `["!bow"]` all but bows. A kind with `"item": "epos:bow"` or `"epos:crossbow"` shoots, `"handle": "none"` means it has no handle at all.
Every part wears on its own. `wears` in a slot is the share of the strain it takes: `{ "blow": 0.35, "guard": 0.25, "shot": 0.1 }`. `durability` in a module is how long the part lasts; a metal part without it lasts by its metal and weight. A worn out part falls off, a metal head never does.
A carving at the bench takes a second thing with `with` and `with_count`.
What is not assembled but should hang on the weapon racks goes into the item tag `epos:racked`.
`handle` in a kind is the length JEI shows it with: `short`, `normal`, `long` or the `length` of your own handle. Without it blades get `short`, the rest `normal`.

Do not write speed, damage or weight for a weapon: Epos works them out of the parts.
- Weight is the metal that goes into the part on the anvil times the density of the material. A part with no anvil recipe takes `"weight"` in kilograms, or `"volume"` in nuggets of metal.
- A guard stops a blow by its shape, weight and metal: `"covers"` in its module is the shape (1 is a plain bar, 1.2 a curved one), weight comes from volume and density, strength from `mail` of the metal.
- The density of a material is `smithing/density/<name>.json`: `{ "material": "ebony", "density": 1.1 }`, iron is 7.8. `bulk` is how many times more of it a part takes.
- `arm` in a kind and in a slot is how far from the hand the weight sits. Without it a head takes the length of the handle: `short` 0.6, `normal` 1, `long` 1.6. A pommel is below the hand, so its `arm` is negative.
- Weight times arm gives the speed, the force of the blow and the strength it needs. `smithing/handling/weapons.json` holds the numbers for all weapons at once.
- `combat/wear`: `worn_from` is the share of durability below which things get worse, `worn_least` what is left of them at zero.

A metal is the one thing here that lies outside `data`, because its items are made when the game starts: a mod can add one, a datapack cannot.
Put `epos_metals/index.json` in the root of the jar (`src/main/resources/epos_metals/`), a list of ids: `["adamant"]`, and `epos_metals/<id>.json` beside it for each:

```json
{
  "kind": "hard",
  "color": "#5E7F8C",
  "names": { "en_us": "Adamant" },
  "tool": { "tier": "diamond", "speed": 7.5, "durability": 700, "damage": 3.0 },
  "blows": 16,
  "mail": 1.3,
  "heat": { "melts": 1600, "work": [900, 1350], "burns": 1450, "hardness": 1.3 },
  "alloy": { "minecraft:iron_ingot": [0.85, 0.95], "epos:tin_ingot": [0.05, 0.15] }
}
```

| Field | What it is |
|---|---|
| `kind` | `hard`: everything, tools and armour too; `armour`: armour, mail and their parts, no tools, weapons or nails; `soft`: plates, nails, rods and wire; `brittle`: only the ingot |
| `names` | `en_us` is required. `uk_ua` is optional: a list of four forms (masculine, feminine, neuter, plural) or of one that goes after the noun. Without it the English name is shown |
| `tool` | `tier` as in `minecraft:incorrect_for_<tier>_tool` or a block tag of your own, `speed`, `durability`, `damage`. Required for every kind |
| `blows` | hammer blows for a plate; the other pieces are counted from it |
| `mail` | how well armour of it protects and how long it lasts, iron is 1 |
| `against` | optional, `{ "thrust": 1.05, "strike": 0.95, "slash": 1.05 }`: what its armour holds better or worse, times `mail` |
| `lasts` | optional: how long its armour lasts beside iron, the same as `mail` if left out |
| `burden` | optional: how much more breath its armour takes, `1.5` is half as much again |
| `knowledge` | optional, the id of a knowledge: who does not have it cannot forge the metal or make anything of it |
| `color` | optional, `#RRGGBB`, the colour of all its items. Without it Epos makes no ingot and does not read `heat` and `alloy` |
| `heat` | needed with `color`: `melts`, `work` (from and to), `burns` in degrees, `hardness` under the hammer, iron is 1 |
| `ingot` | optional, the ingot it is forged from, `epos:<id>_ingot` by default |
| `density` | optional, 7.8 by default: the weight of everything made of it |
| `alloy` | optional, what to melt together: the least and the greatest share of each ingot |
| `rusted_from` | optional, the id of the metal this one is the rust of. It is not forged from ingots |

For now all items of a metal are in the namespace `epos`, such as `epos:adamant_plate`, whichever mod adds it. Choose an id nobody else has: a second metal with the same id is skipped.
Items, recipes, textures and names are made by themselves.

Lands work like that too: a landform is a density function in the tag `epos:relief_forms`, `epos/biome` gives a biome its ground and mixes
landforms, `epos/biome_template` holds ready ones to build on, `epos/land` puts biomes on the map.

You can bring a map of your own. It is a picture and a file like `data/epos/maps/terral_map.json`, say `data/<addon>/maps/<name>.json`, both also in `assets` for the map screen.
The world names it in its biome source: `"type": "epos:map_biome_source", "map": "<addon>:maps/<name>"`, without `map` it is ours. `map_size` makes it bigger.
The dimension may have any name: settlements, the map, roads and spawn go where that biome source is. There is one such land in a world, and if there are more, Terrumbra comes first.
The world size screen shows every world preset on the same map, with the name `world_size.<addon>.<preset>`.

Terrumbra can be turned off, then it is not offered for new worlds; worlds already made keep it. A modpack writes `terrumbra: false` in `config/epos/gameplay.yml`.
An addon takes it out of the list in `data/minecraft/tags/worldgen/world_preset/normal.json`: `{ "values": ["<addon>:<preset>"], "remove": ["epos:terrumbra"] }`, and loads after Epos (`ordering="AFTER"`).
In a world without a mapped land everything else works, and the map and settlements are off.
A land says which map it is on with `"map": "<addon>:maps/<name>"`; the lands of Terrumbra stay off yours, so colors may repeat.

People are data too, put together from three parts:
- `npc/land/<id>.json`: `faction` and `palettes`, and under `professions` what differs there, for example `{ "epos:warrior": { "worth": 40 } }`.
- `npc/profession/<id>.json`: `behavior`, `dialogue`, `trade`, `levels`, `worth`, and the `gear` they wear.
- `smithing/armor/<kind>.json`: what a kind of armour is put together from. `from` is the main part on the bench and gives the metal, `count` how many of them it takes, `needs` the rest; `epos:{metal}_...` there takes any armour metal and the piece remembers which. `binding` names the need that tells kinds of one part apart (twine, nails, rings), `knowledge` what the smith must know (`epos:armor/<kind>` by default), `salvage` how many plates a rusty one burns down to.
- `smithing/armor_slots/<id>.json`: a place for parts on armour, `order` is its line in the bench book, the name is `smithing.<namespace>.armor_slot_<id>`. `"slot"` in `smithing/upgrades/<id>.json` puts a part there; one place holds one part, a new one pushes the old one out if that has `comes_off`. `armor_by` gives the cover by the kind of piece: `helmet`, `vambraces`, `greaves`.
- `npc/gear/<id>.json`: `outfit`, `weapons`, `offhand`, `drops`. A piece comes bare, as a player makes it. `"parts": ["epos:helmet_plume"]` puts those upgrades on it. An upgrade with `"not_with": ["epos:helmet_visor"]` is not offered while that one is on the piece. `"on"` lists the pieces it usually goes on, `"also_on"` the ones only a smith with `"widened_by"` (`epos:inventive` by default) will try. A part whose first need is `epos:{metal}_...` takes any armour metal and keeps that metal and quality: weight follows its density, protection its strength. In item models `"property": "epos:fitted", "look": "visor"` gives that metal; in `worn_mesh` a face with `"when"` is drawn in it, unless it has `"own": true`. Vanilla armour trims: put the piece in `minecraft:trimmable_armor` and add `"trim": "head"`, `"body"`, `"arms"`, `"legs"` or `"feet"` to its `worn_mesh` (arms, legs and feet are drawn for the left side and mirrored on the right); the vanilla picture is laid on every face without `"plain": true` (`"trim_span": [top, bottom]` changes the heights, for the piece or for one face). In the item model `"type": "epos:trim"` is the tint of the trim material.
Every profession lives in every land by itself: the land `<id>:hill` and the profession `epos:smith` give the person `<id>:hill_smith`. A profession of yours gets its namespace in the name when the land is not yours: `epos:ternus_<id>.cook`. A land has the same id as its settlement, and that one file is all a new land needs. Names of professions are the translations `profession.<ns>.<path>`.
`grades` of a profession are its levels of mastery: `{ "master": { "weight": 1, "rank": 2, "purse": 2 } }` and whatever else differs. `weight` beside `grades` is that of the ordinary one, `rank` goes from 0 to 2 (1 by default), `purse` multiplies the money. Goods in `epos/trade` with a `rank` are only sold from that rank on.
Someone without a land is written whole in `npc/<id>.json`: clothes, colours, weapons, height, health, `attributes`, `faction`, `outlaw`, `behavior`, or a `gear`. Such a file also replaces the composed person of the same name.
With `parent` any of these files takes another one of its kind and changes only what it names: `outfit` slot by slot, `palettes`, `attributes` and `levels` key by key, `null` removes.
`epos/behavior` lists the `acts` of a group, also with `parent`: an act of the same name replaces the inherited one, `epos:nothing` removes it. `epos:brawl` is a fist fight where nobody dies, `epos:keep_peace` parts brawlers and talks about the offence (node `offence` of their dialogue), `epos:patrol` walks from home to home. The day of a person: `epos:sleep` (`from`, `to`, hours of the day in ticks), `epos:work` (`blocks`, and if you like `lasts`, `rests`, `stroke`, `sound`, `particle`; a finished job puts one more thing into their shop, ripe crops are cut and sown anew) and `epos:eat` (`foods`, `hours`). All three look for their blocks `within` so many blocks of the home; any bed will do, and any block that is a `Sittable`. A choice can have `fine` (a range) and `settles`: `pays`, `forgiven` or `resists`.
`epos/dialogue` is what a person says, chosen by `dialogue` in their file. `nodes` are the talk: `lines` with `facts`, `reputation` and `unrest`, and `choices` leading `to` other nodes, beginning at `start`. `barks` are the words above the head: `hurt`, `fight`, `chat`, `reply`, `busy`. With `parent` the same names are replaced. `adds` has the shape of `barks`, but its lines join the inherited ones instead. A line may also ask for `natures`, `factions`, `hours` (a range of the day in ticks) and `rain` (true or false); a `chat` line may name in `reply` the barks that answer it. What was said lately is not repeated while there is something else to say. `patience` says, in ticks, how long a person waits in silence before they end the talk (`answer`, `demand` for a fine or a bag, `trade`, `last` after the final word), how long the guards of a village rest after such a demand (`rests`) and how many ignored ones they forgive (`forgives`).
A choice shows its short `say` text; what the player says aloud is the translation `<say>.said.1`, `.said.2` and so on.
A temper may hold `speech` with `tempo`, `pitch`, `loud` and `lively`, all 1 by default: how its people sound. Lines appear letter by letter with a short sound under them, so lines of addons sound by themselves. `assets/<id>/epos_voices/*.json` adds such a sound: `{ "weight": 2, "sound": "<id>:entity.person.blip", "low": 0.85, "high": 1.15 }`; each person keeps one and a pitch between `low` and `high`.

`assets/<id>/epos_actions/*.json` says what the use key does with a block, shown beside the crosshair: a list of `{ "blocks": ["#minecraft:beds"], "when": { "open": "false" }, "say": "action.epos.sleep" }`, where `when` is optional. A block with a menu shows Open by itself.

A thing with the item component `epos:owned` belongs to the people of the place: the prompt beside the crosshair says Steal in red. Everything a settlement puts on shelves, tables and racks gets it by itself. A block of yours that hands things out passes them through `Theft.taken(player, stack)`. What was stolen carries `epos:stolen`.

Guards punish with `epos:pillory`, `epos:shackles` (hang them one block above the floor) and `epos:headsman_block`: put them into the buildings of a settlement, and the choices appear in the talk by themselves. Behaviours have two acts for it: `epos:report` for those who run to a guard with what they saw, `epos:escort` for the guards who lead the culprit. `epos:gawk` makes people come and look at a player in the pillory or at the block and think worse of them by `disappoints` (0.1). The ready building is `epos:punishment_stage`; keep it out of some villages by giving the empty choice a weight in `required`.

A person or a profession can have `"levels": { "strength": [3, 9], "vitality": [3, 9], "agility": [3, 8], "fighting": [1, 4] }` on the scale of a player, 1 to 20. Strength and vitality make the body bigger.

A pouch is an item of the place `bag` with a line in the data map `epos:bag_places`: how many places it gives. `epos:bag_holds` makes a quiver or a sheath of it: `{ "items": "minecraft:arrows" }` lets in only that tag, `{ "heads": ["long_sword"], "ticks": 16 }` only weapons with such heads, drawn in so many ticks. The model of the item takes the property `epos:fill`, from 0 to 1, how full it is; a sheath hangs down from the middle of its model and is stretched to the blade. `"carry": "back"` in `smithing/kinds` puts a weapon on the back, otherwise blades and short tools hang at the hip. What rings in a pouch is the tag `epos:rattles`, coins and metal ring by themselves.

Large things go into no pouch: the tag `epos:bulky`, every cuirass, and weapons of a kind with `"bulky": true`. Kinds with a long handle, with `carry` and bows are large without that line, `"bulky": false` lets them in.

The parts of a sheath are upgrades like those of armour, `smithing/upgrades` on `#epos:sheaths` in the places `cover`, `wrap` and `fittings`. They change only its look. A model in `items/` picks a part with the select property `epos:upgrade`: `"slot": "cover"`, and a case is the `look` of the upgrade, or the metal when its part is of metal, or an empty text when nothing is there.

The data map `epos:looks` says how a worn item looks, from -20 to 20: `{ "values": { "epos:steel_helmet": 4 } }`. A dialogue with a node `bag` lets its people ask to see the bag; a choice there `settles` with `searched` or `trusted`.

`epos/folk_names` holds names of people by `factions`, `epos/nature` their tempers, where `yields` is how easily they lower a price and `brawls` how readily they answer with fists and `mercy` how readily they spare the one who surrenders. The picture of a temper is `textures/gui/talk/nature/<id>.png`, 12 by 12. A line can ask for `natures`, `opinion` and `met`; a choice can have a `check` (`opinion`, `natures` or `skill` with `level`) that leads to `fails`.
`epos/trade` is what a person sells and buys, chosen by `trade` in their file. A choice with `"opens": "trade"` opens the trade. Coins are items with a value and a `mint` in the data map `epos:coin`.
What people have in their pockets when searched is the loot table `epos:people/pockets`, besides the coins of their land.
`epos/deed` is what changes reputation: `amount`, `daily`, `up_to`, and shares for `allies` and `enemies`.
`epos/household` settles people in `buildings`, or in all the other houses when there are none: `{ "buildings": ["epos:smithy"], "people": [{ "profession": "epos:smith" }, { "profession": "epos:peasant", "chance": 0.4 }] }`. A list of professions means any one of them, `npc` names a certain person. Without `settlements` it holds for every land, `"instead": true` puts it in place of the others for the same building.
`epos/reputation_rank` holds the ranks. New kinds of acts are registered from code in the registry `epos:act`.
Furniture in a building is filled by `"loot"`: a loot table on an entry of `contents`, or on a mark in the `key` of a drawn layout. The tables of the mod are in `loot_table/furniture/`.
Their entry `epos:gear` takes things from people: `{ "type": "epos:gear", "by": "watchman", "pieces": ["tabard", "helmet"] }` gives one of the pieces that a watchman of that land wears, in the same colours and as worn.
So a land of your own needs no tables. A full id in `by` is the same person in every land, and `"arms": "epos:watchman"` instead of `by` makes a weapon.
With `"own": { "arms": "epos:own", "chance": 0.5 }` a file in `arms` sometimes gives the weapon of the person's own land: a head whose `style` is the path of their faction. Its `kind` must be listed in `arms/own.json`.

Wild wheat, rye and oats grow by climate, so they come to your biomes by themselves if those are in `minecraft:is_overworld` or `epos:terrumbra_biomes`. To change where they grow or how many there are, replace
`data/epos/worldgen/placed_feature/wild_wheat.json`, `wild_rye.json` or `wild_oats.json`; to keep them out, replace `data/epos/neoforge/biome_modifier/wild_grains.json`.
The placement `epos:climate` works for your own plants too: `{ "type": "epos:climate", "climates": [ { "temperature": { "min": 0.5, "max": 1.1 }, "downfall": { "max": 0.47 } } ] }` lets the feature stand only in biomes with such a climate.
What the fields of a settlement grow is the list `crops` in `data/<ns>/epos/settlement/<id>.json`: any block of any mod, with its `weight`; `"grain": true` marks the ones for grain fields.

Ore deposits are features of the type `epos:deposit` (`worldgen/configured_feature/deposit/`). `shape` is `lode`, `seam`, `stock` or `pipe`,
`hosts` the rocks it may lie in, `spacing` the size in chunks of the square that holds at most one, `chance` how often it does,
`great_chance` how many of them are full size. With `lands`, a list of `biomes`, `chance` and `great_chance`, those lands have their own chance, and everywhere else `chance` gives small deposits only, in any rock.
`belt` is the size in blocks of the belts the deposits gather in, `trace` the item that lies on the ground above them.
The lands of the mod's deposits are the biome tags `epos:ore_land/<deposit>`. Add the placed feature, with an empty `placement`, to the tag `epos:deposits`, or to `epos:vanilla_deposits` to keep it out of Terrumbra;
its name on the map is `deposit.<namespace>.<file name>`, in lower case, as it comes after "Large deposit:" or "Small deposit:". Small veins of the ores in the block tag `epos:scattered_ores` follow `mode` in `ores.yml`,
ores of other mods stay as they are.

## Blocks and items

A block or an item is one line: its id and what it is. DataCraft, which comes inside the Epos jar, makes the rest: models, loot, tags, recipes, an English name and the creative tab.

```java
new Catalog("myaddon")
        .block("frost_log", LOG)
        .block("glow_log", LOG, log -> log.factory("myaddon:glowing").without(DOOR, TRAPDOOR))
        .item("frost_resin");
```

| Word | What it does |
|---|---|
| `LOG`, `PLANKS`, `NATURAL_STONE`, `ORE`, `PLANT`... | what the block is (`BlockType`). The id can be anything |
| `only(...)`, `without(...)` | what to make from it: `STRIPPED`, `PLANKS`, `SLAB`, `STAIRS`, `FENCE`, `DOOR`... `only()` makes nothing |
| `woodName("frost")` | the name for the planks and the stripped log, if the id does not suit |
| `factory("myaddon:glowing")` | your own class, registered in `BlockFactories` or `ItemFactories` |
| `notOn("minecraft:deepslate")`, `noVanillaStones()` | an ore with `dropItem` gets a variant on every stone, of other mods too. This turns some of them off |
| `hidden()` | not in the creative tabs |

A log gives a stripped log, planks and everything made of planks. Textures: `<id>_side`, `<id>_top`, `stripped_<id>_side`, `stripped_<id>_top`, `<name>_planks`, `<name>_planks_door_top` and so on; `packGen` lists the missing ones.

## Guidebook, info and knowledge

An addon puts these files in its own folder. A modpack puts them in a datapack (`data`) or a resource pack (`assets`); a file with the same path replaces ours.

- `data/<namespace>/guide/<quest>.json` is a quest: `steps` with an `advancement` each, `order`, `info` for the chapter it opens, `quest` to join a chain, `reward` with `skill` and `xp`, `tutorial` if it goes away with the guide.
  Its texts are `guide.<namespace>.<quest>` and `guide.<namespace>.<quest>.<step>`. The trigger `epos:action` counts what a player does in Epos.
- `data/<namespace>/hints/<hint>.json` opens a chapter at the right moment: `action`, `pickup`, `craft`, `use_block` or `break_block`, then `chapter` and `page`.
- `assets/<namespace>/epos_info/<chapter>.json` is a chapter of the info book: `order` and `pages` with `text`, `picture` or `recipe`. Texts without `text` are `info.<namespace>.<chapter>.title` and `.0`, `.1`...
- `data/<namespace>/knowledge/<id>.json` is a knowledge: `category`, `requires`, `implies`, `items` it is needed for. With `"start": true` everyone has it from the beginning, that is how to open something of ours too.
- `data/<namespace>/knowledge_sources/<id>.json` is a way to learn: `type`, `when`, `grants`.
- `assets/<namespace>/lore/<language>.json` tells about lands: `{ "<land>": "text" }`. The texts of all mods and packs are put together.

`{ "enabled": false }` in place of a quest, a hint, a chapter or a way to learn turns it off. `"needs_map": true` hides a quest or a chapter in a world without a map.
Factions with `lands` are seen only where one of those lands is on the map. The title of the chronicle is the translation key `lore.epos.title`.
The whole guide or knowledge is turned off in `features` of `gameplay.yml`: `guide: false`, `knowledge: false`.

## Main menu

The paper in the main menu shows `assets/<namespace>/epos_menu/notes.json` of every mod and resource pack, then `config/epos/menu_notes.json`, meant for servers and modpacks:

```json
{ "replace": true, "notes": [ { "title": "Our server", "text": "Read the rules first.", "link": "https://example.com" } ] }
```

`replace` drops the notes that came before; with no notes left there is no paper. `title` and `text` are text components, so `{ "translate": "..." }` works, `link` may be left out.

The big title of the main menu is `assets/epos/epos_menu/branding/logo.png`: a resource pack can put any picture four times wider than tall there. The line under it is the translation key `menu.epos.land`; an empty text removes it. Buttons, background and embers are in the same folder.

To use another main menu, put `main_menu=false` in `config/epos-client.properties`: the vanilla menu comes back, and menu mods work with it. A menu that another mod opens itself is never replaced.

## Animals and monsters

The moose, the rearer, the bison and the red deer are files. A datapack changes them or adds a new one, a resource pack gives it its body. No code is needed.

| File | What it holds |
| --- | --- |
| `data/<ns>/epos/creature/<id>.json` | health, damage, size, moves, voice, behaviour |
| `data/<ns>/epos/creature_variant/<any>.json` | one coat or build of a creature and where it lives |
| `assets/<ns>/mob_looks/<id>.json` | which model, texture and steps |
| `assets/<ns>/mob_models/<name>.bbmodel` | the Blockbench file as it is, Box UV only |
| `assets/<ns>/mob_animations/<name>.json` | animations exported from Blockbench: `<id>_idle`, `<id>_walk`, `<id>_run` and one for every move |
| `assets/<ns>/textures/<name>.png` | textures, written without `textures/` and `.png`: `myaddon:entity/wolf` |

A new creature that borrows everything from the bison but hunts players:

```json
{
  "parent": "epos:bison",
  "size": { "width": 0.8, "height": 1.1 },
  "attributes": { "minecraft:max_health": 14, "minecraft:attack_damage": 3 },
  "acts": {
    "warn": { "type": "epos:nothing" },
    "hunt": { "type": "epos:hunt", "who": ["minecraft:player"], "within": 20 }
  }
}
```

Its spawn egg appears in the creatures tab by itself; its name is `entity.<ns>.<id>`, its loot `<ns>:entities/<id>`, and the command is `/summon epos:creature ~ ~ ~ {creature:"<ns>:<id>"}`.
Without its own look it takes the look of its `parent`. `template: true` marks a file that is only a parent. To change an animal of the mod, put a file with the same path in your pack: it replaces the whole file.
Creature files are read when the world opens, looks and models with F3+T.

`moves`: `animation`, `ticks`, `hits_at` (the tick of the blow, 0 for none), `reach`, `rest`, `direction` (`top`, `left`, `right`, `thrust`), `sound`.
`sounds`: `ambient`, `hurt`, `death`, `step`. `calls_every` is in ticks. `egg_model` gives the egg another item model.

`acts` have a `priority`, 0 first. An act of the same name replaces the inherited one, `epos:nothing` removes it:

| Type | What it does | Settings |
| --- | --- | --- |
| `epos:swim`, `epos:look_around` | | |
| `epos:look_at_players` | | `within` |
| `epos:stroll` | walks about | `speed` |
| `epos:graze` | plays a move on the right ground | `move`, `chance`, `on` |
| `epos:herd` | keeps near its own kind | `within`, `apart`, `speed` |
| `epos:wary` | someone came close: warns, then answers | `who`, `within`, `sneaking_within`, `move`, `sound`, `then` (`flee`, `attack`, `nothing`), `for`, `every`, `herd_within` |
| `epos:flee` | runs when hurt or frightened, may kick | `for`, `speed`, `herd_within`, `kick`, `kick_within` |
| `epos:fight_back` | gets angry when hurt | `for`, `herd_within` |
| `epos:hunt` | looks for prey | `who`, `within`, `every`, `for` |
| `epos:attack` | runs at whoever it is angry with and hits | `moves`, `speed`, `starts_within` |

`fight_back`, `hunt` and `wary` with `attack` only make it angry: they need `epos:attack` too, and `wary` with `flee` needs `epos:flee`.

A variant names its `creature` and may set `texture`, `glow`, `model`, `sounds`, `attributes` (`minecraft:scale` for size), `hides` (bones, such as antlers), `biomes`, `climates`, `priority` and `weight`.
Of the variants that suit the place the highest `priority` wins, equal ones are drawn by `weight`. A new variant needs no change to the creature itself.

From code: a new kind of act is a `CreatureAct` in the registry `epos:creature_act`. An entity type of your own can be made from `Creature::new` with `Creature.createAttributes()` and `CreatureRenderer::new`;
it takes the creature file with its own id.

Where creatures live is a biome modifier, `data/<ns>/neoforge/biome_modifier/<any>.json`, the same for the mod's animals and for yours:

```json
{
  "type": "epos:add_creatures",
  "biomes": "#epos:lives/bison",
  "creatures": [ { "creature": "myaddon:wolfling", "weight": 4, "min": 2, "max": 3 } ]
}
```

`weight` is counted against the other animals of the biome: sheep, pigs, chickens and cows have about 40 together. The herds of the mod live in the biome tags `epos:lives/deer`, `moose`, `bison` and `rearer`: add a biome to a tag to settle them there,
or replace `data/epos/neoforge/biome_modifier/creatures_<id>.json` to change how many there are. They stand on grass and soil, in daylight. Loot is an ordinary loot table.
`minecraft:leather` in it becomes a raw hide for the entity types in the tag `epos:has_hide`.

## Hides and the vat

What can be done on a frame is the data map `epos:frame_work`. For the `hide_frame`, `way` is `scrape`, `dry` (with `seconds`) or `knead`. In it and in recipes of the type `epos:vat`, `"when": "hide_detail"` keeps an entry for worlds with that feature on, `"!hide_detail"` for those with it off.
`"early": 0.5` in a vat recipe lets things be lifted out after half the time, of a worse quality. The vat hands quality on; materials in the item tag `epos:lends_quality` also hand it to what is crafted of them.

## Breaking blocks

How long a block takes is its hardness, unless it is of a hard kind: `rock`, `ores`, `masonry`, `planks` or `doors`. Add your blocks to the block tag `epos:breaks_as/<kind>` and they follow the world's settings (`breakingHealth` in `timing.yml`).
`data/<ns>/epos_timers/break/<any>.json` sets one block or tag apart:

```json
{ "blocks": ["myaddon:iron_grate"], "health": 200 }
```

`health` is a fixed number (an iron tool takes 6 a blow), `"kind"` takes the number from the settings, `"timed": false` leaves the block to vanilla mining.

`data/<ns>/epos_timers/no_damage/<any>.json` says when blows do nothing at all: a dull thud, no cracks, no stamina spent.

```json
{
  "blocks": ["#myaddon:grates"],
  "except": ["myaddon:rusty_grate"],
  "when": { "without": ["pickaxe", "#myaddon:saws"] }
}
```

| In `when` | Blows do nothing if |
|---|---|
| `without` | nothing of this is in hand: `pickaxe`, `axe`, `shovel`, `hoe`, an item or an item `#tag` |
| `bare_hand` | `true`: the hand is empty or holds no tool |
| `weak_tool` | `true`: the tool is too weak for the block to drop |
| `strength_below` | the strength of the player is lower |

All conditions of a file have to be met; of several files for a block one is enough. To switch off a rule of the mod, put a file with `{ "enabled": false }` in its place:
`data/epos/epos_timers/no_damage/stone_without_pickaxe.json` or `planks_without_axe.json`. The feature `no_damage_rules` switches them all.

## Java API

From code, use `net.picklejar.epos.api`:
- `EposCombat`: weapon and armour values
- `EposSmithing`: quality, grade, metal, alloys
- `EposKnowledge`: what a player knows, granting it, new ways to learn
- `EposGuide`: quest actions
- `EposSpeech`: lets any creature say something above its head
- `EposEvents`: hits, guards, wounds, skill gains, knowledge, forged pieces, speech

Chat bubble mods: listen to `EposEvents.SpeechShown` on the client (`speaker`, `words`, `ticks`), draw your own bubble and cancel the event, then Epos draws nothing. `EposEvents.Speech` fires on the server, where the words can be changed or dropped. Every line also comes to the chat of players within 50 blocks, as `<Name> words`, like a player's message; it has no player behind it, so its sender is the empty UUID.

Timed interactions are in `net.picklejar.epos.timing.api.TimerBindings`. Everything else may change without notice.

## Simple crafts for casual play

A recipe of the type `epos:simple_craft` works only while `simple_crafts` is on, which the casual play style does. Use it for a short way around your own station:

```json
{ "type": "epos:simple_craft", "ingredients": ["epos:raw_hide", "#epos:bark", "#epos:bark"], "result": { "id": "minecraft:leather", "count": 1 } }
```

It is shapeless, 1 to 9 ingredients. Addon metals get nails, wire and rings this way by themselves.
