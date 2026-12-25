package net.picklejar.ignemadferrum.client;

import com.mojang.math.Quadrant;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.furniture.MasonryBlock;
import org.joml.Vector3f;

import java.util.List;

public final class MasonryModel implements DynamicBlockStateModel {
    private static final Direction[] FACES = Direction.values();
    private static final int STOREY = 3;
    private static final int RHYTHM = 2 * STOREY;

    private enum Piece {
        FIELD(""), CORNICE("_cornice"), BELT("_belt"), QUOIN("_quoin"), MOTIF("_motif"), SPLIT("_split");

        private final String suffix;

        Piece(String suffix) {
            this.suffix = suffix;
        }
    }

    private final BlockStateModelPart[][][] quarters;
    private final Material.Baked particle;

    private MasonryModel(BlockStateModelPart[][][] quarters, Material.Baked particle) {
        this.quarters = quarters;
        this.particle = particle;
    }

    public static void register(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "masonry"), Unbaked.CODEC);
    }

    private static int run(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction way) {
        BlockPos.MutableBlockPos next = pos.mutable();
        for (int far = 0; far < MasonryBlock.REACH; far++) {
            if (level.getBlockState(next.move(way)) != state) {
                return far;
            }
        }
        return MasonryBlock.REACH;
    }

    private static boolean rises(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction way, int far) {
        BlockPos.MutableBlockPos above = pos.above().mutable();
        for (int step = 0; step < far; step++) {
            if (level.getBlockState(above.move(way)) == state) {
                return true;
            }
        }
        return false;
    }

    private static Piece motif(int left, int right) {
        if (left == 0 || right == 0 || left + right + 1 < STOREY) {
            return Piece.FIELD;
        }
        int off = Math.floorMod(left - right, RHYTHM);
        return off == 0 ? Piece.MOTIF : off == 1 || off == RHYTHM - 1 ? Piece.SPLIT : Piece.FIELD;
    }

    private static Piece piece(boolean far, boolean low, int left, int right, int under, int over, boolean sill, Piece motif) {
        if (over == 0 && !low) {
            return Piece.CORNICE;
        }
        if (low && under % STOREY == 0 && (under == 0 || over > 0 || sill)) {
            return Piece.BELT;
        }
        if (far ? right == 0 : left == 0) {
            return Piece.QUOIN;
        }
        if (motif == Piece.SPLIT && far != (left < right)) {
            return Piece.FIELD;
        }
        return over > 0 && under % STOREY == 1 ? motif : Piece.FIELD;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> parts) {
        int under = run(level, pos, state, Direction.DOWN);
        int over = run(level, pos, state, Direction.UP);
        for (Direction face : FACES) {
            boolean wall = face.getAxis().isHorizontal();
            Direction right = wall ? face.getCounterClockWise() : null;
            int before = wall ? run(level, pos, state, right.getOpposite()) : 0;
            int after = wall ? run(level, pos, state, right) : 0;
            boolean sill = wall && over == 0 && under % STOREY == 0
                    && (rises(level, pos, state, right.getOpposite(), before) || rises(level, pos, state, right, after));
            Piece motif = motif(before, after);
            for (int corner = 0; corner < 4; corner++) {
                Piece piece = wall ? piece(corner % 2 == 1, corner / 2 == 1, before, after, under, over, sill, motif) : Piece.FIELD;
                parts.add(quarters[face.ordinal()][corner][piece.ordinal()]);
            }
        }
    }

    @Override
    public Material.Baked particleMaterial() {
        return particle;
    }

    @Override
    public int materialFlags() {
        return quarters[0][0][0].materialFlags();
    }

    public record Unbaked(Identifier field, Identifier texture) implements CustomUnbakedBlockStateModel {
        private static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("field").forGetter(Unbaked::field),
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture)).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> codec() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            Piece[] pieces = Piece.values();
            Material.Baked[] materials = new Material.Baked[pieces.length];
            for (Piece piece : pieces) {
                materials[piece.ordinal()] = baker.materials().get(
                        new Material(piece == Piece.FIELD ? field : texture.withSuffix(piece.suffix)), texture::toString);
            }
            BlockStateModelPart[][][] quarters = new BlockStateModelPart[FACES.length][4][pieces.length];
            for (Direction face : FACES) {
                for (int corner = 0; corner < 4; corner++) {
                    for (Piece piece : pieces) {
                        Vector3f from = new Vector3f();
                        Vector3f to = new Vector3f(16.0F);
                        FramedModel.half(from, to, FramedModel.right(face), corner % 2 == 1);
                        FramedModel.half(from, to, FramedModel.down(face), corner / 2 == 1);
                        QuadCollection.Builder built = new QuadCollection.Builder();
                        built.addCulledFace(face, FaceBakery.bakeQuad(baker, from, to,
                                new CuboidFace(face, CuboidFace.NO_TINT, "", null, Quadrant.R0), materials[piece.ordinal()], face,
                                BlockModelRotation.IDENTITY, null, true, 0));
                        quarters[face.ordinal()][corner][piece.ordinal()] = new SimpleModelWrapper(built.build(), true, materials[0]);
                    }
                }
            }
            return new MasonryModel(quarters, materials[0]);
        }
    }
}
