# Settings

Two kinds:

- **yours** (map, HUD, the look) — `config/iaf-client.properties` on the client, change them any time
- **the server's** (gameplay) — affect everyone, live on the server, sent to players on join and after every change.
  only the world's owner (singleplayer / LAN host) or an operator (gamemaster permission) can change them in game;
  everyone else sees them greyed out

## `config/ignemadferrum/gameplay.yml`

```yaml
# hard (5 + pouch 7) / standard (9 + pouch 9) / casual (9 + 9 always + pouch 9)
inventory: "hard"
features:
  stamina: true        # blows, dodges, anvil work tire you
  wounds: true         # cuts, bleeding, bruises, fractures
  soiling: true        # dirt, blood, wet on what you wear
  carrying: true       # off = the whole vanilla inventory
  skills: true         # off = skills don't grow
  smithing_aim: true   # off = every anvil blow counts as true (skill still caps the grade)
  smithing_heat: true  # off = hot metal stays hot
  weapon_blood: true
  directional_combat: true  # off = no combat rose: each blow goes the way that suits the weapon, any guard in front holds
  body_aim: true       # off = blows land on a random body part
  layer_rules: true    # off = mail and plate go on over anything
  map_fog: true        # off = the whole map is shown
  guide: true          # quests for new players. each player can also skip them: settings or /iaf guide skip
  start_kit: true      # clothes and bread on the first join. what is in it: loot table iaf:gameplay/start_kit
```

Timing has its own file, `timing.yml` (see [TIMING.md](TIMING.md)); it's changed from the same Server tab.

## Presets

- **Simple** — casual inventory; no stamina, wounds, dirt, aiming at the anvil, cooling metal, timed actions, combat rose,
  body-part aiming or layer rules; no dirt drawn
- **Normal** — standard inventory, everything on
- **Hardcore** — hard inventory, everything on

A preset sets the server part only if you're allowed to; the look part is always yours. Change something by hand and it
shows "Custom".

## Not switchable (yet)

worldgen (Terrumbra is just a world preset to pick; the normal one stays).

switchable now: the whole KCD fight (`COMBAT` - off = vanilla damage less what the armour holds) and vanilla changes
(`vanilla_changes: false` in gameplay.yml - vanilla gear, ore smelting and the crafting table come back; needs a world restart).

## права на команди (PermissionAPI)

вузли neo PermissionAPI, щоб LuckPerms і подібні могли видавати їх ролям. за замовчуванням - тільки оператори (як було). консоль і командні блоки - за рівнем оператора.

| вузол | команда |
|---|---|
| `iaf.command.config.reload` | `/iaf config reload` |
| `iaf.command.interaction.reload` | `/iaf interaction reload` |
| `iaf.command.skill` | `/iaf skill ...` (навички й перки гравців) |
