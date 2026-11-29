package net.picklejar.ignemadferrum.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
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
        event.register(Registries.PLACEMENT_MODIFIER_TYPE,
                Identifier.fromNamespaceAndPath("iaf", "tree_density"), () -> TreeDensityPlacementModifier.TYPE);
    }
}