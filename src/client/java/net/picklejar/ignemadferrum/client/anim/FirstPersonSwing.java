package net.picklejar.ignemadferrum.client.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * The weapon in first person: held in the guard of the picked direction, swung through a wind-up, the blow and the
 * recovery when the player attacks, raised across the view while blocking, jolted when a blow is blocked or the
 * player is staggered. The whole arm turns about the eye, so a swing sweeps across the view.
 */
public final class FirstPersonSwing {
    // a pose about the eye: turn left (+), raise (+), tilt anticlockwise (+), in degrees; push away (-z)
    private record Pose(float yaw, float pitch, float roll, float z) {
        static final Pose REST = new Pose(0, 0, 0, 0);

        Pose lerp(Pose to, float t) {
            return new Pose(yaw + (to.yaw - yaw) * t, pitch + (to.pitch - pitch) * t, roll + (to.roll - roll) * t,
                    z + (to.z - z) * t);
        }
    }

    private static Pose shown = Pose.REST;
    private static long lastMs = System.currentTimeMillis();

    private FirstPersonSwing() {
    }

    private static Pose stance(AttackDirection direction) {
        return switch (direction) {
            case TOP -> new Pose(6, 16, 8, 0);
            case LEFT -> new Pose(16, 4, 22, 0);
            case RIGHT -> new Pose(-4, 2, -14, 0);
            case THRUST -> new Pose(6, -4, 0, 0.06F);
        };
    }

    private static Pose windUp(AttackDirection direction) {
        return switch (direction) {
            case TOP -> new Pose(4, 50, 10, 0.05F);
            case LEFT -> new Pose(46, 18, 40, 0);
            case RIGHT -> new Pose(-36, 20, -40, 0);
            case THRUST -> new Pose(4, 4, 0, 0.28F);
        };
    }

    private static Pose followThrough(AttackDirection direction) {
        return switch (direction) {
            case TOP -> new Pose(10, -48, 4, -0.1F);
            case LEFT -> new Pose(-50, -14, -30, -0.05F);
            case RIGHT -> new Pose(58, -16, 34, -0.05F);
            case THRUST -> new Pose(8, -4, 0, -0.42F);
        };
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    private static Pose target(Player player) {
        CombatAnimator.Action action = CombatAnimator.action(player.getId());
        AttackDirection direction = CombatAnimator.stance(player);
        Pose stance = CombatAnimator.armed(player) ? stance(direction) : Pose.REST;
        if (action != null && (action.kind() == SwingS2C.ATTACK || action.kind() == SwingS2C.WORK)) {
            float p = action.progress();
            AttackDirection swing = action.direction();
            if (action.kind() == SwingS2C.WORK) {
                Pose raised = new Pose(-6, 28, -12, 0.08F);
                Pose struck = new Pose(2, -34, 4, -0.12F);
                if (p < 0.8F) {
                    return Pose.REST.lerp(raised, ease(p / 0.8F));
                }
                if (p < 0.9F) {
                    return raised.lerp(struck, ease((p - 0.8F) / 0.1F));
                }
                return struck.lerp(Pose.REST, ease((p - 0.9F) / 0.1F));
            }
            float up = 0.42F;
            float down = 0.6F;
            if (p < up) {
                return stance(swing).lerp(windUp(swing), ease(p / up));
            }
            if (p < down) {
                return windUp(swing).lerp(followThrough(swing), ease((p - up) / (down - up)));
            }
            return followThrough(swing).lerp(stance, ease((p - down) / (1 - down)));
        }
        if (CombatAnimator.guarding(player)) {
            Pose guard = new Pose(26, 12, 72, -0.02F);
            if (action != null && action.kind() == SwingS2C.BLOCK) {
                float jolt = (float) Math.sin(action.progress() * Math.PI) * 10;
                return new Pose(guard.yaw, guard.pitch + jolt, guard.roll - jolt, guard.z + jolt * 0.01F);
            }
            return guard;
        }
        if (action != null && action.kind() == SwingS2C.STAGGER) {
            float wobble = (float) Math.sin(action.progress() * Math.PI * 4) * 12 * (1 - action.progress());
            return new Pose(stance.yaw + wobble, stance.pitch - 10, stance.roll + wobble, stance.z + 0.1F);
        }
        return stance;
    }

    // before the main hand is drawn: turn it about the eye to its pose (the caller pops the pose after)
    public static void apply(PoseStack poseStack, InteractionHand hand) {
        Player player = Minecraft.getInstance().player;
        if (player == null || hand != InteractionHand.MAIN_HAND) {
            return;
        }
        long now = System.currentTimeMillis();
        float frame = Math.min(0.1F, (now - lastMs) / 1000F);
        lastMs = now;
        Pose target = target(player);
        CombatAnimator.Action working = CombatAnimator.action(player.getId());
        boolean swinging = CombatAnimator.swinging(player.getId()) || working != null && working.kind() == SwingS2C.WORK;
        // during a swing the pose follows exactly; otherwise it settles smoothly
        shown = swinging ? target : shown.lerp(target, Math.min(1, frame * 14));
        poseStack.translate(0, 0, shown.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(shown.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(shown.pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(shown.roll));
    }
}
