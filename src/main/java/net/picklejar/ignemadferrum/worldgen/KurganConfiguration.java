package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * A steppe burial mound: its fill and top blocks, the radius range, and a stone idol that stands on the top of
 * some mounds ({@code idol_chance} of them).
 */
public record KurganConfiguration(BlockState fill, BlockState top, BlockState idol, int minRadius, int maxRadius,
                                  float idolChance)
        implements FeatureConfiguration {
    public static final Codec<KurganConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockState.CODEC.fieldOf("fill").forGetter(KurganConfiguration::fill),
            BlockState.CODEC.fieldOf("top").forGetter(KurganConfiguration::top),
            BlockState.CODEC.fieldOf("idol").forGetter(KurganConfiguration::idol),
            Codec.intRange(3, 16).fieldOf("min_radius").forGetter(KurganConfiguration::minRadius),
            Codec.intRange(3, 16).fieldOf("max_radius").forGetter(KurganConfiguration::maxRadius),
            Codec.floatRange(0.0f, 1.0f).fieldOf("idol_chance").forGetter(KurganConfiguration::idolChance)
    ).apply(instance, KurganConfiguration::new));
}
