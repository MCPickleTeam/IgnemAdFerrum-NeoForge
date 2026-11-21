# JUNIE_CONTEXT.md — Ignem Ad Ferrum (IAF)

Повністю прочитай цей файл, перш ніж щось змінювати. Це єдине джерело правди для завдання.

## 1. Проєкт

- Мод **Ignem Ad Ferrum (IAF)**, NeoForge для **Minecraft 26.1.2**, **Java 25** (імена Mojang, без етапу мапінгів).
- Базовий пакет `net.picklejar.ignemadferrum`, головний клас `IgnemAdFerrum`. Справжній mod id, пакет і версії дізнайся з проєкту (`gradle.properties`, клас `@Mod`). **Не змінюй версії Minecraft / NeoForge / плагінів Gradle бази.**
- Проєкт скинуто до чистого шаблону. Все нижче будується з нуля.
- Середовище Windows (`gradlew.bat`).

## 2. Що таке DataCraft і навіщо він (головне)

DataCraft це **ядро всередині IAF: бібліотека-генератор**, яка слугує і для самого мода, і як **публічне API для аддонів**.

- Мета: спрощене формулювання блоків, айтемів і сетапів генерації, щоб не прописувати вручну тисячі моделей, блокстейтів і класів. Блок чи айтем описується одним рядком у каталозі (тип, текстура за назвою, пресет), а все решта (блокстейт, модель, item-модель, лут, теги, рецепти, мова, записи креатив-вкладок) виводиться автоматично.
- **Ключова вимога: ресурси й дані генеруються під час запуску гри гравцем, а не заздалегідь.** Нікому (ні нам, ні аддонмейкерам) не треба запускати datagen перед збіркою чи комітити згенеровані файли. Каталоги описані в Java, а JSON створюється в пам'яті й віддається грі як віртуальний ресурспак / датапак.
- Офлайн-генерація у файли (`PackGenerator`) лишається лише як **інструмент розробника** (дамп того, що генерується).
- Референс за духом API: мод **Create** (описувальна, builder-стильна реєстрація, зручна для аддонів).
- **MagicUtils треба використовувати на максимум**: конфіги, команди, мова, логер, діагностика (деталі в етапах).

## 3. Референси (ТІЛЬКИ ДЛЯ ЧИТАННЯ, ніколи не змінюй)

Сусідні папки відносно папки проєкту (знайди їх; якщо ні, зупинись і спитай шлях):

| Референс | Що це |
|---|---|
| `datacraft-main/` | DataCraft: каталоги + генератор датапаків/ресурсів (корінь Gradle = ядро, `datacraft-neoforge/` = адаптер NeoForge). Збирається під NeoForge 21.10.39-beta і Java 21, тож **потрібен порт**. Зараз пише файли на диск через `PackGenerator`. |
| `Terrumbra-main/` | Попередня спроба (MC 1.21.10, Java 21). Структура, яку треба відтворити. |
| `magicutils-neoforge-bundle-1_27_4_java25.jar` | Бандл MagicUtils, modId `magicutils`, версія `1.27.4+java25`. Пакети: bootstrap, config, lang, logger, commands, messaging, diagnostics, platform, http, placeholders. |

## 4. Жорсткі правила

1. **Не вгадуй API.** Кожен клас/метод Minecraft, NeoForge, MagicUtils перевіряй за справжньою залежністю (вихідники, `javap` на jar). Якщо щось невідоме чи видалене, зупинись і повідом, а не вигадуй заміну.
2. Іди етапами з розділу 8, строго по черзі. Після кожного етапу запускай `gradlew.bat compileJava`. Не переходь далі при червоній збірці. Не пиши, що все працює, якщо не перевірив.
3. Обсяг тільки описаний тут. Жодного геймплею, жодних нових фіч, жодних рефакторингів бази поза потрібним.
4. Зберігай оригінальні імена пакетів DataCraft (`dev.theroer.datacraft.*`), щоб порт можна було порівнювати з референсом.
5. Кожного разу, коли роботу не закінчено, чесно перелічуй, що не зроблено.

## 5. Цільова структура

```
<project>/
  settings.gradle(.kts)      include: datacraft, datacraft-neoforge, common
  datacraft/                 ядро (spec, пресети, writers, sink-и), порт з datacraft-main
  datacraft-neoforge/        адаптер NeoForge: реєстрація + віртуальний пак
  common/                    платформо-незалежне: каталоги, конфіги, вхід datagen
  src/main/java/net/picklejar/ignemadferrum/
    IgnemAdFerrum.java            (було Terrumbra)
    IgnemAdFerrumClient.java      (було TerrumbraClient)
    block/ModBlocks.java
    item/ModItems.java
    item/ModCreativeModeTabs.java
    registry/ModCatalogContent.java
    world/WorldgenOverrides.java
  src/main/resources/            assets (текстури), pack.mcmeta
  src/main/templates/META-INF/neoforge.mods.toml
```

DataCraft стає **внутрішньою бібліотекою**: підпроєкти Gradle цього репозиторію, а не координати з `mavenLocal`. Замінюй `dev.theroer.datacraft:datacraft[-neoforge]:0.1.0` на `project(":datacraft")` і `project(":datacraft-neoforge")`. Прибери блоки `maven-publish`.

## 6. Мапінг класів (Terrumbra → IAF)

Пакет `net.lhvn.terrumbra` → `net.picklejar.ignemadferrum`; префікс `Terrumbra` у назвах класів → `IgnemAdFerrum`; namespace `terrumbra` → новий mod id. Поведінка та сама.

Модуль `common`:
- `catalog/TerrumbraCatalogs` → `IgnemAdFerrumCatalogs` (реєструє Ore/Storage/Building блоки та RawOre/Core айтеми в `BlockRegistry` / `ItemRegistry`)
- `catalog/CatalogTabs` (id вкладок у новому namespace)
- `catalog/blocks/{OreBlocks, StorageBlocks, BuildingBlocks}`, `catalog/items/{RawOreItems, CoreItems}`
- `config/{OreConfig, ModConfigs}` (`@ConfigFile` MagicUtils, шлях `<modid>/ores.yml`)
- `datagen/RunPackGenerator` (dev-інструмент дампу)

Основний модуль: `IgnemAdFerrum`, `IgnemAdFerrumClient`, `ModBlocks`, `ModItems`, `ModCreativeModeTabs`, `ModCatalogContent`, `WorldgenOverrides`.

Контент як у Terrumbra (ті самі руди, блоки, айтеми, текстури з `src/main/resources/assets/terrumbra/**` у `assets/<modid>/**`, з перейменуванням усіх посилань і lang-ключів). **Не переносити:** NovoAtlas, gameTest, застарілу теку `data/terrumbra/loot_tables/` (діє лише однина `loot_table`), debug-лог `HELLO FROM CLIENT SETUP`.

## 7. Як частини зв'язуються (відтвори точно)

**Конструктор** `IgnemAdFerrum(IEventBus modEventBus, ModContainer modContainer)`:
1. `NeoForgeBootstrap.forMod(MODID, ServerLifecycleHooks::getCurrentServer).language("en").buildRuntime()`, потім `LOGGER = bootstrap.logger()`.
2. `ModConfigs.init(bootstrap.configManager())` (конфіг MagicUtils читається вже в конструкторі).
3. `ModCatalogContent.register(modEventBus)`, `registerWorldgen(modEventBus, WorldgenOverrides::forBlock)`, `ModCreativeModeTabs.register(modEventBus)`, `modEventBus.addListener(ModCatalogContent::populateCreativeTabs)`.
4. Клієнт: `@Mod(value = MODID, dist = Dist.CLIENT)`, extension point `ConfigurationScreen`.

**ModCatalogContent**: лінивий singleton `NeoForgeCatalogAdapter` (`Catalogs.bootstrap()`, `new NeoForgeCatalogAdapter(MODID)`, `registerCatalogs()`); методи `requireBlock/requireItem/block/item/blocks/items`. `ModBlocks`/`ModItems` тримають `DeferredBlock`/`DeferredItem` через `ModCatalogContent.requireBlock(id)`.

**Overlay hosts**: одна руда розгортається в блок на кожну породу-господаря (`stone`, `deepslate`, ..., плюс кастомні `red_slate`, `grey_granite`). Це поведінка DataCraft, збережи її.

**Реєстри (блоки, айтеми, вкладки) реєструються завжди.** Це Java-реєстрація і вона має бути відомою до `RegisterEvent`. Динамічно генеруються лише JSON-ресурси/дані.

## 8. Етапи

### Етап A. Порт DataCraft як внутрішньої бібліотеки
- Скопіюй `datacraft-main` у підпроєкти `datacraft/` та `datacraft-neoforge/`. Toolchain Java 25.
- `datacraft-neoforge`: використовуй версію NeoForge і плагін проєкту (не `21.10.39-beta`). Виправ поломки API за справжніми вихідниками (наприклад, `ResourceLocation` міг бути перейменований, перевір, не припускай).
- Lombok має підтримувати JDK 25 (перевір, що компілюється).
- Зроби namespace у `PackGenerator` параметром (аргумент `--namespace`), а не константою `terrumbra`.
- Готово, коли `:datacraft:compileJava` і `:datacraft-neoforge:compileJava` зелені.

### Етап B. MagicUtils точно як у Terrumbra
У Terrumbra: плагіни `magicutils.target` + `magicutils.consumer-neoforge`, блок `magicutilsConsumer { magicutilsVersion = ... }`, `jarJar("dev.ua.theroer:magicutils-neoforge-bundle:<версія>")`, `annotationProcessor("dev.ua.theroer:magicutils-processor:<версія>")`, `common` компілюється проти `magicutils-core`.
1. Спочатку спробуй відтворити це з версією `1.27.4` (для цього jar суфікс `+java25`). Перевір, які плагіни й артефакти реально резолвляться.
2. Якщо не резолвляться, використай наданий jar: скопіюй у `libs/`, компілюй проти нього й вклади як jar-in-jar мод. **MagicUtils має завантажуватися рівно один раз** (ніколи одночасно в jar-in-jar і на classpath).
3. Повідом, який шлях використано і чому.
- Перевір API через `javap`: `NeoForgeBootstrap.forMod(...)`, `.language(..)`, `.buildRuntime()`, `ConfigManager.register(Class)`, анотації `@ConfigFile`, `@ConfigSection`, `@ConfigValue`, `@Comment`. У Terrumbra була 1.22.0, а тут 1.27.4, тож сигнатури могли змінитися.
- Готово, коли `common` та основний модуль компілюються з MagicUtils.

### Етап C. Класи Terrumbra та їх зв'язок
Створи всі класи з розділу 6 за схемою розділу 7. Перенеси Gradle-налаштування з `build.gradle.kts` / `common/build.gradle.kts` Terrumbra.
- Вбудуй прості бібліотеки (`datacraft-neoforge`, `common`) у jar мода як у Terrumbra (`embeddedRuntime`), **виключивши `com/google/gson/**`** (друга копія gson ламає читання `pack.mcmeta` з ClassCastException).
- Terrumbra запускалась із fat-jar у `run/mods` (без блоку `mods {}`), бо з `build/classes` були помилки реєстрів «Not bootstrapped». Відтвори її налаштування запуску. Якщо dev-server помічник недоступний для цієї версії, повідом і запропонуй мінімальну альтернативу.
- Готово, коли `gradlew.bat compileJava` зелений.

### Етап D. Генерація під час запуску гри (головна вимога DataCraft)
1. У ядрі додай абстракцію виходу, наприклад `ResourceSink` (записати файл за шляхом відносно кореня паку, на кшталт `assets/<ns>/blockstates/x.json`). Перероби наявні writer-и (`BlockResourceWriter`, `ItemModelWriter`, `ItemDescriptorWriter`, `RecipeWriter`, `BlockTagWriter`, `WorldgenWriter`) так, щоб вони писали через sink. Реалізації: `DirectorySink` (стара поведінка, `PackGenerator.main` продовжує працювати як dev-дамп) і `MemorySink` (мапа шлях → байти).
2. У `datacraft-neoforge` зроби віртуальний `PackResources` (перевір справжній інтерфейс у 26.1.2), який віддає вміст `MemorySink`. Зареєструй його через `AddPackFindersEvent` для **клієнтських ресурсів і серверних даних**. Пак має бути обов'язковим і ввімкненим за замовчуванням, але з пріоритетом, який дозволяє гравцям перекривати його своїми паками (перевір, як це виставляється).
3. Генерація запускається автоматично, коли каталоги вже відомі, без жодних кроків до запуску. Підтримуй **кілька namespace** (мінімум: namespace мода; архітектурно заклади namespace на кожен каталог, щоб аддони могли додавати свої).
4. Збірка більше **не залежить** від `src/generated/resources` і від завдання `packGen`: прибери `processResources.dependsOn(packGen)` і `srcDir`. Завдання `packGen` лишається як необов'язковий інструмент.
5. Перевірка текстур/мови працює в рантаймі через логер (не падає на відсутній текстурі, а попереджає).
- Готово, коли теку `src/generated/resources` повністю видалено, а `runClient` усе одно показує блоки з моделями й текстурами, працюють рецепти, лут і теги, є назви блоків.

### Етап E. MagicUtils на максимум і підсумкова перевірка
Використай усе, що справді є в бандлі й підходить (перевір через `javap`, нічого не вигадуй):
- **Конфіг**: перемикачі функцій DataCraft (наприклад, `runtimeGeneration`, `dumpOnStart`, `validateOnStart`), налаштування руд; усе через `@ConfigFile`/`@ConfigValue`/`@Comment`.
- **Команди** (модуль commands): корінь `/iaf`, підкоманди `datacraft dump [шлях]`, `datacraft validate`, `datacraft stats`, `config reload`. Дамп пише згенерований пак на диск через `DirectorySink`.
- **Мова** (модуль lang): усі повідомлення гравцю беруться з мовних файлів, а не з коду.
- **Логер**: окремий під-логер для DataCraft; **діагностика** і **messaging**, якщо їх API підходить.
- Підсумкова перевірка: `runClient` стартує без помилок про дублікати реєстрацій чи відсутні текстури; у грі є креатив-вкладки, руди з варіантами по породах; працює `/iaf datacraft dump`; жодного слова `terrumbra` поза теками референсів (`grep -ri terrumbra`).

## 9. Формат звіту

Наприкінці кожного етапу: список створених/змінених файлів, що перенесено чи відхилено від Terrumbra і чому, який шлях MagicUtils використано (плагін чи локальний jar), які API довелося змінити (старе → нове), що лишилося неперевіреним, чи компілюється збірка.

## 10. На майбутнє (зараз не робити)

- Геймплей розбито на модулі з перемикачами. Правило: **реєстри (блоки, айтеми, пакети, GUI-шари) завжди реєструються; перемикач модуля лише вмикає/вимикає поведінку в обробниках подій.**
- Публічне fluent-API для аддонів у стилі Create (реєстратор на mod id, builder-и блоків/айтемів). Тримай ядро DataCraft незалежним від конкретного мода (без жорстко прописаних namespace), щоб його можна було відкрити як API.
