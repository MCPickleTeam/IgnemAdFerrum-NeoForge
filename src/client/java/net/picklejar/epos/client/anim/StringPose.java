package net.picklejar.epos.client.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.smithing.Stringing;

final class StringPose {
    private static final float BEGINS = 0.25F;

    private StringPose() {
    }

    private static float weight(Player player) {
        return CombatAnimator.part(Stringing.seconds(player), 0, BEGINS);
    }

    static void apply(HumanoidModel<?> model, Player player) {
        if (!Stringing.going(player)) {
            return;
        }
        float weight = weight(player);
        float bend = Stringing.bend(player);
        boolean right = (Stringing.hand(player) == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        float side = right ? 1 : -1;
        turn(right ? model.rightArm : model.leftArm, Mth.lerp(bend, -0.55F, -0.95F), -0.4F * side, 0.1F * side, weight);
        turn(right ? model.leftArm : model.rightArm, Mth.lerp(bend, -0.75F, -2.15F), 0.55F * side, 0, weight);
        turn(right ? model.leftLeg : model.rightLeg, -0.4F, -0.1F * side, 0, weight);
        model.head.xRot += 0.3F * weight * (1 - bend);
    }

    private static void turn(ModelPart part, float x, float y, float z, float weight) {
        part.xRot = Mth.lerp(weight, part.xRot, x);
        part.yRot = Mth.lerp(weight, part.yRot, y);
        part.zRot = Mth.lerp(weight, part.zRot, z);
    }

    static boolean hand(PoseStack poses, Player player, InteractionHand hand) {
        if (!Stringing.going(player)) {
            return false;
        }
        float weight = weight(player);
        float bend = Stringing.bend(player);
        float side = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT) ? 1 : -1;
        if (hand == Stringing.hand(player)) {
            poses.translate(-0.2F * side * weight, -0.06F * bend * weight, 0);
            poses.mulPose(Axis.ZP.rotationDegrees(side * weight * (8 + 10 * bend)));
            poses.mulPose(Axis.XP.rotationDegrees(-10 * bend * weight));
        } else {
            poses.translate(-0.3F * side * weight, (0.5F * bend - 0.1F) * weight, -0.1F * weight);
        }
        return true;
    }
}
