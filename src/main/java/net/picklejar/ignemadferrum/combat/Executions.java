package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * Finishing blows, as in Kingdom Come: a humanoid foe (or another player) that is badly hurt and off balance, or
 * barely standing, in front of the player is finished instead of struck. The two are set face to face at arm's
 * length, both held still, both play the finishing animations, and the foe falls when the blade goes in.
 */
public final class Executions {
    private static final double HURT_SHARE = 0.35;
    private static final double BARELY_SHARE = 0.15;
    /** Reach beyond the weapon's own: a finishing blow is made stepping in. */
    private static final double STEP_IN = 0.5;
    /** How far apart the two stand for the finishing animations (blocks, centre to centre). */
    private static final double APART = 1.3;
    private static final int STRIKER_TICKS = 37;
    private static final int FOE_TICKS = 31;
    private static final int KILL_AT = 24;

    private record Finishing(ServerPlayer striker, long start) {}

    private static final Map<LivingEntity, Finishing> FINISHING = new HashMap<>();
    private static final Map<UUID, Long> BUSY_UNTIL = new HashMap<>();

    private Executions() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Executions::onTick);
    }

    /** Whether the player is busy finishing someone (no swings meanwhile). */
    static boolean busy(ServerPlayer player) {
        return player.level().getGameTime() < BUSY_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE);
    }

    /** Whether a fighter could be finished now: badly hurt and off balance, or barely standing. */
    public static boolean ready(LivingEntity foe) {
        double share = foe.getHealth() / Math.max(1.0F, foe.getMaxHealth());
        boolean staggered = Guard.staggered(foe) || foe instanceof Mob mob && MobGuard.isStaggered(mob);
        return share <= BARELY_SHARE || share <= HURT_SHARE && staggered;
    }

    /** A click to swing: if a foe in front can be finished, the finishing blow starts instead. */
    static boolean tryStart(ServerPlayer player) {
        if (busy(player)) {
            return true;
        }
        Vec3 look = player.getViewVector(1.0F).multiply(1, 0, 1).normalize();
        double reach = CombatData.weapon(player.getMainHandItem()).reach() + STEP_IN;
        LivingEntity victim = null;
        for (LivingEntity foe : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach))) {
            if (foe == player || !foe.isAlive() || FINISHING.containsKey(foe) || !BladeSweep.within(player, foe, reach)
                    || !foe.getType().builtInRegistryHolder().is(CombatDamage.HUMANOID)
                    || foe instanceof Player other && (other.isCreative() || other.isSpectator())
                    || !(foe instanceof Mob) && !(foe instanceof Player)) {
                continue;
            }
            Vec3 to = foe.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            if (ready(foe) && to.dot(look) > 0.75) {
                victim = foe;
                break;
            }
        }
        if (victim == null) {
            return false;
        }
        long now = player.level().getGameTime();
        FINISHING.put(victim, new Finishing(player, now));
        BUSY_UNTIL.put(player.getUUID(), now + STRIKER_TICKS);
        setFaceToFace(player, victim);
        hold(player, STRIKER_TICKS);
        hold(victim, FOE_TICKS);
        Swing.broadcast(player, SwingS2C.EXECUTION, AttackDirection.RIGHT, STRIKER_TICKS, 0);
        Swing.broadcast(victim, SwingS2C.EXECUTED, AttackDirection.RIGHT, FOE_TICKS, 0);
        Guard.tell(player, "combat.iaf.execution");
        Guard.tell(victim, "combat.iaf.being_executed");
        return true;
    }

    /**
     * Sets the two face to face at arm's length: the foe is brought to stand right in front of the striker (if the
     * ground there is clear), and both turn to each other.
     */
    private static void setFaceToFace(ServerPlayer striker, LivingEntity victim) {
        Vec3 dir = victim.position().subtract(striker.position()).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1.0E-4 ? striker.getViewVector(1.0F).multiply(1, 0, 1).normalize() : dir.normalize();
        Vec3 spot = striker.position().add(dir.scale(APART));
        Vec3 eye = striker.getEyePosition();
        boolean clear = striker.level().clip(new ClipContext(eye, spot.add(0, victim.getBbHeight() * 0.5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, striker)).getType() == HitResult.Type.MISS
                && striker.level().noCollision(victim, victim.getBoundingBox().move(spot.subtract(victim.position())));
        if (!clear) {
            spot = victim.position();
        }
        float victimYaw = (float) Math.toDegrees(Math.atan2(dir.x, -dir.z));      // looking back at the striker
        float strikerYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        if (victim instanceof ServerPlayer other) {
            other.connection.teleport(spot.x, spot.y, spot.z, victimYaw, 0);
        } else {
            victim.snapTo(spot.x, spot.y, spot.z, victimYaw, 0);
            victim.setYHeadRot(victimYaw);
            victim.yBodyRot = victimYaw;
        }
        striker.connection.teleport(striker.getX(), striker.getY(), striker.getZ(), strikerYaw, 0);
    }

    /** Holds a body still for the finishing animations. */
    private static void hold(LivingEntity entity, int ticks) {
        entity.setDeltaMovement(Vec3.ZERO);
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
        } else {
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false, false));
            entity.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, ticks, 128, false, false, false));
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        Iterator<Map.Entry<LivingEntity, Finishing>> it = FINISHING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Finishing> entry = it.next();
            LivingEntity victim = entry.getKey();
            Finishing finishing = entry.getValue();
            long elapsed = victim.level().getGameTime() - finishing.start();
            if (!victim.isAlive() || victim.isRemoved() || !finishing.striker().isAlive()) {
                release(victim);
                it.remove();
                continue;
            }
            victim.setDeltaMovement(Vec3.ZERO);
            if (elapsed >= KILL_AT && victim.level() instanceof ServerLevel level) {
                it.remove();
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_CRIT,
                        SoundSource.PLAYERS, 1.0F, 0.7F);
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x7A0C0C, 1.4F), victim.getX(),
                        victim.getY() + victim.getBbHeight() * 0.7, victim.getZ(), 30, 0.2, 0.2, 0.2, 0.02);
                release(victim);
                if (victim instanceof Mob mob) {
                    mob.setLastHurtByPlayer(finishing.striker(), 100);
                }
                victim.kill(level);
            }
        }
    }

    private static void release(LivingEntity victim) {
        if (victim instanceof Mob mob) {
            mob.setNoAi(false);
        } else {
            victim.removeEffect(MobEffects.SLOWNESS);
            victim.removeEffect(MobEffects.JUMP_BOOST);
        }
    }
}
