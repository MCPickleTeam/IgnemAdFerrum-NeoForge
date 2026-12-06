package net.picklejar.ignemadferrum.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.network.HitFlowS2C;

/**
 * The story of a blow, shown to both fighters as a strip: the kind of damage, what the armour, the under-armour and
 * the clothing each did to it (stopped it, gave way worn, were pierced, or were not there), and what reached the body
 * (nothing, a bruise, a cut, a broken bone).
 */
public final class HitFlow {
    public static final int UNHURT = 0;
    public static final int BRUISE = 1;
    public static final int CUT = 2;
    public static final int BROKEN = 3;
    /** Damage (of a 20-health body) above which a blunt blow breaks a bone. */
    private static final double BREAKS_AT = 7.0;

    private HitFlow() {
    }

    static int wound(CombatDamage.Hit hit) {
        if (hit.damage() < 0.3) {
            return UNHURT;
        }
        if (hit.kind() == CombatDamage.STRIKE) {
            return hit.damage() >= BREAKS_AT ? BROKEN : BRUISE;
        }
        return CUT;
    }

    static void send(LivingEntity attacker, LivingEntity target, CombatDamage.Hit hit) {
        int[] layers = hit.layers();
        HitFlowS2C packet = new HitFlowS2C(hit.part().id, hit.kind(), layers[2], layers[1], layers[0], wound(hit),
                (float) hit.damage(), false);
        if (attacker instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, packet);
        }
        if (target instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new HitFlowS2C(packet.part(), packet.kind(), packet.armour(),
                    packet.underArmour(), packet.clothing(), packet.wound(), packet.damage(), true));
        }
    }
}
