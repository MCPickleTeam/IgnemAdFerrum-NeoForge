package net.picklejar.epos.talk;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.equipment.Looks;
import net.picklejar.epos.faction.FactionLore;
import net.picklejar.epos.faction.Reputation;
import net.picklejar.epos.faction.ReputationRank;
import net.picklejar.epos.guide.Guide;
import org.jspecify.annotations.Nullable;

public final class Voice extends Goal {
    public static final int PRIORITY = 9;
    private static final int THINKS_EVERY = 10;
    private static final int BREATH = 100;
    private static final int GREETS_AGAIN = 6000;
    private static final int CHATS_ONCE_IN = 300;
    private static final int ANSWERS_IN = 50;
    private static final int FRESH_WOUND = 20;
    private static final double NEAR = 5;
    private static final float REMARKS = 0.6F;
    private static final String REPLY = "reply";

    private final Person person;
    private final boolean sociable;
    private final Map<UUID, Integer> greeted = new HashMap<>();
    private LivingEntity foe;
    private int quietUntil;
    private int answersAt = -1;
    private String answer = REPLY;

    public Voice(Person person, boolean sociable) {
        this.person = person;
        this.sociable = sociable;
        setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = person.getTarget();
        boolean roused = target != null && target != foe;
        foe = target;
        if (roused) {
            if (target instanceof Player player) {
                FactionLore.met(player, person);
            }
            answersAt = -1;
            if (!person.brawling() || person.tickCount >= quietUntil) {
                bark(person.brawling() ? "brawl" : "fight");
            }
            return false;
        }
        if (person.tickCount < quietUntil && answersAt < 0) {
            return false;
        }
        if (target == null && person.getLastHurtByMob() != null && person.tickCount - person.getLastHurtByMobTimestamp() < FRESH_WOUND) {
            bark(person.afraid() ? "help" : "hurt");
        } else if (sociable && target == null && !person.asleep() && Talks.with(person) == null) {
            if (answersAt >= 0 && person.tickCount >= answersAt) {
                if (!bark(answer)) {
                    bark(REPLY);
                }
            } else if (answersAt < 0 && person.getRandom().nextInt(reducedTickDelay(THINKS_EVERY)) == 0 && !greet()) {
                chat();
            }
        }
        return false;
    }

    private boolean greet() {
        Player player = person.level().getNearestPlayer(person, NEAR);
        if (player == null || player.isSpectator() || person.tickCount < greeted.getOrDefault(player.getUUID(), 0) || !person.hasLineOfSight(player)) {
            return false;
        }
        Component words = greeting(player);
        met(player);
        if (words == null) {
            return false;
        }
        person.getLookControl().setLookAt(player);
        if (!remark(player)) {
            say(words);
        }
        return true;
    }

    private boolean remark(Player player) {
        int looks = Looks.of(player);
        if (person.outlaw() || Math.abs(looks) < Looks.STRIKING || person.getRandom().nextFloat() >= REMARKS || !bark(looks < 0 ? "shabby" : "splendid")) {
            return false;
        }
        if (looks < 0) {
            Guide.did(player, "judged");
        }
        return true;
    }

    @Nullable Component greeting(Player player) {
        List<Component> ranked = Reputation.rank(player, person.faction()).map(ReputationRank::greetings).orElse(List.of());
        List<Dialogue.Line> own = Dialogue.of(person.registryAccess(), person.dialogue()).barks().getOrDefault("greet", List.of()).stream()
                .filter(line -> Talks.suits(player, person, line)).toList();
        if (ranked.isEmpty()) {
            return null;
        }
        return own.isEmpty() ? ranked.get(person.getRandom().nextInt(ranked.size())) : Hearsay.NOTHING.words(Talks.pick(own, person));
    }

    void met(Player player) {
        person.meet(player);
        FactionLore.met(player, person);
        greeted.put(player.getUUID(), person.tickCount + GREETS_AGAIN);
    }

    private void chat() {
        if (person.getRandom().nextInt(CHATS_ONCE_IN) != 0) {
            return;
        }
        person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(NEAR), other -> other != person && other.isAlive()
                && !person.relation(other).hostile() && person.hasLineOfSight(other)).stream().map(Person::voice)
                .filter(other -> other != null && other.listens()).findFirst().ifPresent(other -> {
                    Dialogue.Line line = speak("chat");
                    if (line != null) {
                        person.getLookControl().setLookAt(other.person);
                        other.person.getLookControl().setLookAt(person);
                        other.answersAt = other.person.tickCount + ANSWERS_IN;
                        other.answer = line.reply().orElse(REPLY);
                    }
                });
    }

    private boolean listens() {
        return sociable && answersAt < 0 && person.tickCount >= quietUntil && person.getTarget() == null && !person.asleep()
                && Talks.with(person) == null;
    }

    public boolean bark(String occasion) {
        return speak(occasion) != null;
    }

    private Dialogue.@Nullable Line speak(String occasion) {
        List<Dialogue.Line> lines = Dialogue.of(person.registryAccess(), person.dialogue()).barks().getOrDefault(occasion, List.of()).stream()
                .filter(line -> Talks.fits(person, line)).toList();
        if (lines.isEmpty()) {
            answersAt = -1;
            return null;
        }
        Dialogue.Line line = Talks.pick(lines, person);
        say(Hearsay.NOTHING.words(line));
        return line;
    }

    private void say(Component words) {
        answersAt = -1;
        quietUntil = person.tickCount + BREATH;
        Speech.say(person, words);
    }
}
