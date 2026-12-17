package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.ThreatS2C;

/**
 * Whether the player is being hunted, as the danger sign of Kingdom Come shows: a foe that has the player as its target
 * (even one far off, behind them) makes them "noticed"; a foe close by, or one swinging at them, makes them
 * "attacked". The player is told when it changes, with how many and from which way the nearest comes.
 */
public final class Threat {
    private static final double NOTICE_RANGE = 48;
    private static final double ATTACK_RANGE = 5;
    private static final Map<UUID, String> LAST = ServerState.perServer(new HashMap<>());

    private Threat() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Threat::onTick);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) {
            return;
        }
        int foes = 0;
        Mob nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        boolean attacked = false;
        if (!player.isCreative() && !player.isSpectator()) {
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(NOTICE_RANGE),
                    mob -> mob.isAlive() && mob.getTarget() == player)) {
                foes++;
                double distance = mob.distanceTo(player);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = mob;
                }
                if (distance <= ATTACK_RANGE || MobSwing.attackingOther(player, null) || BeastLunge.attackingOther(player, null)) {
                    attacked = true;
                }
            }
        }
        int level = foes == 0 ? ThreatS2C.NONE : attacked ? ThreatS2C.ATTACKED : ThreatS2C.NOTICED;
        float bearing = 0;
        if (nearest != null) {
            Vec3 to = nearest.position().subtract(player.position());
            float yawTo = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            bearing = Mth.wrapDegrees(yawTo - player.getYRot());
        }
        // tell only when the picture changes (the bearing by a sixth of a turn)
        String key = level + "/" + Math.min(foes, 9) + "/" + Math.round(bearing / 60);
        if (!key.equals(LAST.get(player.getUUID()))) {
            LAST.put(player.getUUID(), key);
            if (level != ThreatS2C.NONE) {
                Guide.did(player, "noticed");
            }
            PacketDistributor.sendToPlayer(player, new ThreatS2C(level, foes, bearing));
        }
    }
}
