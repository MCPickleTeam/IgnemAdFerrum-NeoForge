package net.picklejar.ignemadferrum.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The direction of a blow, as on the Kingdom Come combat rose: the player picks it by moving the mouse (up for an
 * overhead blow, to a side for a blow from that side, down for a thrust) or by the thrust key. The
 * direction decides which kind of damage the weapon mostly does (a thrust stabs, a swing cuts and bludgeons), how hard
 * the blow lands for this weapon, how much stamina it costs, and where on the body it falls.
 */
public enum AttackDirection {
    TOP(0.1, 1.0, 1.0, 1.15, "up"),
    LEFT(0.1, 0.9, 1.0, 1.0, "left"),
    RIGHT(0.1, 0.9, 1.0, 1.0, "right"),
    THRUST(1.0, 0.3, 0.15, 0.8, "down");

    private final double thrustWeight;
    private final double strikeWeight;
    private final double slashWeight;
    /** Stamina cost of the blow compared to a plain swing. */
    public final double staminaCost;
    /** The name of this direction in the animations ("attack_up", "stance_left", ...). */
    public final String animationName;

    private static final Map<UUID, AttackDirection> CHOSEN = new ConcurrentHashMap<>();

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

    /** What a fighter has picked: a player on their rose, a foe for the blow it is winding up (right if none). */
    public static AttackDirection of(LivingEntity entity) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.DIRECTIONAL_COMBAT)) {
            return best(entity);                               // no rose: the way that suits the weapon best
        }
        return CHOSEN.getOrDefault(entity.getUUID(), RIGHT);
    }

    /** the direction this entity's weapon hits hardest from */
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

    /**
     * The side a blow arrives from, as the one it is aimed at sees it: facing each other, a swing from the striker's
     * right comes in on the defender's left (and the other way round); a blow from above and a thrust stay as they are.
     * That is the side to guard to parry it.
     */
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

    /** The weapon's damage kinds as this blow uses them. */
    public DamageProfile panel(DamageProfile weapon) {
        DamageProfile weighed = weigh(weapon);
        return weighed.total() > 0 ? weighed : weapon;
    }

    /**
     * How hard this blow lands with this weapon compared to its best direction (0.5..1): a messer stabs worse than it
     * cuts, an axe hardly stabs at all.
     */
    public double effectiveness(DamageProfile weapon) {
        double best = 0;
        for (AttackDirection direction : values()) {
            best = Math.max(best, direction.weigh(weapon).total());
        }
        return best <= 0 ? 1.0 : 0.5 + 0.5 * weigh(weapon).total() / best;
    }

    /** Where the blow falls, given the part the attacker looked at. */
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
