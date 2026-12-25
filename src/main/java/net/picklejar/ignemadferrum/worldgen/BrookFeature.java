package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.common.worldgen.Brook;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;
import net.picklejar.ignemadferrum.worldgen.settlement.Terrain;

public final class BrookFeature extends Feature<BrookFeature.Config> {
    private static final Map<RandomState, Map<Long, Optional<Brook>>> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int CELL = Brook.REACH + 12;
    private static final int TRIES = 24;
    private static final int KEPT = 1024;
    private static final int GUARD = 8;
    private static final int CLEARED = 2;
    private static final long SALT = 0x51AF6D2E9C0B7743L;

    public record Rock(Optional<TagKey<Biome>> within, BlockStateProvider bed, BlockStateProvider bank, BlockStateProvider laid) {
        private static final Codec<Rock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.codec(Registries.BIOME).optionalFieldOf("within").forGetter(Rock::within),
                BlockStateProvider.CODEC.fieldOf("bed").forGetter(Rock::bed),
                BlockStateProvider.CODEC.fieldOf("bank").forGetter(Rock::bank),
                BlockStateProvider.CODEC.fieldOf("laid").forGetter(Rock::laid)
        ).apply(instance, Rock::new));
    }

    public record Config(TagKey<Biome> within, double chance, double stony, double laid, double green, BlockStateProvider plants,
                         List<Rock> rocks) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.codec(Registries.BIOME).fieldOf("within").forGetter(Config::within),
                Codec.doubleRange(0.0, 1.0).fieldOf("chance").forGetter(Config::chance),
                Codec.doubleRange(0.0, 1.0).fieldOf("stony").forGetter(Config::stony),
                Codec.doubleRange(0.0, 1.0).fieldOf("laid").forGetter(Config::laid),
                Codec.doubleRange(0.0, 1.0).fieldOf("green").forGetter(Config::green),
                BlockStateProvider.CODEC.fieldOf("plants").forGetter(Config::plants),
                Rock.CODEC.listOf(1, 64).fieldOf("rocks").forGetter(Config::rocks)
        ).apply(instance, Config::new));
    }

    public BrookFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        ChunkPos chunk = ChunkPos.containing(context.origin());
        boolean placed = false;
        for (Brook brook : around(level.getLevel(), context.config(), chunk)) {
            placed |= draw(level, context.config(), brook, chunk);
        }
        return placed;
    }

    public static List<Brook> around(ServerLevel level, Config config, ChunkPos chunk) {
        RandomState state = level.getChunkSource().randomState();
        Map<Long, Optional<Brook>> known = WORLDS.computeIfAbsent(state, key -> Collections.synchronizedMap(new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Optional<Brook>> eldest) {
                return size() > KEPT;
            }
        }));
        List<Brook> found = new ArrayList<>();
        int cellX = Math.floorDiv(chunk.getMiddleBlockX(), CELL);
        int cellZ = Math.floorDiv(chunk.getMiddleBlockZ(), CELL);
        for (int x = cellX - 1; x <= cellX + 1; x++) {
            for (int z = cellZ - 1; z <= cellZ + 1; z++) {
                long key = ChunkPos.pack(x, z);
                Optional<Brook> brook = known.get(key);
                if (brook == null) {
                    brook = spring(level, config, state, x, z);
                    known.put(key, brook);
                }
                brook.ifPresent(found::add);
            }
        }
        return found;
    }

    private static Optional<Brook> spring(ServerLevel level, Config config, RandomState state, int cellX, int cellZ) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        var rivers = runtime.map().descriptor().rivers();
        RandomSource random = RandomSource.create(runtime.seed() ^ SALT ^ ChunkPos.pack(cellX, cellZ) * 0x9E3779B97F4A7C15L);
        if (rivers.isEmpty() || random.nextDouble() >= config.chance()) {
            return Optional.empty();
        }
        int riverTop = rivers.get().level() - 1;
        Terrain terrain = Settlements.of(level).terrain();
        Brook.Land land = new Brook.Land() {
            @Override
            public int top(int x, int z) {
                return terrain.top(x, z);
            }

            @Override
            public double shore(int x, int z) {
                return runtime.map().riverShoreAt(x, z, runtime.seed());
            }
        };
        for (int i = 0; i < TRIES; i++) {
            int x = cellX * CELL + random.nextInt(CELL);
            int z = cellZ * CELL + random.nextInt(CELL);
            long seed = random.nextLong();
            if (!Brook.springs(land, riverTop, x, z) || !biome(level, state, x, riverTop, z).is(config.within())) {
                continue;
            }
            Brook brook = Brook.flow(land, riverTop, seed, x, z);
            if (brook != null && clear(level, brook)) {
                return Optional.of(brook);
            }
        }
        return Optional.empty();
    }

    private static boolean clear(ServerLevel level, Brook brook) {
        Settlements settlements = Settlements.of(level);
        int step = 0;
        for (Brook.Cell cell : brook.water().keySet()) {
            if (step++ % GUARD == 0 && settlements.keeps(cell.x(), cell.z(), GUARD)) {
                return false;
            }
        }
        return true;
    }

    private static Holder<Biome> biome(ServerLevel level, RandomState state, int x, int y, int z) {
        return level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, state.sampler());
    }

    private static boolean draw(WorldGenLevel level, Config config, Brook brook, ChunkPos chunk) {
        Terrain terrain = Settlements.of(level.getLevel()).terrain();
        Holder<Biome> home = biome(level.getLevel(), level.getLevel().getChunkSource().randomState(), brook.x(),
                level.getSeaLevel(), brook.z());
        Rock rock = config.rocks().stream().filter(each -> each.within().map(home::is).orElse(true)).findFirst().orElse(null);
        if (rock == null) {
            return false;
        }
        boolean placed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Map.Entry<Brook.Cell, Brook.Water> entry : brook.water().entrySet()) {
            Brook.Cell cell = entry.getKey();
            if (!inside(chunk, cell)) {
                continue;
            }
            Brook.Water water = entry.getValue();
            int depth = water.pond() ? 2 : 1;
            RandomSource random = random(brook, cell);
            pos.set(cell.x(), water.level() - depth, cell.z());
            level.setBlock(pos, rock.bed().getState(level, random, pos), 2);
            for (int y = water.level() - depth + 1; y <= water.level(); y++) {
                level.setBlock(pos.setY(y), Blocks.WATER.defaultBlockState(), 2);
            }
            for (int y = water.level() + 1; y <= water.from(); y++) {
                level.setBlock(pos.setY(y), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, y == water.from() ? 1 : 8), 2);
            }
            int top = Math.max(water.from(), terrain.top(cell.x(), cell.z()) + CLEARED);
            for (int y = water.from() + 1; y <= top; y++) {
                level.setBlock(pos.setY(y), Blocks.AIR.defaultBlockState(), 2);
            }
            placed = true;
        }
        for (Map.Entry<Brook.Cell, Integer> entry : brook.banks().entrySet()) {
            if (inside(chunk, entry.getKey())) {
                bank(level, config, rock, random(brook, entry.getKey()), pos, terrain, entry.getKey(), entry.getValue());
            }
        }
        return placed;
    }

    private static void bank(WorldGenLevel level, Config config, Rock rock, RandomSource random, BlockPos.MutableBlockPos pos,
                             Terrain terrain, Brook.Cell cell, int away) {
        int top = terrain.found(level, cell.x(), cell.z());
        pos.set(cell.x(), top, cell.z());
        if (!level.getFluidState(pos.setY(top + 1)).isEmpty() || !level.isEmptyBlock(pos)) {
            return;
        }
        double near = away == 1 ? 1.0 : 0.35;
        if (random.nextDouble() < config.stony() * near) {
            level.setBlock(pos.setY(top), rock.bank().getState(level, random, pos), 2);
        } else if (random.nextDouble() < config.laid() * near) {
            level.setBlock(pos.setY(top + 1), rock.laid().getState(level, random, pos), 2);
        } else if (random.nextDouble() < config.green()) {
            BlockState plant = config.plants().getState(level, random, pos.setY(top + 1));
            if (plant.canSurvive(level, pos)) {
                level.setBlock(pos, plant, 2);
            }
        }
    }

    private static boolean inside(ChunkPos chunk, Brook.Cell cell) {
        return cell.x() >> 4 == chunk.x() && cell.z() >> 4 == chunk.z();
    }

    private static RandomSource random(Brook brook, Brook.Cell cell) {
        return RandomSource.create(brook.seed() ^ ChunkPos.pack(cell.x(), cell.z()) * 0x9E3779B97F4A7C15L);
    }
}
