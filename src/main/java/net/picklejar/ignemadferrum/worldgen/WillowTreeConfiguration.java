package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

public record WillowTreeConfiguration(BlockState log, BlockState leaves, BlockState vine, BlockState roots,
                                      BlockState muddyRoots, int minHeight, int maxHeight)
        implements FeatureConfiguration {
    public static final Codec<WillowTreeConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockState.CODEC.fieldOf("log").forGetter(WillowTreeConfiguration::log),
            BlockState.CODEC.fieldOf("leaves").forGetter(WillowTreeConfiguration::leaves),
            BlockState.CODEC.fieldOf("vine").forGetter(WillowTreeConfiguration::vine),
            BlockState.CODEC.fieldOf("roots").forGetter(WillowTreeConfiguration::roots),
            BlockState.CODEC.fieldOf("muddy_roots").forGetter(WillowTreeConfiguration::muddyRoots),
            Codec.intRange(4, 32).fieldOf("min_height").forGetter(WillowTreeConfiguration::minHeight),
            Codec.intRange(4, 32).fieldOf("max_height").forGetter(WillowTreeConfiguration::maxHeight)
    ).apply(instance, WillowTreeConfiguration::new));
}
