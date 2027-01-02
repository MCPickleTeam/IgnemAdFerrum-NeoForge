package net.picklejar.epos.client.anim;

import net.picklejar.epos.equipment.Sheathing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.combat.AttackDirection;
import net.picklejar.epos.network.SwingS2C;

public final class FirstPersonSwing {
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
        float drawn = CombatAnimator.drawn(action);
        if (drawn >= 0) {
            Pose hip = switch (action.direction().ordinal()) {
                case Sheathing.HEAD -> new Pose(18, 40, -12, 0.08F);
                case Sheathing.BACK -> new Pose(-18, 72, 20, 0.15F);
                default -> new Pose(48, -62, -34, 0.12F);
            };
            Pose out = switch (action.direction().ordinal()) {
                case Sheathing.HEAD -> new Pose(14, 64, -12, 0.08F);
                case Sheathing.BACK -> new Pose(-8, 24, 8, 0);
                default -> new Pose(24, 12 + 26 * CombatAnimator.reach(action), 16, 0);
            };
            return stance.lerp(hip, CombatAnimator.part(drawn, 0, Sheathing.DRAWN)).lerp(out, CombatAnimator.part(drawn, Sheathing.DRAWN, CombatAnimator.OUT))
                    .lerp(stance, CombatAnimator.part(drawn, CombatAnimator.OUT, 1));
        }
        if (action != null && (action.kind() == SwingS2C.ATTACK || action.kind() == SwingS2C.WORK
                || action.kind() == SwingS2C.SMITH)) {
            float p = action.progress();
            AttackDirection swing = action.direction();
            if (action.kind() == SwingS2C.WORK) {
                if (p < CombatAnimator.WORK_REST) {
                    return Pose.REST;
                }
                if (p < 0.8F) {
                    return Pose.REST.lerp(windUp(swing), ease((p - CombatAnimator.WORK_REST) / (0.8F - CombatAnimator.WORK_REST)));
                }
                if (p < 0.9F) {
                    return windUp(swing).lerp(followThrough(swing), ease((p - 0.8F) / 0.1F));
                }
                return followThrough(swing).lerp(Pose.REST, ease((p - 0.9F) / 0.1F));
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

    public static void apply(PoseStack poseStack, InteractionHand hand) {
        Player player = Minecraft.getInstance().player;
        if (player == null || StringPose.hand(poseStack, player, hand) || hand != InteractionHand.MAIN_HAND) {
            return;
        }
        long now = System.currentTimeMillis();
        float frame = Math.min(0.1F, (now - lastMs) / 1000F);
        lastMs = now;
        Pose target = target(player);
        CombatAnimator.Action working = CombatAnimator.action(player.getId());
        boolean swinging = CombatAnimator.swinging(player.getId()) || working != null && (working.kind() == SwingS2C.WORK
                || working.kind() == SwingS2C.SMITH || CombatAnimator.drawn(working) >= 0);
        shown = swinging ? target : shown.lerp(target, Math.min(1, frame * 14));
        poseStack.translate(0, 0, shown.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(shown.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(shown.pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(shown.roll));
    }
}
