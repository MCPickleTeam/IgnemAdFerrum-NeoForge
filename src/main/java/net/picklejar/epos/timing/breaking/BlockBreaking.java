package net.picklejar.epos.timing.breaking;

import net.picklejar.epos.wood.Woodwork;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.Exposure;
import net.picklejar.epos.combat.Stamina;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.fire.EmberBlock;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.BreakS2C;
import net.picklejar.epos.registry.ModSounds;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.guide.Guide;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.Block;

public final class BlockBreaking {
    private record Rule(String what, double health, String kind, boolean timed) {
    }

    private record Blow(ResourceKey<Level> level, BlockPos pos, BlockState state, long start, int ticks) {
    }

    private static final class Damage {
        float done;
        long last;
    }

    public static final TagKey<Block> HURTS_BARE_HAND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Epos.MODID, "hurts_bare_hand"));

    public static boolean bareHanded(net.minecraft.world.item.ItemStack held) {
        return held.isEmpty() || !held.has(net.minecraft.core.component.DataComponents.TOOL)
                && !net.picklejar.epos.combat.CombatData.isWeapon(held);
    }
    public static final ResourceKey<DamageType> BARE_HAND = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "bare_hand"));

    private static final Map<UUID, Blow> BLOWS = ServerState.perServer(new HashMap<>());
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Damage>> DAMAGE = ServerState.perServer(new HashMap<>());
    private static volatile List<Rule> rules = List.of();

    private BlockBreaking() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(Identifier.fromNamespaceAndPath(Epos.MODID, "break_rules"), new Loader()));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(Identifier.fromNamespaceAndPath(Epos.MODID, "no_damage_rules"), new NoDamage.Loader()));
        NeoForge.EVENT_BUS.addListener(BlockBreaking::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> BLOWS.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getSource().is(BARE_HAND)) {
                Guide.did(event.getEntity(), "bare_hand_death");
            }
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()) {
                if (tired(player)) {
                    event.setCanceled(true);
                } else {
                    Stamina.spend(player, ModConfigs.getTiming().getBreakStaminaPerPlace());
                }
            }
        });
    }

    public static boolean enabled() {
        return ModConfigs.getTiming().isEnabled() && ModConfigs.getTiming().isBreakingEnabled();
    }

    private static Rule rule(BlockState state) {
        for (Rule rule : rules) {
            if (NoDamage.is(state, rule.what())) {
                return rule;
            }
        }
        return null;
    }

    public static boolean timed(Level level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0) {
            return false;
        }
        Rule rule = rule(state);
        return rule == null || rule.timed();
    }

    private static double health(Level level, BlockPos pos, BlockState state) {
        Rule rule = rule(state);
        if (rule != null && rule.health() > 0) {
            return rule.health();
        }
        double own = state.getDestroySpeed(level, pos) * ModConfigs.getTiming().getBreakHealthPerHardness();
        return rule == null || rule.kind() == null ? own
                : Math.max(own, ModConfigs.getTiming().getBreakingHealth().getOrDefault(rule.kind(), 0.0));
    }

    public static boolean tired(ServerPlayer player) {
        return Stamina.winded(player) || Stamina.current(player) < ModConfigs.getTiming().getBreakStaminaPerBlow() * ModConfigs.getTiming().getBreakMinPartial();
    }

    private static double strength(ServerPlayer player) {
        return Skills.level(player, Skill.STRENGTH) * ModConfigs.getTiming().getBreakStrengthPerLevel();
    }

    private static double power(ServerPlayer player, BlockState state) {
        var timing = ModConfigs.getTiming();
        ItemStack tool = player.getMainHandItem();
        double power = Math.max(1, tool.getDestroySpeed(state) * net.picklejar.epos.combat.WeaponWear.holds(tool)) * timing.getBreakPowerPerSpeed();
        if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
            power *= timing.getBreakWrongToolFactor();
        }
        return power * (1 + strength(player)) * Stamina.attackMultiplier(player);
    }

    private static int ticks(ServerPlayer player) {
        return Math.max(4, (int) Math.round(ModConfigs.getTiming().getBreakSwingTicks()
                * ModConfigs.getTiming().getBreakingMultiplier() * (1 - Math.min(0.5, strength(player))) * Exposure.work(player)));
    }

    public static void start(ServerPlayer player, BlockPos pos) {
        if (!enabled()) {
            PacketDistributor.sendToPlayer(player, new BreakS2C(pos, 0, false, true));
            return;
        }
        if (player.isCreative() || player.isSpectator() || !player.isWithinBlockInteractionRange(pos, 1.0)
                || !player.level().mayInteract(player, pos)) {
            PacketDistributor.sendToPlayer(player, new BreakS2C(pos, 0, false, false));
            return;
        }
        BlockState state = player.level().getBlockState(pos);
        if (!timed(player.level(), pos, state)) {
            PacketDistributor.sendToPlayer(player, new BreakS2C(pos, 0, false, true));
            return;
        }
        if (tired(player)) {
            PacketDistributor.sendToPlayer(player, new BreakS2C(pos, -1, false, false));
            return;
        }
        int ticks = ticks(player);
        BLOWS.put(player.getUUID(), new Blow(player.level().dimension(), pos.immutable(), state, player.level().getGameTime(), ticks));
        PacketDistributor.sendToPlayer(player, new BreakS2C(pos, ticks, false, false, NoDamage.stops(player, state)));
    }

    public static void forget(ServerPlayer player) {
        BLOWS.remove(player.getUUID());
    }

    public static void stop(ServerPlayer player) {
        Blow blow = BLOWS.remove(player.getUUID());
        if (blow == null) {
            return;
        }
        double part = (player.level().getGameTime() - blow.start()) / (double) blow.ticks();
        if (part >= ModConfigs.getTiming().getBreakMinPartial()) {
            strike(player, blow, Math.min(1, part));
        }
    }

    private static int breakerId(BlockPos pos) {
        return Integer.MIN_VALUE + (int) (pos.asLong() & 0x3FFFFFFF);
    }

    private static void thud(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, double part) {
        var sound = state.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) * (float) (0.3 + 0.3 * part), sound.getPitch() * 0.5F);
        hurtFist(player, level, state, part);
    }

    private static void hurtFist(ServerPlayer player, ServerLevel level, BlockState state, double part) {
        if (ModConfigs.getTiming().isBreakingBareHandHurts() && bareHanded(player.getMainHandItem()) && state.is(HURTS_BARE_HAND)) {
            float hurt = (float) (ModConfigs.getTiming().getBreakBareHandDamage() * part);
            if (hurt > 0) {
                player.hurtServer(level, level.damageSources().source(BARE_HAND), hurt);
            }
            if (player.getRandom().nextDouble() < ModConfigs.getTiming().getBreakBareHandBruiseChance() * part) {
                Wounds.bruise(player, Wounds.ARMS);
            }
            Guide.did(player, "bare_hand");
        }
    }

    private static boolean strike(ServerPlayer player, Blow blow, double part) {
        ServerLevel level = (ServerLevel) player.level();
        BlockState state = level.getBlockState(blow.pos());
        if (state.getBlock() != blow.state().getBlock()) {
            return true;
        }
        state = EmberBlock.beneath(level, blow.pos(), state);
        if (NoDamage.stops(player, state)) {
            thud(player, level, blow.pos(), state, part);
            return false;
        }
        Stamina.spend(player, ModConfigs.getTiming().getBreakStaminaPerBlow() * part);
        var sound = state.getSoundType(level, blow.pos(), player);
        level.playSound(null, blow.pos(), sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) * (float) (0.4 + 0.6 * part), sound.getPitch() * 0.8F);
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && player.getMainHandItem().getDestroySpeed(state) > 1) {
            level.playSound(null, blow.pos(), ModSounds.PICKAXE_RING.get(), SoundSource.BLOCKS, (float) (0.4 + 0.6 * part),
                    0.94F + 0.12F * player.getRandom().nextFloat());
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE) && Woodwork.isAxe(player.getMainHandItem())) {
            Woodwork.knock(level, blow.pos(), (float) (0.4 + 0.5 * part));
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), blow.pos().getX() + 0.5, blow.pos().getY() + 0.5,
                blow.pos().getZ() + 0.5, (int) (3 + 5 * part), 0.3, 0.3, 0.3, 0.05);
        hurtFist(player, level, state, part);
        Damage damage = DAMAGE.computeIfAbsent(level.dimension(), key -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(blow.pos().asLong(), key -> new Damage());
        damage.done += (float) (power(player, state) * part);
        damage.last = level.getGameTime();
        double health = health(level, blow.pos(), state);
        if (damage.done >= health) {
            DAMAGE.get(level.dimension()).remove(blow.pos().asLong());
            level.destroyBlockProgress(breakerId(blow.pos()), blow.pos(), -1);
            if (player.gameMode.destroyBlock(blow.pos())) {
                Skills.gain(player, Skill.STRENGTH, ModConfigs.getTiming().getWorkExperience() * Math.min(3, health / 40));
            }
            return true;
        }
        level.destroyBlockProgress(breakerId(blow.pos()), blow.pos(), Math.min(9, (int) (damage.done / health * 10)));
        return false;
    }

    private static void onTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (!BLOWS.isEmpty()) {
            Iterator<Map.Entry<UUID, Blow>> blows = BLOWS.entrySet().iterator();
            List<Map.Entry<UUID, Blow>> again = new ArrayList<>();
            while (blows.hasNext()) {
                var entry = blows.next();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                Blow blow = entry.getValue();
                if (player == null || player.level().dimension() != blow.level() || !player.isWithinBlockInteractionRange(blow.pos(), 1.5)) {
                    blows.remove();
                    if (player != null) {
                        PacketDistributor.sendToPlayer(player, new BreakS2C(blow.pos(), 0, false, false));
                    }
                    continue;
                }
                if (player.level().getGameTime() - blow.start() >= blow.ticks()) {
                    boolean broken = strike(player, blow, 1);
                    blows.remove();
                    if (broken) {
                        PacketDistributor.sendToPlayer(player, new BreakS2C(blow.pos(), 0, true, false));
                    } else if (tired(player)) {
                        PacketDistributor.sendToPlayer(player, new BreakS2C(blow.pos(), -1, true, false));
                    } else {
                        again.add(Map.entry(entry.getKey(), new Blow(blow.level(), blow.pos(), blow.state(), player.level().getGameTime(), ticks(player))));
                        PacketDistributor.sendToPlayer(player, new BreakS2C(blow.pos(), ticks(player), true, false, NoDamage.stops(player, blow.state())));
                    }
                }
            }
            again.forEach(entry -> BLOWS.put(entry.getKey(), entry.getValue()));
        }
        if (server.getTickCount() % 20 != 0 || DAMAGE.isEmpty()) {
            return;
        }
        long heal = ModConfigs.getTiming().getBreakHealSeconds() * 20L;
        for (var levelEntry : DAMAGE.entrySet()) {
            ServerLevel level = server.getLevel(levelEntry.getKey());
            var iterator = levelEntry.getValue().long2ObjectEntrySet().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                if (level == null || level.getGameTime() - entry.getValue().last >= heal) {
                    if (level != null) {
                        BlockPos pos = BlockPos.of(entry.getLongKey());
                        level.destroyBlockProgress(breakerId(pos), pos, -1);
                    }
                    iterator.remove();
                }
            }
        }
    }

    static final class Loader extends SimplePreparableReloadListener<List<Rule>> {
        private static final String FOLDER = "epos_timers/break";

        @Override
        protected List<Rule> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Rule> found = new ArrayList<>();
            resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    double health = json.has("health") ? json.get("health").getAsDouble() : 0;
                    String kind = json.has("kind") ? json.get("kind").getAsString() : null;
                    boolean timed = !json.has("timed") || json.get("timed").getAsBoolean();
                    NoDamage.names(json.get("blocks")).forEach(one -> found.add(new Rule(one, health, kind, timed)));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad break rule " + file + ": " + exception.getMessage());
                }
            });
            found.sort((a, b) -> Boolean.compare(a.what().startsWith("#"), b.what().startsWith("#")));
            return found;
        }

        @Override
        protected void apply(List<Rule> loaded, ResourceManager resources, ProfilerFiller profiler) {
            rules = List.copyOf(loaded);
        }
    }
}
