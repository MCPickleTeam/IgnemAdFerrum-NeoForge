# API для інших модів

публічне — тільки пакет `net.picklejar.ignemadferrum.api`, решта може мінятись між версіями.
всі події йдуть на `NeoForge.EVENT_BUS`, на сервері.

| подія | коли | скасовується | що можна міняти |
|---|---|---|---|
| `IafEvents.CombatHit` | удар у ближньому бою перед розрахунком (частина тіла, шари броні) | так → удар іде як у ванілі | `setDamage` |
| `IafEvents.Guarded` | удар прийнято на захист або щит; `perfect` = парирування | ні | — |
| `IafEvents.Wounded` | гравець от-от отримає рану (`bruise`/`cut`/`broken`, зона) | так → без рани | — |
| `IafEvents.SkillXp` | гравець от-от отримає досвід навички | так | `setAmount` |
| `IafEvents.Forged` | річ докована на ковадлі | ні | `result()` (стак, змінний) |

```java
NeoForge.EVENT_BUS.addListener((IafEvents.SkillXp e) -> {
    if (e.skill().equals("smithing")) e.setAmount(e.amount() * 2);
});
```

## дані (датапаки)

- `data/<ns>/smithing/kinds/<kind>.json` — вид головки (швидкість, удар, що копає, чим кріпиться, як б'ється). опис полів — у `HeadKinds.java`
- `data/<ns>/combat/weapons/*.json` — бойові записи зброї
- `data/<ns>/smithing/metals/*.json` — метали
- зброя з інших модів без запису підхоплюється за тегами: `c:tools/spear`, `minecraft:spears`, `c:tools/mace`, `c:tools/dagger`, `minecraft:swords`, `c:tools/melee_weapon`
