package net.picklejar.ignemadferrum.client;

import com.mojang.math.Quadrant;
import com.mojang.serialization.Codec;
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
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import org.joml.Vector3f;

import java.util.List;

public final class FramedModel implements DynamicBlockStateModel {
    private static final Direction[] FACES = Direction.values();
    private static final int AROUND = 8;

    private final BlockStateModelPart[][] faces;
    private final Material.Baked particle;
    private final boolean single;

    private FramedModel(BlockStateModelPart[][] faces, Material.Baked particle, boolean single) {
        this.single = single;
        this.faces = faces;
        this.particle = particle;
    }

    public static void register(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "framed"), Unbaked.CODEC);
    }

    static Direction right(Direction face) {
        return switch (face) {
            case DOWN, UP, SOUTH -> Direction.EAST;
            case NORTH -> Direction.WEST;
            case WEST -> Direction.SOUTH;
            case EAST -> Direction.NORTH;
        };
    }

    static Direction down(Direction face) {
        return switch (face) {
            case DOWN -> Direction.NORTH;
            case UP -> Direction.SOUTH;
            default -> Direction.DOWN;
        };
    }

    static void half(Vector3f from, Vector3f to, Direction side, boolean far) {
        int axis = side.getAxis().ordinal();
        boolean upper = far == (side.getAxisDirection() == Direction.AxisDirection.POSITIVE);
        (upper ? from : to).setComponent(axis, 8.0F);
    }

    private static int bit(int across, int along) {
        int index = (along + 1) * 3 + across + 1;
        return 1 << (index > 4 ? index - 1 : index);
    }

    private boolean joins(BlockState state, BlockPos from, BlockPos to) {
        if (!single) {
            return true;
        }
        Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
        for (Direction.Axis other : Direction.Axis.values()) {
            if (other != axis && from.get(other) != to.get(other)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> parts) {
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (Direction face : FACES) {
            Direction right = right(face);
            Direction down = down(face);
            int same = 0;
            for (int along = -1; along <= 1; along++) {
                for (int across = -1; across <= 1; across++) {
                    if ((along != 0 || across != 0) && level.getBlockState(
                            next.setWithOffset(pos, right.getStepX() * across + down.getStepX() * along,
                                    right.getStepY() * across + down.getStepY() * along,
                                    right.getStepZ() * across + down.getStepZ() * along)) == state && joins(state, pos, next)) {
                        same |= bit(across, along);
                    }
                }
            }
            parts.add(faces[face.ordinal()][same]);
        }
    }

    @Override
    public Material.Baked particleMaterial() {
        return particle;
    }

    @Override
    public int materialFlags() {
        return faces[0][0].materialFlags();
    }

    private enum Piece {
        PLAIN(""), SIDES("_sides"), ENDS("_ends"), FRAME("_frame"), CORNERS("_corners");

        private final String suffix;

        Piece(String suffix) {
            this.suffix = suffix;
        }

        private static Piece of(boolean across, boolean along, boolean corner) {
            if (across && along) {
                return corner ? PLAIN : CORNERS;
            }
            return across ? ENDS : along ? SIDES : FRAME;
        }
    }

    public record Unbaked(Identifier texture, boolean single) implements CustomUnbakedBlockStateModel {
        private static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture),
                Codec.BOOL.optionalFieldOf("single", false).forGetter(Unbaked::single)).apply(instance, Unbaked::new));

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
                        new Material(texture.withSuffix((single && piece == Piece.CORNERS ? Piece.FRAME : piece).suffix)), texture::toString);
            }
            BlockStateModelPart[][] faces = new BlockStateModelPart[FACES.length][1 << AROUND];
            for (Direction face : FACES) {
                BakedQuad[][] quads = new BakedQuad[4][pieces.length];
                for (int corner = 0; corner < 4; corner++) {
                    for (Piece piece : pieces) {
                        quads[corner][piece.ordinal()] = quarter(baker, face, corner, materials[piece.ordinal()]);
                    }
                }
                for (int same = 0; same < 1 << AROUND; same++) {
                    QuadCollection.Builder built = new QuadCollection.Builder();
                    for (int corner = 0; corner < 4; corner++) {
                        int across = corner % 2 * 2 - 1;
                        int along = corner / 2 * 2 - 1;
                        Piece piece = Piece.of((same & bit(across, 0)) != 0, (same & bit(0, along)) != 0,
                                (same & bit(across, along)) != 0);
                        built.addCulledFace(face, quads[corner][piece.ordinal()]);
                    }
                    faces[face.ordinal()][same] = new SimpleModelWrapper(built.build(), true, materials[0]);
                }
            }
            return new FramedModel(faces, materials[0], single);
        }

        private static BakedQuad quarter(ModelBaker baker, Direction face, int corner, Material.Baked material) {
            Vector3f from = new Vector3f();
            Vector3f to = new Vector3f(16.0F);
            half(from, to, right(face), corner % 2 == 1);
            half(from, to, down(face), corner / 2 == 1);
            return FaceBakery.bakeQuad(baker, from, to,
                    new CuboidFace(face, CuboidFace.NO_TINT, "", null, Quadrant.R0), material, face,
                    BlockModelRotation.IDENTITY, null, true, 0);
        }

    }
}
