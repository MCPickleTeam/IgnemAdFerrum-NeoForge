package net.picklejar.epos.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.picklejar.epos.smithing.AssemblyBenchBlockEntity;
import net.picklejar.epos.client.ClientSettings;
import net.picklejar.epos.client.WornLayer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class StationArms {
    private static final float ARM = 0.58F;
    private static final double REACH = 8.6 / 16;
    private static final double SHOULDER_SIDE = 0.4;
    private static final double SHOULDER_DOWN = 0.55;
    private static final double SHOULDER_BACK = 0.1;
    private static final double ABOVE = 0.1;
    private static final double PRESS = 0.07;
    private static final double ASIDE = 0.1;
    private static final double RIGHT_MOST = 0.42;
    private static final double LEFT_REST = -0.4;
    private static final double NEAR = 0.26;
    private static final double FAR = 0.3;
    private static final double LEFT_FOLLOW = 0.18;
    private static final float PRESS_MS = 260;
    private static final float HAMMER_SIZE = 0.66F;
    private static final float GRASP_MS = 220;
    private static double grasp;
    private static Vec3 worker;
    private static Vec3 helper;
    private static long pressed;
    private static long lastMs;

    private StationArms() {
    }

    static void press() {
        pressed = System.currentTimeMillis();
    }

    static void forget() {
        worker = null;
        helper = null;
        pressed = 0;
        grasp = 0;
    }

    static Vector3f toView(Vec3 way, Quaternionf turn) {
        return turn.transform(way.toVector3f());
    }

    static float zoom() {
        Minecraft mc = Minecraft.getInstance();
        float hud = mc.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState.hudFov;
        return (float) (Math.tan(Math.toRadians(hud) / 2) / Math.tan(Math.toRadians(mc.gameRenderer.getMainCamera().getFov()) / 2));
    }

    public static boolean renderBench(RenderHandEvent event) {
        if (!StationView.working() || StationView.isAnvil()) {
            return false;
        }
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (!ClientSettings.benchHands || event.getHand() != InteractionHand.MAIN_HAND || player == null || !mc.options.getCameraType().isFirstPerson()) {
            return true;
        }
        var camera = mc.gameRenderer.getMainCamera();
        double side = player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        Vec3 look = StationView.forward();
        Vec3 right = new Vec3(-look.z, 0, look.x);
        Vec3 table = StationView.target();
        boolean away = StationTray.over(StationView.mouseX(), StationView.mouseY())
                || StationBook.over(StationView.mouseX(), StationView.mouseY());
        Vec3 cursor = away ? null : StationView.onTable();
        double aside = RIGHT_MOST * side;
        double ahead = -NEAR;
        if (cursor != null) {
            Vec3 from = cursor.subtract(table);
            aside = Math.clamp(from.dot(right) + ASIDE * side, -RIGHT_MOST, RIGHT_MOST);
            ahead = Math.clamp(from.dot(look), -NEAR, FAR);
        }
        long now = System.currentTimeMillis();
        float t = (now - pressed) / PRESS_MS;
        double dip = t < 1 ? Math.sin(Math.PI * t) * PRESS : 0;
        Vec3 work = table.add(right.scale(aside)).add(look.scale(ahead)).add(0, ABOVE, 0);
        Vec3 help = table.add(right.scale(LEFT_REST * side + (aside - RIGHT_MOST * side) * LEFT_FOLLOW)).add(look.scale(-NEAR + 0.08)).add(0, ABOVE * 0.6, 0);
        double frame = Math.min(0.1, (now - lastMs) / 1000.0);
        lastMs = now;
        worker = worker == null ? work : worker.lerp(work, 1 - Math.exp(-frame * 22));
        helper = helper == null ? help : helper.lerp(help, 1 - Math.exp(-frame * 8));

        Quaternionf turn = camera.rotation().conjugate(new Quaternionf());
        float zoom = zoom();
        double sunk = (1 - StationView.blend()) * 0.6;
        BenchScene scene = StationView.station() != null && mc.level.getBlockEntity(StationView.station()) instanceof AssemblyBenchBlockEntity bench ? BenchScene.of(bench) : null;
        BenchScene.Hands hands = scene == null ? null : scene.hands(cursor, BenchScene.hammers((AssemblyBenchBlockEntity) mc.level.getBlockEntity(StationView.station()), player.getMainHandItem()));
        grasp = Math.clamp(grasp + (hands == null ? -1 : 1) * frame * 1000 / GRASP_MS, 0, 1);
        if (hands != null) {
            double held = grasp * grasp * (3 - 2 * grasp);
            Vec3 onRight = (side > 0 ? worker : helper).lerp(hands.right(), held).subtract(0, sunk, 0);
            Vec3 onLeft = (side > 0 ? helper : worker).lerp(hands.left(), held).subtract(0, sunk, 0);
            if (hands.hammer()) {
                hammer(player, event, onRight.subtract(camera.position()), look, hands.lift(), turn, zoom);
            }
            hand(player, event, onRight.subtract(camera.position()), shoulder(look, right, 1), turn, zoom, false);
            hand(player, event, onLeft.subtract(camera.position()), shoulder(look, right, -1), turn, zoom, true);
            if (grasp >= 1) {
                worker = side > 0 ? hands.right() : hands.left();
                helper = side > 0 ? hands.left() : hands.right();
            }
            return true;
        }
        hand(player, event, worker.subtract(0, dip + sunk, 0).subtract(camera.position()), shoulder(look, right, side), turn, zoom, side < 0);
        hand(player, event, helper.subtract(0, sunk, 0).subtract(camera.position()), shoulder(look, right, -side), turn, zoom, side > 0);
        return true;
    }

    private static void hammer(AbstractClientPlayer player, RenderHandEvent event, Vec3 grip, Vec3 look, float lift, Quaternionf turn, float zoom) {
        double angle = Math.toRadians(lift);
        Vec3 up = new Vec3(0, 1, 0);
        Vector3f u = toView(look.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))), turn);
        Vector3f v = toView(up.scale(Math.cos(angle)).subtract(look.scale(Math.sin(angle))), turn);
        Vector3f n = new Vector3f(u).cross(v);
        Vector3f at = toView(grip, turn).mul(zoom, zoom, 1);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(new Matrix4f(new Matrix3f(u, v, n)));
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        pose.scale(HAMMER_SIZE, HAMMER_SIZE, HAMMER_SIZE);
        pose.translate(0.2F, 0.2F, 0);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, player.getMainHandItem(),
                ItemDisplayContext.NONE, pose, event.getSubmitNodeCollector(), event.getPackedLight());
        pose.popPose();
    }

    private static Vec3 shoulder(Vec3 look, Vec3 right, double side) {
        return right.scale(SHOULDER_SIDE * side).add(0, -SHOULDER_DOWN, 0).add(look.scale(-SHOULDER_BACK));
    }

    private static void hand(AbstractClientPlayer player, RenderHandEvent event, Vec3 at, Vec3 shoulder, Quaternionf turn, float zoom, boolean left) {
        arm(player, event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight(),
                toView(at, turn).mul(zoom, zoom, 1), toView(shoulder, turn), left);
    }

    static void arm(AbstractClientPlayer player, PoseStack pose, SubmitNodeCollector collector, int light, Vector3f grip,
            Vector3f shoulder, boolean left) {
        PlayerModel model = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player).getModel();
        model.root().getAllParts().forEach(part -> part.resetPose());
        ModelPart near = left ? model.leftArm : model.rightArm;
        ModelPart other = left ? model.rightArm : model.leftArm;
        near.setPos(0, 0, 0);
        near.setRotation(0, 0, 0);
        other.setPos(0, 0, 16000);
        near.visible = true;
        model.rightSleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        model.leftSleeve.visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        WornLayer.hideCoveredSkin(model, player.getId());
        float length = (float) (grip.distance(shoulder) / REACH);
        Vector3f y = new Vector3f(grip).sub(shoulder).normalize();
        Vector3f x = new Vector3f(y).cross(0, 1, 0).normalize();
        Vector3f z = new Vector3f(x).cross(y);
        pose.pushPose();
        pose.translate(shoulder.x, shoulder.y, shoulder.z);
        pose.mulPose(new Matrix4f(new Matrix3f(x, y, z)));
        pose.scale(ARM, length, ARM);
        pose.translate((left ? -1.0F : 1.0F) / 16, 0, 0);
        collector.submitModelPart(near, pose, RenderTypes.entityTranslucent(player.getSkin().body().texturePath()), light,
                OverlayTexture.NO_OVERLAY, null);
        WornLayer.submitFirstPersonArms(player.getId(), model, pose, collector, light);
        pose.popPose();
    }
}
