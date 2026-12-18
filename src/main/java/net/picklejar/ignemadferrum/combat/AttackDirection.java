package net.picklejar.ignemadferrum.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.settings.Features;

public enum AttackDirection {
    TOP(0.1, 1.0, 1.0, 1.15, "up"),
    LEFT(0.1, 0.9, 1.0, 1.0, "left"),
    RIGHT(0.1, 0.9, 1.0, 1.0, "right"),
    THRUST(1.0, 0.3, 0.15, 0.8, "down");

    private final double thrustWeight;
    private final double strikeWeight;
    private final double slashWeight;
    public final double staminaCost;
    public final String animationName;

    private static final Map<UUID, AttackDirection> CHOSEN = ServerState.perServer(new ConcurrentHashMap<>());

    AttackDirection(double thrustWeight, double strikeWeight, double slashWeight, double staminaCost,
            String animationName) {
        this.animationName = animationName;
        this.thrustWeight = thrustWeight;
        this.strikeWeight = strikeWeight;
        this.slashWeight = slashWeight;
        this.staminaCost = staminaCost;
    }

    public static AttackDirection byIndex(int index) {
        AttackDirection[] values = values();
        return index >= 0 && index < values.length ? values[index] : RIGHT;
    }

    public static AttackDirection of(LivingEntity entity) {
        if (!Features.on(Features.Feature.DIRECTIONAL_COMBAT)) {
            return best(entity);
        }
        return CHOSEN.getOrDefault(entity.getUUID(), RIGHT);
    }

    public static AttackDirection best(LivingEntity entity) {
        DamageProfile panel = CombatData.weapon(entity.getMainHandItem()).panel();
        AttackDirection best = RIGHT;
        for (AttackDirection direction : values()) {
            if (direction.effectiveness(panel) > best.effectiveness(panel)) {
                best = direction;
            }
        }
        return best;
    }

    public static void choose(LivingEntity entity, AttackDirection direction) {
        CHOSEN.put(entity.getUUID(), direction);
    }

    public static void forget(LivingEntity entity) {
        CHOSEN.remove(entity.getUUID());
    }

    public AttackDirection asSeenByDefender() {
        return switch (this) {
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
            default -> this;
        };
    }

    private DamageProfile weigh(DamageProfile panel) {
        return new DamageProfile(panel.thrust() * thrustWeight, panel.strike() * strikeWeight, panel.slash() * slashWeight);
    }

    public DamageProfile panel(DamageProfile weapon) {
        DamageProfile weighed = weigh(weapon);
        return weighed.total() > 0 ? weighed : weapon;
    }

    public double effectiveness(DamageProfile weapon) {
        double best = 0;
        for (AttackDirection direction : values()) {
            best = Math.max(best, direction.weigh(weapon).total());
        }
        return best <= 0 ? 1.0 : 0.5 + 0.5 * weigh(weapon).total() / best;
    }

    public BodyPart part(BodyPart aimed) {
        boolean head = aimed == BodyPart.CROWN || aimed == BodyPart.FACE || aimed == BodyPart.SIDE_HEAD;
        boolean legs = aimed == BodyPart.THIGH || aimed == BodyPart.KNEE || aimed == BodyPart.CALF
                || aimed == BodyPart.FOOT;
        return switch (this) {
            case TOP -> head || aimed == BodyPart.NECK ? BodyPart.CROWN : BodyPart.SHOULDER;
            case LEFT, RIGHT -> head ? BodyPart.SIDE_HEAD : legs ? BodyPart.THIGH : aimed;
            case THRUST -> head ? BodyPart.FACE : legs ? BodyPart.THIGH : aimed;
        };
    }
}
