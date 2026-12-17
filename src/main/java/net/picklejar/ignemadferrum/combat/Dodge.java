package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.equipment.Soiling;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Dodging, as in Kingdom Come: in a fight (locked on a foe) the dodge key throws the body aside or back (the client
 * moves it); for a moment blows in close combat miss. It costs stamina and cannot be done winded.
 */
public final class Dodge {
    public static final double COST = 15.0;
    private static final int EVADE_TICKS = 8;
    private static final int COOLDOWN_TICKS = 14;
    private static final Map<UUID, Long> EVADING_UNTIL = ServerState.perServer(new HashMap<>());
    private static final Map<UUID, Long> LAST = ServerState.perServer(new HashMap<>());

    private Dodge() {
    }

    // a player dodges (told by their client, which has already moved them)
    public static void dodge(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (player.isSpectator() || Stamina.winded(player) || Wounds.legBroken(player)
                || now - LAST.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) < COOLDOWN_TICKS) {
            return;
        }
        LAST.put(player.getUUID(), now);
        Stamina.spend(player, COST * (1 + Stamina.armourCostIncrease(player))
                * Skills.dodgeCost(player)
                * CombatData.shield(player.getOffhandItem()).dodgeStaminaCost()); // a heavy shield is a burden to throw aside
        EVADING_UNTIL.put(player.getUUID(), now + EVADE_TICKS);
        Guide.did(player, "dodged");
        Soiling.add(Soiling.outer(player, Wounds.FEET),
                Soiling.DIRT, 0.015);
        Soiling.add(Soiling.outer(player, Wounds.LEGS),
                Soiling.DIRT, 0.008);
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.35F, 1.6F);
        }
    }

    // whether a blow in close combat misses this body now (it is in the middle of a dodge)
    public static boolean evading(Player player) {
        return player.level().getGameTime() <= EVADING_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE);
    }
}
