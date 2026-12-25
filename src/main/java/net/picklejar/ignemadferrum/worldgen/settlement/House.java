package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

import java.util.List;
import java.util.Optional;

public record House(Optional<HolderSet<BuildingType>> buildings, WeightedList<BuildingType.Body> bodies,
                    WeightedList<BlockStateProvider> walls, BlockStateProvider posts, WeightedList<Roof> roofs,
                    BlockStateProvider floor, BlockStateProvider foundation, BlockStateProvider steps, Optional<BlockStateProvider> door,
                    Optional<BlockStateProvider> window, Optional<Extra> shutters, WeightedList<BlockStateProvider> chimneys,
                    Optional<Stove> stove, Optional<Loft> loft, Optional<BlockStateProvider> ladder,
                    Optional<Timber> timber) {
    static final Codec<House> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            RegistryCodecs.homogeneousList(BuildingType.REGISTRY).optionalFieldOf("buildings").forGetter(House::buildings),
            WeightedList.nonEmptyCodec(BuildingType.Body.CODEC).fieldOf("bodies").forGetter(House::bodies),
            WeightedList.nonEmptyCodec(BlockStateProvider.CODEC).fieldOf("walls").forGetter(House::walls),
            BlockStateProvider.CODEC.fieldOf("posts").forGetter(House::posts),
            WeightedList.nonEmptyCodec(Roof.CODEC).fieldOf("roofs").forGetter(House::roofs),
            BlockStateProvider.CODEC.fieldOf("floor").forGetter(House::floor),
            BlockStateProvider.CODEC.fieldOf("foundation").forGetter(House::foundation),
            BlockStateProvider.CODEC.fieldOf("steps").forGetter(House::steps),
            BlockStateProvider.CODEC.optionalFieldOf("door").forGetter(House::door),
            BlockStateProvider.CODEC.optionalFieldOf("window").forGetter(House::window),
            Extra.CODEC.optionalFieldOf("shutters").forGetter(House::shutters),
            WeightedList.codec(BlockStateProvider.CODEC).optionalFieldOf("chimneys", WeightedList.of()).forGetter(House::chimneys),
            Stove.CODEC.optionalFieldOf("stove").forGetter(House::stove),
            Loft.CODEC.optionalFieldOf("loft").forGetter(House::loft),
            BlockStateProvider.CODEC.optionalFieldOf("ladder").forGetter(House::ladder),
            Timber.CODEC.optionalFieldOf("timber").forGetter(House::timber)
    ).apply(instance, House::new));

    public enum Shape implements StringRepresentable {
        ALONG("along"), ACROSS("across"), HIP("hip"), FLAT("flat");

        static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);
        private final String name;

        Shape(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Roof(Shape shape, BlockStateProvider cover, BlockStateProvider ridge, Optional<Stripe> stripe) {
        static final Codec<Roof> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Shape.CODEC.fieldOf("shape").forGetter(Roof::shape),
                BlockStateProvider.CODEC.fieldOf("cover").forGetter(Roof::cover),
                BlockStateProvider.CODEC.fieldOf("ridge").forGetter(Roof::ridge),
                Stripe.CODEC.optionalFieldOf("stripe").forGetter(Roof::stripe)
        ).apply(instance, Roof::new));

        Roof shaped(Shape other) {
            return new Roof(other, cover, ridge, stripe);
        }
    }

    public record Stripe(BlockStateProvider cover, BlockStateProvider ridge) {
        static final Codec<Stripe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("cover").forGetter(Stripe::cover),
                BlockStateProvider.CODEC.fieldOf("ridge").forGetter(Stripe::ridge)
        ).apply(instance, Stripe::new));
    }

    public record Extra(BlockStateProvider blocks, float chance) {
        static final Codec<Extra> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("blocks").forGetter(Extra::blocks),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Extra::chance)
        ).apply(instance, Extra::new));

        static Optional<BlockStateProvider> pick(Optional<Extra> extra, RandomSource random) {
            float luck = random.nextFloat();
            return extra.filter(found -> luck < found.chance()).map(Extra::blocks);
        }
    }

    public record Timber(BlockStateProvider beam, Optional<BlockStateProvider> brace) {
        static final Codec<Timber> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("beam").forGetter(Timber::beam),
                BlockStateProvider.CODEC.optionalFieldOf("brace").forGetter(Timber::brace)
        ).apply(instance, Timber::new));
    }

    public record Stove(List<BuildingType.Part> parts, Optional<BuildingType.Stack> bunk, Optional<BuildingType.Stack> bed) {
        static final Codec<Stove> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuildingType.Part.CODEC.listOf().fieldOf("parts").forGetter(Stove::parts),
                BuildingType.Stack.CODEC.optionalFieldOf("bunk").forGetter(Stove::bunk),
                BuildingType.Stack.CODEC.optionalFieldOf("bed").forGetter(Stove::bed)
        ).apply(instance, Stove::new));
    }

    public record Loft(float chance, float open, BlockStateProvider floor, Optional<BuildingType.Stack> rooms,
                       List<BuildingType.Stack> contents) {
        static final Codec<Loft> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Loft::chance),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("open", 0.0F).forGetter(Loft::open),
                BlockStateProvider.CODEC.fieldOf("floor").forGetter(Loft::floor),
                BuildingType.Stack.CODEC.optionalFieldOf("rooms").forGetter(Loft::rooms),
                BuildingType.Stack.CODEC.listOf().optionalFieldOf("contents", List.of()).forGetter(Loft::contents)
        ).apply(instance, Loft::new));
    }

    record Look(House house, BlockStateProvider walls, Roof roof, Optional<BlockStateProvider> shutters,
                Optional<BlockStateProvider> chimney, Optional<Loft> loft) {
        private static Optional<Loft> high(House house, RandomSource random) {
            float luck = random.nextFloat();
            boolean half = random.nextFloat() < house.loft.map(Loft::open).orElse(0.0F);
            return house.loft.filter(loft -> house.ladder.isPresent() && luck < loft.chance())
                    .map(loft -> new Loft(1.0F, half ? 1.0F : 0.0F, loft.floor(), loft.rooms(), loft.contents()));
        }

        static Look of(House house, RandomSource random) {
            return new Look(house, house.walls.getRandomOrThrow(random), house.roofs.getRandomOrThrow(random),
                    Extra.pick(house.shutters, random), house.chimneys.getRandom(random), high(house, random));
        }
    }

    static House fit(List<House> houses, Optional<Holder<BuildingType>> type, RandomSource random) {
        List<House> own = houses.stream().filter(house -> type.isPresent()
                && house.buildings.filter(set -> set.contains(type.get())).isPresent()).toList();
        List<House> fitting = own.isEmpty() ? houses.stream().filter(house -> house.buildings.isEmpty()).toList() : own;
        return fitting.get(random.nextInt(fitting.size()));
    }
}
