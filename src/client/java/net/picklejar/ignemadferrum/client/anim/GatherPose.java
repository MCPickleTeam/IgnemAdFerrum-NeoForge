package net.picklejar.ignemadferrum.client.anim;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.network.GatherS2C;

public final class GatherPose {
    private static final float BLEND_MS = 260;
    private static final float SINK = 8.5F;
    private static final float LEAN = 0.5F;
    private static final float HIPS = 7.5F;
    private static final float FRONT_LEG = -1.2F;
    private static final float BACK_LEG = 1.15F;
    private static final float ARM_DOWN = -0.55F;
    private static final float ARM_REACH = -1.15F;
    private static final float RUMMAGE = 0.12F;
    private static final double CAMERA_DOWN = 0.5;
    private static final double CAMERA_AHEAD = 0.18;
    private static final Map<Integer, Bend> BENDS = new HashMap<>();

    private static final class Bend {
        private boolean active;
        private boolean kneel;
        private float weight;
        private long last = System.currentTimeMillis();

        private float eased() {
            long now = System.currentTimeMillis();
            float step = Math.min(100, now - last) / BLEND_MS;
            last = now;
            weight = Math.clamp(active ? weight + step : weight - step, 0, 1);
            return weight * weight * (3 - 2 * weight);
        }
    }

    private GatherPose() {
    }

    public static void receive(GatherS2C packet) {
        if (packet.bend() == GatherS2C.UPRIGHT) {
            Bend bend = BENDS.get(packet.entityId());
            if (bend != null) {
                bend.active = false;
            }
            return;
        }
        Bend bend = BENDS.computeIfAbsent(packet.entityId(), id -> new Bend());
        bend.active = true;
        bend.kneel = packet.bend() == GatherS2C.KNEEL;
    }

    static void clear() {
        BENDS.clear();
    }

    private static float weight(int id) {
        Bend bend = BENDS.get(id);
        if (bend == null) {
            return 0;
        }
        float eased = bend.eased();
        if (!bend.active && bend.weight <= 0) {
            BENDS.remove(id);
        }
        return eased;
    }

    static void apply(HumanoidModel<?> model, Player player) {
        Bend bend = BENDS.get(player.getId());
        float weight = weight(player.getId());
        if (weight <= 0) {
            return;
        }
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        ModelPart main = left ? model.leftArm : model.rightArm;
        ModelPart other = left ? model.rightArm : model.leftArm;
        float busy = RUMMAGE * Mth.sin(System.currentTimeMillis() % 100000L / 1000F * 9);
        main.xRot = Mth.lerp(weight, main.xRot, (bend.kneel ? ARM_DOWN : ARM_REACH) + busy);
        main.zRot = Mth.lerp(weight, main.zRot, 0);
        if (!bend.kneel) {
            return;
        }
        other.xRot = Mth.lerp(weight, other.xRot, -0.9F);
        ModelPart front = left ? model.rightLeg : model.leftLeg;
        ModelPart back = left ? model.leftLeg : model.rightLeg;
        front.xRot = Mth.lerp(weight, front.xRot, FRONT_LEG);
        back.xRot = Mth.lerp(weight, back.xRot, BACK_LEG);
        front.yRot = Mth.lerp(weight, front.yRot, 0);
        back.yRot = Mth.lerp(weight, back.yRot, 0);
        for (ModelPart leg : new ModelPart[] {front, back}) {
            leg.y += HIPS * weight;
            leg.z += 3.0F * weight;
        }
        model.body.xRot = Mth.lerp(weight, model.body.xRot, LEAN);
        for (ModelPart part : new ModelPart[] {model.body, model.head, main, other}) {
            part.y += SINK * weight;
            part.z -= 2.5F * weight;
        }
    }

    public static Vec3 camera(Vec3 from) {
        var player = Minecraft.getInstance().player;
        Bend bend = player == null ? null : BENDS.get(player.getId());
        if (bend == null || !bend.kneel) {
            return from;
        }
        float weight = weight(player.getId());
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        return from.add(-Mth.sin(yaw) * CAMERA_AHEAD * weight, -CAMERA_DOWN * weight, Mth.cos(yaw) * CAMERA_AHEAD * weight);
    }
}
