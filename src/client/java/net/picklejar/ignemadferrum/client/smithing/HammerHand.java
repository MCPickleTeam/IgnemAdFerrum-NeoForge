package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.Hammers;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class HammerHand {
    private static final float LANDS = 450;
    private static final float LIFTED = 250;
    private static final float FALLS = 345;
    private static final float STICKS = 510;
    private static final float REBOUNDS = 640;
    private static final float ENDS = 1000;
    private static final float SIZE = 0.66F;
    private static final double HANDLE = 0.31;
    private static final double HEAD_HALF = 0.17;
    private static final double SHOULDER_SIDE = 0.36;
    private static final double SHOULDER_DOWN = 0.55;
    private static final double TOP_SIDE = 0.44;
    private static final double TOP_REACH = 0.74;
    private static final double TOP_ANGLE = Math.toRadians(17);
    private static final double THROW = 0.1;

    private record Pose(float angle, float turn, float arc, float hover) {
        Pose to(Pose other, float wrist, float arm) {
            return new Pose(Mth.lerp(wrist, angle, other.angle), Mth.lerp(arm, turn, other.turn),
                    Mth.lerp(arm, arc, other.arc), Mth.lerp(arm, hover, other.hover));
        }
    }

    private static final Pose REST = new Pose(38, 70, 0, 0.05F);
    private static final Pose TOP = new Pose(112, 18, 0.94F, 0);
    private static final Pose DRAWN = new Pose(128, 14, 1, 0);
    private static final Pose HIT = new Pose(-6, 22, 0, 0);
    private static final Pose BOUNCED = new Pose(24, 34, 0.08F, 0.03F);
    private static Pose from = REST;
    private static long struck;
    private static Vec3 blow;
    private static Vec3 shown;
    private static long lastMs;

    private HammerHand() {
    }

    static void forget() {
        struck = 0;
        from = REST;
        blow = null;
        shown = null;
    }

    static boolean ready() {
        Minecraft mc = Minecraft.getInstance();
        return StationView.working() && StationView.isAnvil() && mc.player != null && Hammers.is(mc.player.getMainHandItem())
                && mc.options.getCameraType().isFirstPerson();
    }

    static void aimed(Vec3 point) {
        if (System.currentTimeMillis() - struck > STICKS) {
            blow = point == null ? null : onAnvil(point);
        }
    }

    private static Vec3 onAnvil(Vec3 point) {
        var level = Minecraft.getInstance().level;
        var station = StationView.station();
        var top = level.getBlockState(station).getShape(level, station).toAabbs().stream()
                .max(Comparator.comparingDouble((AABB box) -> box.maxY)).orElse(null);
        if (top == null) {
            return point;
        }
        AABB face = top.move(station);
        return new Vec3(Math.clamp(point.x, face.minX, face.maxX), point.y, Math.clamp(point.z, face.minZ, face.maxZ));
    }

    public static boolean swing() {
        if (!ready()) {
            return false;
        }
        long now = System.currentTimeMillis();
        from = pose(now - struck);
        struck = now;
        return true;
    }

    private static Pose pose(float ms) {
        if (ms < LIFTED) {
            float t = ms / LIFTED;
            return from.to(TOP, smooth(t), smooth(t));
        }
        if (ms < FALLS) {
            float t = (ms - LIFTED) / (FALLS - LIFTED);
            return TOP.to(DRAWN, 1 - (1 - t) * (1 - t), 1 - (1 - t) * (1 - t));
        }
        if (ms < LANDS) {
            float t = (ms - FALLS) / (LANDS - FALLS);
            return DRAWN.to(HIT, t * t * t, t * t * (2 - t));
        }
        if (ms < STICKS) {
            return HIT;
        }
        if (ms < REBOUNDS) {
            float t = (ms - STICKS) / (REBOUNDS - STICKS);
            return HIT.to(BOUNCED, 1 - (1 - t) * (1 - t), 1 - (1 - t) * (1 - t));
        }
        return ms < ENDS ? BOUNCED.to(REST, smooth((ms - REBOUNDS) / (ENDS - REBOUNDS)), smooth((ms - REBOUNDS) / (ENDS - REBOUNDS))) : REST;
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    public static boolean render(RenderHandEvent event) {
        if (!ready()) {
            return false;
        }
        if (event.getHand() == InteractionHand.OFF_HAND) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        long now = System.currentTimeMillis();
        float ms = now - struck;
        Vec3 goal = ms < STICKS && blow != null ? blow
                : StationBook.over(StationView.mouseX(), StationView.mouseY()) ? StationView.target() : StationView.onTop();
        if (goal == null) {
            goal = shown == null ? StationView.target() : shown;
        }
        goal = onAnvil(goal);
        float frame = Math.min(0.1F, (now - lastMs) / 1000F);
        lastMs = now;
        shown = shown == null ? goal : shown.lerp(goal, 1 - Math.exp(-frame * 28));

        var camera = mc.gameRenderer.getMainCamera();
        Quaternionf turn = camera.rotation().conjugate(new Quaternionf());
        float side = player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        Vec3 look = Vec3.directionFromRotation(0, camera.yRot());
        Vec3 right = new Vec3(-look.z, 0, look.x).scale(side);
        Vec3 up = new Vec3(0, 1, 0);
        Pose stance = pose(ms);
        double yaw = Math.toRadians(stance.turn());
        Vec3 handle = look.scale(-Math.cos(yaw)).add(right.scale(Math.sin(yaw)));
        double lift = Math.toRadians(stance.angle());
        Vec3 along = handle.scale(-Math.cos(lift)).add(up.scale(Math.sin(lift)));
        Vec3 crown = up.scale(Math.cos(lift)).add(handle.scale(Math.sin(lift)));
        Vec3 shoulder = right.scale(SHOULDER_SIDE).add(up.scale(-SHOULDER_DOWN));
        Vec3 low = shown.subtract(camera.position()).add(handle.scale(HANDLE)).add(up.scale(HEAD_HALF + stance.hover())).subtract(shoulder);
        Vec3 hand = shoulder.add(arc(low, look, right, up, stance.arc()));

        float zoom = StationArms.zoom();
        Vector3f point = StationArms.toView(shown.subtract(camera.position()), turn);
        point.mul(zoom, zoom, 1);
        Vector3f grip = StationArms.toView(hand, turn).add(point.x * (1 - 1 / zoom), point.y * (1 - 1 / zoom), 0);
        Vector3f u = StationArms.toView(along, turn);
        Vector3f v = StationArms.toView(crown, turn);
        Vector3f n = new Vector3f(u).cross(v);

        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        pose.pushPose();
        pose.translate(grip.x, grip.y, grip.z);
        pose.mulPose(new Matrix4f(new Matrix3f(u, v, n)));
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(0.2F, 0.2F, 0);
        mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, player.getMainHandItem(),
                ItemDisplayContext.NONE, pose, collector, light);
        pose.popPose();
        StationArms.arm(player, pose, collector, light, grip, StationArms.toView(shoulder, turn), side < 0);
        tongs(event, player, right, up, camera.position(), turn, zoom, side < 0);
        event.setCanceled(true);
        return true;
    }

    private static void tongs(RenderHandEvent event, AbstractClientPlayer player, Vec3 right, Vec3 up, Vec3 eye, Quaternionf turn, float zoom, boolean lefty) {
        if (!(player.level().getBlockEntity(StationView.station()) instanceof AnvilBlockEntity anvil) || AnvilGrip.tongs(anvil).isEmpty()
                || AnvilGrip.last(anvil) == null) {
            return;
        }
        Vector3f at = StationArms.toView(AnvilGrip.last(anvil).hand(anvil, SmithingClient.AnvilRenderer.FACE).subtract(eye), turn).mul(zoom, zoom, 1);
        Vec3 shoulder = right.scale(-SHOULDER_SIDE).add(up.scale(-SHOULDER_DOWN));
        StationArms.arm(player, event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight(), at, StationArms.toView(shoulder, turn), !lefty);
    }

    private static Vec3 arc(Vec3 low, Vec3 look, Vec3 right, Vec3 up, float t) {
        double ahead = low.dot(look);
        double high = low.dot(up);
        double reach = Mth.lerp(t, Math.hypot(ahead, high), TOP_REACH) + THROW * Math.sin(Math.PI * t);
        double angle = Mth.lerp(t, Math.atan2(high, ahead), TOP_ANGLE);
        double aside = Mth.lerp(t, low.dot(right), TOP_SIDE - SHOULDER_SIDE);
        return look.scale(reach * Math.cos(angle)).add(up.scale(reach * Math.sin(angle))).add(right.scale(aside));
    }
}
