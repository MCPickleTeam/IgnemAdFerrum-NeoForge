# Ремесло: API

публічне тільки в `net.picklejar.ignemadferrum.api`.

## знання

- файл `data/<ns>/knowledge/<id>.json`, id знання `<ns>:<id>`
- `requires`: що треба знати раніше, без цього не видається
- `implies`: що дається разом

```json
{ "requires": [ "iaf:tools" ], "implies": [ "iaf:axe_head", "iaf:handle" ] }
```

- назва для гравця: ключ перекладу `knowledge.<ns>.<id>`
- `IafKnowledge.knows(player, id)`, `known(player)`: працює і на сервері, і на клієнті
- `IafKnowledge.grant(player, ids, source)`: єдина видача; повертає те, що вивчено зараз; повтор нічого не дає
- `IafKnowledge.revoke(player, id)`
- подія `IafEvents.KnowledgeGranted(player, id, source)` на кожне нове знання
- команди: `/iaf knowledge list|grant|revoke <гравець> [id]`, дозвіл `iaf.command.knowledge`
- знання зберігаються після смерті

## джерела знань

- файл `data/<ns>/knowledge_sources/<id>.json`: `type`, `when`, `grants`
- джерело тільки видає знання через `grant`, нічого свого не відкриває

```json
{ "type": "iaf:skill_level", "when": { "skill": "smithing", "level": 5 }, "grants": [ "iaf:axe_head" ] }
```

| type | when | коли спрацьовує |
|---|---|---|
| `iaf:advancement` | `advancement` | гравець отримав досягнення |
| `iaf:skill_level` | `skill`, `level` | навичка дійшла до рівня |
| `iaf:use_item` | `item` (id або `#тег`) | ПКМ предметом |
| `iaf:blueprint` | `item` | вивчено креслення (C6) |
| `iaf:disassemble` | `item` або `kind`, `share` | розібрано річ на станції; `share` — частка частин, що повертаються (0.6) |
| `iaf:craft_item` | `item` або `kind` | скрафтив річ у сітці (швидка сокира) |

- свій тип: `IafKnowledge.sourceType("mymod:dissect", (when, player, payload) -> ...)`, викликати `IafKnowledge.fire(player, "mymod:dissect", payload)`
`when` для предметів: `item` (id або `#тег`) або `kind` (вид головки знаряддя: `axe`, `pick`...).

## доступ до збірки

- річ невідомого виду на станції можна лише «Розібрати»: гравець вчить вид, кожна частина повертається з імовірністю `share`

- вид (`smithing/kinds/*.json`) і частина (`smithing/modules/*.json`) мають поле `knowledge`
- без знання на станції не видно частин і тесання, зібрати не можна; перевіряє й сервер
- головка без свого `knowledge` бере знання свого виду; без поля взагалі — доступно всім (чужі предмети)
- стандарти: `iaf:standard/<вид>` тягне частини `iaf:part/<частина>` через `implies`
- поле `category` у знанні: підрозділ у розділі «Знання» меню «Інформація»; назва `knowledge_category.<ns>.<id>`, опис знання `knowledge.<ns>.<id>.desc`
- броня на станції: варіант виду `garment` (кольчуга, шолом...) потребує знання `iaf:armor/<варіант>`; невідому броню можна лише «Розібрати»
- `when.work` у джерелі: варіант броні (`hauberk`, `cuirass`, `brigandine`...)

## що можна робити

- поле `items` у знанні: id, `#тег` або шаблон із `*` (`iaf:*_plate`)
- станція й ковадло показують варіант, лише якщо знаєш, як зробити його результат
- якщо підходить кілька шаблонів, діє найточніший (`iaf:*_armor_plate` важить більше за `iaf:*_plate`)
- розбирання вчить і речі, і частин, що з неї випали
