# Ignem Ad Ferrum

**Version:** 0.5.88 | **License:** [Pickle License](LICENSE.md) — code by Pickle.jar, the World of Terrumbra by Lyhvyn Maryn

Renaissance-era survival for Minecraft 26.1.2 (NeoForge). Kingdom Come-ish combat, smithing done by hand in the world,
and Terrumbra, a world with its own map. Big systems can be switched off.

## What's in it

**Combat.** Directional blows, guard, stamina, layered armour (shirt, mail, plate), body parts, wounds and bleeding,
skills and perks.

**Smithing.** Bloomery for ore, forge with bellows, crucibles for alloys, quench tub.
- Right-click the anvil and you step up to it: the view stays still, the cursor leads the hammer.
- Hit the mark when the ring closes. A miss costs quality, whatever your skill.
- Tongs hold the hot piece. Shift + right-click turns it to the horn and back.
- Work a shape out yourself once and its recipe stays with you.

**Assembly bench.** Tools and weapons are put together from a head, a handle, a guard, a binding and a wrap.
Each part keeps its own quality.
- Drag parts onto the bench and do the work: knap, drive, wrap, rivet.
- Flint and stone tools need no forge and no knowledge.
- Swords, spears and the like have to be learned: take one apart or forge its head.
- `Tab` switches between assembly and the plain workbench. The vanilla crafting table, tools, weapons and armour are gone.

**Armour.** Mail, and plate made three ways: shaped, riveted, Moremian. Old armour can be taken apart.

**Inventory.** You carry little: Hard 5 + pouch 7, Standard 9 + 9, Casual 18 + 9.

**World.** Terrumbra is generated from its own map: rivers, marshes, forests, villages and roads.
- Pick the size when you make the world: Mini, the default (twice as large), Large or Realistic.
- While `vanilla_changes` is on, vanilla tree shapes give way to ours, saplings too.

A station takes one worker at a time; others see what you are doing.

## Keys

| Key | What |
|---|---|
| `N` | IAF menu and settings |
| `M` | world map |
| `J` / `H` | quests / show the current one |
| `K` | skills |
| `R` | ready the weapon, next foe |
| `C` | dodge in a fight, sit down otherwise |
| `Left Alt` | lock on |

## Settings

`N` → Settings. **Map** and **Look** are yours. Look also has the leaves (vanilla, standard, realism) and lush grass. **Server** belongs to the world: its owner or an operator changes it.

Each world keeps its own `gameplay.yml` and `timing.yml` in `<world>/serverconfig/ignemadferrum/`, copied from
`config/ignemadferrum/` when the world is made. Modpacks put their defaults there. `ores.yml`, and in `gameplay.yml`
`vanilla_changes`, `vanilla_substitutes`, `block_stack_size`, `hearth_light` and the food tints, are read only from `config/`.

`/iaf config reload` and `/iaf interaction reload` read the world's files again.
`/iaf settlements locate` finds the nearest settlement, `reveal` puts every settlement and road of the seed on your map, `conceal` takes them off.

## Install

NeoForge 26.1.2 and Java 25. MagicUtils and DataCraft are inside the jar. JEI is optional.

## Building

```
gradlew build
```

The jar is in `build/libs/`.

## Addons

Metals, tool parts, anvil forms, bench work, knowledge, quests and hints are data: see `src/main/resources/data/iaf/`.
A datapack can add its own the same way.

From code, use `net.picklejar.ignemadferrum.api`:
- `IafCombat`: weapon and armour values
- `IafSmithing`: quality, grade, metal, alloys
- `IafKnowledge`: what a player knows, granting it, new ways to learn
- `IafGuide`: quest actions
- `IafEvents`: hits, guards, wounds, skill gains, knowledge, forged pieces

Timed interactions are in `net.picklejar.ignemadferrum.timing.api.TimerBindings`. Everything else may change without notice.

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
