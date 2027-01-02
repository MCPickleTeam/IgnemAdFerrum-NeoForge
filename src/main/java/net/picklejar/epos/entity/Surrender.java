package net.picklejar.epos.entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.network.GatherS2C;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.talk.Demands;
import net.picklejar.epos.talk.Dialogue;
import net.picklejar.epos.talk.Talks;
import net.picklejar.epos.trade.Shop;

public final class Surrender {
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(Epos.MODID, "surrender");
    private static final double SEEN_WITHIN = 24;
    private static final double BAND = 20;
    private static final int THINKS = 25;
    private static final int SPARES = 2400;
    private static final int REFUSES = 1200;
    private static final int COMES = 200;
    private static final double REACH = 3;
    private static final float WEAPON_DRAWN = 0.6F;
    private static final float ATTITUDE = 0.005F;
    private static final float ROBBERS_IDLE = 0.05F;
    private static final float ROBBERS_WARY = 0.35F;
    private static final float ROBBERS_LOSING = 0.7F;
    private static final float ROBBERS_TAKE = 0.6F;

    private enum Stage { THINKS, COMES, SPARES, REFUSES }

    private static final class Word {
        private final UUID player;
        private Stage stage = Stage.THINKS;
        private long until;
        private int ransom;

        private Word(UUID player, long until) {
            this.player = player;
            this.until = until;
        }
    }

    private static final class Kneeling {
        private boolean still;
    }

    private static final Map<UUID, Kneeling> KNEELING = ServerState.perServer(new HashMap<>());
    private static final Map<Person, Word> WORDS = ServerState.perServer(new HashMap<>());

    private Surrender() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                tick(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> KNEELING.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) -> {
            if (event.getSource().getEntity() instanceof ServerPlayer player) {
                rise(player);
                if (event.getEntity() instanceof Person person) {
                    WORDS.remove(person);
                }
            }
        });
    }

    public static boolean kneels(ServerPlayer player) {
        return KNEELING.containsKey(player.getUUID());
    }

    public static void toggle(ServerPlayer player) {
        if (kneels(player)) {
            rise(player);
        } else if (player.isAlive() && !player.isSpectator() && !player.isPassenger() && player.onGround() && !Downed.is(player) && !Captivity.bound(player)) {
            CombatMode.set(player, false);
            player.stopUsingItem();
            KNEELING.put(player.getUUID(), new Kneeling());
            Downed.root(player, HELD, true);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new GatherS2C(player.getId(), GatherS2C.YIELD));
        }
    }

    private static void rise(ServerPlayer player) {
        if (KNEELING.remove(player.getUUID()) != null) {
            Downed.root(player, HELD, false);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new GatherS2C(player.getId(), GatherS2C.UPRIGHT));
        }
    }

    static boolean spares(Person person, LivingEntity other) {
        Word word = WORDS.get(person);
        return word != null && word.stage != Stage.REFUSES && word.player.equals(other.getUUID()) && person.level().getGameTime() < word.until;
    }

    public static int ransom(Person person, ServerPlayer player) {
        Word word = WORDS.get(person);
        return word != null && word.player.equals(player.getUUID()) ? word.ransom : 0;
    }

    public static void paid(Person person) {
        Word word = WORDS.get(person);
        if (word != null) {
            word.ransom = 0;
        }
    }

    public static void broken(Person person, ServerPlayer player) {
        for (Person one : band(person)) {
            refuse(one, player);
        }
    }

    public static void defied(Person guard, ServerPlayer player) {
        rise(player);
        Demands.defied(guard.village(), player);
        WORDS.entrySet().removeIf(one -> one.getValue().player.equals(player.getUUID()) && guard.village() != null && guard.village().equals(one.getKey().village()));
        refuse(guard, player);
    }

    private static void tick(ServerPlayer player) {
        Kneeling kneeling = KNEELING.get(player.getUUID());
        if (kneeling != null) {
            boolean moves = moves(player.getLastClientInput());
            kneeling.still |= !moves;
            if (moves && kneeling.still || !player.isAlive() || player.isPassenger() || Downed.is(player) || CombatMode.in(player)) {
                rise(player);
            } else {
                asks(player);
            }
        }
        long now = player.level().getGameTime();
        for (Iterator<Map.Entry<Person, Word>> all = WORDS.entrySet().iterator(); all.hasNext();) {
            Map.Entry<Person, Word> one = all.next();
            if (!one.getKey().isAlive() || one.getKey().isRemoved() || one.getValue().until + THINKS < now) {
                all.remove();
            }
        }
        for (Map.Entry<Person, Word> one : List.copyOf(WORDS.entrySet())) {
            if (one.getValue().player.equals(player.getUUID()) && WORDS.get(one.getKey()) == one.getValue()) {
                lives(one.getKey(), one.getValue(), player, now);
            }
        }
    }

    private static boolean moves(Input input) {
        return input.forward() || input.backward() || input.left() || input.right() || input.jump();
    }

    private static void asks(ServerPlayer player) {
        long now = player.level().getGameTime();
        for (Person person : player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(SEEN_WITHIN), one -> one.getTarget() == player)) {
            Word word = WORDS.get(person);
            if (word == null || !word.player.equals(player.getUUID())) {
                WORDS.put(person, new Word(player.getUUID(), now + THINKS + person.getRandom().nextInt(THINKS)));
                person.setTarget(null);
                person.getNavigation().stop();
            }
        }
    }

    private static void lives(Person person, Word word, ServerPlayer player, long now) {
        if (word.stage == Stage.THINKS) {
            person.getNavigation().stop();
            person.getLookControl().setLookAt(player, 30.0F, 30.0F);
            if (now + 1 >= word.until) {
                decide(person, word, player, now);
            }
        } else if (word.stage == Stage.COMES) {
            person.getLookControl().setLookAt(player, 30.0F, 30.0F);
            if (Talks.with(person) == player) {
                person.getNavigation().stop();
                word.until = now + COMES;
            } else if (Talks.hunted(player)) {
                person.getNavigation().stop();
                word.until = now + COMES;
            } else if (now + 1 >= word.until) {
                if (word.ransom > 0) {
                    broken(person, player);
                }
            } else if (person.distanceTo(player) > REACH) {
                if (now % 5 == 0) {
                    person.getNavigation().moveTo(player, 1);
                }
            } else {
                person.getNavigation().stop();
                if (!person.outlaw() && Demands.resting(person, player)) {
                    word.stage = Stage.SPARES;
                } else if (Talks.confront(player, person, person.outlaw() ? Dialogue.EXTORT : Dialogue.OFFENCE)) {
                    word.stage = person.outlaw() ? Stage.COMES : Stage.SPARES;
                }
            }
        }
    }

    private static void decide(Person person, Word word, ServerPlayer player, long now) {
        if (person.outlaw()) {
            robbers(person, player, now);
        } else if (Talks.lawful(person)) {
            person.calmDown();
            boolean fined = Villages.of(player.level()).fine(person.village(), player) > 0;
            word.stage = fined ? Stage.COMES : Stage.SPARES;
            word.until = now + COMES;
            person.voice().bark("yielded");
        } else if (person.getRandom().nextFloat() < mercy(person.character().mercy(), person.attitude(player), person.attackedWithWeapon())) {
            person.calmDown();
            word.stage = Stage.SPARES;
            word.until = now + SPARES;
            person.voice().bark("spare");
        } else {
            refuse(person, player);
            person.voice().bark("no_mercy");
        }
    }

    private static void robbers(Person person, ServerPlayer player, long now) {
        int money = Shop.money(player, person);
        List<Person> band = band(person);
        if (person.getRandom().nextFloat() < robbery(Lure.odds(person, player), ModConfigs.getGameplay().getBlindlingCourage(), money)) {
            for (Person one : band) {
                one.calmDown();
                Word word = new Word(player.getUUID(), now + SPARES);
                word.stage = Stage.SPARES;
                WORDS.put(one, word);
            }
            Word word = WORDS.get(person);
            word.stage = Stage.COMES;
            word.until = now + COMES;
            word.ransom = Math.max(1, Math.round(money * ROBBERS_TAKE));
            person.voice().bark("spare");
        } else {
            band.forEach(one -> refuse(one, player));
            person.voice().bark("no_mercy");
        }
    }

    private static void refuse(Person person, ServerPlayer player) {
        Word word = new Word(player.getUUID(), player.level().getGameTime() + REFUSES);
        word.stage = Stage.REFUSES;
        WORDS.put(person, word);
        person.setTarget(player);
    }

    private static List<Person> band(Person person) {
        return person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(BAND), one -> one == person || one.isAlive() && one.outlaw() && person.outlaw());
    }

    static float mercy(float mercy, float attitude, boolean weapon) {
        return Math.clamp((mercy + attitude * ATTITUDE) * (weapon ? WEAPON_DRAWN : 1), 0.02F, 0.98F);
    }

    static float robbery(double odds, double courage, int money) {
        return money <= 0 ? 0 : odds >= courage ? ROBBERS_IDLE : odds < courage / 2 ? ROBBERS_LOSING : ROBBERS_WARY;
    }
}
