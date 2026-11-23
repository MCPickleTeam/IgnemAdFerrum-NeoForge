package net.picklejar.ignemadferrum.worldgen.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.worldgen.layer.LayerPipeline;
import net.picklejar.ignemadferrum.common.worldgen.palette.MapConfig;
import net.picklejar.ignemadferrum.common.worldgen.palette.PaletteEntry;
import net.picklejar.ignemadferrum.common.worldgen.projection.MapProjection;
import net.picklejar.ignemadferrum.worldgen.loader.MapConfigParser;
import net.picklejar.ignemadferrum.worldgen.loader.MapLoader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * A BiomeSource that generates biomes from a PNG map image.
 *
 * <p>Uses LayerPipeline to determine biome at each position based on:
 * - Map pixel color → base biome
 * - Noise layers → subtypes and variants
 * - River detection → river biomes
 *
 * <p>The codec reads two parameters from JSON:
 * - "config": Identifier for the map config JSON (e.g., "iaf:terral")
 * - "fallback_biome": Fallback biome for unknown colors
 *
 * <p>The actual map loading happens lazily when the world is created,
 * using the server's ResourceManager.
 */
public class MapDrivenBiomeSource extends BiomeSource {

    public static final MapCodec<MapDrivenBiomeSource> CODEC = RecordCodecBuilder.mapCodec(
            inst -> inst.group(
                    Identifier.CODEC.fieldOf("config").forGetter(s -> s.configId),
                    Biome.CODEC.fieldOf("fallback_biome").forGetter(s -> s.fallbackBiome),
                    Codec.LONG.optionalFieldOf("seed", 0L).forGetter(s -> s.seed)
            )
            .apply(inst, inst.stable(MapDrivenBiomeSource::fromCodec))
    );

    private final Identifier configId;
    private final Holder<Biome> fallbackBiome;
    private final long seed;

    // Lazy-loaded components
    private volatile MapConfig config;
    private volatile LayerPipeline pipeline;
    private volatile java.util.List<Integer> paletteKeysList;
    private volatile boolean initialized = false;
    private volatile Throwable initError;

    public MapDrivenBiomeSource(Identifier configId, Holder<Biome> fallbackBiome, long seed) {
        this.configId = configId;
        this.fallbackBiome = fallbackBiome;
        this.seed = seed;
    }

    /**
     * Creates a MapDrivenBiomeSource from codec parameters.
     */
    private static MapDrivenBiomeSource fromCodec(Identifier configId, Holder<Biome> fallbackBiome, long seed) {
        return new MapDrivenBiomeSource(configId, fallbackBiome, seed);
    }

    /**
     * Lazy initialization of the map config and pipeline.
     */
    private void ensureInitialized() {
        if (initialized) {
            return;
        }

        synchronized (this) {
            if (initialized) {
                return;
            }

            try {
                var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
                if (server == null) {
                    throw new IllegalStateException("Server not available for map loading");
                }

                // Parse config JSON
                this.config = MapConfigParser.parse(server.getResourceManager(), configId);

                // Load map image
                Identifier mapId = Identifier.tryParse(config.map());
                if (mapId == null) {
                    throw new IllegalArgumentException("Invalid map identifier: " + config.map());
                }

                MapLoader.MapData mapData = MapLoader.load(server.getResourceManager(), mapId);

                // Create projection
                MapProjection projection = new MapProjection(
                        config.scale(),
                        config.originX(),
                        config.originZ(),
                        mapData.width(),
                        mapData.height()
                );

                // Build pipeline
                this.pipeline = new LayerPipeline(seed, config, projection, mapData.pixels(), mapData.width(), mapData.height());
                this.paletteKeysList = new ArrayList<>(config.palette().keySet());

                IgnemAdFerrum.LOGGER.info("Initialized MapDrivenBiomeSource with config " + configId);
            } catch (Throwable t) {
                this.initError = t;
                IgnemAdFerrum.LOGGER.error("Failed to initialize MapDrivenBiomeSource: " + t.getMessage(), t);
            }

            this.initialized = true;
        }
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        ensureInitialized();

        if (initError != null || config == null) {
            return Stream.of(fallbackBiome);
        }

        // Collect all biomes from the palette plus fallback
        Stream<Holder<Biome>> paletteBiomes = config.palette().values().stream()
                .map(entry -> resolveBiome(entry.biome()))
                .filter(Optional::isPresent)
                .map(Optional::get);

        Stream<Holder<Biome>> subtypeBiomes = config.palette().values().stream()
                .flatMap(entry -> entry.subtypes().stream())
                .map(subtype -> resolveBiome(subtype.biome()))
                .filter(Optional::isPresent)
                .map(Optional::get);

        Stream<Holder<Biome>> riverBiomes = config.riverPalette().values().stream()
                .map(entry -> resolveBiome(entry.biome()))
                .filter(Optional::isPresent)
                .map(Optional::get);

        return Stream.concat(
                Stream.concat(paletteBiomes, subtypeBiomes),
                Stream.concat(riverBiomes, Stream.of(fallbackBiome))
        );
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        ensureInitialized();

        if (initError != null || pipeline == null || config == null) {
            return fallbackBiome;
        }

        // Convert quarter coordinates to block coordinates
        int blockX = quartX << 2;
        int blockZ = quartZ << 2;

        // Check river first
        if (pipeline.isRiver(blockX, blockZ)) {
            // Return first river biome
            if (!config.riverPalette().isEmpty()) {
                PaletteEntry riverEntry = config.riverPalette().values().iterator().next();
                Optional<Holder<Biome>> riverBiome = resolveBiome(riverEntry.biome());
                if (riverBiome.isPresent()) {
                    return riverBiome.get();
                }
            }
        }

        // Get biome index from pipeline
        int biomeIndex = pipeline.getBiomeIndex(blockX, blockZ);
        if (biomeIndex < 0) {
            return fallbackBiome;
        }

        // Look up the palette entry
        if (paletteKeysList == null || biomeIndex >= paletteKeysList.size()) {
            return fallbackBiome;
        }

        int colorKey = paletteKeysList.get(biomeIndex);
        PaletteEntry entry = config.palette().get(colorKey);
        if (entry == null) {
            return fallbackBiome;
        }

        return resolveBiome(entry.biome()).orElse(fallbackBiome);
    }

    public Identifier configId() {
        return configId;
    }

    public Holder<Biome> fallbackBiome() {
        return fallbackBiome;
    }

    public MapConfig config() {
        ensureInitialized();
        return config;
    }

    public LayerPipeline getPipeline() {
        ensureInitialized();
        return pipeline;
    }

    private Optional<Holder<Biome>> resolveBiome(String biomeId) {
        Identifier id = Identifier.tryParse(biomeId);
        if (id == null) {
            return Optional.empty();
        }
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        var biomeRegistry = server.registryAccess().lookupOrThrow(Registries.BIOME);
        return biomeRegistry.getOptional(id).map(biomeRegistry::wrapAsHolder);
    }
}
