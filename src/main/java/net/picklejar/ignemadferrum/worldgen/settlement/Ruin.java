package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.util.valueproviders.FloatProviders;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

import java.util.List;
import java.util.Optional;

public record Ruin(FloatProvider severity, HolderSet<BuildingType> spared, HolderSet<Block> sturdy, HolderSet<Block> gone, float furniture,
                   float doors, float paths, float breach, House.Extra rubble, House.Extra webs, Optional<Growth> growth,
                   SettlementType.Yard yard, List<Fields.Crop> gardens) {
    private static final double CONTRAST = 0.8;

    static final Codec<Ruin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FloatProviders.codec(0.0F, 1.0F).fieldOf("severity").forGetter(Ruin::severity),
            RegistryCodecs.homogeneousList(BuildingType.REGISTRY).optionalFieldOf("spared", HolderSet.empty()).forGetter(Ruin::spared),
            RegistryCodecs.homogeneousList(Registries.BLOCK).optionalFieldOf("sturdy", HolderSet.empty()).forGetter(Ruin::sturdy),
            RegistryCodecs.homogeneousList(Registries.BLOCK).optionalFieldOf("gone", HolderSet.empty()).forGetter(Ruin::gone),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("furniture", 1.0F).forGetter(Ruin::furniture),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("doors", 1.0F).forGetter(Ruin::doors),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("paths", 1.0F).forGetter(Ruin::paths),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("breach", 0.0F).forGetter(Ruin::breach),
            House.Extra.CODEC.fieldOf("rubble").forGetter(Ruin::rubble),
            House.Extra.CODEC.fieldOf("webs").forGetter(Ruin::webs),
            Growth.CODEC.optionalFieldOf("growth").forGetter(Ruin::growth),
            SettlementType.Yard.CODEC.fieldOf("yard").forGetter(Ruin::yard),
            ExtraCodecs.nonEmptyList(Fields.Crop.CODEC.listOf()).fieldOf("gardens").forGetter(Ruin::gardens)
    ).apply(instance, Ruin::new));

    public record Growth(Holder<ConfiguredFeature<?, ?>> feature, float chance) {
        static final Codec<Growth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ConfiguredFeature.CODEC.fieldOf("feature").forGetter(Growth::feature),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Growth::chance)
        ).apply(instance, Growth::new));
    }

    static double wear(long seed, double x, double z) {
        return Math.clamp(0.5 + GradientNoise.sample(seed, x, z) * CONTRAST, 0.0, 1.0);
    }

    boolean spares(Holder<BuildingType> type) {
        return spared.contains(type);
    }

    boolean overgrown(long seed, int x, int z) {
        return overgrown(seed, x, z, paths);
    }

    static boolean overgrown(long seed, int x, int z, double share) {
        return share < 1.0 && wear(~seed, x / 3.0, z / 3.0) >= share;
    }

    Fields.Crop garden(int bed) {
        return gardens.get(bed % gardens.size());
    }

    Decay decay(RandomSource random) {
        return new Decay(this, severity.sample(random));
    }
}
