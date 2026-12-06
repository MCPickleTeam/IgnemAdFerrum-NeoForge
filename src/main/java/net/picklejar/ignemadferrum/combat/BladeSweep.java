package net.picklejar.ignemadferrum.combat;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where a blow lands, by the weapon itself rather than a cone: the blade (from a little way out from the eye to the
 * weapon's reach) is swept through its arc (from the left or the right across the front, from above down to the
 * chest, or straight out for a thrust) and the first living thing it passes through, not behind a wall, is struck.
 * So a short sword has to be close, a halberd keeps a foe at two body lengths, and a cut from the side catches
 * whoever stands on that side first.
 */
public final class BladeSweep {
    /** How far the blade starts from the eye (the hand, roughly). */
    private static final double HILT = 0.35;
    /** The blade's thickness, added round every body it might pass through. */
    private static final double EDGE = 0.12;
    private static final int STEPS = 12;

    /** A blow found its mark: what was struck and how far from the eye (along the blade). */
    public record Mark(LivingEntity target, double distance) {}

    private BladeSweep() {
    }

    /**
     * Sweeps a blow from the attacker's eye: the first living thing (passing the filter) the blade meets, or null.
     */
    public static Mark sweep(LivingEntity attacker, AttackDirection direction, double reach, int style,
            Predicate<LivingEntity> filter) {
        Vec3 eye = attacker.getEyePosition();
        List<LivingEntity> near = attacker.level().getEntitiesOfClass(LivingEntity.class,
                attacker.getBoundingBox().inflate(reach + 1.0),
                entity -> entity != attacker && entity.isAlive() && !entity.isSpectator() && entity.isPickable()
                        && !attacker.isPassengerOfSameVehicle(entity) && filter.test(entity));
        if (near.isEmpty()) {
            return null;
        }
        float yaw = attacker.getYHeadRot();
        float pitch = attacker.getXRot();
        for (int i = 0; i <= STEPS; i++) {
            Vec3 along = direction == AttackDirection.THRUST
                    ? Vec3.directionFromRotation(Mth.clamp(pitch, -60.0F, 60.0F), yaw + (i % 3 - 1) * 6.0F)
                    : bladeAt(yaw, pitch, direction, style, i / (float) STEPS);
            Vec3 from = eye.add(along.scale(HILT));
            Vec3 to = eye.add(along.scale(reach));
            Mark best = null;
            for (LivingEntity entity : near) {
                AABB box = entity.getBoundingBox().inflate(EDGE);
                Vec3 hit = box.contains(from) ? from : box.clip(from, to).orElse(null);
                if (hit == null) {
                    continue;
                }
                double distance = hit.distanceTo(eye);
                if ((best == null || distance < best.distance()) && clear(attacker, eye, hit)) {
                    best = new Mark(entity, distance);
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /**
     * Which way the blade points at a share t (0..1) of its sweep, for an attacker looking along yaw and pitch: a cut
     * from the left or right crosses the front (a polearm's long haft a narrower arc), one from above falls from over
     * the head to the chest, a thrust goes straight out. The client draws the blade's trail by the same path.
     */
    public static Vec3 bladeAt(float yaw, float pitch, AttackDirection direction, int style, float t) {
        pitch = Mth.clamp(pitch, -60.0F, 60.0F);
        float half = switch (style) {
            case WeaponStats.POLEARM -> 45.0F;
            case WeaponStats.LONGSWORD -> 60.0F;
            default -> 55.0F;
        };
        return switch (direction) {
            case LEFT -> Vec3.directionFromRotation(pitch, yaw + Mth.lerp(t, -half, half));
            case RIGHT -> Vec3.directionFromRotation(pitch, yaw + Mth.lerp(t, half, -half));
            case TOP -> Vec3.directionFromRotation(Mth.clamp(pitch + Mth.lerp(t, -55.0F, 35.0F), -89.0F, 89.0F), yaw);
            case THRUST -> Vec3.directionFromRotation(pitch, yaw);
        };
    }

    /** Nothing solid between the eye and where the blade meets the body. */
    private static boolean clear(LivingEntity attacker, Vec3 eye, Vec3 point) {
        return attacker.level().clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                attacker)).getType() == HitResult.Type.MISS;
    }

    /** Whether a body is within a weapon's reach of the eye at all (its nearest point). */
    public static boolean within(LivingEntity attacker, LivingEntity target, double reach) {
        Vec3 eye = attacker.getEyePosition();
        AABB box = target.getBoundingBox();
        Vec3 nearest = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY),
                Mth.clamp(eye.z, box.minZ, box.maxZ));
        return nearest.distanceTo(eye) <= reach;
    }
}
