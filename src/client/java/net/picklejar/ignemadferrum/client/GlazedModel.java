package net.picklejar.ignemadferrum.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.List;
import java.util.Set;

public record GlazedModel(List<Piece> pieces, Set<Block> kin) implements DynamicBlockStateModel {
    public record Piece(BlockStateModel model, Rule rule) {
    }

    public record Rule(List<Direction> edge, List<Direction> joined, List<Direction> loose) {
        private static final MapCodec<Rule> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Direction.CODEC.listOf().optionalFieldOf("edge", List.of()).forGetter(Rule::edge),
                Direction.CODEC.listOf().optionalFieldOf("joined", List.of()).forGetter(Rule::joined),
                Direction.CODEC.listOf().optionalFieldOf("loose", List.of()).forGetter(Rule::loose)).apply(instance, Rule::new));

        private boolean fits(BlockAndTintGetter level, BlockPos pos, BlockState state, Set<Block> kin) {
            return joined.stream().allMatch(way -> reaches(state, way)) && loose.stream().noneMatch(way -> reaches(state, way))
                    && edge.stream().noneMatch(way -> kin.contains(level.getBlockState(pos.relative(way)).getBlock()));
        }

        private static boolean reaches(BlockState state, Direction way) {
            return state.getValueOrElse(PipeBlock.PROPERTY_BY_DIRECTION.get(way), false);
        }
    }

    public static void register(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "glazed"), Unbaked.CODEC);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> parts) {
        for (Piece piece : pieces) {
            if (piece.rule().fits(level, pos, state, kin)) {
                piece.model().collectParts(level, pos, state, random, parts);
            }
        }
    }

    @Override
    public Material.Baked particleMaterial() {
        return pieces.getFirst().model().particleMaterial();
    }

    @Override
    public int materialFlags() {
        return pieces.stream().mapToInt(piece -> piece.model().materialFlags()).reduce(0, (left, right) -> left | right);
    }

    private record RawPiece(BlockStateModel.Unbaked model, Rule rule) {
        private static final Codec<RawPiece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("model").forGetter(RawPiece::model),
                Rule.CODEC.forGetter(RawPiece::rule)).apply(instance, RawPiece::new));
    }

    public record Unbaked(List<RawPiece> pieces, List<Block> kin) implements CustomUnbakedBlockStateModel {
        private static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                RawPiece.CODEC.listOf(1, 64).fieldOf("pieces").forGetter(Unbaked::pieces),
                BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("kin").forGetter(Unbaked::kin)).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> codec() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            pieces.forEach(piece -> piece.model().resolveDependencies(resolver));
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new GlazedModel(pieces.stream().map(piece -> new Piece(piece.model().bake(baker), piece.rule())).toList(), Set.copyOf(kin));
        }
    }
}
