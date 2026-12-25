package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.picklejar.ignemadferrum.common.worldgen.TreeGrowth;

public record GrownTreeConfiguration(Block log, Block leaves, TreeGrowth.Trunk trunk, TreeGrowth.Crown crown,
                                     TreeGrowth.Foliage foliage, double vines, Optional<Roots> roots,
                                     Optional<Blossom> blossom, Optional<Strands> strands, double nest)
        implements FeatureConfiguration {
    private static final Codec<TreeGrowth.Trunk> TRUNK = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(3, 48).fieldOf("min_height").forGetter(TreeGrowth.Trunk::least),
            Codec.intRange(3, 48).fieldOf("max_height").forGetter(TreeGrowth.Trunk::most),
            Codec.doubleRange(0.0, 4.0).fieldOf("thickness").forGetter(TreeGrowth.Trunk::thickness),
            Codec.doubleRange(0.0, 0.5).optionalFieldOf("bend", 0.0).forGetter(TreeGrowth.Trunk::bend),
            Codec.doubleRange(0.0, 1.0).fieldOf("bare").forGetter(TreeGrowth.Trunk::bare),
            Codec.doubleRange(0.2, 1.0).optionalFieldOf("youngest", 1.0).forGetter(TreeGrowth.Trunk::youngest)
    ).apply(instance, TreeGrowth.Trunk::new));
    private static final Codec<TreeGrowth.Crown> CROWN = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.5, 10.0).fieldOf("spread").forGetter(TreeGrowth.Crown::spread),
            Codec.DOUBLE.listOf(1, 16).fieldOf("outline").forGetter(TreeGrowth.Crown::outline),
            Codec.intRange(1, 96).fieldOf("limbs").forGetter(TreeGrowth.Crown::limbs),
            Codec.doubleRange(-60.0, 80.0).optionalFieldOf("pitch", 0.0).forGetter(TreeGrowth.Crown::pitch),
            Codec.doubleRange(0.0, 2.0).optionalFieldOf("droop", 0.0).forGetter(TreeGrowth.Crown::droop),
            Codec.BOOL.optionalFieldOf("wood", true).forGetter(TreeGrowth.Crown::wood)
    ).apply(instance, TreeGrowth.Crown::new));
    private static final Codec<TreeGrowth.Foliage> FOLIAGE = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.5, 4.0).fieldOf("width").forGetter(TreeGrowth.Foliage::width),
            Codec.doubleRange(0.5, 4.0).fieldOf("height").forGetter(TreeGrowth.Foliage::height),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("from", 0.45).forGetter(TreeGrowth.Foliage::from),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("gaps", 0.3).forGetter(TreeGrowth.Foliage::gaps),
            Codec.intRange(0, 8).optionalFieldOf("curtain", 0).forGetter(TreeGrowth.Foliage::curtain),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("curtain_chance", 0.0).forGetter(TreeGrowth.Foliage::curtainChance)
    ).apply(instance, TreeGrowth.Foliage::new));
    public static final Codec<GrownTreeConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("log").forGetter(GrownTreeConfiguration::log),
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("leaves").forGetter(GrownTreeConfiguration::leaves),
            TRUNK.fieldOf("trunk").forGetter(GrownTreeConfiguration::trunk),
            CROWN.fieldOf("crown").forGetter(GrownTreeConfiguration::crown),
            FOLIAGE.fieldOf("foliage").forGetter(GrownTreeConfiguration::foliage),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("vines", 0.0).forGetter(GrownTreeConfiguration::vines),
            Roots.CODEC.optionalFieldOf("roots").forGetter(GrownTreeConfiguration::roots),
            Blossom.CODEC.optionalFieldOf("blossom").forGetter(GrownTreeConfiguration::blossom),
            Strands.CODEC.optionalFieldOf("strands").forGetter(GrownTreeConfiguration::strands),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("nest", 0.0).forGetter(GrownTreeConfiguration::nest)
    ).apply(instance, GrownTreeConfiguration::new));

    public record Strands(Block block, double chance, int longest) {
        private static final Codec<Strands> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Strands::block),
                Codec.doubleRange(0.0, 1.0).fieldOf("chance").forGetter(Strands::chance),
                Codec.intRange(1, 16).fieldOf("longest").forGetter(Strands::longest)
        ).apply(instance, Strands::new));
    }

    public record Blossom(Block block, double chance) {
        private static final Codec<Blossom> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Blossom::block),
                Codec.doubleRange(0.0, 1.0).fieldOf("chance").forGetter(Blossom::chance)
        ).apply(instance, Blossom::new));
    }

    public record Roots(Block block, Block muddy) {
        private static final Codec<Roots> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Roots::block),
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("muddy").forGetter(Roots::muddy)
        ).apply(instance, Roots::new));
    }
}
