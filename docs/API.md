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
- `data/<ns>/smithing/slots/<slot>.json` — слот модульного інструмента: коли відкритий, вага в якості, час, звук, іржа. опис полів — у `ToolSlots.java`. `"enabled": false` вимикає слот. у модулях чужий слот пишеться з namespace: `"slot": "addon:gem"`, переклади — `smithing.<ns>.slot_gem`, `closed_gem`, `slot_nothing_gem`, `work_gem`
- вигляд деталі на інструменті: у моделі предмета `"property": "iaf:part", "slot": "handle"` (ключ деталі) та `"iaf:part_rust"`. поки все в одному `items/modular_tool.json`, тож аддону треба його перекрити
- `data/<ns>/combat/weapons/*.json` — бойові записи зброї. `"training": 0.25` — тренувальна: шкоди не завдає, число — шанс, що удар потре одяг цілі
- `data/<ns>/smithing/modules/*.json` — деталі. у головки `"becomes": "addon:bone_axe"` — цілий інструмент стає цим предметом (але лишається розбірним), `"made_with": [...]` — з яких деталей такий предмет, якщо його не збирали на столі
- `data/<ns>/smithing/carving/<id>.json` — що з чого витісують на столі: `{ "from": "minecraft:flint", "count": 3, "make": "iaf:flint_axe_head" }`. `from` — предмет або `#тег`, ще можна `amount`, `order`, `sound`. `"amount": 0` прибирає
- `data/<ns>/smithing/tool_materials/*.json` — матеріал головки. з `"training": 0.25` зброя тренувальна
- `data/<ns>/hints/<id>.json` — підказка, коли щось стається вперше: `{ "action": "addon:brewed", "chapter": "addon:brewing" }`. дія та сама, що в `IafGuide.action`. тексти `hint.<ns>.<id>.title|text`, розділ в Інформації `info.<ns>.<розділ>.title|text` (наші — без namespace: `"stamina"`). клавіша в тексті — `{key.iaf.dodge}`. вимкнути: `"enabled": false`. наші дії: `iaf:` noticed, struck, winded, blocked, parried, dodged, wounded, bleeding, clothes_broken, combo, bow_drawn, skill_up, died, at_<блок станції>
- `data/iaf/data_maps/block/pebble.json` (карти з різних модів зливаються) — який камінець лежить над яким каменем
- `data/iaf/data_maps/item/lays_down.json` — який предмет кладеться на землю яким блоком (кремінь, палиця)
- теги: біоми з камінцями й гілками `iaf:has_ground_litter`, на чому вони лежать — блоки `iaf:litter_ground`
- `data/<ns>/smithing/metals/*.json` — метали
- `data/<ns>/guide/<id>.json` — навчальний квест: кроки, порядок, нагорода. опис полів — у `GuideQuest.java`. крок = звичайне досягнення без `display`, тож годиться будь-який тригер. для своїх дій є тригер `iaf:action` (`"conditions": {"action": "addon:brewed"}`), шлеться через `IafGuide.action(player, id)`. свій квест вимикає `"enabled": false`, усе навчання — `guide: false` у `gameplay.yml`
- `data/iaf/loot_table/gameplay/start_kit.json` — стартовий набір, звичайна таблиця здобичі. одяг одразу вдягається, решта в інвентар. порожні `pools` — нічого не видавати
- зброя з інших модів без запису підхоплюється за тегами: `c:tools/spear`, `minecraft:spears`, `c:tools/mace`, `c:tools/dagger`, `minecraft:swords`, `c:tools/melee_weapon`

## сумісність між версіями

- стабільне тільки те, що в `net.picklejar.ignemadferrum.api` і `net.picklejar.ignemadferrum.timing.api`. біля кожного класу `@since` - з якої версії він є
- в межах 0.x поле чи метод API не прибирається одразу: спершу `@Deprecated` з підказкою, чим замінити, і тільки через мінорну версію - геть
- формати даних (`smithing/kinds`, `smithing/slots`, `combat/weapons`, `worldgen-src`) можуть мінятися, зміни пишуться в CHANGELOG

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
