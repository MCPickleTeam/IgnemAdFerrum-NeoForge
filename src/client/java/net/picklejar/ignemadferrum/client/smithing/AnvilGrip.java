package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

record AnvilGrip(ItemStack piece, float layers, Vec3 way, float turn, Vec3 jaws) {
    private static final float SIZE = 0.6F;
    private static final float TIP = 0.34F;
    private static final float HAND = 0.3F;
    private static final double BITE = 0.05;
    private static final double RAISED = 0.16;
    private static final double LONG = 1.6;
    private static final float SWING = 3;
    private static final double PULL = 0.018;
    private static final double HOP = 0.014;
    private static final Map<AnvilBlockEntity, AnvilGrip> GRIPS = new WeakHashMap<>();

    static ItemStack tongs(AnvilBlockEntity anvil) {
        var player = Minecraft.getInstance().player;
        if (player == null || anvil.piece().isEmpty() || !HammerHand.ready() || !anvil.getBlockPos().equals(StationView.station())) {
            return ItemStack.EMPTY;
        }
        var bag = player.getInventory();
        for (int slot = 0; slot < bag.getContainerSize(); slot++) {
            ItemStack stack = bag.getItem(slot);
            if (stack.getItem() instanceof TongsItem && !TongsItem.loaded(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    static AnvilGrip of(AnvilBlockEntity anvil, ItemStackRenderState item, PoseStack.Pose placed, float layers, boolean loose, float yaw) {
        double side = Minecraft.getInstance().player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        Vec3 look = StationView.forward();
        Vec3 way = new Vec3(-look.z, 0, look.x).scale(0.62 * side).add(look.scale(0.78)).normalize();
        AnvilGrip known = GRIPS.get(anvil);
        if (known != null && known.piece == anvil.piece() && known.layers == layers && known.way.equals(way)) {
            return known;
        }
        double[] centre = anvil.centre();
        List<float[]> solid = AnvilMark.solid(item, placed, (x, z) -> true).stream()
                .map(at -> new float[] {(float) (at[0] - centre[0]), (float) (at[1] - centre[1])}).toList();
        double turn = loose || solid.isEmpty() ? 0 : bearing(way.x, way.z) - lies(solid, yaw);
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        List<double[]> held = solid.stream().map(at -> {
            double x = at[0] * cos + at[1] * sin;
            double z = at[1] * cos - at[0] * sin;
            return new double[] {x * way.x + z * way.z, x * -way.z + z * way.x};
        }).toList();
        double near = held.stream().mapToDouble(at -> at[0]).min().orElse(0);
        double across = held.stream().filter(at -> at[0] < near + BITE).mapToDouble(at -> at[1]).average().orElse(0);
        double along = near + BITE;
        Vec3 jaws = new Vec3(centre[0] + way.x * along - way.z * across, 0, centre[1] + way.z * along + way.x * across);
        AnvilGrip grip = new AnvilGrip(anvil.piece(), layers, way, (float) Math.toDegrees(turn), jaws);
        GRIPS.put(anvil, grip);
        return grip;
    }

    private static double bearing(double x, double z) {
        return Math.atan2(-z, x);
    }

    private static double lies(List<float[]> solid, float yaw) {
        double mx = solid.stream().mapToDouble(at -> at[0]).average().orElse(0);
        double mz = solid.stream().mapToDouble(at -> at[1]).average().orElse(0);
        double xx = 0;
        double zz = 0;
        double xz = 0;
        for (float[] at : solid) {
            xx += (at[0] - mx) * (at[0] - mx);
            zz += (at[1] - mz) * (at[1] - mz);
            xz += (at[0] - mx) * (at[1] - mz);
        }
        double spread = Math.hypot((xx - zz) / 2, xz);
        double middle = (xx + zz) / 2;
        double base = Math.toRadians(yaw);
        if (middle - spread > 0 && (middle + spread) / (middle - spread) < LONG) {
            return base + Math.PI;
        }
        double axis = Math.atan2(2 * xz, xx - zz) / 2;
        double lies = bearing(Math.cos(axis), Math.sin(axis));
        double up = base + bearing(-1, 1);
        return Math.cos(lies - up) < 0 ? lies + Math.PI : lies;
    }

    private Vec3 slope() {
        return way.add(0, -RAISED, 0).normalize();
    }

    private Vec3 hand(double height) {
        return new Vec3(0.5, height, 0.5).add(jaws).subtract(slope().scale((TIP + HAND) * Math.sqrt(2) * SIZE));
    }

    static Matrix4f moved(AnvilGrip grip, double height, long struckAt) {
        float ms = System.currentTimeMillis() - struckAt;
        Matrix4f move = new Matrix4f();
        if (grip == null || ms > 450) {
            return move;
        }
        double hop = HOP * Math.exp(-ms / 80) * Math.abs(Math.cos(ms / 28));
        double swing = ms < 90 ? 0 : Math.sin(Math.PI * (ms - 90) / 360);
        Vec3 hand = grip.hand(height);
        Vec3 pull = grip.way.scale(-PULL * swing);
        return move.translate((float) (hand.x + pull.x), (float) (hand.y + hop), (float) (hand.z + pull.z))
                .rotateY((float) Math.toRadians(SWING * swing)).translate((float) -hand.x, (float) -hand.y, (float) -hand.z);
    }

    Vec3 hand(AnvilBlockEntity anvil, double height) {
        Vec3 hand = hand(height);
        Vector3f at = moved(this, height, anvil.struckAt).transformPosition(new Vector3f((float) hand.x, (float) hand.y, (float) hand.z));
        return Vec3.atLowerCornerOf(anvil.getBlockPos()).add(at.x, at.y, at.z);
    }

    static AnvilGrip last(AnvilBlockEntity anvil) {
        return GRIPS.get(anvil);
    }

    void place(PoseStack pose, double height) {
        Vector3f u = slope().toVector3f();
        Vector3f v = new Vec3(0, 1, 0).subtract(slope().scale(slope().y)).normalize().toVector3f();
        pose.translate(0.5 + jaws.x, height, 0.5 + jaws.z);
        pose.mulPose(new Matrix4f(new Matrix3f(u, new Vector3f(u).cross(v).negate(), v)));
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(-TIP, -TIP, 0);
    }
}
