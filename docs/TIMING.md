# Система таймінгового використання

## Призначення

Система додає затримку перед виконанням дій у грі. Гравець утримує праву кнопку миші, навколо прицілу з'являється кільце прогресу, і після завершення прогресу дія виконується (скриня відкривається, блок ставиться, тварина доїться тощо).

## Словник

- **Клас таймера (TimerClass)** — категорія взаємодії з базовою тривалістю (наприклад, `iaf:container` = 25 тіків).
- **Прив'язка (TimerBinding)** — правило "якщо ціль відповідає, то клас X з множником M".
- **Множник (multiplier)** — коефіцієнт, що множить базову тривалість (2.0 для поличок).
- **Виконавець (ExecutorType)** — як виконується дія після таймера: `VANILLA_USE` (повторює ванільну взаємодію) або `CUSTOM` (спеціальна логіка).
- **Контекст (InteractionContext)** — дані про поточну взаємодію: тип, гравець, рука, предмет, ціль.

## Карта файлів

| Файл | Роль | Source set |
|---|---|---|
| `TimerClass.java` | Класи таймерів з baseTicks + TagKey для аддонів | main |
| `TimerBinding.java` | Прив'язки з фільтрами цілі | main |
| `InteractionContext.java` | Контекст взаємодії | main |
| `TimerResolver.java` | Розв'язує прив'язку для контексту (теги → bindings) | main |
| `BuiltInBindings.java` | Вбудовані прив'язки IAF | main |
| `InteractionPredicates.java` | Спільні предикати предметів і сутностей | main |
| `BlockPredicates.java` | Предикати блоків (Container, MenuProvider, Bed, Exempt) | main |
| `EntityPredicates.java` | Предикати сутностей (mounts, shearable) | main |
| `InteractionContextFactory.java` | Фабрика контекстів (server + client) | main |
| `InteractionPipeline.java` | Єдиний конвеєр для всіх подій | main |
| `BlockAdapter.java` | RightClickBlock → InteractionContext | main |
| `EntityAdapter.java` | EntityInteractSpecific → InteractionContext | main |
| `InteractionTimer.java` | Серверний таймер | main |
| `InteractionState.java` | Стан активної взаємодії | main |
| `InteractionProgressRenderer.java` | Клієнтські дані (synced) | main |
| `InteractionProgressBarRenderer.java` | Клієнтський рендерер кільця | client |
| `MountMountHandler.java` | EntityMountEvent → універсальні mounts | main |
| `TimerBindings.java` | Публічне API для аддон-мейкерів | main |

## Стан

- **Одне джерело правди**: `TimerResolver` використовується і сервером, і клієнтом.
- **Клієнт не обчислює тіки**: тривалість приходить з `ConfirmStartS2C`.
- **getUseDuration() > 0**: універсальна перевірка виключень (їжа, зілля, bow, crossbow, shield, trident, spyglass, goat horn).
- **Теги для аддонів**: кожен `TimerClass` має `TagKey<Block>`, `TagKey<Item>`, `TagKey<EntityType<?>>` у форматі `iaf:timer/<id>`.
- **Жодних JSON-тегів у resources**: всі теги створюються програмно.
- **Жодних ID-констант**: `Blocks.`, `Items.`, `EntityType.` відсутні в timing-коді.
- **checkTimingForbiddenPatterns**: Gradle-завдання, підключено до `check` lifecycle. Перевіряє 29 файлів (timing, network, commands, client, config).
- **Конфіг timedItems**: предмети без універсального інтерфейсу (armor_stand, bone_meal) додаються через YAML конфіг.
- **MountMountHandler**: EntityMountEvent — універсальне розпізнавання mounts без instanceof.
- **TimerBindings API**: публічне API для аддон-мейкерів (forBlockTag, forItem, forEntity тощо).
- **Універсальні механізми**: `DispensibleContainerItem` для відер, `canPerformAction(SHEARS_DIG)` для ножиць, `DataComponents.ENTITY_DATA` для яєць спавна.

## Схема потоку

```
Подія (RightClickBlock/EntityInteractSpecific/RightClickItem)
    ↓
Адаптер (BlockAdapter/EntityAdapter/ItemUseAdapter)
    ↓
InteractionPipeline.handle(InteractionContext)
    ↓
TimerResolver.resolve() → TimerResolution або null
    ↓
Якщо null → ванільна поведінка
Якщо є → скасувати подію, старт стану, синхронізація клієнту
    ↓
Сервер щотіка перевіряє: приціл, предмет, дистанцію
    ↓
Клієнт малює кільце прогресу
    ↓
Завершення → виконавець (VANILLA_USE/CUSTOM)
```

## Формула тривалості

```
duration = round(baseTicks × binding.multiplier × configClassMultiplier × configTargetMultiplier × globalMultiplier)
```

Мінімум 0. Множник 0 = миттєво. Множник -1 = ванільно (null).

## Порядок розв'язання

0. Пріоритетні прив'язки (`TimerBindings.forBlockFirst`) — перевіряються ще до виключень, для вузьких випадків, що
   мають перебити широкий виняток
1. Виключення (-1) для id або тегу → null (ванільно)
2. Явна прив'язка за точним id блоку/предмета/сутності
3. Прив'язка за тегом
4. Прив'язка за здатністю предмета + фільтр цілі
5. Нічого не знайдено → null (ванільно)

## Вбудовані класи таймерів

| Клас | baseTicks | ExecutorType | Опис |
|---|---|---|---|
| `iaf:container` | 25 | VANILLA_USE | Скрині, бочки, шалкери (0.4×) |
| `iaf:workstation` | 25 | VANILLA_USE | Верстати, печі, ковадла |
| `iaf:bed` | 15 | VANILLA_USE | Ліжка |
| `iaf:mount` | 15 | VANILLA_USE | Човни, коні, вагонетки |
| `iaf:till` | 20 | VANILLA_USE | Мотика на землю |
| `iaf:path` | 20 | VANILLA_USE | Лопата на стежку |
| `iaf:plant` | 10 | VANILLA_USE | Насіння, саджанці |
| `iaf:bone_meal` | 20 | VANILLA_USE | Кісткове борошно |
| `iaf:hang` | 20 | VANILLA_USE | Рамки, картини, горщики, armor stand, spawn eggs |
| `iaf:shear` | 20 | VANILLA_USE | Стрижка овець |
| `iaf:milk` | 20 | VANILLA_USE | Доїння корів/коз |
| `iaf:bucket` | 15 | VANILLA_USE | Відра з водою/лавою |
| `iaf:place_block` | 10 | VANILLA_USE | Постановка блоку |

## Конфігурація

Файл: `config/iaf/timing.yml`

```yaml
enabled: true
hold_to_use: true
skip_in_creative: true
global_multiplier: 1.0
chest_open_ticks: 25
```

Команда `/iaf interaction reload` перечитує конфіг і пересилає гравцям.

## Теги для аддонів

Кожен `TimerClass` має три `TagKey`, які створюються програмно (lazy initialization):

| Тег | Тип | Формат |
|---|---|---|
| `iaf:timer/container` | Block | `iaf:timer/<class_id>` |
| `iaf:timer/container` | Item | `iaf:timer/<class_id>` |
| `iaf:timer/container` | EntityType | `iaf:timer/<class_id>` |

Жодних JSON-файлів у `src/main/resources/data/iaf/tags/` — теги існують тільки в коді.

### Як аддон-мейкер додає блок з таймером

Створити `data/mymod/tags/block/timer/container.json`:
```json
{"values": ["mymod:my_chest"]}
```

Блок автоматично отримає таймер `iaf:container` (25 тіків).

### Як аддон-мейкер додає предмет з таймером

Створити `data/mymod/tags/item/timer/hang.json`:
```json
{"values": ["mymod:my_frame"]}
```

Предмет автоматично отримає таймер `iaf:hang` (20 тіків).

### Як аддон-мейкер додає сутність з таймером

Створити `data/mymod/tags/entity_type/timer/mount.json`:
```json
{"values": ["mymod:slug_mount"]}
```

Сутність автоматично отримає таймер `iaf:mount` (15 тіків).

### Пріоритет

Теги перевіряються **перед** вбудованими прив'язками. Якщо аддон додає блок у тег `iaf:timer/container`, він отримає таймер навіть якщо вбудована прив'язка не покриває цей блок.

## Універсальні механізми розпізнавання

Система використовує **типізацію за поведінкою**, а не за ID:

| Механізм | Що розпізнає | Універсальність |
|---|---|---|
| `BlockEntity instanceof Container` | Скрині, бочки, воронки, роздавачі, шалкери | Так — будь-який BlockEntity з Container |
| `BlockState.getMenuProvider() != null` | Верстати, печі, зачарування, ткацький верстат, картографія, лектерн | Так — будь-який блок з GUI |
| `BedBlock instanceof` + `BlockTags.BEDS` | Ліжка | Так — спадкоємці + теги |
| `ItemAbility.HOE_TILL` / `SHOVEL_FLATTEN` | Мотика, лопата | Так — NeoForge, модові інструменти |
| `DispensibleContainerItem instanceof` | Відра (water, lava, powder snow, mob buckets) | Так — інтерфейс, не клас |
| `canPerformAction(SHEARS_DIG)` | Ножиці | Так — NeoForge IItemExtension |
| `DataComponents.ENTITY_DATA` | Яйця спавна | Так — DataComponent, не клас |
| `HangingEntityItem instanceof` | Рамка, картина | Так — спадкоємці |
| `ArmorStandItem instanceof` (config timedItems fallback) | Armor stand | Частково — через конфіг |
| `BoneMealItem instanceof` (config timedItems fallback) | Кісткове борошно | Частково — через конфіг |
| `BlockItem` + `BlockTags.CROPS/SAPLINGS` | Насіння, саджанці | Так — модові блоки в тегах |
| `getUseDuration(player) > 0` | Виключення (їжа, зілля, bow, crossbow, shield, trident, spyglass, goat horn) | Так — будь-який предмет з use duration |
| `Shearable instanceof` | Стрижувані сутності (sheep, snow golem, bogged, mooshroom) | Так — реалізатори інтерфейсу |
| `AbstractBoat/Minecart/AbstractHorse/Llama/Camel/Pig/Strider instanceof` | Маунти | Частково — спадкоємці ванільних класів |
| `Animal instanceof` + `DispensibleContainerItem` | Доїння | Частково — модові дойні тварини потребують тегу |

## Тест-охоронець

`gradlew.bat checkTimingForbiddenPatterns` — перевіряє timing-файли на заборонені шаблони:
- `Blocks.CONSTANT` — конкретні блоки
- `Items.CONSTANT` — конкретні предмети
- `EntityType.CONSTANT` — конкретні сутності
- `"minecraft:constant"` — рядкові ID

Дозволені винятки: `BlockTags.*`, `ItemTags.*`, `DataComponents.*`, `ItemAbilities.*`, instanceof на класи.

## Універсальні механізми прив'язок

Система використовує **інтерфейси, DataComponents і ItemAbilities** як основний механізм. instanceof — це fallback для випадків, коли універсального механізму немає.

### Блоки: BlockPredicates

| Метод | Механізм | Покриває |
|---|---|---|
| `isContainer()` | `BlockEntity instanceof Container` | Скрині, бочки, воронки, роздавачі, шалкери, ender chest |
| `isWorkstation()` | `BlockState.getMenuProvider() != null` | Верстати, печі, зачарування, ткацький верстат, картографія, лектерн, ковадла |
| `isBed()` | `BedBlock instanceof` + `BlockTags.BEDS` | Усі 16 кольорів ліжок |
### Предмети: InteractionPredicates

| Механізм | Покриває |
|---|---|
| `ItemAbilities.HOE_TILL` | Будь-яка мотика (ванільна + модова) |
| `ItemAbilities.SHOVEL_FLATTEN` | Будь-яка лопата (ванільна + модова) |
| `BlockItem instanceof` | Постановка блоку |
| `DispensibleContainerItem instanceof` | Відра (water, lava, powder snow, mob buckets) |
| `canPerformAction(SHEARS_DIG)` | Ножиці (ванільні + модові) |
| `DataComponents.ENTITY_DATA` | Яйця спавна (ванільні + модові) |
| `HangingEntityItem instanceof` | Item frame, painting |
| `ArmorStandItem instanceof` | Armor stand |
| `BoneMealItem instanceof` | Кісткове борошно |
| `getUseDuration(player) > 0` | Виключення (їжа, зілля, bow, crossbow, shield, trident, spyglass, goat horn) |

### Сутності: EntityPredicates

| Метод | Механізм | Покриває |
|---|---|---|
| `isShearable()` | `Shearable instanceof` | Овець, снігові големи, bogged, mooshroom, модові |

**Mounts**: `MountMountHandler` слухає `EntityMountEvent` — універсально для будь-якої сутності, що приймає пасажирів. Жодного instanceof списку.

Модові сутності, що спадкують ванільні класи, розпізнаються автоматично.

## API для аддон-мейкерів

### Як модові блоки отримують таймер

**Автоматично** — якщо BlockEntity реалізує інтерфейс:
- `BlockEntity instanceof Container` → автоматично `iaf:container` (25 тіків)
- `BlockState.getMenuProvider() != null` → автоматично `iaf:workstation` (25 тіків)
- `BedBlock instanceof` → автоматично `iaf:bed` (15 тіків)

**Через тег** — якщо блок не має відповідного інтерфейсу:
```json
// data/mymod/tags/block/timer/workstation.json
{"values":["mymod:my_workstation"]}
```

### Як модові предмети отримують таймер

**Автоматично** — якщо предмет реалізує інтерфейс або має DataComponent:
- `BlockItem` → `iaf:place_block` (10 тіків)
- `DispensibleContainerItem` (інтерфейс) → `iaf:bucket` (15 тіків)
- `canPerformAction(SHEARS_DIG)` (NeoForge) → `iaf:shear` (20 тіків)
- `DataComponents.ENTITY_DATA` → `iaf:hang` (20 тіків, spawn eggs)
- `HangingEntityItem` → `iaf:hang` (20 тіків, рамки, картини)
- `getUseDuration(player) > 0` → автоматично виключений

**Через тег** — якщо предмет не має відповідного інтерфейсу:
```json
// data/mymod/tags/item/timer/hang.json
{"values":["mymod:my_frame"]}
```

### Як модові сутності отримують таймер

**Автоматично** — якщо сутність спадкує ванільний клас або реалізує інтерфейс:
- `AbstractBoat`, `Minecart`, `AbstractHorse`, `Llama`, `Camel`, `Pig`, `Strider` → `iaf:mount` (15 тіків)
- `Shearable` (інтерфейс) → `iaf:shear` (20 тіків)

**Через тег** — для сутностей без відповідного інтерфейсу:
```json
// data/mymod/tags/entity_type/timer/mount.json
{"values":["mymod:slug_mount"]}
```

### Додати виключення

```java
TimerBindings.exemptItem(TagKey.create(Item.ITEM_TAG_KEY, Identifier.fromNamespaceAndPath("mymod", "instant_tools")));
```

### Публічне API (TimerBindings)

```java
// Блоки через тег
TimerBindings.forBlockTag(
    TagKey.create(Block.BLOCK_TAG_KEY, Identifier.fromNamespaceAndPath("mymod", "my_containers")),
    TimerClass.CONTAINER, 1.0
);

// Предмети через предикат
TimerBindings.forItem(
    TimerClass.WORKSTATION, 1.0,
    (stack, ctx) -> stack.getItem() instanceof MyCustomItem
);

// Сутності через предикат
TimerBindings.forEntity(
    TimerClass.MOUNT, 1.0,
    (entity, ctx) -> entity instanceof MyCustomMount
);

// Множники
TimerBindings.setClassMultiplier("container", 0.5);
TimerBindings.setGlobalMultiplier(2.0);
```

### Конфіг timedItems

Для предметів без універсального інтерфейсу (armor_stand, bone_meal, або модові предмети):

```yaml
# config/ignemadferrum/timing.yml
timedItems:
  minecraft:armor_stand: iaf:hang
  minecraft:bone_meal: iaf:bone_meal
  mymod:custom_item: iaf:place_block
```

Предмет отримає таймер на будь-який ПКМ-клік, незалежно від функції.

## Інструменти налагодження

- `/iaf interaction status` — показує таймери для всіх блоків (пагінація по 12 рядків)
- `/iaf interaction reload` — перечитує конфіг
- INFO-логи на сервері: старт, скасування з причиною, завершення
- INFO-логи на клієнті: старт, скасування з причиною

### Свої завершення таймера

`InteractionTimer.CUSTOM_COMPLETIONS` — список `(гравець, влучання) -> boolean`: для CUSTOM-таймерів, де по завершенні
треба зробити щось своє замість повтору використання блоку. Хто перший повернув true — той і зробив.

### Зміна налаштувань у грі

Таймінг міняється з вкладки «Сервер» налаштувань мода (`SettingC2S`, тільки власник світу чи оператор), не лише в
одиночній грі.

## Стан системи (2026-11-23)

### Перевірено в грі
- Скриня, верстак, піч, ліжко, шалкер — таймер працює
- Двері, важіль — миттєво, без таймера
- Мотика, лопата — таймер працює
- Постановка блоку — таймер 10 тіків
- Рамка, картина, armor stand — таймер 20 тіків
- Стрижка овець — таймер + вовна випадає
- Доїння корів — таймер + молоко збирається
- Відра з водою/лавою — таймер 15 тіків
- Яйця спавна — таймер + моб спавниться
- Кущі ягід — таймер при зборі порожньою рукою
- Човни (включно з chest boats), вагонетки, коні — таймер
- Shift+ПКМ — миттєво, без таймера
- Зачарування, ткацький верстат, картографія — таймер (через getMenuProvider)
- getUseDuration() > 0 — їжа, зілля, bow, crossbow, shield, trident, spyglass, goat horn виключені

### Лише скомпільовано
- Універсальні механізми: `DispensibleContainerItem`, `canPerformAction(SHEARS_DIG)`, `DataComponents.ENTITY_DATA`, `SelectableSlotContainer`
- Конфіг timedItems (armor_stand, bone_meal)
- TimerBindings API
- checkTimingForbiddenPatterns: 29 файлів, 0 заборонених шаблонів
- Юніт-тести: 23/23 пройшли (15 TimerResolverTest + 8 TimerBindingsTest)

### Заплановано (не реалізовано)
- Етап C: виконавці (VANILLA_USE/CUSTOM рефакторинг)
- Ланцюжкове продовження (chain continuation)
- Аудит мультиплеєра (PlayerChangedDimension, PlayerRespawn, ServerAboutToStop)

## Чек-лист ручного тестування

- [x] Скриня відкривається після утримання ПКМ
- [x] Кільце прогресу з'являється навколо прицілу
- [x] Відпускання кнопки скасовує цикл
- [x] Відхід від скрині скасовує цикл
- [x] Мотика на землі працює
- [x] Лопата на стежку працює
- [x] Піч і ліжко
- [x] Блок у руці (ставиться після таймеру)
- [x] Ендер-скриня, подвійна скриня
- [x] Стрижка овець
- [x] Доїння корів
- [x] Човни та коні (через EntityMountEvent)
- [ ] Вудка та запальничка
- [x] Збір врожаю (кущі ягід)
- [x] Лук, щит, трезубець без таймера (виключення)
- [ ] Креатив без таймера
