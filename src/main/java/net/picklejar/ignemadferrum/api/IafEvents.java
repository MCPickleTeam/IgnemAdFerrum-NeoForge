package net.picklejar.ignemadferrum.api;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * IAF's own events, on {@code NeoForge.EVENT_BUS}, for other mods and addons to hook into the fight, wounds, skills and
 * the anvil. this package (net.picklejar.ignemadferrum.api) is the public part: it stays stable between versions,
 * the rest may change. see docs/API.md.
 *
 * @since 0.4.0
 */
public final class IafEvents {
    private IafEvents() {
    }

    /**
     * a melee blow about to be worked out by IAF's damage model (body part, armour layers, blow kinds). cancel it to
     * leave the hit to vanilla, or change the damage it starts from.
     *
     * @since 0.4.0
     */
    public static final class CombatHit extends Event implements ICancellableEvent {
        private final LivingEntity attacker;
        private final LivingEntity target;
        private final ItemStack weapon;
        private final String bodyPart;
        private double damage;

        public CombatHit(LivingEntity attacker, LivingEntity target, ItemStack weapon, String bodyPart, double damage) {
            this.attacker = attacker;
            this.target = target;
            this.weapon = weapon;
            this.bodyPart = bodyPart;
            this.damage = damage;
        }

        public LivingEntity attacker() {
            return attacker;
        }

        public LivingEntity target() {
            return target;
        }

        public ItemStack weapon() {
            return weapon;
        }

        /** where it lands: crown, face, neck, chest, arm, thigh... (lower case) */
        public String bodyPart() {
            return bodyPart;
        }

        /** the damage the blow starts from, before armour */
        public double damage() {
            return damage;
        }

        public void setDamage(double damage) {
            this.damage = damage;
        }
    }

    /**
     * a blow caught on a guard or a shield (after IAF decided how): perfect = a parry that opens a master strike
     *
     * @since 0.4.0
     */
    public static final class Guarded extends Event {
        private final LivingEntity defender;
        private final LivingEntity attacker;
        private final boolean perfect;
        private final boolean shield;

        public Guarded(LivingEntity defender, LivingEntity attacker, boolean perfect, boolean shield) {
            this.defender = defender;
            this.attacker = attacker;
            this.perfect = perfect;
            this.shield = shield;
        }

        public LivingEntity defender() {
            return defender;
        }

        /** may be null (a blow from nothing living) */
        public LivingEntity attacker() {
            return attacker;
        }

        public boolean perfect() {
            return perfect;
        }

        public boolean shield() {
            return shield;
        }
    }

    /**
     * a player about to be wounded: kind = bruise, cut or broken; zone = head, torso, arms, legs, feet. cancel = no wound
     *
     * @since 0.4.0
     */
    public static final class Wounded extends Event implements ICancellableEvent {
        private final Player player;
        private final String kind;
        private final String zone;

        public Wounded(Player player, String kind, String zone) {
            this.player = player;
            this.kind = kind;
            this.zone = zone;
        }

        public Player player() {
            return player;
        }

        public String kind() {
            return kind;
        }

        public String zone() {
            return zone;
        }
    }

    /**
     * a player about to gain skill xp; change the amount or cancel it
     *
     * @since 0.4.0
     */
    public static final class SkillXp extends Event implements ICancellableEvent {
        private final Player player;
        private final String skill;
        private double amount;

        public SkillXp(Player player, String skill, double amount) {
            this.player = player;
            this.skill = skill;
            this.amount = amount;
        }

        public Player player() {
            return player;
        }

        /** the skill's name, lower case (smithing, long_blade, ...) */
        public String skill() {
            return skill;
        }

        public double amount() {
            return amount;
        }

        public void setAmount(double amount) {
            this.amount = amount;
        }
    }

    /**
     * a piece finished on the anvil: the result can be changed (its quality etc) before it's handed on
     *
     * @since 0.4.0
     */
    public static final class Forged extends Event {
        private final Player smith;
        private final ItemStack result;
        private final String form;

        public Forged(Player smith, ItemStack result, String form) {
            this.smith = smith;
            this.result = result;
            this.form = form;
        }

        public Player smith() {
            return smith;
        }

        /** the finished piece (mutable) */
        public ItemStack result() {
            return result;
        }

        /** what was forged: plate, rod, long_sword_blade, reforge... */
        public String form() {
            return form;
        }
    }
}
