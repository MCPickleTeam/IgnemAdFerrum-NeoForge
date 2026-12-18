package net.picklejar.ignemadferrum.combat;

import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Person;
import net.picklejar.ignemadferrum.network.FoeStaminaS2C;
import net.picklejar.ignemadferrum.network.StaminaS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Perk;
import net.picklejar.ignemadferrum.skills.Skills;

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
    // armour worse at half stamina and at none (linear between)
    private static final double LOW_ARMOR_REDUCTION = 0.1;
    private static final double EXHAUSTED_ARMOR_REDUCTION = 0.35;
    // winded until back to this
    private static final double RECOVERED_AT = 0.33;
    // under this you walk slower, down to WINDED_SLOWDOWN winded
    private static final double TIRED_BELOW = 0.35;
    private static final double WINDED_SLOWDOWN = 0.35;
    private static final Identifier FATIGUE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "fatigue");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("stamina",
            () -> AttachmentType.builder(State::new).build());

    // not saved, everyone wakes rested
    static final class State {
        double current = MAX;
        long lastSpent = Long.MIN_VALUE;
        double lastSent = -1;
        double lastMax = -1;
        double lastNourishment = -1;
        boolean winded;
        boolean lastWinded;
        // foe let its breath run low, holds off until most is back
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
                    && !(event.getTarget() instanceof ArmorStand)) {
                return;  // swing paid at start, jabbing a body does nothing
            }
            WeaponStats weapon = CombatData.weapon(player.getMainHandItem());
            spend(player, (ATTACK_COST + weapon.baseImpact() * 0.15) * AttackDirection.of(player).staminaCost
                    * (1 + armourCostIncrease(player))
                    * Skills.swingCost(player, weapon.style()));
        });
        // wounds knock the wind out
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post event) -> {
            if (tires(event.getEntity()) && event.getHealthDamage() > 0) {
                spend(event.getEntity(), Math.min(20.0, 2.0 + event.getHealthDamage() * 2.0)
                        * (Skills.has(event.getEntity(), Perk.Kind.COMPOSURE) ? 0.5 : 1.0));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                AttackDirection.forget(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((LivingEvent.LivingJumpEvent event) -> {
            if (event.getEntity() instanceof Player player) {
                spend(player, JUMP_COST * (Skills.has(player, Perk.Kind.ACROBAT) ? 0.5 : 1.0));
            }
        });
    }

    // players and foes that play by these rules, others always rested
    public static double current(LivingEntity entity) {
        if (entity instanceof Player player) {
            return player.getData(STATE.get()).current;
        }
        return entity.hasData(STATE.get()) ? entity.getData(STATE.get()).current : MAX;
    }

    // tires: players, humanoid foes, beasts
    public static boolean tires(LivingEntity entity) {
        return entity instanceof Player
                || entity instanceof Mob
                && (entity.typeHolder().is(CombatDamage.HUMANOID)
                        || entity.typeHolder().is(BeastLunge.BEAST));
    }

    // player grows with vitality
    public static double pool(LivingEntity entity) {
        return Skills.staminaPool(entity);
    }

    public static double ratio(LivingEntity entity) {
        return Math.min(1.0, current(entity) / pool(entity));
    }

    // max now (wounds and hunger lower it)
    public static double max(LivingEntity entity) {
        return entity instanceof Player player ? Vitals.maxStamina(player) : MAX;
    }

    // spend, never below 0. true if enough
    public static boolean spend(LivingEntity entity, double amount) {
        if (!Features.on(Features.Feature.STAMINA)) {
            return true;  // stamina off on this server
        }
        if (!tires(entity) || entity instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return true;
        }
        if (!(entity instanceof Player player)) {
            // foe, no hunger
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
        if (state.current <= 0 && !state.winded) {
            state.winded = true;
            Guide.did(player, "winded");
        }
        Vitals.work(player, amount);
        Skills.spent(player, amount);
        state.lastSpent = player.level().getGameTime();
        return enough;
    }

    // 0 rested .. 0.35 dead tired
    public static double armourReduction(LivingEntity entity) {
        double ratio = ratio(entity);
        if (ratio >= 0.5) {
            return LOW_ARMOR_REDUCTION * (1 - ratio) / 0.5;
        }
        return LOW_ARMOR_REDUCTION + (EXHAUSTED_ARMOR_REDUCTION - LOW_ARMOR_REDUCTION) * (0.5 - ratio) / 0.5;
    }

    // 1 rested .. 0.5 empty
    public static double attackMultiplier(LivingEntity entity) {
        return 0.5 + 0.5 * Math.min(1, ratio(entity) / 0.6);
    }

    // foe takes a breather: from under 1/5 until back over 3/5 (or winded), so it fights in bouts
    // unskilled (bandit = peasant with a rusty blade) pays more, recovers slower and doesn't save any, swings until winded.
    // trained ones (and later leaders, soldiers) fight in bouts
    public static boolean novice(LivingEntity entity) {
        return entity instanceof Person person && person.novice();
    }

    // extra cost from no skill
    public static double clumsiness(LivingEntity entity) {
        return novice(entity) ? 1.6 : 1.0;
    }

    public static boolean catchingBreath(LivingEntity entity) {
        if (!entity.hasData(STATE.get())) {
            return false;
        }
        if (novice(entity)) {
            return entity.getData(STATE.get()).winded;  // no point stopping before its spent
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

    // winded = ran dry, not back to a third yet
    public static boolean winded(LivingEntity entity) {
        return (entity instanceof Player || entity.hasData(STATE.get())) && entity.getData(STATE.get()).winded;
    }

    // 1 rested .. 1.6 empty
    public static double swingSlowdown(double ratio) {
        return 1 + 0.6 * Math.max(0, 1 - ratio / 0.6);
    }

    // extra cost from what's worn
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
        if (state.winded && state.current >= max * (Skills.has(player, Perk.Kind.IRON_LUNGS) ? 0.25 : RECOVERED_AT)) {
            state.winded = false;
        }
        if (player.isSprinting() && !player.isCreative()) {
            spend(player, SPRINT_COST_PER_TICK * (Skills.has(player, Perk.Kind.MARATHON) ? 0.75 : 1.0));
            if (state.winded) {
                player.setSprinting(false);
            }
        } else if (!player.isBlocking() && now - state.lastSpent >= REGEN_DELAY_TICKS && state.current < max) {
            double regen = (Vitals.hunger(player) == Vitals.Hunger.OVERFED ? REGEN_PER_TICK * 0.5 : REGEN_PER_TICK)
                    * (1 + 0.15 * Skills.perks(player, Perk.Kind.SECOND_WIND));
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

    // foe breath comes back after a pause too, tired foe walks slower, players locked on see a bar under its hp
    private static void onMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()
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
                    new FoeStaminaS2C(mob.getId(), (float) ratio, state.winded));
        }
    }

    // tired walks slower, winded barely jumps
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
