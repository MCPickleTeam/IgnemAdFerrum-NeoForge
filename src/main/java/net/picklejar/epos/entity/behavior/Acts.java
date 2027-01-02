package net.picklejar.epos.entity.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.picklejar.epos.entity.Downed;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.talk.Demands;
import net.picklejar.epos.talk.Talks;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.entity.Dread;
import net.picklejar.epos.entity.Gang;
import net.picklejar.epos.entity.Justice;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.Reports;
import net.picklejar.epos.entity.Surrender;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.Reputation;

public final class Acts {
    private static final DeferredRegister<MapCodec<? extends Act>> ACTS = DeferredRegister.create(Act.REGISTRY, Epos.MODID);
    private static final Registry<MapCodec<? extends Act>> REGISTRY = ACTS.makeRegistry(builder -> { });
    static final MapCodec<Act> CODEC = REGISTRY.byNameCodec().dispatchMap("type", Act::codec, codec -> codec);

    static final Codec<Double> SPEED = Codec.doubleRange(0.1, 4.0);
    private static final Codec<Double> BLOCKS = Codec.doubleRange(1.0, 128.0);

    private Acts() {
    }

    public static void register(IEventBus modEventBus) {
        ACTS.register("nothing", () -> Simple.NOTHING.codec);
        ACTS.register("swim", () -> Simple.SWIM.codec);
        ACTS.register("open_doors", () -> Simple.OPEN_DOORS.codec);
        ACTS.register("flee_feared", () -> Simple.FLEE_FEARED.codec);
        ACTS.register("look_around", () -> Simple.LOOK_AROUND.codec);
        ACTS.register("fight_back", () -> Simple.FIGHT_BACK.codec);
        ACTS.register("arm_when_needed", () -> Simple.ARM_WHEN_NEEDED.codec);
        ACTS.register("panic", () -> Panic.CODEC);
        ACTS.register("brawl", () -> Brawl.CODEC);
        ACTS.register("keep_peace", () -> KeepPeace.CODEC);
        ACTS.register("report", () -> Report.CODEC);
        ACTS.register("gawk", () -> Gawk.CODEC);
        ACTS.register("escort", () -> Simple.ESCORT.codec);
        ACTS.register("patrol", () -> Patrol.CODEC);
        ACTS.register("fight", () -> Fight.CODEC);
        ACTS.register("keep_near_home", () -> KeepNearHome.CODEC);
        ACTS.register("go_home", () -> GoHome.CODEC);
        ACTS.register("sleep", () -> Sleep.CODEC);
        ACTS.register("work", () -> Work.CODEC);
        ACTS.register("eat", () -> Eat.CODEC);
        ACTS.register("stroll", () -> Stroll.CODEC);
        ACTS.register("visit_blocks", () -> VisitBlocks.CODEC);
        ACTS.register("look_at_players", () -> LookAtPlayers.CODEC);
        ACTS.register("hunt_players", () -> HuntPlayers.CODEC);
        ACTS.register("hunt_enemies", () -> HuntEnemies.CODEC);
        ACTS.register("hunt_creatures", () -> HuntCreatures.CODEC);
        ACTS.register("help_own", () -> HelpOwn.CODEC);
        ACTS.register("call_gang", () -> CallGang.CODEC);
        ACTS.register(modEventBus);
        modEventBus.addListener(Behavior::registries);
    }

    public enum When implements StringRepresentable {
        ALWAYS, DAY, NIGHT;

        static final Codec<When> CODEC = StringRepresentable.fromEnum(When::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean now(Person person) {
            return this == ALWAYS || person.level().isDarkOutside() == (this == NIGHT);
        }
    }

    private enum Simple implements Act {
        NOTHING(false), SWIM(false), OPEN_DOORS(false), FLEE_FEARED(false), LOOK_AROUND(false), FIGHT_BACK(true), ARM_WHEN_NEEDED(false), ESCORT(false);

        private final boolean targeting;
        private final MapCodec<Act> codec = MapCodec.unit(this);

        Simple(boolean targeting) {
            this.targeting = targeting;
        }

        @Override
        public MapCodec<? extends Act> codec() {
            return codec;
        }

        @Override
        public boolean targeting() {
            return targeting;
        }

        @Override
        public Goal goal(Person person) {
            return switch (this) {
                case NOTHING -> null;
                case SWIM -> new FloatGoal(person);
                case OPEN_DOORS -> {
                    person.getNavigation().setCanOpenDoors(true);
                    yield new OpenDoorGoal(person, true);
                }
                case FLEE_FEARED -> new Dread(person);
                case LOOK_AROUND -> new RandomLookAroundGoal(person);
                case FIGHT_BACK -> new HurtByTargetGoal(person) {
                    @Override
                    public boolean canUse() {
                        return person.getLastHurtByMob() != null && person.strikesBack(person.getLastHurtByMob()) && super.canUse();
                    }
                };
                case ARM_WHEN_NEEDED -> new Arming(person);
                case ESCORT -> new Escorting(person);
            };
        }
    }

    private static final class Escorting extends Goal {
        private final Person person;

        private Escorting(Person person) {
            this.person = person;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return Justice.escort(person) != null;
        }
    }

    private static final class Arming extends Goal {
        private static final int CALMS_IN = 80;

        private final Person person;
        private int calm;

        private Arming(Person person) {
            this.person = person;
            setFlags(EnumSet.noneOf(Flag.class));
            person.putAway();
        }

        @Override
        public boolean canUse() {
            return person.getTarget() != null;
        }

        @Override
        public boolean canContinueToUse() {
            calm = person.getTarget() != null ? 0 : calm + 1;
            return calm < reducedTickDelay(CALMS_IN);
        }

        @Override
        public void start() {
            calm = 0;
            arm();
        }

        @Override
        public void tick() {
            arm();
        }

        private void arm() {
            if (person.getTarget() != null && !person.brawling()) {
                person.draw();
            }
        }

        @Override
        public void stop() {
            person.putAway();
        }
    }

    public record Panic(double speed) implements Act {
        static final MapCodec<Panic> CODEC = SPEED.optionalFieldOf("speed", 1.3).xmap(Panic::new, Panic::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new PanicGoal(person, speed) {
                @Override
                protected boolean shouldPanic() {
                    return person.afraid() || super.shouldPanic() && !(person.getLastHurtByMob() instanceof Player);
                }
            };
        }
    }

    public record Brawl(double speed, float hates) implements Act {
        static final MapCodec<Brawl> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 1.1).forGetter(Brawl::speed),
                Codec.floatRange(-100, 0).optionalFieldOf("hates_below", -40.0F).forGetter(Brawl::hates)
        ).apply(instance, Brawl::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new MeleeAttackGoal(person, speed, false) {
                private static final int THINKS_EVERY = 40;
                private static final double NEAR = 7;
                private boolean hides;

                @Override
                public void start() {
                    super.start();
                    hides = !person.getMainHandItem().isEmpty();
                    if (hides) {
                        person.putAway();
                    }
                }

                @Override
                public void stop() {
                    super.stop();
                    if (hides) {
                        person.draw();
                    }
                }

                @Override
                public boolean canUse() {
                    if (person.getTarget() == null && person.getRandom().nextInt(reducedTickDelay(THINKS_EVERY)) == 0) {
                        seek();
                    }
                    return person.brawling() && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return person.brawling() && super.canContinueToUse();
                }

                private void seek() {
                    Player player = person.level().getNearestPlayer(person, NEAR);
                    if (player instanceof ServerPlayer foe && !foe.getAbilities().invulnerable && !foe.isSpectator() && person.canAttack(foe) && !person.asleep()
                            && person.attitude(foe) <= hates && person.character().brawls() > 0 && person.hasLineOfSight(foe) && person.once(foe, "quarrel")
                            && person.getRandom().nextFloat() < person.character().brawls()) {
                        person.pickQuarrel(foe);
                    }
                }
            };
        }
    }

    public record KeepPeace(double within, double speed) implements Act {
        static final MapCodec<KeepPeace> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BLOCKS.optionalFieldOf("within", 28.0).forGetter(KeepPeace::within),
                SPEED.optionalFieldOf("speed", 1.25).forGetter(KeepPeace::speed)
        ).apply(instance, KeepPeace::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Peacekeeping(person, this);
        }
    }

    private static final class Peacekeeping extends Goal {
        private static final int LOOKS_EVERY = 10;
        private static final int WAITS = 100;
        private static final double REACH = 3;

        private final Person person;
        private final KeepPeace duty;
        private ServerPlayer culprit;
        private int restsUntil;

        private Peacekeeping(Person person, KeepPeace duty) {
            this.person = person;
            this.duty = duty;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private List<Person> brawlers(ServerPlayer player) {
            return person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(duty.within()), other -> other != person
                    && person.faction() != null && person.faction().equals(other.faction()) && (other.brawls(player) || other.afraid()));
        }

        private boolean owes(ServerPlayer player) {
            return !player.getAbilities().invulnerable && !player.isSpectator() && player.isAlive() && !Downed.is(player) && !Captivity.bound(player) && person.distanceTo(player) <= duty.within()
                    && (!brawlers(player).isEmpty() || person.canAttack(player) && Demands.step(person, player) != Demands.Step.WAITS);
        }

        @Override
        public boolean canUse() {
            if (person.getTarget() != null || person.faction() == null || person.tickCount < restsUntil || person.getRandom().nextInt(reducedTickDelay(LOOKS_EVERY)) != 0) {
                return false;
            }
            culprit = getServerLevel(person).players().stream().filter(player -> owes(player) && person.hasLineOfSight(player)).findFirst().orElse(null);
            return culprit != null;
        }

        @Override
        public boolean canContinueToUse() {
            return culprit != null && person.getTarget() == null && person.tickCount >= restsUntil && owes(culprit);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            person.getLookControl().setLookAt(culprit, 30.0F, 30.0F);
            if (person.distanceTo(culprit) > REACH || !person.hasLineOfSight(culprit)) {
                if (person.tickCount % 5 == 0) {
                    person.getNavigation().moveTo(culprit, duty.speed());
                }
                return;
            }
            person.getNavigation().stop();
            List<Person> brawlers = brawlers(culprit);
            if (!brawlers.isEmpty()) {
                brawlers.forEach(Person::calmDown);
                person.voice().bark("part");
            }
            restsUntil = person.tickCount + WAITS;
            switch (Demands.step(person, culprit)) {
                case WAITS -> { }
                case ASKS -> {
                    if (Villages.of(culprit.level()).fine(person.village(), culprit) > 0) {
                        Talks.accost(culprit, person);
                    } else {
                        Talks.inspect(culprit, person);
                    }
                }
                case WARNS -> {
                    person.voice().bark("sheathe");
                    Demands.warned(person, culprit);
                }
                case STRIKES -> {
                    person.voice().bark("resist");
                    Surrender.defied(person, culprit);
                }
            }
        }

        @Override
        public void stop() {
            person.getNavigation().stop();
            culprit = null;
        }
    }

    public record Gawk(double speed, double within, float disappoints) implements Act {
        static final MapCodec<Gawk> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 0.9).forGetter(Gawk::speed),
                BLOCKS.optionalFieldOf("within", 40.0).forGetter(Gawk::within),
                Codec.floatRange(0, 100).optionalFieldOf("disappoints", 0.1F).forGetter(Gawk::disappoints)
        ).apply(instance, Gawk::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Gawking(person, this);
        }
    }

    private static final class Gawking extends Goal {
        private static final double NEAR = 5;
        private static final int STARES = 120;
        private static final int GIVES_UP = 600;
        private static final int THINKS = 40;

        private final Person person;
        private final Gawk way;
        private ServerPlayer shamed;
        private long seen = -1;
        private int until;
        private int stares;

        private Gawking(Person person, Gawk way) {
            this.person = person;
            this.way = way;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (person.getTarget() != null || person.asleep() || person.getRandom().nextInt(reducedTickDelay(THINKS)) != 0) {
                return false;
            }
            shamed = Captivity.shown(person, way.within());
            return shamed != null && Captivity.of(shamed).since() != seen;
        }

        @Override
        public void start() {
            until = person.tickCount + GIVES_UP;
            stares = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return person.getTarget() == null && person.tickCount < until && stares < STARES && Captivity.is(shamed) && !shamed.isRemoved();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Captivity.Bonds bonds = Captivity.of(shamed);
            if (bonds == null) {
                return;
            }
            person.getLookControl().setLookAt(shamed, 30.0F, 30.0F);
            if (person.distanceTo(shamed) > NEAR || !person.hasLineOfSight(shamed)) {
                if (person.tickCount % 10 == 0) {
                    person.getNavigation().moveTo(shamed, way.speed());
                }
                return;
            }
            person.getNavigation().stop();
            long since = bonds.since();
            if (++stares >= THINKS && seen != since) {
                seen = since;
                person.think(shamed, -way.disappoints());
            }
        }

        @Override
        public void stop() {
            person.getNavigation().stop();
            shamed = null;
        }
    }

    public record Report(double speed) implements Act {
        static final MapCodec<Report> CODEC = SPEED.optionalFieldOf("speed", 1.2).xmap(Report::new, Report::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Telling(person, speed);
        }
    }

    private static final class Telling extends Goal {
        private static final double REACH = 3.5;

        private final Person person;
        private final double speed;
        private Person guard;

        private Telling(Person person, double speed) {
            this.person = person;
            this.speed = speed;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (person.getTarget() != null || !Reports.tells(person)) {
                return false;
            }
            guard = Reports.guard(person);
            return guard != null;
        }

        @Override
        public boolean canContinueToUse() {
            return person.getTarget() == null && guard.isAlive() && !Downed.is(guard) && Reports.tells(person);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            person.getLookControl().setLookAt(guard, 30.0F, 30.0F);
            if (person.distanceTo(guard) <= REACH) {
                Reports.told(person, guard);
            } else if (person.tickCount % 10 == 0) {
                person.getNavigation().moveTo(guard, speed);
            }
        }

        @Override
        public void stop() {
            person.getNavigation().stop();
        }
    }

    public record Patrol(double speed, int rests, When when) implements Act {
        static final MapCodec<Patrol> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 0.85).forGetter(Patrol::speed),
                Codec.intRange(1, 24000).optionalFieldOf("rests", 200).forGetter(Patrol::rests),
                When.CODEC.optionalFieldOf("when", When.ALWAYS).forGetter(Patrol::when)
        ).apply(instance, Patrol::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Rounds(person, this);
        }
    }

    private static final class Rounds extends Goal {
        private static final double THERE = 4;
        private static final int GIVES_UP = 1200;
        private static final int STEPS_EVERY = 20;

        private final Person person;
        private final Patrol way;
        private BlockPos door;
        private int until;
        private int stuck;

        private Rounds(Person person, Patrol way) {
            this.person = person;
            this.way = way;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (person.getTarget() != null || !way.when().now(person) || person.getRandom().nextInt(reducedTickDelay(way.rests())) != 0) {
                return false;
            }
            List<BlockPos> doors = Villages.of(getServerLevel(person)).homes(person.village()).stream().filter(one -> !one.closerToCenterThan(person.position(), THERE * 2)).toList();
            door = doors.isEmpty() ? null : doors.get(person.getRandom().nextInt(doors.size()));
            return door != null;
        }

        @Override
        public void start() {
            until = person.tickCount + GIVES_UP;
            stuck = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return person.getTarget() == null && person.tickCount < until && stuck < 3 && !door.closerToCenterThan(person.position(), THERE);
        }

        @Override
        public void tick() {
            if (person.getNavigation().isDone() && person.tickCount % reducedTickDelay(STEPS_EVERY) == 0
                    && !person.getNavigation().moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, way.speed())) {
                stuck++;
            }
        }

        @Override
        public void stop() {
            person.getNavigation().stop();
        }
    }

    public record Fight(double speed) implements Act {
        static final MapCodec<Fight> CODEC = SPEED.optionalFieldOf("speed", 1.1).xmap(Fight::new, Fight::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Fighting(person, speed);
        }
    }

    public record KeepNearHome(double speed) implements Act {
        static final MapCodec<KeepNearHome> CODEC = SPEED.optionalFieldOf("speed", 0.9).xmap(KeepNearHome::new, KeepNearHome::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new MoveTowardsRestrictionGoal(person, speed);
        }
    }

    public record GoHome(double speed, double within, When when) implements Act {
        static final MapCodec<GoHome> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 0.95).forGetter(GoHome::speed),
                BLOCKS.optionalFieldOf("within", 2.0).forGetter(GoHome::within),
                When.CODEC.optionalFieldOf("when", When.NIGHT).forGetter(GoHome::when)
        ).apply(instance, GoHome::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Homing(person, this);
        }
    }

    private static final class Homing extends Goal {
        private static final int THINKS_EVERY = 40;

        private final Person person;
        private final GoHome way;

        private Homing(Person person, GoHome way) {
            this.person = person;
            this.way = way;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean called() {
            return person.hasHome() && way.when().now(person) && person.getTarget() == null
                    && !person.getHomePosition().closerToCenterThan(person.position(), way.within());
        }

        @Override
        public boolean canUse() {
            return called() && person.getRandom().nextInt(reducedTickDelay(THINKS_EVERY)) == 0;
        }

        @Override
        public void start() {
            Vec3 home = Vec3.atBottomCenterOf(person.getHomePosition());
            person.getNavigation().moveTo(home.x, home.y, home.z, way.speed());
        }

        @Override
        public boolean canContinueToUse() {
            return called() && !person.getNavigation().isDone();
        }

        @Override
        public void stop() {
            person.getNavigation().stop();
        }
    }

    public record Stroll(double speed, When when) implements Act {
        static final MapCodec<Stroll> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 0.85).forGetter(Stroll::speed),
                When.CODEC.optionalFieldOf("when", When.ALWAYS).forGetter(Stroll::when)
        ).apply(instance, Stroll::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new WaterAvoidingRandomStrollGoal(person, speed) {
                @Override
                public boolean canUse() {
                    return when.now(person) && super.canUse();
                }
            };
        }
    }

    public record VisitBlocks(HolderSet<Block> blocks, double speed, int within, When when) implements Act {
        static final MapCodec<VisitBlocks> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("blocks").forGetter(VisitBlocks::blocks),
                SPEED.optionalFieldOf("speed", 0.85).forGetter(VisitBlocks::speed),
                Codec.intRange(1, 32).optionalFieldOf("within", 16).forGetter(VisitBlocks::within),
                When.CODEC.optionalFieldOf("when", When.DAY).forGetter(VisitBlocks::when)
        ).apply(instance, VisitBlocks::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new MoveToBlockGoal(person, speed, within, 3) {
                @Override
                public boolean canUse() {
                    return when.now(person) && person.getTarget() == null && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return when.now(person) && person.getTarget() == null && super.canContinueToUse();
                }

                @Override
                public double acceptedDistance() {
                    return 2.0;
                }

                @Override
                protected boolean isValidTarget(LevelReader level, BlockPos pos) {
                    return level.getBlockState(pos).is(blocks);
                }
            };
        }
    }

    public record LookAtPlayers(double within) implements Act {
        static final MapCodec<LookAtPlayers> CODEC = BLOCKS.optionalFieldOf("within", 8.0).xmap(LookAtPlayers::new, LookAtPlayers::within);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new LookAtPlayerGoal(person, Player.class, (float) within);
        }
    }

    public record HuntPlayers(boolean onlyOutlaws) implements Act {
        static final MapCodec<HuntPlayers> CODEC = Codec.BOOL.optionalFieldOf("only_outlaws", false).xmap(HuntPlayers::new, HuntPlayers::onlyOutlaws);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public boolean threatens(Person person, Player player) {
            return !onlyOutlaws || person.faction() != null && Reputation.outlawed(player, person.faction());
        }

        @Override
        public Goal goal(Person person) {
            return new NearestAttackableTargetGoal<>(person, Player.class, true, (other, level) -> other instanceof Player player && threatens(person, player));
        }
    }

    private record HuntEnemies() implements Act {
        static final MapCodec<HuntEnemies> CODEC = MapCodec.unit(HuntEnemies::new);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public Goal goal(Person person) {
            return new NearestAttackableTargetGoal<>(person, Person.class, true, (other, level) -> person.relation(other).hostile());
        }
    }

    public record HuntCreatures(HolderSet<EntityType<?>> creatures) implements Act {
        static final MapCodec<HuntCreatures> CODEC = RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE).fieldOf("creatures")
                .xmap(HuntCreatures::new, HuntCreatures::creatures);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public Goal goal(Person person) {
            return new NearestAttackableTargetGoal<>(person, LivingEntity.class, true, (other, level) -> creatures.contains(other.typeHolder()));
        }
    }

    public record CallGang(Gang gang, int near, int far) implements Act {
        static final MapCodec<CallGang> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Gang.CODEC.forGetter(CallGang::gang),
                Codec.intRange(8, 64).optionalFieldOf("near", 16).forGetter(CallGang::near),
                Codec.intRange(9, 64).optionalFieldOf("far", 28).forGetter(CallGang::far)
        ).apply(instance, CallGang::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Calling(person, this);
        }
    }

    private static final class Calling extends Goal {
        private static final int TRIES_EVERY = 20;
        private static final int TRIES = 16;
        private static final int REMEMBERS = 200;
        private static final int UNEVEN = 12;

        private final Person person;
        private final CallGang call;

        private Calling(Person person, CallGang call) {
            this.person = person;
            this.call = call;
            setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return !person.called() && person.getTarget() != null && person.getLastHurtByMob() != null
                    && person.tickCount - person.getLastHurtByMobTimestamp() <= REMEMBERS
                    && person.getRandom().nextInt(reducedTickDelay(TRIES_EVERY)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            ServerLevel level = getServerLevel(person);
            LivingEntity foe = person.getTarget();
            for (int i = 0; i < TRIES; i++) {
                double angle = person.getRandom().nextDouble() * Math.PI * 2;
                double away = call.near() + person.getRandom().nextDouble() * Math.max(0, call.far() - call.near());
                BlockPos place = BlockPos.containing(person.getX() + Math.cos(angle) * away, person.getY(), person.getZ() + Math.sin(angle) * away);
                if (!level.isLoaded(place)) {
                    continue;
                }
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place);
                if (Math.abs(ground.getY() - person.getY()) <= UNEVEN && level.getFluidState(ground.below()).isEmpty() && Gang.unseen(level, ground)) {
                    person.call();
                    for (Identifier kind : call.gang().roll(person.getRandom())) {
                        Person helper = Person.arrive(level, kind, ground, EntitySpawnReason.REINFORCEMENT);
                        if (helper != null) {
                            helper.setTarget(foe);
                        }
                    }
                    return;
                }
            }
        }
    }

    public record HelpOwn(double within) implements Act {
        static final MapCodec<HelpOwn> CODEC = BLOCKS.optionalFieldOf("within", 24.0).xmap(HelpOwn::new, HelpOwn::within);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public Goal goal(Person person) {
            return new Helping(person, within);
        }
    }

    private static final class Helping extends Goal {
        private static final int LISTENS_EVERY = 10;
        private static final int REMEMBERS = 60;

        private final Person person;
        private final double within;
        private LivingEntity foe;

        private Helping(Person person, double within) {
            this.person = person;
            this.within = within;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (person.getTarget() != null || person.faction() == null || person.getRandom().nextInt(reducedTickDelay(LISTENS_EVERY)) != 0) {
                return false;
            }
            foe = person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(within), one -> one != person
                            && person.relation(one) == Faction.Relation.ALLY && person.distanceTo(one) <= within).stream()
                    .filter(one -> one.getLastHurtByMob() != null && (!(one.getLastHurtByMob() instanceof Player) || one.attackedWithWeapon()) && one.tickCount - one.getLastHurtByMobTimestamp() <= REMEMBERS)
                    .map(LivingEntity::getLastHurtByMob)
                    .filter(one -> one.isAlive() && person.relation(one) != Faction.Relation.ALLY && person.canAttack(one)).findFirst().orElse(null);
            return foe != null;
        }

        @Override
        public void start() {
            person.setTarget(foe);
        }

        @Override
        public boolean canContinueToUse() {
            return person.getTarget() == foe && foe.isAlive() && person.canAttack(foe);
        }

        @Override
        public void stop() {
            if (person.getTarget() == foe) {
                person.setTarget(null);
            }
            foe = null;
        }
    }
}
