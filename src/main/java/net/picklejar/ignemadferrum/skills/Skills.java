package net.picklejar.ignemadferrum.skills;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.Wounds;
import net.picklejar.ignemadferrum.network.SkillsS2C;

/**
 * Skills, as in Kingdom Come, made simpler. Each goes from 1 to 20 and grows with use: blows landed train the weapon's
 * skill and strength, guarding and parrying train warfare, dodging trains agility, spending breath and taking wounds
 * train vitality. A newcomer knows nothing: their blows are weak, their swings tiring, their
 * parries late, their aim unsteady; a master hits hard and cheap and parries in good time.
 * <p>
 * On death the attributes (not the skills of arms) lose a share of what was learned: next to nothing up to level 6, and
 * from there more and more up to level 20; death never takes an attribute that was at 6 or more below 6.
 */
public final class Skills {
    public static final int MAX_LEVEL = 20;
    /** Up to this level death takes next to nothing, and it never takes an attribute below it. */
    public static final int SAFE_LEVEL = 6;
    private static final Skill[] ALL = Skill.values();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("skills",
            () -> AttachmentType.builder(State::new)
                    .serialize(com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(instance -> instance.group(
                            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).fieldOf("xp").forGetter(State::save),
                            Codec.STRING.listOf().optionalFieldOf("perks", List.of()).forGetter(state -> List.copyOf(state.perks)))
                            .apply(instance, State::of)))
                    .copyOnDeath().build());

    /** On the client: the player's own experience and perks, as the server last told them. */
    private static double[] clientXp = new double[ALL.length];
    private static java.util.Set<String> clientPerks = java.util.Set.of();

    /** What one player has learned. */
    static final class State {
        final double[] xp = new double[ALL.length];
        final java.util.Set<String> perks = new java.util.TreeSet<>();
        boolean dirty = true;

        static State of(Map<String, Double> saved, List<String> perks) {
            State state = of(saved);
            for (String id : perks) {
                if (Perk.byId(id) != null) {
                    state.perks.add(id);
                }
            }
            return state;
        }

        static State of(Map<String, Double> saved) {
            State state = new State();
            saved.forEach((id, value) -> {
                Skill skill = Skill.byId(id);
                if (skill != null) {
                    state.xp[skill.ordinal()] = Math.max(0, value);
                }
            });
            return state;
        }

        Map<String, Double> save() {
            Map<String, Double> map = new java.util.TreeMap<>();
            for (Skill skill : ALL) {
                if (xp[skill.ordinal()] > 0) {
                    map.put(skill.id(), xp[skill.ordinal()]);
                }
            }
            return map;
        }
    }

    private Skills() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(Skills::onTick);
        NeoForge.EVENT_BUS.addListener(Skills::onDeath);
        NeoForge.EVENT_BUS.addListener(Skills::onHurt);
        NeoForge.EVENT_BUS.addListener(Skills::onHurtPost);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> markDirty(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> markDirty(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> markDirty(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((ArrowLooseEvent event) -> {
            if (event.getCharge() >= 10) {
                gain(event.getEntity(), Skill.BOW, 1.0);
                gain(event.getEntity(), Skill.STRENGTH, 0.5);
            }
        });
        NeoForge.EVENT_BUS.addListener(SkillCommands::register);
    }

    // --- levels and experience ---

    /**
     * The experience it takes to reach a level from nothing: level 2 200 (about fifteen blows landed), level 6 5000,
     * level 10 16200, level 20 72200 - a master is made by years of fighting, not one afternoon.
     */
    public static double xpFor(int level) {
        return level <= 1 ? 0 : 200.0 * (level - 1) * (level - 1);
    }

    public static int levelOf(double xp) {
        int level = 1;
        while (level < MAX_LEVEL && xp >= xpFor(level + 1)) {
            level++;
        }
        return level;
    }

    public static double xp(Player player, Skill skill) {
        if (player.level().isClientSide()) {
            return clientXp[skill.ordinal()];
        }
        return player.getData(STATE.get()).xp[skill.ordinal()];
    }

    public static int level(Player player, Skill skill) {
        return levelOf(xp(player, skill));
    }

    /** A fighter's level in a skill: players by what they learned; others fight as a middling hand would. */
    public static int level(LivingEntity entity, Skill skill) {
        return entity instanceof Player player ? level(player, skill) : 8;
    }

    /** How far a level is from 1 to 20 (0 .. 1). */
    private static double progress(LivingEntity entity, Skill skill) {
        return (level(entity, skill) - 1) / (double) (MAX_LEVEL - 1);
    }

    /** Learns by doing (server side; in creative mode too, nothing in spectator mode). */
    public static void gain(Player player, Skill skill, double amount) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SKILLS)) {
            return;
        }
        if (!(player instanceof ServerPlayer server) || amount <= 0 || !skill.active || server.isSpectator()) {
            return;
        }
        State state = server.getData(STATE.get());
        int before = levelOf(state.xp[skill.ordinal()]);
        state.xp[skill.ordinal()] = Math.min(xpFor(MAX_LEVEL) * 1.5, state.xp[skill.ordinal()] + amount);
        state.dirty = true;
        int after = levelOf(state.xp[skill.ordinal()]);
        if (after > before) {
            server.sendSystemMessage(Component.translatable("skills.iaf.level_up", name(skill), after)
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
            server.level().playSound(null, server.getX(), server.getY(), server.getZ(),
                    net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.4F, 1.4F);
        }
    }

    /** Adds experience as if learned (for the operator's command: in any game mode). */
    public static void addRaw(ServerPlayer player, Skill skill, double amount) {
        State state = player.getData(STATE.get());
        state.xp[skill.ordinal()] = Math.min(xpFor(MAX_LEVEL) * 1.5, state.xp[skill.ordinal()] + amount);
        state.dirty = true;
    }

    /** Sets a skill to the start of a level (for the operator's command). */
    public static void set(ServerPlayer player, Skill skill, int level) {
        State state = player.getData(STATE.get());
        state.xp[skill.ordinal()] = xpFor(Math.clamp(level, 1, MAX_LEVEL));
        state.dirty = true;
    }

    public static Component name(Skill skill) {
        return Component.translatable("skills.iaf." + skill.id());
    }

    private static void markDirty(Player player) {
        if (player instanceof ServerPlayer server) {
            server.getData(STATE.get()).dirty = true;
        }
    }

    /** The client is told what it has learned (from the packet). */
    public static void receive(float[] xp, String[] perks) {
        clientPerks = java.util.Set.of(perks);
        double[] next = new double[ALL.length];
        for (int i = 0; i < Math.min(xp.length, next.length); i++) {
            next[i] = xp[i];
        }
        clientXp = next;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        State state = player.getData(STATE.get());
        if (player.tickCount % 20 == 0) {
            // walking laden trains strength
            double weight = Wounds.wornStats(player).weight();
            if (weight > Wounds.BURDEN_AT * 0.5 && player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 || weight > 0 && player.isSprinting()) {
                gain(player, Skill.STRENGTH, weight / 40.0);
            }
        }
        if (state.dirty && player.tickCount % 10 == 0) {
            state.dirty = false;
            float[] xp = new float[ALL.length];
            for (int i = 0; i < xp.length; i++) {
                xp[i] = (float) state.xp[i];
            }
            PacketDistributor.sendToPlayer(player, new SkillsS2C(xp, state.perks.toArray(String[]::new)));
        }
    }

    // --- what is learned by fighting ---

    /** A blow landed on a foe with the weapon in hand. */
    public static void landed(LivingEntity attacker, int style, double damage) {
        if (attacker instanceof Player player) {
            gain(player, Skill.forStyle(style), 6 + 2 * damage);
            gain(player, Skill.STRENGTH, 2 + damage);
            gain(player, Skill.WARFARE, 4);
            gain(player, Skill.AGILITY, 1);
        }
    }

    /** A blow caught on the guard (perfect: parried in time). */
    public static void guarded(LivingEntity defender, int style, boolean perfect) {
        if (defender instanceof Player player) {
            gain(player, Skill.WARFARE, perfect ? 10 : 4);
            gain(player, Skill.forStyle(style), perfect ? 5 : 3);
            gain(player, perfect ? Skill.AGILITY : Skill.STRENGTH, perfect ? 4 : 1.5);
        }
    }

    /** A blow thrown aside. */
    public static void dodged(Player player) {
        gain(player, Skill.AGILITY, 8);
        gain(player, Skill.WARFARE, 2);
    }

    /** An arrow found its mark, from so far. */
    public static void shot(LivingEntity shooter, double distance) {
        if (shooter instanceof Player player) {
            gain(player, Skill.BOW, 8 + distance * 0.3);
            gain(player, Skill.AGILITY, 2);
        }
    }

    /** A thrown spear found its mark, from so far. */
    public static void thrown(LivingEntity thrower, double distance) {
        if (thrower instanceof Player player) {
            gain(player, Skill.POLEARM, 6 + distance * 0.3);
            gain(player, Skill.STRENGTH, 2);
        }
    }

    /** Breath spent trains vitality. */
    public static void spent(Player player, double stamina) {
        gain(player, Skill.VITALITY, stamina * 0.15);
    }

    // --- what the skills and perks do (players by what they learned; others at 1.0) ---

    /** How hard a blow lands for the hand that throws it: the weapon's skill most, strength some, and perks. */
    public static double meleeDamage(LivingEntity attacker, int style) {
        if (!(attacker instanceof Player)) {
            return 1.0;
        }
        Skill skill = Skill.forStyle(style);
        double weapon = 0.8 + 0.375 * progress(attacker, skill);                       // 0.80 .. 1.175
        double strength = 0.95 + 0.2 * progress(attacker, Skill.STRENGTH);              // 0.95 .. 1.15
        return weapon * strength * (1 + 0.05 * perks(attacker, Perk.Kind.HEAVY_HAND))
                * (1 + 0.05 * perks(attacker, Perk.Kind.DRILL, skill)) * (1 + 0.08 * perks(attacker, Perk.Kind.POWER, skill));
    }

    /**
     * How much harder a blow lands for the perks that pick a kind of foe: against one whose struck part is under armour
     * (mail or plate), or against one whose part is not.
     */
    public static double againstArmour(LivingEntity attacker, int style, boolean armoured) {
        Skill skill = Skill.forStyle(style);
        return armoured ? 1 + 0.15 * perks(attacker, Perk.Kind.ARMOUR_BREAKER, skill)
                : 1 + 0.15 * perks(attacker, Perk.Kind.FLESH_HUNTER, skill);
    }

    /** How much breath a swing takes for the hand that throws it (unskilled: much more). */
    public static double swingCost(LivingEntity attacker, int style) {
        if (!(attacker instanceof Player)) {
            return 1.0;
        }
        Skill skill = Skill.forStyle(style);
        return (1.3 - 0.38 * progress(attacker, skill)) * (1 - 0.15 * perks(attacker, Perk.Kind.ECONOMY, skill));  // 1.30 .. 0.92
    }

    /** How long after raising the guard a blow is still parried (ticks): warfare and agility. */
    public static int perfectWindow(LivingEntity defender) {
        if (!(defender instanceof Player)) {
            return 6;
        }
        return (int) Math.round(3 + 3.5 * progress(defender, Skill.WARFARE) + 1.5 * progress(defender, Skill.AGILITY))
                + perks(defender, Perk.Kind.QUICK_REFLEXES);
    }

    /** How much breath a blow caught on the guard takes (warfare and strength). */
    public static double blockCost(LivingEntity defender) {
        return blockCost(defender, -1);
    }

    /** As above, guarding with a weapon of this style (its ward perk). */
    public static double blockCost(LivingEntity defender, int style) {
        if (!(defender instanceof Player)) {
            return 1.0;
        }
        double cost = 1.25 - 0.25 * progress(defender, Skill.WARFARE) - 0.12 * progress(defender, Skill.STRENGTH);
        cost *= (1 - 0.1 * perks(defender, Perk.Kind.IRON_GUARD)) * (1 - 0.1 * perks(defender, Perk.Kind.BEAR_GRIP));
        if (style >= 0) {
            cost *= 1 - 0.1 * perks(defender, Perk.Kind.WARD, Skill.forStyle(style));
        }
        return cost;
    }

    /** How much breath a dodge takes (agility). */
    public static double dodgeCost(LivingEntity entity) {
        return entity instanceof Player
                ? (1.2 - 0.35 * progress(entity, Skill.AGILITY)) * (1 - 0.15 * perks(entity, Perk.Kind.LIGHT_FEET)) * (1 - 0.2 * perks(entity, Perk.Kind.EVASION)) : 1.0;
    }

    /** The breath a rested body holds (vitality): 85 at first, 100 by level 7, 132 at 20. */
    public static double staminaPool(LivingEntity entity) {
        return entity instanceof Player ? 85 + 2.5 * (level(entity, Skill.VITALITY) - 1) : 100;
    }

    /** How much of a wound a body takes (vitality): a little more than it should at first, much less at 20. */
    public static double woundTaken(LivingEntity entity) {
        return entity instanceof Player
                ? (1.08 - 0.23 * progress(entity, Skill.VITALITY)) * (1 - 0.05 * perks(entity, Perk.Kind.THICK_SKIN)) : 1.0;
    }

    /** How much more than usual can be carried before it weighs (strength). */
    public static double carryFactor(LivingEntity entity) {
        return entity instanceof Player
                ? (0.9 + 0.4 * progress(entity, Skill.STRENGTH)) * (1 + 0.15 * perks(entity, Perk.Kind.MULE)) : 1.0;
    }

    /** How hard an arrow flies from this bow hand: the bow skill and the strength drawing it. */
    public static double bowDamage(LivingEntity shooter) {
        if (!(shooter instanceof Player)) {
            return 1.0;
        }
        return (0.65 + 0.5 * progress(shooter, Skill.BOW)) * (0.95 + 0.15 * progress(shooter, Skill.STRENGTH))
                * (1 + 0.08 * perks(shooter, Perk.Kind.DRAW)) * (1 + 0.1 * perks(shooter, Perk.Kind.MIGHTY_DRAW));
    }

    /** How much a drawn bow sways (bow and agility): twice as much at first, a third at 20. */
    public static double bowSway(LivingEntity shooter) {
        return shooter instanceof Player
                ? (2.0 - 1.2 * progress(shooter, Skill.BOW) - 0.45 * progress(shooter, Skill.AGILITY))
                        * (1 - 0.15 * perks(shooter, Perk.Kind.ARCHERS_EYE)) * (1 - 0.25 * perks(shooter, Perk.Kind.STEADY_HAND))
                : 1.0;
    }

    // --- perks ---

    /** The perks a player has learned (on the client, as the server told it). */
    public static java.util.Set<String> learned(Player player) {
        return player.level().isClientSide() ? clientPerks : player.getData(STATE.get()).perks;
    }

    /** Whether a perk works for this fighter: learned, with its skill at its level. */
    public static boolean active(LivingEntity entity, Perk perk) {
        return entity instanceof Player player && learned(player).contains(perk.id()) && level(player, perk.skill()) >= perk.minLevel();
    }

    /** How many working perks of a kind a fighter has (its ranks, across skills). */
    public static int perks(LivingEntity entity, Perk.Kind kind) {
        if (!(entity instanceof Player)) {
            return 0;
        }
        int count = 0;
        for (Perk perk : Perk.all()) {
            if (perk.kind() == kind && active(entity, perk)) {
                count++;
            }
        }
        return count;
    }

    /** As above, of one skill's perks (the weapon perks). */
    public static int perks(LivingEntity entity, Perk.Kind kind, Skill skill) {
        if (!(entity instanceof Player)) {
            return 0;
        }
        int count = 0;
        for (Perk perk : Perk.of(skill)) {
            if (perk.kind() == kind && active(entity, perk)) {
                count++;
            }
        }
        return count;
    }

    public static boolean has(LivingEntity entity, Perk.Kind kind) {
        return perks(entity, kind) > 0;
    }

    /** The perk points a skill has given: one for every second level. */
    public static int points(Player player, Skill skill) {
        return level(player, skill) / 2;
    }

    /** The points of a skill not yet spent. */
    public static int freePoints(Player player, Skill skill) {
        int spent = 0;
        for (Perk perk : Perk.of(skill)) {
            if (learned(player).contains(perk.id())) {
                spent++;
            }
        }
        return Math.max(0, points(player, skill) - spent);
    }

    /** Why a perk cannot be learned now (a translation key), or null if it can. */
    public static String cannotLearn(Player player, Perk perk) {
        if (learned(player).contains(perk.id())) {
            return "skills.iaf.perk.learned";
        }
        Perk other = perk.alternative();
        if (other != null && learned(player).contains(other.id())) {
            return "skills.iaf.perk.chosen_other";                  // only one of the two offered at this level
        }
        if (level(player, perk.skill()) < perk.minLevel()) {
            return "skills.iaf.perk.needs_level";
        }
        if (perk.requires() != null && !learned(player).contains(perk.requires())) {
            return "skills.iaf.perk.needs_rank";
        }
        if (freePoints(player, perk.skill()) <= 0) {
            return "skills.iaf.perk.no_points";
        }
        return null;
    }

    /** The player picks a perk (told by their client): learned if allowed. */
    public static void learn(ServerPlayer player, String id) {
        Perk perk = Perk.byId(id);
        if (perk == null || cannotLearn(player, perk) != null) {
            return;
        }
        State state = player.getData(STATE.get());
        state.perks.add(perk.id());
        state.dirty = true;
        player.sendSystemMessage(Component.translatable("skills.iaf.perk.got", perkName(perk))
                .withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    /** Gives or takes perks without the rules (the operator's command). */
    public static void setPerk(ServerPlayer player, Perk perk, boolean learned) {
        State state = player.getData(STATE.get());
        if (learned) {
            state.perks.add(perk.id());
        } else {
            state.perks.remove(perk.id());
        }
        state.dirty = true;
    }

    public static Component perkName(Perk perk) {
        net.minecraft.network.chat.MutableComponent name = Component.translatable("perk.iaf." + perk.kind().key());
        return perk.ranked() ? name.append(" " + "I".repeat(Math.min(3, perk.rank())).replace("III", "III")) : name;
    }

    /** What death takes of an attribute at this level (share of all its experience); 1 % of the level's own below 6. */
    public static double deathLoss(int level) {
        if (level <= SAFE_LEVEL) {
            return 0.01;
        }
        return 0.02 + 0.08 * (level - SAFE_LEVEL) / (double) (MAX_LEVEL - SAFE_LEVEL);
    }

    private static void onDeath(LivingDeathEvent event) {
        // a foe slain teaches the hand that slew it
        if (event.getSource().getEntity() instanceof ServerPlayer killer && killer != event.getEntity()
                && net.picklejar.ignemadferrum.combat.Stamina.tires(event.getEntity())) {
            if (event.getSource().getDirectEntity() == killer) {
                gain(killer, Skill.forStyle(net.picklejar.ignemadferrum.combat.CombatData.weapon(killer.getMainHandItem()).style()), 15);
                gain(killer, Skill.WARFARE, 10);
            } else if (event.getSource().getDirectEntity() instanceof net.picklejar.ignemadferrum.entity.ThrownSpear) {
                gain(killer, Skill.POLEARM, 12);
            } else if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow) {
                gain(killer, Skill.BOW, 12);
            }
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        State state = player.getData(STATE.get());
        List<Component> lost = new ArrayList<>();
        for (Skill skill : ALL) {
            if (skill.category != Skill.Category.ATTRIBUTE) {
                continue;
            }
            double xp = state.xp[skill.ordinal()];
            int level = levelOf(xp);
            double next;
            if (level <= SAFE_LEVEL) {
                // next to nothing: a sliver of this level's progress, never the level itself
                next = xp - (xp - xpFor(level)) * deathLoss(level);
            } else {
                next = Math.max(xpFor(SAFE_LEVEL), xp * (1 - deathLoss(level)));
            }
            if (next < xp) {
                state.xp[skill.ordinal()] = next;
                int after = levelOf(next);
                lost.add(Component.translatable("skills.iaf.death_lost_one", name(skill),
                        String.format(java.util.Locale.ROOT, "%.0f", xp - next), after));
            }
        }
        state.dirty = true;
        if (!lost.isEmpty()) {
            net.minecraft.network.chat.MutableComponent text = Component.translatable("skills.iaf.death_lost");
            for (Component line : lost) {
                text.append("\n").append(line);
            }
            player.sendSystemMessage(text.withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    /** A hardy body takes wounds better. */
    private static void onHurt(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            event.setNewDamage((float) (event.getNewDamage() * woundTaken(player)));
        }
    }

    /** Wounds taken harden the body. */
    private static void onHurtPost(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && event.getHealthDamage() > 0) {
            // a wound teaches at most so much (a fall into the void or a /kill teaches nothing)
            if (!event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                gain(player, Skill.VITALITY, 3 * Math.min(8.0F, event.getHealthDamage()));
            }
        }
    }

    /** All the levels, for the command that reports them. */
    public static Map<Skill, Integer> levels(ServerPlayer player) {
        Map<Skill, Integer> map = new EnumMap<>(Skill.class);
        for (Skill skill : ALL) {
            map.put(skill, level(player, skill));
        }
        return map;
    }
}
