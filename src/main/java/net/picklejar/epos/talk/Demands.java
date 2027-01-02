package net.picklejar.epos.talk;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.entity.Losses;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.handler.ServerState;
import org.jspecify.annotations.Nullable;

public final class Demands {
    public enum Step { WAITS, ASKS, WARNS, STRIKES }

    enum End {
        SETTLED, LEFT, SILENT, BROKEN;

        boolean ignores() {
            return this == LEFT || this == SILENT;
        }
    }

    record Demand(int ignored, long restsUntil) {
        static final Demand NEW = new Demand(0, 0);

        Demand after(End end, boolean owes, long now, int rests) {
            return new Demand(!owes ? 0 : end.ignores() ? ignored + 1 : ignored, now + rests);
        }

        Demand settled() {
            return new Demand(0, restsUntil);
        }

        Step step(boolean troubled, boolean armed, long now, int forgives) {
            return troubled || now < restsUntil ? Step.WAITS : ignored >= forgives ? Step.STRIKES : armed ? Step.WARNS : Step.ASKS;
        }
    }

    private static final Map<String, Demand> DEMANDS = ServerState.perServer(new HashMap<>());

    private Demands() {
    }

    private static String key(String village, ServerPlayer player) {
        return village + "|" + player.getUUID();
    }

    private static boolean owes(Person guard, ServerPlayer player) {
        return Villages.of(player.level()).fine(guard.village(), player) > 0 || Losses.of(player.level()).wants(guard, player);
    }

    public static Step step(Person guard, ServerPlayer player) {
        if (guard.village() == null || resting(guard, player) || Talks.talks(player) || !owes(guard, player)) {
            return Step.WAITS;
        }
        return DEMANDS.getOrDefault(key(guard.village(), player), Demand.NEW)
                .step(Talks.hunted(player), CombatMode.in(player), player.level().getGameTime(), Talks.patience(guard).forgives());
    }

    public static boolean resting(Person guard, ServerPlayer player) {
        return guard.village() != null && player.level().getGameTime() < DEMANDS.getOrDefault(key(guard.village(), player), Demand.NEW).restsUntil;
    }

    public static void warned(Person guard, ServerPlayer player) {
        ended(guard, player, End.LEFT);
    }

    static void ended(Person guard, ServerPlayer player, End end) {
        if (guard.village() != null) {
            DEMANDS.put(key(guard.village(), player), DEMANDS.getOrDefault(key(guard.village(), player), Demand.NEW)
                    .after(end, owes(guard, player), player.level().getGameTime(), Talks.patience(guard).rests()));
        }
    }

    public static void settled(String village, ServerPlayer player) {
        DEMANDS.computeIfPresent(key(village, player), (key, demand) -> demand.settled());
    }

    public static void defied(@Nullable String village, ServerPlayer player) {
        if (village != null) {
            DEMANDS.remove(key(village, player));
        }
    }
}
