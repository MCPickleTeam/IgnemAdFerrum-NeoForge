package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.List;
import java.util.Optional;

public record SettlementType(HolderSet<Biome> biomes, Placement placement, List<Size> sizes, Layout layout, Yard yard,
                             List<House> houses, List<Fields.Crop> gardens, Fields.Style fields, RoadStyle road, int roadReach,
                             Signs signs, List<Jetty.Style> waterside, Optional<Ruin> ruins) {
    static final int ROOM = 5;
    public static final ResourceKey<Registry<SettlementType>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "settlement"));

    public static final Codec<SettlementType> CODEC = RecordCodecBuilder.<SettlementType>create(
            instance -> instance.group(
                    RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(SettlementType::biomes),
                    Placement.CODEC.fieldOf("placement").forGetter(SettlementType::placement),
                    ExtraCodecs.nonEmptyList(Size.CODEC.listOf()).fieldOf("sizes").forGetter(SettlementType::sizes),
                    Layout.CODEC.fieldOf("layout").forGetter(SettlementType::layout),
                    Yard.CODEC.fieldOf("yard").forGetter(SettlementType::yard),
                    ExtraCodecs.nonEmptyList(House.CODEC.listOf()).fieldOf("houses").forGetter(SettlementType::houses),
                    ExtraCodecs.nonEmptyList(Fields.Crop.CODEC.listOf()).fieldOf("gardens").forGetter(SettlementType::gardens),
                    Fields.Style.CODEC.fieldOf("fields").forGetter(SettlementType::fields),
                    RoadStyle.CODEC.fieldOf("road").forGetter(SettlementType::road),
                    Codec.intRange(0, 4096).fieldOf("road_reach").forGetter(SettlementType::roadReach),
                    Signs.CODEC.fieldOf("signs").forGetter(SettlementType::signs),
                    Jetty.Style.CODEC.listOf().optionalFieldOf("waterside", List.of()).forGetter(SettlementType::waterside),
                    Ruin.CODEC.optionalFieldOf("ruins").forGetter(SettlementType::ruins)
            ).apply(instance, SettlementType::new)).validate(SettlementType::validate);

    private DataResult<SettlementType> validate() {
        if (houses.stream().noneMatch(house -> house.buildings().isEmpty())) {
            return DataResult.error(() -> "there has to be a house without buildings, for ordinary homes");
        }
        if (ruins.isEmpty() && sizes.stream().anyMatch(size -> size.abandoned() > 0.0F || size.emptyHouse() > 0.0F)) {
            return DataResult.error(() -> "abandoned places need ruins");
        }
        int least = houses.stream().filter(house -> house.buildings().isEmpty()).flatMap(house -> house.bodies().unwrap().stream())
                .mapToInt(body -> Math.max(body.value().width(), body.value().depth())).max().orElse(0) / 2 * 2 + ROOM;
        return layout.frontage().minInclusive() < least || sizes.stream().flatMap(size -> size.palisade().stream())
                .anyMatch(palisade -> palisade.frontage().minInclusive() < least)
                ? DataResult.error(() -> "frontage is too narrow for the house, the least is " + least)
                : DataResult.success(this);
    }

    int outskirts() {
        return Math.max(fields.reach(), waterside.stream().mapToInt(style -> style.reach() + Jetty.ROOM * 2).max().orElse(0));
    }

    int widest() {
        return sizes.stream().mapToInt(Size::radius).max().orElse(0);
    }

    public record Placement(int spacing, float chance, int gap) {
        static final Codec<Placement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(64, 16_384).fieldOf("spacing").forGetter(Placement::spacing),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Placement::chance),
                Codec.intRange(0, 4096).fieldOf("gap").forGetter(Placement::gap)
        ).apply(instance, Placement::new));
    }

    public record Size(Identifier name, int weight, int radius, IntProvider yards, int lanes, int mostLanes,
                       Optional<Palisade.Style> palisade, List<List<Choice>> required,
                       HolderSet<BuildingType> buildings, List<List<Choice>> outlying,
                       Optional<Holder<NameBank>> names, float abandoned, float emptyHouse) {
        static final Codec<Size> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("name").forGetter(Size::name),
                ExtraCodecs.POSITIVE_INT.fieldOf("weight").forGetter(Size::weight),
                Codec.intRange(16, 384).fieldOf("radius").forGetter(Size::radius),
                IntProviders.codec(1, 128).fieldOf("yards").forGetter(Size::yards),
                Codec.intRange(0, 16).optionalFieldOf("lanes", 0).forGetter(Size::lanes),
                Codec.intRange(0, 16).optionalFieldOf("most_lanes", 0).forGetter(Size::mostLanes),
                Palisade.Style.CODEC.optionalFieldOf("palisade").forGetter(Size::palisade),
                ExtraCodecs.nonEmptyList(Choice.CODEC.listOf()).listOf().optionalFieldOf("required", List.of()).forGetter(Size::required),
                RegistryCodecs.homogeneousList(BuildingType.REGISTRY).optionalFieldOf("buildings", HolderSet.empty()).forGetter(Size::buildings),
                ExtraCodecs.nonEmptyList(Choice.CODEC.listOf()).listOf().optionalFieldOf("outlying", List.of()).forGetter(Size::outlying),
                RegistryFixedCodec.create(NameBank.REGISTRY).optionalFieldOf("names").forGetter(Size::names),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("abandoned", 0.0F).forGetter(Size::abandoned),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("empty_house", 0.0F).forGetter(Size::emptyHouse)
        ).apply(instance, Size::new));
    }

    public record Choice(Optional<Holder<BuildingType>> building, int weight) {
        static final Codec<Choice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryFixedCodec.create(BuildingType.REGISTRY).optionalFieldOf("building").forGetter(Choice::building),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Choice::weight)
        ).apply(instance, Choice::new));
    }

    public record Layout(IntProvider frontage, IntProvider spacing, IntProvider yard, int depth, float gapChance, int maxSlope) {
        static final Codec<Layout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                IntProviders.codec(8, 128).fieldOf("frontage").forGetter(Layout::frontage),
                IntProviders.codec(0, 32).fieldOf("spacing").forGetter(Layout::spacing),
                IntProviders.codec(1, 32).fieldOf("yard").forGetter(Layout::yard),
                Codec.intRange(16, Plots.DEEPEST - 1).fieldOf("depth").forGetter(Layout::depth),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("gap_chance", 0.0F).forGetter(Layout::gapChance),
                Codec.intRange(0, 32).fieldOf("max_slope").forGetter(Layout::maxSlope)
        ).apply(instance, Layout::new));
    }

    public record Yard(BlockStateProvider fence, float fenceChance, float gaps, BlockStateProvider props, float propChance,
                       BlockStateProvider lawn, float lawnChance, Optional<Holder<ConfiguredFeature<?, ?>>> tree, float treeChance) {
        static final Codec<Yard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("fence").forGetter(Yard::fence),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("fence_chance", 1.0F).forGetter(Yard::fenceChance),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("gaps", 0.0F).forGetter(Yard::gaps),
                BlockStateProvider.CODEC.fieldOf("props").forGetter(Yard::props),
                Codec.floatRange(0.0F, 1.0F).fieldOf("prop_chance").forGetter(Yard::propChance),
                BlockStateProvider.CODEC.fieldOf("lawn").forGetter(Yard::lawn),
                Codec.floatRange(0.0F, 1.0F).fieldOf("lawn_chance").forGetter(Yard::lawnChance),
                ConfiguredFeature.CODEC.optionalFieldOf("tree").forGetter(Yard::tree),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("tree_chance", 0.0F).forGetter(Yard::treeChance)
        ).apply(instance, Yard::new));
    }
}

