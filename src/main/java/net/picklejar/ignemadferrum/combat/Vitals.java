package net.picklejar.ignemadferrum.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Nourishment and health, as in Kingdom Come, in place of the vanilla hunger bar and its quick healing.
 *
 * <p>Nourishment (0..{@link #MAX_NOURISHMENT}) falls slowly through the day and rises with every meal; above 100 the
 * player is overfed. Vanilla food still works as it is: the vanilla food level is held at {@link #HELD_FOOD_LEVEL}
 * (so food can always be eaten, but never heals on its own) and whatever a meal adds to it goes into nourishment.
 *
 * <p>Health no longer heals fast on a full stomach: it comes back slowly while the player is fed and has not been hurt
 * for a while, and well after a night's sleep. Hunger lowers the most stamina the player can have, and starving hurts.
 */
public final class Vitals {
    public static final double MAX_NOURISHMENT = 130.0;
    public static final double OVERFED = 100.0;
    public static final double HUNGRY = 50.0;
    public static final double FAMISHED = 25.0;
    public static final double STARVING = 10.0;
    private static final double START_NOURISHMENT = 75.0;
    /** From full to empty in two in-game days. */
    private static final double DECAY_PER_TICK = 100.0 / 48000.0;
    private static final double NOURISHMENT_PER_FOOD_POINT = 6.0;
    private static final int HELD_FOOD_LEVEL = 8;
    private static final int REGEN_INTERVAL_TICKS = 300;
    private static final int REGEN_AFTER_HURT_TICKS = 200;
    private static final int STARVE_INTERVAL_TICKS = 200;
    private static final double SLEEP_NOURISHMENT_COST = 25.0;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("vitals",
            () -> AttachmentType.builder(() -> new State()).serialize(State.CODEC).build());

    /** A player's nourishment (saved; a new life starts at 75) and when they were last hurt (not saved). */
    static final class State {
        static final MapCodec<State> CODEC = Codec.DOUBLE.fieldOf("nourishment").xmap(State::new, state -> state.nourishment);

        double nourishment;
        long lastHurt = Long.MIN_VALUE / 2;

        State() {
            this(START_NOURISHMENT);
        }

        State(double nourishment) {
            this.nourishment = nourishment;
        }
    }

    /** How fed someone is, shown by the hud and in the inventory. */
    public enum Hunger {
        OVERFED, FED, HUNGRY, FAMISHED, STARVING;

        public static Hunger of(double nourishment) {
            if (nourishment > Vitals.OVERFED) {
                return Hunger.OVERFED;
            }
            if (nourishment >= Vitals.HUNGRY) {
                return FED;
            }
            if (nourishment >= Vitals.FAMISHED) {
                return Hunger.HUNGRY;
            }
            return nourishment >= Vitals.STARVING ? Hunger.FAMISHED : Hunger.STARVING;
        }

        public String key() {
            return "hud.iaf.hunger." + name().toLowerCase(java.util.Locale.ROOT);
        }

        /** Stamina this state takes off the most a fighter can have. */
        double staminaPenalty() {
            return switch (this) {
                case OVERFED -> 15;
                case FED -> 0;
                case HUNGRY -> 10;
                case FAMISHED -> 25;
                case STARVING -> 40;
            };
        }
    }

    private Vitals() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(Vitals::onTick);
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getHealthDamage() > 0) {
                player.getData(STATE.get()).lastHurt = player.level().getGameTime();
            }
        });
        NeoForge.EVENT_BUS.addListener(Vitals::onWakeUp);
    }

    public static double nourishment(Player player) {
        return player.getData(STATE.get()).nourishment;
    }

    public static Hunger hunger(Player player) {
        return Hunger.of(nourishment(player));
    }

    /** Hard work makes one hungry: spent stamina costs a little nourishment. */
    static void work(Player player, double staminaSpent) {
        State state = player.getData(STATE.get());
        state.nourishment = Math.max(0, state.nourishment - staminaSpent * 0.01);
    }

    /**
     * The most stamina a player can have now: as in Kingdom Come it is held down by their wounds (no more than their
     * share of health), and by hunger or overeating.
     */
    public static double maxStamina(Player player) {
        double health = player.getHealth() / Math.max(1.0F, player.getMaxHealth());
        double max = Stamina.pool(player) * Math.min(1.0, 0.25 + health * 0.75) - hunger(player).staminaPenalty()
                - Wounds.staminaPenalty(player);
        return Math.max(20.0, max);
    }

    private static void onTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        State state = player.getData(STATE.get());
        // what a meal added to the vanilla food level is nourishment; the vanilla level stays where it is held
        FoodData food = player.getFoodData();
        int eaten = food.getFoodLevel() - HELD_FOOD_LEVEL;
        if (eaten > 0) {
            state.nourishment = Math.min(MAX_NOURISHMENT, state.nourishment + eaten * NOURISHMENT_PER_FOOD_POINT
                    + food.getSaturationLevel() * 1.5);
        }
        if (food.getFoodLevel() != HELD_FOOD_LEVEL || food.getSaturationLevel() != 0) {
            food.setFoodLevel(HELD_FOOD_LEVEL);
            food.setSaturation(0);
        }

        state.nourishment = Math.max(0, state.nourishment - DECAY_PER_TICK);
        long now = player.level().getGameTime();
        Hunger hunger = Hunger.of(state.nourishment);
        if (hunger == Hunger.STARVING) {
            if (now % STARVE_INTERVAL_TICKS == 0 && player.getHealth() > 2.0F) {
                player.hurtServer(player.level(), player.damageSources().starve(), 1.0F);
            }
        } else if (hunger != Hunger.FAMISHED && player.getHealth() < player.getMaxHealth()
                && now - state.lastHurt >= REGEN_AFTER_HURT_TICKS) {
            int interval = hunger == Hunger.HUNGRY ? REGEN_INTERVAL_TICKS * 2 : REGEN_INTERVAL_TICKS;
            if (now % interval == 0) {
                player.heal(1.0F);
            }
        }
    }

    /** A night's sleep heals, if there was something to eat before it. */
    private static void onWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.wakeImmediately()) {
            return;
        }
        State state = player.getData(STATE.get());
        Hunger hunger = Hunger.of(state.nourishment);
        if (hunger == Hunger.FED || hunger == Hunger.OVERFED) {
            player.setHealth(player.getMaxHealth());
        } else if (hunger == Hunger.HUNGRY) {
            player.heal(player.getMaxHealth() * 0.5F);
        }
        state.nourishment = Math.max(0, state.nourishment - SLEEP_NOURISHMENT_COST);
    }
}
