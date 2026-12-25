package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

public final class MapDrivenBiomeSource extends BiomeSource {
    private static final Codec<HolderSet<Biome>> BIOME_SET_CODEC =
            RegistryCodecs.homogeneousList(Registries.BIOME);
    public static final MapCodec<MapDrivenBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BIOME_SET_CODEC.fieldOf("biomes").forGetter(source -> source.biomes),
            Codec.intRange(1, 16).optionalFieldOf("map_size", 1).forGetter(source -> source.mapSize)
    ).apply(instance, MapDrivenBiomeSource::new));

    private final HolderSet<Biome> biomes;
    private final int mapSize;
    private volatile Map<Identifier, Holder<Biome>> biomeById;

    public MapDrivenBiomeSource(HolderSet<Biome> biomes, int mapSize) {
        this.biomes = biomes;
        this.mapSize = mapSize;
    }

    public int mapSize() {
        return mapSize;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return biomes.stream();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        int color = runtime.map().sampleBiomeColor(quartX, quartZ, runtime.seed());
        TerrumbraMapData.BiomeVariant variant = runtime.map().chooseVariant(color, quartX, quartZ, runtime.seed());
        Identifier biomeId = variant.biome();
        Holder<Biome> biome = biomesById().get(biomeId);
        if (biome == null) {
            throw new IllegalStateException("Terrumbra biome pack references " + biomeId
                    + " which is not present in the biome source tag");
        }
        return biome;
    }

    private Map<Identifier, Holder<Biome>> biomesById() {
        Map<Identifier, Holder<Biome>> current = biomeById;
        if (current != null) {
            return current;
        }

        synchronized (this) {
            current = biomeById;
            if (current == null) {
                Map<Identifier, Holder<Biome>> resolved = new HashMap<>();
                biomes.stream().forEach(holder -> holder.unwrapKey().ifPresent(key -> resolved.put(key.identifier(), holder)));
                current = resolved;
                biomeById = resolved;
            }
        }
        return current;
    }
}