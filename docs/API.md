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

## читання значень

- `IafCombat.weapon(stack)` — урон за видами, удар, пробиття броні, досяжність, швидкість, стиль
- `IafCombat.armor(stack)` — захист, покриття частин тіла, ціна носіння (порожньо, якщо не броня)
- `IafSmithing.quality(stack)`, `grade(stack)`, `gradeName(stack)`, `worth(stack)` — якість кованої речі
- `IafSmithing.metal(stack)` — з якого металу річ
- `IafSmithing.alloys()` — сплави, які знають тиглі, зі складом

## дані (датапаки)

- `data/<ns>/smithing/kinds/<kind>.json` — вид головки (швидкість, удар, що копає, чим кріпиться, як б'ється). опис полів — у `HeadKinds.java`
- `data/<ns>/combat/weapons/*.json` — бойові записи зброї
- `data/<ns>/smithing/metals/*.json` — метали
- зброя з інших модів без запису підхоплюється за тегами: `c:tools/spear`, `minecraft:spears`, `c:tools/mace`, `c:tools/dagger`, `minecraft:swords`, `c:tools/melee_weapon`

## сумісність між версіями

- стабільне тільки те, що в `net.picklejar.ignemadferrum.api` і `net.picklejar.ignemadferrum.timing.api`. біля кожного класу `@since` - з якої версії він є
- в межах 0.x поле чи метод API не прибирається одразу: спершу `@Deprecated` з підказкою, чим замінити, і тільки через мінорну версію - геть
- формати даних (`smithing/kinds`, `combat/weapons`, `worldgen-src`) можуть мінятися, зміни пишуться в CHANGELOG

## свій метал в аддоні

поклади в jar аддона `iaf_metals/index.json` (список id) і по файлу на метал, `iaf_metals/<id>.json`:

```json
{
  "kind": "hard",
  "color": "#3FA36B",
  "names": { "en_us": "Orichalcum", "uk_ua": ["Оріхалковий", "Оріхалкова", "Оріхалкове", "Оріхалкові"] },
  "tool": { "tier": "iron", "speed": 6.5, "durability": 300, "damage": 2.5 },
  "blows": 11,
  "mail": 1.1,
  "heat": { "melts": 1000, "work": [700, 1000], "burns": 1100, "hardness": 1.0 },
  "alloy": { "minecraft:copper_ingot": [0.85, 0.92], "iaf:tin_ingot": [0.08, 0.15] }
}
```

- `kind`: `soft` (пластини, цвяхи, дріт), `hard` (ще головки, кольчуга, броня), `brittle` (тільки лиття)
- `ingot`: чужий злиток, якщо є (`"minecraft:iron_ingot"`); без нього IAF робить свій `iaf:<id>_ingot`
- `alloy`: необов'язково, частки металів у сплаві
- `uk_ua`: прикметник у чотирьох родах (ч, ж, с, мн) або один родовий відмінок (`["дзвонової бронзи"]`)

IAF реєструє частини металу як `iaf:<id>_<частина>`, на старті генерує для них дані ковальства і показує їх сірою базою, пофарбованою в `color`. броня цього металу на тілі й головка на зібраному інструменті поки без власного вигляду.
