package net.picklejar.ignemadferrum.client.anim;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.client.smithing.BenchScene;
import net.picklejar.ignemadferrum.client.smithing.StationView;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity;

final class StationPose {
    private static final float REACH = -0.95F;
    private static final float INWARD = 0.28F;
    private static final float HAMMER = -0.75F;
    private static final float STEADY = -0.62F;
    private static final float BUSY = 0.07F;
    private static final float BLEND_MS = 220;
    private static final Map<Integer, Float> WEIGHT = new HashMap<>();
    private static final Map<Integer, Long> LAST = new HashMap<>();
    private static final Map<Integer, Boolean> ANVIL = new HashMap<>();

    private StationPose() {
    }

    static void clear() {
        WEIGHT.clear();
        LAST.clear();
        ANVIL.clear();
    }

    static void apply(HumanoidModel<?> model, Player player) {
        int id = player.getId();
        var station = StationView.stationOf(id);
        float weight = WEIGHT.getOrDefault(id, 0F);
        if (station == null && weight <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        float step = Math.min(100, now - LAST.getOrDefault(id, now)) / BLEND_MS;
        LAST.put(id, now);
        weight = Math.clamp(station == null ? weight - step : weight + step, 0, 1);
        if (station == null && weight <= 0) {
            WEIGHT.remove(id);
            LAST.remove(id);
            ANVIL.remove(id);
            return;
        }
        WEIGHT.put(id, weight);
        if (station != null) {
            ANVIL.put(id, player.level().getBlockState(station).getBlock() instanceof AnvilBlock);
        }
        float eased = weight * weight * (3 - 2 * weight);
        float beat = (now % 100000L) / 1000F;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        ModelPart main = left ? model.leftArm : model.rightArm;
        ModelPart other = left ? model.rightArm : model.leftArm;
        float turn = left ? 1 : -1;
        if (ANVIL.getOrDefault(id, false)) {
            pose(main, HAMMER, INWARD * 0.6F * turn, eased);
            pose(other, STEADY, -INWARD * turn, eased);
        } else {
            float[] posture = station != null && player.level().getBlockEntity(station) instanceof AssemblyBenchBlockEntity bench ? BenchScene.posture(bench) : new float[2];
            pose(main, REACH + BUSY * Mth.sin(beat * 4.1F) - posture[1], (INWARD + posture[0] + BUSY * Mth.sin(beat * 2.3F)) * turn, eased);
            pose(other, REACH + BUSY * 0.5F * Mth.sin(beat * 2.9F + 1), (-INWARD - posture[0]) * turn, eased);
        }
    }

    private static void pose(ModelPart arm, float pitch, float yaw, float weight) {
        arm.xRot = Mth.lerp(weight, arm.xRot, pitch);
        arm.yRot = Mth.lerp(weight, arm.yRot, yaw);
        arm.zRot = Mth.lerp(weight, arm.zRot, 0);
    }
}
