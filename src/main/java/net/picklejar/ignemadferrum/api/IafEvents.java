package net.picklejar.ignemadferrum.api;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

public final class IafEvents {
    private IafEvents() {
    }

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

        public String bodyPart() {
            return bodyPart;
        }

        public double damage() {
            return damage;
        }

        public void setDamage(double damage) {
            this.damage = damage;
        }
    }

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

    public static final class KnowledgeGranted extends Event {
        private final Player player;
        private final String id;
        private final String source;

        public KnowledgeGranted(Player player, String id, String source) {
            this.player = player;
            this.id = id;
            this.source = source;
        }

        public Player player() {
            return player;
        }

        public String id() {
            return id;
        }

        public String source() {
            return source;
        }
    }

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

        public ItemStack result() {
            return result;
        }

        public String form() {
            return form;
        }
    }
}
