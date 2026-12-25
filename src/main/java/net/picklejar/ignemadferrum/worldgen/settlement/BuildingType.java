package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

public record BuildingType(int weight, Frame frame, boolean common, Optional<BlockStateProvider> paving, List<Saved> structures, WeightedList<Body> bodies,
                           List<Stack> contents, List<Module> modules,
                           Optional<Sails> sails, Optional<Wheel> wheel, Optional<Holder<Item>> icon, Optional<Part> emblem, Optional<Cellar> cellar,
                           Optional<House.Extra> bedding) {
    public static final ResourceKey<Registry<BuildingType>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "building"));
    private static final Codec<Integer> SIDE = Codec.intRange(3, 21).validate(side -> side % 2 == 1
            ? DataResult.success(side) : DataResult.error(() -> "building sides have to be odd, got " + side));

    public static final Codec<BuildingType> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(BuildingType::weight),
            Frame.CODEC.optionalFieldOf("frame", Frame.CLOSED).forGetter(BuildingType::frame),
            Codec.BOOL.optionalFieldOf("common", false).forGetter(BuildingType::common),
            BlockStateProvider.CODEC.optionalFieldOf("paving").forGetter(BuildingType::paving),
            Saved.CODEC.listOf().optionalFieldOf("structures", List.of()).forGetter(BuildingType::structures),
            WeightedList.codec(Body.CODEC).optionalFieldOf("bodies", WeightedList.of()).forGetter(BuildingType::bodies),
            Stack.CODEC.listOf().optionalFieldOf("contents", List.of()).forGetter(BuildingType::contents),
            Module.CODEC.listOf().optionalFieldOf("modules", List.of()).forGetter(BuildingType::modules),
            Sails.CODEC.optionalFieldOf("sails").forGetter(BuildingType::sails),
            Wheel.CODEC.optionalFieldOf("wheel").forGetter(BuildingType::wheel),
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("icon").forGetter(BuildingType::icon),
            Part.CODEC.optionalFieldOf("emblem").forGetter(BuildingType::emblem),
            Cellar.CODEC.optionalFieldOf("cellar").forGetter(BuildingType::cellar),
            House.Extra.CODEC.optionalFieldOf("bedding").forGetter(BuildingType::bedding)
    ).apply(instance, BuildingType::new));

    public record Saved(Identifier structure, int weight, Identifier entrance,
                        Optional<Holder<StructureProcessorList>> processors) {
        private static final Identifier ENTRANCE = Identifier.withDefaultNamespace("building_entrance");
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("structure").forGetter(Saved::structure),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Saved::weight),
                Identifier.CODEC.optionalFieldOf("entrance", ENTRANCE).forGetter(Saved::entrance),
                StructureProcessorType.LIST_CODEC.optionalFieldOf("processors").forGetter(Saved::processors)
        ).apply(instance, Saved::new));
    }

    public record Body(int width, int depth, int height) {
        static final Codec<Body> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                SIDE.fieldOf("width").forGetter(Body::width),
                SIDE.fieldOf("depth").forGetter(Body::depth),
                Codec.intRange(2, 12).fieldOf("height").forGetter(Body::height)
        ).apply(instance, Body::new));
    }

    public record Part(int side, int up, int out, BlockStateProvider block, Optional<CompoundTag> data) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("side", 0).forGetter(Part::side),
                Codec.INT.optionalFieldOf("up", 0).forGetter(Part::up),
                Codec.INT.optionalFieldOf("out", 0).forGetter(Part::out),
                BlockStateProvider.CODEC.fieldOf("block").forGetter(Part::block),
                CompoundTag.CODEC.optionalFieldOf("data").forGetter(Part::data)
        ).apply(instance, Part::new));

        static List<Part> column(List<BlockStateProvider> blocks) {
            return IntStream.range(0, blocks.size()).mapToObj(up -> new Part(0, up, 0, blocks.get(up), Optional.empty())).toList();
        }
    }

    public record Stack(List<Part> parts, int count, float chance, Optional<ResourceKey<LootTable>> loot,
                        Optional<BlockStateProvider> flue) {
        private static final MapCodec<List<Part>> PARTS = Codec.mapEither(
                ExtraCodecs.nonEmptyList(Part.CODEC.listOf()).fieldOf("parts"),
                ExtraCodecs.nonEmptyList(BlockStateProvider.CODEC.listOf()).fieldOf("blocks")
        ).xmap(either -> either.map(parts -> parts, Part::column), Either::left);
        static Stack of(List<Part> parts) {
            return new Stack(parts, 1, 1.0F, Optional.empty(), Optional.empty());
        }

        static final Codec<Stack> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                PARTS.forGetter(Stack::parts),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Stack::count),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Stack::chance),
                ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("loot").forGetter(Stack::loot),
                BlockStateProvider.CODEC.optionalFieldOf("flue").forGetter(Stack::flue)
        ).apply(instance, Stack::new));
    }

    public record Cellar(Body size, float chance, List<Stack> contents) {
        static final Codec<Cellar> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Body.CODEC.fieldOf("size").forGetter(Cellar::size),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Cellar::chance),
                Stack.CODEC.listOf().optionalFieldOf("contents", List.of()).forGetter(Cellar::contents)
        ).apply(instance, Cellar::new));

        boolean fits(Body house, House.Shape shape) {
            return (shape != House.Shape.ACROSS || house.depth() > size.depth()) && house.width() >= size.width() + 2 && house.depth() >= size.depth() && size.width() >= size.height() + 4;
        }
    }

    public record Sails(int radius, BlockStateProvider axle, BlockStateProvider frame, BlockStateProvider cloth) {
        static final Codec<Sails> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(2, 10).fieldOf("radius").forGetter(Sails::radius),
                BlockStateProvider.CODEC.fieldOf("axle").forGetter(Sails::axle),
                BlockStateProvider.CODEC.fieldOf("frame").forGetter(Sails::frame),
                BlockStateProvider.CODEC.fieldOf("cloth").forGetter(Sails::cloth)
        ).apply(instance, Sails::new));
    }

    public record Wheel(int radius, int hub, BlockStateProvider axle, BlockStateProvider spoke, BlockStateProvider rim) {
        static final Codec<Wheel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(2, 8).fieldOf("radius").forGetter(Wheel::radius),
                Codec.intRange(0, 8).fieldOf("hub").forGetter(Wheel::hub),
                BlockStateProvider.CODEC.fieldOf("axle").forGetter(Wheel::axle),
                BlockStateProvider.CODEC.fieldOf("spoke").forGetter(Wheel::spoke),
                BlockStateProvider.CODEC.fieldOf("rim").forGetter(Wheel::rim)
        ).apply(instance, Wheel::new));
    }

    public enum Frame implements StringRepresentable {
        CLOSED("closed"), OPEN("open"), PEN("pen"), TOWER("tower"), WELL("well"), MOUND("mound");

        static final Codec<Frame> CODEC = StringRepresentable.fromEnum(Frame::values);
        private final String name;

        Frame(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Module(Frame frame, boolean behind, int gap, float chance, Body size, Optional<BlockStateProvider> floor,
                         List<Stack> contents, Optional<House.Roof> roof, Optional<House.Extra> bedding, Optional<House.Extra> sunken) {
        static final Codec<Module> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Frame.CODEC.fieldOf("frame").forGetter(Module::frame),
                Codec.BOOL.optionalFieldOf("behind", false).forGetter(Module::behind),
                Codec.intRange(0, 8).optionalFieldOf("gap", 0).forGetter(Module::gap),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Module::chance),
                Body.CODEC.fieldOf("size").forGetter(Module::size),
                BlockStateProvider.CODEC.optionalFieldOf("floor").forGetter(Module::floor),
                Stack.CODEC.listOf().optionalFieldOf("contents", List.of()).forGetter(Module::contents),
                House.Roof.CODEC.optionalFieldOf("roof").forGetter(Module::roof),
                House.Extra.CODEC.optionalFieldOf("bedding").forGetter(Module::bedding),
                House.Extra.CODEC.optionalFieldOf("sunken").forGetter(Module::sunken)
        ).apply(instance, Module::new));
    }
}
