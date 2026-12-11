# Settings

Two kinds:

- **yours** (map, HUD, the look) — `config/iaf-client.properties` on the client, change them any time
- **the server's** (gameplay) — affect everyone, live on the server, sent to players on join n after every change.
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
```

Timing has its own file, `timing.yml` (see [TIMING.md](TIMING.md)); it's changed from the same Server tab.

## Presets

- **Simple** — casual inventory; no stamina, wounds, dirt, aiming at the anvil, cooling metal, timed actions; no dirt drawn
- **Normal** — standard inventory, everything on
- **Hardcore** — hard inventory, everything on

A preset sets the server part only if you're allowed to; the look part is always yours. Change something by hand and it
shows "Custom".

## Not switchable (yet)

KCD combat itself (directional blows, guard), armour layers, worldgen, vanilla gear removal, map fog.
