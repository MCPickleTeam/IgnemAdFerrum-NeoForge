package net.picklejar.ignemadferrum.combat;

import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.StaminaS2C;

/**
 * Stamina, as in Kingdom Come: swinging, sprinting, jumping, blocking and being hit spend it; it comes back after a
 * short rest. Low on it, a fighter hits weaker and slower, walks slower and their armour holds worse. Run dry, they
 * are winded until it is back to a third: no sprinting, hardly a jump, no new swing, a guard that breaks. Numbers follow Kingdom Come Combat (100 points, 1.2 back a tick after 40 ticks of rest).
 */
public final class Stamina {
    public static final double MAX = 100.0;
    private static final double REGEN_PER_TICK = 1.2;
    private static final int REGEN_DELAY_TICKS = 25;
    private static final double ATTACK_COST = 6.0;
    private static final double SPRINT_COST_PER_TICK = 0.25;
    private static final double JUMP_COST = 3.0;
    /** Armour holds this much worse at half stamina, and this much at none (between, linearly). */
    private static final double LOW_ARMOR_REDUCTION = 0.1;
    private static final double EXHAUSTED_ARMOR_REDUCTION = 0.35;
    /** Winded until stamina is back to this share. */
    private static final double RECOVERED_AT = 0.33;
    /** Below this share of stamina one walks slower, down to {@link #WINDED_SLOWDOWN} when winded. */
    private static final double TIRED_BELOW = 0.35;
    private static final double WINDED_SLOWDOWN = 0.35;
    private static final Identifier FATIGUE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "fatigue");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("stamina",
            () -> AttachmentType.builder(State::new).build());

    /** A player's stamina (not saved: everyone wakes rested). */
    static final class State {
        double current = MAX;
        long lastSpent = Long.MIN_VALUE;
        double lastSent = -1;
        double lastMax = -1;
        double lastNourishment = -1;
        boolean winded;
        boolean lastWinded;
        /** A foe that let its breath run low and holds off until it has most of it back. */
        boolean resting;
        double lastSlowdown = -1;
    }

    private Stamina() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        Vitals.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(Stamina::onTick);
        NeoForge.EVENT_BUS.addListener(Stamina::onMobTick);
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent event) -> {
            Player player = event.getEntity();
            if (Swing.isStriking() || event.getTarget() instanceof LivingEntity
                    && !(event.getTarget() instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
                return;                                        // a swing already paid when it started; a jab at a body does nothing
            }
            WeaponStats weapon = CombatData.weapon(player.getMainHandItem());
            spend(player, (ATTACK_COST + weapon.baseImpact() * 0.15) * AttackDirection.of(player).staminaCost
                    * (1 + armourCostIncrease(player))
                    * net.picklejar.ignemadferrum.skills.Skills.swingCost(player, weapon.style()));
        });
        // every wound knocks the wind out: stamina goes with the health lost
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) -> {
            if (tires(event.getEntity()) && event.getHealthDamage() > 0) {
                spend(event.getEntity(), Math.min(20.0, 2.0 + event.getHealthDamage() * 2.0)
                        * (net.picklejar.ignemadferrum.skills.Skills.has(event.getEntity(), net.picklejar.ignemadferrum.skills.Perk.Kind.COMPOSURE) ? 0.5 : 1.0));
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                AttackDirection.forget(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((LivingEvent.LivingJumpEvent event) -> {
            if (event.getEntity() instanceof Player player) {
                spend(player, JUMP_COST * (net.picklejar.ignemadferrum.skills.Skills.has(player, net.picklejar.ignemadferrum.skills.Perk.Kind.ACROBAT) ? 0.5 : 1.0));
            }
        });
    }

    /** The current stamina of a fighter (players, and the foes that fight by these rules; others are always rested). */
    public static double current(LivingEntity entity) {
        if (entity instanceof Player player) {
            return player.getData(STATE.get()).current;
        }
        return entity.hasData(STATE.get()) ? entity.getData(STATE.get()).current : MAX;
    }

    /** Whether a creature fights by these rules and so tires: players, humanoid foes and beasts. */
    public static boolean tires(LivingEntity entity) {
        return entity instanceof Player
                || entity instanceof net.minecraft.world.entity.Mob
                && (entity.getType().builtInRegistryHolder().is(CombatDamage.HUMANOID)
                        || entity.getType().builtInRegistryHolder().is(BeastLunge.BEAST));
    }

    /** What a rested body holds: a player's grows with vitality. */
    public static double pool(LivingEntity entity) {
        return net.picklejar.ignemadferrum.skills.Skills.staminaPool(entity);
    }

    public static double ratio(LivingEntity entity) {
        return Math.min(1.0, current(entity) / pool(entity));
    }

    /** The most stamina this fighter can have now (wounds and hunger hold it down). */
    public static double max(LivingEntity entity) {
        return entity instanceof Player player ? Vitals.maxStamina(player) : MAX;
    }

    /** Spends stamina (it may run out, never below zero); true if there was enough. */
    public static boolean spend(LivingEntity entity, double amount) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.STAMINA)) {
            return true;                                       // stamina turned off on this server
        }
        if (!tires(entity) || entity instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return true;
        }
        if (!(entity instanceof Player player)) {
            // a foe: the same pool, no hunger behind it
            State state = entity.getData(STATE.get());
            boolean enough = state.current >= amount;
            state.current = Math.max(0, state.current - amount);
            if (state.current <= 0) {
                state.winded = true;
            }
            state.lastSpent = entity.level().getGameTime();
            return enough;
        }
        State state = player.getData(STATE.get());
        boolean enough = state.current >= amount;
        state.current = Math.max(0, state.current - amount);
        if (state.current <= 0) {
            state.winded = true;
        }
        Vitals.work(player, amount);
        net.picklejar.ignemadferrum.skills.Skills.spent(player, amount);
        state.lastSpent = player.level().getGameTime();
        return enough;
    }

    /** How much worse armour holds at this fighter's stamina (0 rested .. 0.35 exhausted). */
    public static double armourReduction(LivingEntity entity) {
        double ratio = ratio(entity);
        if (ratio >= 0.5) {
            return LOW_ARMOR_REDUCTION * (1 - ratio) / 0.5;
        }
        return LOW_ARMOR_REDUCTION + (EXHAUSTED_ARMOR_REDUCTION - LOW_ARMOR_REDUCTION) * (0.5 - ratio) / 0.5;
    }

    /** How hard a tired fighter still hits (1 rested .. 0.5 run dry). */
    public static double attackMultiplier(LivingEntity entity) {
        return 0.5 + 0.5 * Math.min(1, ratio(entity) / 0.6);
    }

    /**
     * Whether a foe holds off to catch its breath: from when it falls under a fifth until it is back over three
     * fifths (or while winded), so it fights in bouts instead of swinging itself dry.
     */
    /**
     * An unskilled fighter (a bandit: a peasant who took up a rusty blade): every move costs it more, it gets its breath
     * back slower, and it does not husband it - it swings until it is winded. Trained foes (and, later, bandit leaders
     * and soldiers) fight in bouts and keep some back.
     */
    public static boolean novice(LivingEntity entity) {
        return entity instanceof net.picklejar.ignemadferrum.entity.Bandit;
    }

    /** How much more a fighter spends on each move for want of skill. */
    public static double clumsiness(LivingEntity entity) {
        return novice(entity) ? 1.6 : 1.0;
    }

    public static boolean catchingBreath(LivingEntity entity) {
        if (!entity.hasData(STATE.get())) {
            return false;
        }
        if (novice(entity)) {
            return entity.getData(STATE.get()).winded;        // no sense to stop before it is spent
        }
        State state = entity.getData(STATE.get());
        double ratio = state.current / MAX;
        if (ratio < 0.2) {
            state.resting = true;
        } else if (ratio >= 0.6) {
            state.resting = false;
        }
        return state.resting || state.winded;
    }

    /** Out of breath: stamina ran dry and is not yet back to a third. */
    public static boolean winded(LivingEntity entity) {
        return (entity instanceof Player || entity.hasData(STATE.get())) && entity.getData(STATE.get()).winded;
    }

    /** How much slower a swing is for a tired fighter (1 rested .. 1.6 run dry). */
    public static double swingSlowdown(double ratio) {
        return 1 + 0.6 * Math.max(0, 1 - ratio / 0.6);
    }

    /** The extra stamina every action costs in what is worn. */
    public static double armourCostIncrease(LivingEntity entity) {
        double increase = 0;
        for (ArmorStats layer : CombatDamage.wornLayers(entity)) {
            increase += layer.staminaCostIncrease();
        }
        return increase;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        State state = player.getData(STATE.get());
        long now = player.level().getGameTime();
        double max = max(player);
        if (state.winded && state.current >= max * (net.picklejar.ignemadferrum.skills.Skills.has(player, net.picklejar.ignemadferrum.skills.Perk.Kind.IRON_LUNGS) ? 0.25 : RECOVERED_AT)) {
            state.winded = false;
        }
        if (player.isSprinting() && !player.isCreative()) {
            spend(player, SPRINT_COST_PER_TICK * (net.picklejar.ignemadferrum.skills.Skills.has(player, net.picklejar.ignemadferrum.skills.Perk.Kind.MARATHON) ? 0.75 : 1.0));
            if (state.winded) {
                player.setSprinting(false);
            }
        } else if (!player.isBlocking() && now - state.lastSpent >= REGEN_DELAY_TICKS && state.current < max) {
            double regen = (Vitals.hunger(player) == Vitals.Hunger.OVERFED ? REGEN_PER_TICK * 0.5 : REGEN_PER_TICK)
                    * (1 + 0.15 * net.picklejar.ignemadferrum.skills.Skills.perks(player, net.picklejar.ignemadferrum.skills.Perk.Kind.SECOND_WIND));
            state.current = Math.min(max, state.current + regen);
        }
        state.current = Math.min(state.current, max);
        applyFatigue(player, state);
        double nourishment = Vitals.nourishment(player);
        if (state.winded != state.lastWinded || Math.abs(state.current - state.lastSent) >= 0.5 || Math.abs(max - state.lastMax) >= 0.5
                || Math.abs(nourishment - state.lastNourishment) >= 0.5 || (state.current == max && state.lastSent != max)) {
            state.lastSent = state.current;
            state.lastMax = max;
            state.lastNourishment = nourishment;
            state.lastWinded = state.winded;
            PacketDistributor.sendToPlayer(player, new StaminaS2C((float) state.current, (float) max, (float) nourishment,
                    state.winded));
        }
    }

    /**
     * A foe's breath: it comes back after a pause, as a player's does; a tired foe walks slower, and the players who
     * see it are told how winded it is (the bar under its health when locked on it).
     */
    private static void onMobTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.Mob mob) || mob.level().isClientSide()
                || !mob.hasData(STATE.get())) {
            return;
        }
        State state = mob.getData(STATE.get());
        long now = mob.level().getGameTime();
        if (state.winded && state.current >= MAX * RECOVERED_AT) {
            state.winded = false;
        }
        if (now - state.lastSpent >= (novice(mob) ? REGEN_DELAY_TICKS * 2 : REGEN_DELAY_TICKS) && state.current < MAX) {
            state.current = Math.min(MAX, state.current + REGEN_PER_TICK * (novice(mob) ? 0.63 : 0.9));
        }
        double ratio = state.current / MAX;
        double slowdown = state.winded ? WINDED_SLOWDOWN : ratio < TIRED_BELOW ? WINDED_SLOWDOWN * 0.6 * (1 - ratio / TIRED_BELOW) : 0;
        slowdown = Math.round(slowdown * 100) / 100.0;
        if (slowdown != state.lastSlowdown) {
            state.lastSlowdown = slowdown;
            setModifier(mob.getAttribute(Attributes.MOVEMENT_SPEED), -slowdown);
        }
        if (now % 5 == 0 && (Math.abs(state.current - state.lastSent) >= 3 || state.winded != state.lastWinded
                || state.current == MAX && state.lastSent != MAX)) {
            state.lastSent = state.current;
            state.lastWinded = state.winded;
            PacketDistributor.sendToPlayersTrackingEntity(mob,
                    new net.picklejar.ignemadferrum.network.FoeStaminaS2C(mob.getId(), (float) ratio, state.winded));
        }
    }

    /** A tired body walks slower; a winded one hardly jumps. */
    private static void applyFatigue(ServerPlayer player, State state) {
        double ratio = Math.min(1.0, state.current / pool(player));
        double slowdown = player.isCreative() ? 0 : state.winded ? WINDED_SLOWDOWN
                : ratio < TIRED_BELOW ? WINDED_SLOWDOWN * 0.6 * (1 - ratio / TIRED_BELOW) : 0;
        slowdown = Math.round(slowdown * 100) / 100.0;
        if (slowdown == state.lastSlowdown) {
            return;
        }
        state.lastSlowdown = slowdown;
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), -slowdown);
        setModifier(player.getAttribute(Attributes.JUMP_STRENGTH), state.winded && !player.isCreative() ? -0.45 : 0);
    }

    private static void setModifier(AttributeInstance attribute, double amount) {
        if (attribute == null) {
            return;
        }
        attribute.removeModifier(FATIGUE);
        if (amount != 0) {
            attribute.addTransientModifier(new AttributeModifier(FATIGUE, amount,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
