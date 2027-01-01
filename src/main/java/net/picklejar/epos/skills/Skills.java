package net.picklejar.epos.skills;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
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
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.Epos;
import net.picklejar.epos.api.EposEvents;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.Stamina;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.ThrownSpear;
import net.picklejar.epos.network.SkillsS2C;
import net.picklejar.epos.smithing.Heft;
import net.picklejar.epos.settings.Features;

public final class Skills {
    public static final int MAX_LEVEL = 20;
    public static final int SAFE_LEVEL = 6;
    private static final Skill[] ALL = Skill.values();
    private static final Identifier BODY = Identifier.fromNamespaceAndPath(Epos.MODID, "body");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Epos.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("skills",
            () -> AttachmentType.builder(State::new)
                    .serialize(RecordCodecBuilder.mapCodec(instance -> instance.group(
                            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).fieldOf("xp").forGetter(State::save),
                            Codec.STRING.listOf().optionalFieldOf("perks", List.of()).forGetter(state -> List.copyOf(state.perks)))
                            .apply(instance, State::of)))
                    .copyOnDeath().build());

    private static double[] clientXp = new double[ALL.length];
    private static Set<String> clientPerks = Set.of();

    static final class State {
        final double[] xp = new double[ALL.length];
        final Set<String> perks = new TreeSet<>();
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
            Map<String, Double> map = new TreeMap<>();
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

    public static double xpFor(int level) {
        return level <= 1 ? 0 : 120.0 * (level - 1) * (level - 1);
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

    public static int level(LivingEntity entity, Skill skill) {
        return entity instanceof Player player ? level(player, skill) : entity instanceof Person person ? person.build().level(skill) : 8;
    }

    public static boolean leveled(LivingEntity entity) {
        return entity instanceof Player || entity instanceof Person;
    }

    public static double progress(LivingEntity entity, Skill skill) {
        return (level(entity, skill) - 1) / (double) (MAX_LEVEL - 1);
    }

    public static void gain(Player player, Skill skill, double amount) {
        if (!Features.on(Features.Feature.SKILLS)) {
            return;
        }
        if (!(player instanceof ServerPlayer server) || amount <= 0 || !skill.active || server.isSpectator()) {
            return;
        }
        var xpEvent = NeoForge.EVENT_BUS.post(new EposEvents.SkillXp(player, skill.name().toLowerCase(Locale.ROOT), amount));
        if (xpEvent.isCanceled() || xpEvent.amount() <= 0) {
            return;
        }
        amount = xpEvent.amount();
        State state = server.getData(STATE.get());
        int before = levelOf(state.xp[skill.ordinal()]);
        state.xp[skill.ordinal()] = Math.min(xpFor(MAX_LEVEL) * 1.5, state.xp[skill.ordinal()] + amount);
        state.dirty = true;
        int after = levelOf(state.xp[skill.ordinal()]);
        if (after > before) {
            Guide.did(server, "skill_up");
            server.sendSystemMessage(Component.translatable("skills.epos.level_up", name(skill), after)
                    .withStyle(ChatFormatting.GOLD));
            server.level().playSound(null, server.getX(), server.getY(), server.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4F, 1.4F);
        }
    }

    public static void addRaw(ServerPlayer player, Skill skill, double amount) {
        State state = player.getData(STATE.get());
        state.xp[skill.ordinal()] = Math.min(xpFor(MAX_LEVEL) * 1.5, state.xp[skill.ordinal()] + amount);
        state.dirty = true;
    }

    public static void set(ServerPlayer player, Skill skill, int level) {
        State state = player.getData(STATE.get());
        state.xp[skill.ordinal()] = xpFor(Math.clamp(level, 1, MAX_LEVEL));
        state.dirty = true;
    }

    public static Component name(Skill skill) {
        return Component.translatable("skills.epos." + skill.id());
    }

    private static void markDirty(Player player) {
        if (player instanceof ServerPlayer server) {
            server.getData(STATE.get()).dirty = true;
        }
    }

    public static void receive(float[] xp, String[] perks) {
        clientPerks = Set.of(perks);
        double[] next = new double[ALL.length];
        for (int i = 0; i < Math.min(xp.length, next.length); i++) {
            next[i] = xp[i];
        }
        clientXp = next;
    }

    private static void grow(ServerPlayer player) {
        AttributeInstance scale = player.getAttribute(Attributes.SCALE);
        if (scale == null) {
            return;
        }
        if (Features.on(Features.Feature.SKILLS)) {
            scale.addOrUpdateTransientModifier(new AttributeModifier(BODY, Build.size(level(player, Skill.STRENGTH), level(player, Skill.VITALITY)) - 1,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else {
            scale.removeModifier(BODY);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        State state = player.getData(STATE.get());
        if (player.tickCount % 20 == 0) {
            double weight = Wounds.wornStats(player).weight();
            if (weight > Wounds.BURDEN_AT * 0.5 && player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 || weight > 0 && player.isSprinting()) {
                gain(player, Skill.STRENGTH, weight / 40.0);
            }
        }
        if (state.dirty && player.tickCount % 10 == 0) {
            state.dirty = false;
            grow(player);
            float[] xp = new float[ALL.length];
            for (int i = 0; i < xp.length; i++) {
                xp[i] = (float) state.xp[i];
            }
            PacketDistributor.sendToPlayer(player, new SkillsS2C(xp, state.perks.toArray(String[]::new)));
            net.picklejar.epos.knowledge.KnowledgeSources.fire(player, net.picklejar.epos.knowledge.KnowledgeSources.SKILL_LEVEL, null);
        }
    }

    public static void landed(LivingEntity attacker, int style, double damage) {
        if (attacker instanceof Player player) {
            gain(player, Skill.forStyle(style), 6 + 2 * damage);
            gain(player, Skill.STRENGTH, 2 + damage);
            gain(player, Skill.WARFARE, 4);
            gain(player, Skill.AGILITY, 1);
        }
    }

    public static void guarded(LivingEntity defender, int style, boolean perfect) {
        if (defender instanceof Player player) {
            gain(player, Skill.WARFARE, perfect ? 10 : 4);
            gain(player, Skill.forStyle(style), perfect ? 5 : 3);
            gain(player, perfect ? Skill.AGILITY : Skill.STRENGTH, perfect ? 4 : 1.5);
        }
    }

    public static void dodged(Player player) {
        gain(player, Skill.AGILITY, 8);
        gain(player, Skill.WARFARE, 2);
    }

    public static void shot(LivingEntity shooter, double distance) {
        if (shooter instanceof Player player) {
            gain(player, Skill.BOW, 8 + distance * 0.3);
            gain(player, Skill.AGILITY, 2);
        }
    }

    public static void thrown(LivingEntity thrower, double distance) {
        if (thrower instanceof Player player) {
            gain(player, Skill.POLEARM, 6 + distance * 0.3);
            gain(player, Skill.STRENGTH, 2);
        }
    }

    public static void spent(Player player, double stamina) {
        gain(player, Skill.VITALITY, stamina * 0.15);
    }

    public static double meleeDamage(LivingEntity attacker, int style, net.minecraft.world.item.ItemStack weapon) {
        double heavy = weapon.isEmpty() ? 1 : Heft.heavy(weapon);
        return meleeDamage(attacker, style, heavy) * Heft.damage(attacker, weapon);
    }

    public static double swingTime(LivingEntity attacker, net.minecraft.world.item.ItemStack weapon) {
        if (!leveled(attacker) || weapon.isEmpty()) {
            return 1.0;
        }
        double heavy = Heft.heavy(weapon);
        double body = heavy * progress(attacker, Skill.STRENGTH) + (1 - heavy) * progress(attacker, Skill.AGILITY);
        double skill = progress(attacker, Skill.forStyle(net.picklejar.epos.combat.Swing.style(weapon)));
        return (1.16 - 0.3 * skill) * (1.05 - 0.12 * body) * Heft.time(attacker, weapon);
    }

    public static double meleeDamage(LivingEntity attacker, int style) {
        return meleeDamage(attacker, style, 1.0);
    }

    public static double bodyBlow(double body) {
        return 0.93 + 0.3 * body;
    }

    private static double meleeDamage(LivingEntity attacker, int style, double heavy) {
        if (!leveled(attacker)) {
            return 1.0;
        }
        Skill skill = Skill.forStyle(style);
        double weapon = 0.6 + 0.9 * progress(attacker, skill);
        double body = heavy * progress(attacker, Skill.STRENGTH) + (1 - heavy) * progress(attacker, Skill.AGILITY);
        return weapon * bodyBlow(body) * (1 + 0.05 * perks(attacker, Perk.Kind.HEAVY_HAND))
                * (1 + 0.05 * perks(attacker, Perk.Kind.DRILL, skill)) * (1 + 0.08 * perks(attacker, Perk.Kind.POWER, skill));
    }

    public static double againstArmour(LivingEntity attacker, int style, boolean armoured) {
        Skill skill = Skill.forStyle(style);
        return armoured ? 1 + 0.15 * perks(attacker, Perk.Kind.ARMOUR_BREAKER, skill)
                : 1 + 0.15 * perks(attacker, Perk.Kind.FLESH_HUNTER, skill);
    }

    public static double swingCost(LivingEntity attacker, int style) {
        if (!leveled(attacker)) {
            return 1.0;
        }
        Skill skill = Skill.forStyle(style);
        return (1.3 - 0.55 * progress(attacker, skill)) * (1 - 0.15 * perks(attacker, Perk.Kind.ECONOMY, skill));
    }

    public static int perfectWindow(LivingEntity defender) {
        if (!leveled(defender)) {
            return 6;
        }
        return (int) Math.round(3 + 3.5 * progress(defender, Skill.WARFARE) + 1.5 * progress(defender, Skill.AGILITY))
                + perks(defender, Perk.Kind.QUICK_REFLEXES);
    }

    public static double blockCost(LivingEntity defender) {
        return blockCost(defender, -1);
    }

    public static double blockCost(LivingEntity defender, int style) {
        if (!leveled(defender)) {
            return 1.0;
        }
        double cost = 1.25 - 0.25 * progress(defender, Skill.WARFARE) - 0.12 * progress(defender, Skill.STRENGTH);
        cost *= (1 - 0.1 * perks(defender, Perk.Kind.IRON_GUARD)) * (1 - 0.1 * perks(defender, Perk.Kind.BEAR_GRIP));
        if (style >= 0) {
            cost *= 1 - 0.1 * perks(defender, Perk.Kind.WARD, Skill.forStyle(style));
        }
        return cost;
    }

    public static double dodgeCost(LivingEntity entity) {
        return leveled(entity)
                ? (1.2 - 0.35 * progress(entity, Skill.AGILITY)) * (1 - 0.15 * perks(entity, Perk.Kind.LIGHT_FEET)) * (1 - 0.2 * perks(entity, Perk.Kind.EVASION)) : 1.0;
    }

    public static double staminaPool(LivingEntity entity) {
        return leveled(entity) ? 85 + 4 * (level(entity, Skill.VITALITY) - 1) : 100;
    }

    public static double woundTaken(LivingEntity entity) {
        return leveled(entity)
                ? (1.08 - 0.33 * progress(entity, Skill.VITALITY)) * (1 - 0.05 * perks(entity, Perk.Kind.THICK_SKIN)) : 1.0;
    }

    public static double knockPoint(LivingEntity entity) {
        return 0.2 - 0.15 * progress(entity, Skill.VITALITY);
    }

    public static double carryFactor(LivingEntity entity) {
        return leveled(entity)
                ? (0.9 + 0.7 * progress(entity, Skill.STRENGTH)) * (1 + 0.15 * perks(entity, Perk.Kind.MULE)) : 1.0;
    }

    public static double bowDamage(LivingEntity shooter) {
        if (!leveled(shooter)) {
            return 1.0;
        }
        return (0.65 + 0.5 * progress(shooter, Skill.BOW)) * (0.95 + 0.15 * progress(shooter, Skill.STRENGTH))
                * (1 + 0.08 * perks(shooter, Perk.Kind.DRAW)) * (1 + 0.1 * perks(shooter, Perk.Kind.MIGHTY_DRAW));
    }

    public static double bowSway(LivingEntity shooter) {
        return shooter instanceof Player
                ? (2.0 - 1.2 * progress(shooter, Skill.BOW) - 0.45 * progress(shooter, Skill.AGILITY))
                        * (1 - 0.15 * perks(shooter, Perk.Kind.ARCHERS_EYE)) * (1 - 0.25 * perks(shooter, Perk.Kind.STEADY_HAND))
                : 1.0;
    }

    public static Set<String> learned(Player player) {
        return player.level().isClientSide() ? clientPerks : player.getData(STATE.get()).perks;
    }

    public static boolean active(LivingEntity entity, Perk perk) {
        return entity instanceof Player player && learned(player).contains(perk.id()) && level(player, perk.skill()) >= perk.minLevel();
    }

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

    public static int points(Player player, Skill skill) {
        return level(player, skill) / 2;
    }

    public static int freePoints(Player player, Skill skill) {
        int spent = 0;
        for (Perk perk : Perk.of(skill)) {
            if (learned(player).contains(perk.id())) {
                spent++;
            }
        }
        return Math.max(0, points(player, skill) - spent);
    }

    public static String cannotLearn(Player player, Perk perk) {
        if (learned(player).contains(perk.id())) {
            return "skills.epos.perk.learned";
        }
        Perk other = perk.alternative();
        if (other != null && learned(player).contains(other.id())) {
            return "skills.epos.perk.chosen_other";
        }
        if (level(player, perk.skill()) < perk.minLevel()) {
            return "skills.epos.perk.needs_level";
        }
        if (perk.requires() != null && !learned(player).contains(perk.requires())) {
            return "skills.epos.perk.needs_rank";
        }
        if (freePoints(player, perk.skill()) <= 0) {
            return "skills.epos.perk.no_points";
        }
        return null;
    }

    public static void learn(ServerPlayer player, String id) {
        Perk perk = Perk.byId(id);
        if (perk == null || cannotLearn(player, perk) != null) {
            return;
        }
        State state = player.getData(STATE.get());
        state.perks.add(perk.id());
        state.dirty = true;
        player.sendSystemMessage(Component.translatable("skills.epos.perk.got", perkName(perk))
                .withStyle(ChatFormatting.GOLD));
    }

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
        MutableComponent name = Component.translatable("perk.epos." + perk.kind().key());
        return perk.ranked() ? name.append(" " + "I".repeat(Math.min(3, perk.rank())).replace("III", "III")) : name;
    }

    public static double deathLoss(int level) {
        if (level <= SAFE_LEVEL) {
            return 0.01;
        }
        return 0.02 + 0.08 * (level - SAFE_LEVEL) / (double) (MAX_LEVEL - SAFE_LEVEL);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer killer && killer != event.getEntity()
                && Stamina.tires(event.getEntity())) {
            if (event.getSource().getDirectEntity() == killer) {
                gain(killer, Skill.forStyle(CombatData.weapon(killer.getMainHandItem()).style()), 15);
                gain(killer, Skill.WARFARE, 10);
            } else if (event.getSource().getDirectEntity() instanceof ThrownSpear) {
                gain(killer, Skill.POLEARM, 12);
            } else if (event.getSource().getDirectEntity() instanceof AbstractArrow) {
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
                next = xp - (xp - xpFor(level)) * deathLoss(level);
            } else {
                next = Math.max(xpFor(SAFE_LEVEL), xp * (1 - deathLoss(level)));
            }
            if (next < xp) {
                state.xp[skill.ordinal()] = next;
                int after = levelOf(next);
                lost.add(Component.translatable("skills.epos.death_lost_one", name(skill),
                        String.format(Locale.ROOT, "%.0f", xp - next), after));
            }
        }
        state.dirty = true;
        if (!lost.isEmpty()) {
            MutableComponent text = Component.translatable("skills.epos.death_lost");
            for (Component line : lost) {
                text.append("\n").append(line);
            }
            player.sendSystemMessage(text.withStyle(ChatFormatting.GRAY));
        }
    }

    private static void onHurt(LivingDamageEvent.Pre event) {
        if (leveled(event.getEntity()) && !event.getEntity().level().isClientSide()) {
            event.setNewDamage((float) (event.getNewDamage() * woundTaken(event.getEntity())));
        }
    }

    private static void onHurtPost(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && event.getHealthDamage() > 0) {
            if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                gain(player, Skill.VITALITY, 3 * Math.min(8.0F, event.getHealthDamage()));
            }
        }
    }

    public static Map<Skill, Integer> levels(ServerPlayer player) {
        Map<Skill, Integer> map = new EnumMap<>(Skill.class);
        for (Skill skill : ALL) {
            map.put(skill, level(player, skill));
        }
        return map;
    }
}
