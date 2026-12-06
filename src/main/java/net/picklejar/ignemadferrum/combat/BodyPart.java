package net.picklejar.ignemadferrum.combat;

import java.util.List;

/**
 * Where a blow lands on a humanoid body. Each part multiplies the damage (head and neck most, hands and feet least)
 * and falls back to its neighbours when no worn piece names it.
 */
public enum BodyPart {
    CROWN("crown", 1.8), FACE("face", 2.1), SIDE_HEAD("side_head", 2.0), NECK("neck", 2.5),
    SHOULDER("shoulder", 0.9), ARM("arm", 0.75), HAND("hand", 0.7),
    CHEST("chest", 1.2), ABDOMEN("abdomen", 1.1),
    THIGH("thigh", 0.8), KNEE("knee", 0.9), CALF("calf", 0.75), FOOT("foot", 0.7);

    public final String id;
    public final double damageMultiplier;

    BodyPart(String id, double damageMultiplier) {
        this.id = id;
        this.damageMultiplier = damageMultiplier;
    }

    public static BodyPart byId(String id) {
        if ("feet".equals(id)) {
            return FOOT;                                       // Kingdom Come Combat files also say "feet"
        }
        for (BodyPart part : values()) {
            if (part.id.equals(id)) {
                return part;
            }
        }
        return null;
    }

    /** The part itself and the parts a piece covering them also shields it with, nearest first. */
    public List<BodyPart> withNeighbours() {
        return switch (this) {
            case NECK -> List.of(NECK, FACE, SIDE_HEAD, SHOULDER, CHEST);
            case SHOULDER -> List.of(SHOULDER, ARM, CHEST);
            case ARM -> List.of(ARM, HAND, SHOULDER);
            case ABDOMEN -> List.of(ABDOMEN, CHEST, THIGH);
            case KNEE -> List.of(KNEE, THIGH, CALF);
            default -> List.of(this);
        };
    }

    /**
     * The part at a height (0 feet .. 1 top of the head) and side offset (0 middle .. 1 edge of the body), seen from
     * the front or not.
     */
    public static BodyPart at(double height, double side, boolean front) {
        if (height > 0.93) {
            return CROWN;
        }
        if (height > 0.86) {
            return front ? FACE : SIDE_HEAD;
        }
        if (height > 0.8) {
            return NECK;
        }
        if (height > 0.62) {
            return side > 0.65 ? (height > 0.72 ? SHOULDER : ARM) : CHEST;
        }
        if (height > 0.5) {
            return side > 0.7 ? HAND : ABDOMEN;
        }
        if (height > 0.33) {
            return THIGH;
        }
        if (height > 0.25) {
            return KNEE;
        }
        return height > 0.08 ? CALF : FOOT;
    }
}
