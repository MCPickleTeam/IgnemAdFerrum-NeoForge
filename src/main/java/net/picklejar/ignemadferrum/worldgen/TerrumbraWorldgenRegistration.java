package net.picklejar.ignemadferrum.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.DiskConfiguration;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class TerrumbraWorldgenRegistration {
    private TerrumbraWorldgenRegistration() {
    }

    public static void register(RegisterEvent event) {
        event.register(Registries.BIOME_SOURCE,
                Identifier.fromNamespaceAndPath("iaf", "map_biome_source"), () -> MapDrivenBiomeSource.CODEC);
        event.register(Registries.DENSITY_FUNCTION_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "map_parameter"), () -> MapParameterDensityFunction.CODEC.codec());
        event.register(Registries.DENSITY_FUNCTION_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "fbm"), () -> FbmDensityFunction.CODEC.codec());
        event.register(Registries.CHUNK_GENERATOR,
                Identifier.fromNamespaceAndPath("iaf", "terrumbra_surface"),
                () -> TerrumbraSurfaceChunkGenerator.CODEC);
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "quagmire_patch"),
                () -> new QuagmirePatchFeature(DiskConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "water_plant_patch"),
                () -> new WaterPlantPatchFeature(BlockStateConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "natural_bridge"),
                () -> new NaturalBridgeFeature(RockFormationConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "grown_tree"),
                () -> new GrownTreeFeature(GrownTreeConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "kurgan"),
                () -> new KurganFeature(KurganConfiguration.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "ground_litter"),
                () -> new GroundLitterFeature(GroundLitterFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "creeper"),
                () -> new CreeperFeature(CreeperFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "bark_growth"),
                () -> new BarkGrowthFeature(BarkGrowthFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "heap"),
                () -> new HeapFeature(HeapFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "lying_log"),
                () -> new LyingLogFeature(LyingLogFeature.Config.CODEC));
        event.register(Registries.FEATURE,
                Identifier.fromNamespaceAndPath("iaf", "brook"),
                () -> new BrookFeature(BrookFeature.Config.CODEC));
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "under_trees"), () -> UnderTreesFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "tree_density"), () -> TreeDensityPlacementModifier.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "tree_count"), () -> VariantTreeCountPlacement.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "in_variant"), () -> InVariantFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "y_range"), () -> YRangeFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "river_shore"), () -> RiverShoreFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "outside_settlements"), () -> OutsideSettlementsFilter.TYPE);
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "off_road"), () -> OffRoadFilter.TYPE);
    }
}