# Генерація світу з карти-зображення

## Призначення

Система генерує біоми світу на основі PNG-карти. Колір пікселя задає базовий біом, шари шуму додають підтипи, варіанти та річки. Тип генерації "IAF Terrumbra" з'являється як окремий варіант при створенні світу (не заміняє стандартну генерацію). Усе описується даними (JSON у ресурсах), аддон може підкласти свою карту чи палітру без коду.

## Словник

- **Карта (Map)** — PNG-зображення, де кожен піксель відповідає ділянці світу.
- **Палітра (Palette)** — JSON-мапінг кольорів пікселів на біоми з підтипами та варіантами.
- **Підтип (Subtype)** — шум-базований варіант біому (наприклад, щільний/рідкісний ліс).
- **Варіант (Variant)** — атрибут ділянки (квіти, гриби), не окремий біом.
- **Шар (Layer)** — Stateless перетворювач координат → значення. Кожен шар детерміністичний за seed.
- **Конвеєр шарів (LayerPipeline)** — послідовність шарів: Map → Zoom → Smooth → Subtype → Variant → River.
- **Проєкція (MapProjection)** — єдине перетворення піксель ↔ блок.
- **Масштаб (Scale)** — блоки на піксель (2^scalePower, наприклад 64).

## Карта файлів

| Файл | Роль | Source set |
|---|---|---|
| `MapConfig.java` | Конфіг карти (JSON): шлях, палітра, шум | common |
| `PaletteEntry.java` | Запис палітри: біом, підтипи, варіанти | common |
| `SubtypeEntry.java` | Підтип: біом + поріг шуму | common |
| `VariantEntry.java` | Варіант: id + вага | common |
| `MapProjection.java` | Проєкція піксель ↔ блок | common |
| `DeterministicNoise.java` | Детерміністичний шум (без Minecraft) | common |
| `Layer.java` | Базовий абстрактний шар | common |
| `MapLayer.java` | Базовий біом з карти | common |
| `ZoomLayer.java` | Зум із детермінованим рандомом | common |
| `SmoothLayer.java` | Згладжування меж | common |
| `SubtypeLayer.java` | Шум → підтип біому | common |
| `VariantLayer.java` | Великий + дрібний шум → варіант | common |
| `RiverLayer.java` | Річки: виділення → звуження | common |
| `LayerPipeline.java` | Конвеєр шарів | common |
| `MapDrivenBiomeSource.java` | Кастомний BiomeSource з Codec та lazy init | main |
| `MapLoader.java` | Завантаження PNG з ResourceManager | main |
| `MapConfigParser.java` | Парсинг JSON палітри (Gson) | main |
| `MapCommands.java` | Команди /iaf map reload\|info\|dump | main |
| `TerralBiomepackMap3.png` | Карта для генерації (3807×2695) | resources |
| `terral_palette.json` | Палітра + конфіг карти | resources |
| `terrubra.json` | WorldPreset для вибору при створенні світу | resources |
| `normal.json` | Тег для відображення в UI | resources |
| `en_us.json` | Переклад "IAF Terrumbra" | resources |

## Стан

- **Кастомний BiomeSource**: `iaf:map_driven` зареєстрований у `BuiltInRegistries.BIOME_SOURCE` через `RegisterEvent`.
- **Карта + палітра у ресурсах**: PNG у `assets/iaf/maps/`, палітра у `assets/iaf/map_config/`.
- **LayerPipeline як stateless конвеєр**: одна карта = один інстанс, без статичного глобального стану.
- **Детермінізм**: результат залежить лише від seed.
- **Без ліміту 256 біомів**: індексація палітри через Map<Integer, PaletteEntry>.
- **MapProjection**: публічне API для майбутніх структур, вейпоінтів, фракцій.
- **WorldPreset**: "IAF Terrumbra" з'являється як окремий варіант при створенні світу.

## Схема потоку

```
TerralBiomepackMap3.png + terral_palette.json
    ↓
MapConfig (палітра, шум, проєкція)
    ↓
LayerPipeline (seed + config + mapData)
    ↓
MapLayer (піксель → індекс палітри)
    ↓
ZoomLayer (зум із seed-рандомом)
    ↓
SmoothLayer (згладжування меж)
    ↓
SubtypeLayer (шум → підтип біому)
    ↓
VariantLayer (шум → варіант ділянки)
    ↓
RiverLayer (річки з карти)
    ↓
MapDrivenBiomeSource.getNoiseBiome(quartX, quartY, quartZ)
    ↓
Holder<Biome> → Minecraft chunk generation
```

## JSON конфігурація

### Палітра (terral_palette.json)

```json
{
  "map": "iaf:maps/TerralBiomepackMap3.png",
  "scale_power": 6,
  "origin": { "x": 0, "z": 0 },
  "palette": {
    "#059186": { "biome": "minecraft:deep_ocean" },
    "#38821D": { "biome": "minecraft:forest", "subtypes": [
      { "biome": "minecraft:old_growth_taiga", "threshold": 0.3 }
    ]},
    "#D8C3A8": { "biome": "minecraft:plains" }
  },
  "river_palette": {
    "#7E7E7E": { "biome": "minecraft:river" }
  },
  "unknown_color_policy": "ocean",
  "noise_config": {
    "subtype_layers": 3,
    "variant_coarse_scale": 128,
    "variant_fine_scale": 16,
    "river_erosion_passes": 2
  }
}
```

### WorldPreset (terrubra.json)

```json
{
  "dimensions": {
    "minecraft:overworld": {
      "type": "minecraft:overworld",
      "generator": {
        "type": "minecraft:noise",
        "settings": "minecraft:overworld",
        "biome_source": {
          "type": "iaf:map_driven",
          "config": "iaf:map_config/terral_palette",
          "fallback_biome": "minecraft:ocean"
        }
      }
    }
  }
}
```

## API для аддон-мейкерів

### Додати власну карту

1. Помістити PNG у `assets/mymod/maps/MyMap.png`.
2. Створити `data/mymod/worldgen/map_config/my_palette.json` з мапінгом кольорів.
3. Створити `data/mymod/worldgen/world_preset/my_world.json` з WorldPreset.
4. Додати тег `data/minecraft/tags/worldgen/world_preset/normal.json`.

### Використати MapProjection

```java
// Отримати проєкцію з BiomeSource
MapDrivenBiomeSource source = ...;
MapProjection projection = source.getPipeline().getProjection();

// Перетворення координат
int pixelX = projection.blockToPixelX(blockX);
int blockZ = projection.pixelToBlockZ(pixelZ);
```

## Команди

| Команда | Опис |
|---|---|
| `/iaf map reload` | Перезавантажити конфіг карти |
| `/iaf map info` | Інформація про поточну карту |
| `/iaf map dump <file.png>` | Зберегти карту у PNG |

## Відкриті питання

1. **Варіанти як атрибут ділянки** — як зберігати варіант після визначення біому? (DataComponent на Chunk, окремий Map, або ChunkAccess через NeoForge події).
2. **Тести** — LayerPipelineTest, ZoomLayerTest, PaletteParserTest, MapProjectionTest ще не написані.
3. **Запуск сервера** — генерація світу з WorldPreset "IAF Terrumbra" ще не перевірена в грі.

## Стан системи (2026-11-23)

### Скомпільовано
- Common модуль: palette, projection, noise, layer (13 класів)
- MapDrivenBiomeSource з реальним Codec (RecordCodecBuilder.mapCodec) та lazy initialization
- MapLoader для завантаження PNG з ResourceManager
- MapConfigParser для парсингу JSON палітри (Gson)
- MapCommands з підкомандами reload, info, dump
- Ресурси: карта 3807×2695, палітра з 20 кольорами, WorldPreset, тег normal, переклад

### Архітектурні рішення
- **Lazy initialization**: MapDrivenBiomeSource завантажує карту і палітру при першому виклику getNoiseBiome через ServerLifecycleHooks.getCurrentServer().getResourceManager()
- **Палітра в assets/**: JSON палітри лежить у `assets/iaf/map_config/` для доступу через ResourceManager (не datapack)
- **Codec**: читає `config` (Identifier JSON палітри), `fallback_biome` (біом), `seed` (long) з JSON
- **WorldPreset**: "IAF Terrumbra" з'являється в UI створення світу через тег `minecraft:normal`

### Не перевірено
- Запуск сервера з WorldPreset "IAF Terrumbra"
- Генерація чанків з карти
- Команди /iaf map у грі
- Тести (LayerPipelineTest, ZoomLayerTest, PaletteParserTest, MapProjectionTest)

### Заплановано
- Тести детермінізму за seed
- Варіанти як DataComponent на Chunk
- Запуск сервера та верифікація генерації
