package net.picklejar.ignemadferrum.client.banner;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import java.util.EnumSet;
import java.util.Set;

public final class BannerCloth extends Model<Float> {
    static final float TOP = -72.0F;
    static final float STANDING_TOP = -44.0F;
    static final float WALL_TOP = -20.5F;
    static final float WALL_DEPTH = 10.5F;
    private static final int WIDTH = 20;
    private static final int LENGTH = 40;
    private static final int STEP = 2;
    private static final int TAIL = 12;
    private static final int BACK = 22;
    private static final float LEAN = -0.0125F;
    private static final float SWAY = 0.01F;
    private static final Set<Direction> FRONT_SIDES = EnumSet.complementOf(EnumSet.of(Direction.SOUTH));
    private static final Set<Direction> BACK_SIDE = EnumSet.of(Direction.SOUTH);

    private final ModelPart flag;

    public BannerCloth(ModelPart root) {
        super(root, RenderTypes::entitySolid);
        flag = root.getChild("flag");
    }

    public static LayerDefinition layer(float top, float depth, boolean forked) {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder cloth = CubeListBuilder.create();
        int whole = forked ? LENGTH - TAIL : LENGTH;
        piece(cloth, 0, WIDTH, 0, whole);
        for (int at = whole; at < LENGTH; at += STEP) {
            int notch = (at - whole + STEP) * (WIDTH / 2 - 1) / TAIL;
            piece(cloth, 0, WIDTH / 2 - notch, at, STEP);
            piece(cloth, WIDTH / 2 + notch, WIDTH / 2 - notch, at, STEP);
        }
        mesh.getRoot().addOrReplaceChild("flag", cloth,
                PartPose.offset(0.0F, top, depth));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void piece(CubeListBuilder cloth, int from, int wide, int at, int tall) {
        cloth.texOffs(from, at).addBox(from - WIDTH / 2.0F, at, -2.0F, wide, tall, 1.0F, FRONT_SIDES);
        cloth.texOffs(BACK + WIDTH - from - wide - 2 - wide, at).addBox(from - WIDTH / 2.0F, at, -2.0F, wide, tall, 1.0F, BACK_SIDE);
    }

    @Override
    public void setupAnim(Float phase) {
        super.setupAnim(phase);
        flag.xRot = (LEAN + SWAY * Mth.cos(Mth.TWO_PI * phase)) * Mth.PI;
    }
}
