package net.picklejar.ignemadferrum.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * cancer: a crab-beetle of the bogs. leaves you alone until you hit one, then every cancer around (and bolotnyk) gets mad
 * at you for a while, like zombified piglins. small bites, a hard shell. lots of them in bogs, annoying
 */
public class Cancer extends PathfinderMob {
    // how far a hit one calls the others
    private static final double ALERT_RANGE = 16.0;
    // ticks of anger left (a cancer cools down after, a bolotnyk never does)
    private int anger;

    public Cancer(EntityType<? extends Cancer> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 4.0)  // the shell
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    // anywhere solid in a bog, day or night
    public static boolean checkSpawnRules(EntityType<Cancer> type, LevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        return level.getBlockState(pos.below()).isSolid();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof Cancer)
                && !(attacker instanceof Player player && player.getAbilities().invulnerable)) {
            // the whole lot nearby goes for whoever did it
            for (Cancer other : level.getEntitiesOfClass(Cancer.class, getBoundingBox().inflate(ALERT_RANGE))) {
                other.angerAt(attacker);
            }
        }
        return hurt;
    }

    void angerAt(LivingEntity who) {
        setTarget(who);
        anger = 400 + random.nextInt(380);  // 20-39 s like zombified piglins
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (anger > 0 && --anger == 0 && forgets() && getTarget() != null
                && tickCount - getLastHurtByMobTimestamp() > 100) {
            setTarget(null);  // cooled down
        }
    }

    // a cancer cools down; a bolotnyk doesn't
    protected boolean forgets() {
        return true;
    }

    // beetle and spider noises, higher - its small
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SPIDER_STEP, 0.12F, 1.6F);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.45F;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }
}
