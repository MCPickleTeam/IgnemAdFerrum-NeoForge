package dev.theroer.datacraft.neoforge.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.mojang.serialization.MapCodec;

import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.WorldgenSettings;
import dev.theroer.datacraft.common.spec.WorldgenSettings.Defaults;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers configured/placed ore features and a biome modifier using RegisterEvent.
 */
final class WorldgenRegistry {
    private static final Logger LOGGER = LogManager.getLogger("catalog-neoforge-worldgen");
    private final String modId;
    private final Map<String, PlacedFeature> placedByName = new LinkedHashMap<>();
    private final List<WorldgenEntry> worldgenEntries = new ArrayList<>();

    WorldgenRegistry(String modId, Collection<RegisteredBlock> blocks,
            Function<BlockEntry, WorldgenSettings> settingsProvider) {
        Objects.requireNonNull(modId, "modId");
        Objects.requireNonNull(blocks, "blocks");
        this.modId = modId;
        Function<BlockEntry, WorldgenSettings> provider =
                settingsProvider == null ? BlockEntry::worldgen : settingsProvider;
        collectEntries(blocks, provider);
        LOGGER.info("Collected worldgen entries: {}", worldgenEntries.size());
    }

    void register(IEventBus bus) {
        bus.addListener(this::onRegisterEvent);
    }

    private void collectEntries(Collection<RegisteredBlock> blocks,
            Function<BlockEntry, WorldgenSettings> provider) {
        Map<BlockEntry, List<RegisteredBlock>> grouped = blocks.stream()
                .collect(java.util.stream.Collectors.groupingBy(RegisteredBlock::entry, LinkedHashMap::new,
                        java.util.stream.Collectors.toList()));

        for (Map.Entry<BlockEntry, List<RegisteredBlock>> entry : grouped.entrySet()) {
            WorldgenSettings settings = provider.apply(entry.getKey());
            if (settings == null) {
                LOGGER.debug("Skipping worldgen for block id={}", entry.getKey().id());
                continue;
            }
            worldgenEntries.add(new WorldgenEntry(entry.getValue(), settings));
            LOGGER.info("Worldgen entry: {} -> {}", entry.getKey().id(), settings.featureName());
        }
    }

    private void onRegisterEvent(RegisterEvent event) {
        event.register(Registries.CONFIGURED_FEATURE, helper -> {
            for (WorldgenEntry we : worldgenEntries) {
                ConfiguredFeature<?, ?> cfg = configuredOre(we.variants, we.settings.defaults().veinSize());
                helper.register(ResourceKey.create(Registries.CONFIGURED_FEATURE,
                        Identifier.fromNamespaceAndPath(modId, we.settings.featureName())), cfg);
            }
        });
        event.register(Registries.PLACED_FEATURE, helper -> {
            for (WorldgenEntry we : worldgenEntries) {
                ConfiguredFeature<?, ?> cfg = configuredOre(we.variants, we.settings.defaults().veinSize());
                PlacedFeature plc = new PlacedFeature(net.minecraft.core.Holder.direct(cfg), placement(we.settings));
                helper.register(ResourceKey.create(Registries.PLACED_FEATURE,
                        Identifier.fromNamespaceAndPath(modId, we.settings.featureName())), plc);
                placedByName.put(we.settings.featureName(), plc);
            }
        });
        event.register(NeoForgeRegistries.Keys.BIOME_MODIFIERS, helper -> {
            if (!placedByName.isEmpty()) {
                List<PlacedFeature> features = new ArrayList<>(placedByName.values());
                TagKey<Biome> overworld = BiomeTags.IS_OVERWORLD;
                helper.register(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS,
                        Identifier.fromNamespaceAndPath(modId, "add_overworld_ores")),
                        new TaggedBiomeModifier(overworld, features, Decoration.UNDERGROUND_ORES));
            }
        });
    }

    private ConfiguredFeature<?, ?> configuredOre(List<RegisteredBlock> variants, int veinSize) {
        List<OreConfiguration.TargetBlockState> targets = variants.stream()
                .map(this::targetBlock)
                .toList();
        return new ConfiguredFeature<>(Feature.ORE, new OreConfiguration(targets, veinSize));
    }

    private OreConfiguration.TargetBlockState targetBlock(RegisteredBlock block) {
        OverlayHostSpec host = block.host();
        String target = host != null ? host.targetTag() : "minecraft:stone_ore_replaceables";
        TagKey<Block> tag = TagKey.create(Registries.BLOCK, Identifier.parse(target));
        RuleTest test = new TagMatchTest(tag);
        return OreConfiguration.target(test, block.block().get().defaultBlockState());
    }

    private List<PlacementModifier> placement(WorldgenSettings settings) {
        if (!settings.enabled()) {
            return List.of(CountPlacement.of(0), BiomeFilter.biome());
        }
        Defaults defaults = settings.defaults();
        int minY = Math.min(defaults.minY(), defaults.maxY());
        int maxY = Math.max(defaults.minY(), defaults.maxY());
        return List.of(
                CountPlacement.of(Math.max(0, defaults.veinsPerChunk())),
                InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(minY), VerticalAnchor.absolute(maxY)),
                BiomeFilter.biome());
    }

    private static class TaggedBiomeModifier implements BiomeModifier {
        private final TagKey<Biome> biomes;
        private final List<PlacedFeature> features;
        private final Decoration step;

        TaggedBiomeModifier(TagKey<Biome> biomes, List<PlacedFeature> features, Decoration step) {
            this.biomes = biomes;
            this.features = features;
            this.step = step;
        }

        @Override
        public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
            if (phase == Phase.ADD && biome.is(biomes)) {
                for (PlacedFeature f : features) {
                    builder.getGenerationSettings().addFeature(step, net.minecraft.core.Holder.direct(f));
                }
            }
        }

        @Override
        public MapCodec<? extends BiomeModifier> codec() {
            return MapCodec.unit(this);
        }
    }

    private record WorldgenEntry(List<RegisteredBlock> variants, WorldgenSettings settings) {}
}
