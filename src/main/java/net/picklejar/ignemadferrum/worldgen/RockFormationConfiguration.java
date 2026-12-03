package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Rock built of horizontal beds, the same as the canyon walls around it ({@code ground.strata}): {@code layers} repeat
 * upward from {@code from}, each its own thickness; {@code top} covers the upper face.
 */
public record RockFormationConfiguration(int from, List<Layer> layers, BlockState top) implements FeatureConfiguration {
    public static final Codec<RockFormationConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("from").forGetter(RockFormationConfiguration::from),
            Layer.CODEC.listOf().fieldOf("layers").forGetter(RockFormationConfiguration::layers),
            BlockState.CODEC.fieldOf("top").forGetter(RockFormationConfiguration::top)
    ).apply(instance, RockFormationConfiguration::new));

    public BlockState layerAt(int y) {
        int period = 0;
        for (Layer layer : layers) {
            period += layer.thickness();
        }
        int into = Math.floorMod(y - from, period);
        for (Layer layer : layers) {
            if (into < layer.thickness()) {
                return layer.state();
            }
            into -= layer.thickness();
        }
        return layers.getFirst().state();
    }

    public record Layer(BlockState state, int thickness) {
        public static final Codec<Layer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("state").forGetter(Layer::state),
                Codec.intRange(1, 64).fieldOf("thickness").forGetter(Layer::thickness)
        ).apply(instance, Layer::new));
    }
}
