package net.picklejar.ignemadferrum.guide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.GuideS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Skills;

public final class Guide {
    private record State(boolean skipped, Set<String> rewarded) {
        static final State NEW = new State(false, Set.of());
        static final MapCodec<State> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("skipped", false).forGetter(State::skipped),
                Codec.STRING.listOf().optionalFieldOf("rewarded", List.of()).forGetter(state -> List.copyOf(state.rewarded)))
                .apply(instance, (skipped, rewarded) -> new State(skipped, Set.copyOf(rewarded))));
    }

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("guide",
            () -> AttachmentType.builder(() -> State.NEW).serialize(State.CODEC).copyOnDeath().build());
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, IgnemAdFerrum.MODID);
    private static final Supplier<ActionTrigger> ACTION = TRIGGERS.register("action", ActionTrigger::new);

    private Guide() {
    }

    public static void register(IEventBus modEventBus) {
        Hints.register(ATTACHMENT_TYPES);
        Travels.register(ATTACHMENT_TYPES);
        ATTACHMENT_TYPES.register(modEventBus);
        TRIGGERS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> {
            event.addListener(GuideQuest.Loader.ID, new GuideQuest.Loader());
            event.addListener(Hints.Loader.ID, new Hints.Loader());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (!event.isEndConquered()) {
                did(event.getEntity(), "died");
            }
        });
        NeoForge.EVENT_BUS.addListener((AdvancementEvent.AdvancementProgressEvent event) -> {
            if (event.getProgressType() == AdvancementEvent.AdvancementProgressEvent.ProgressType.GRANT
                    && event.getAdvancementProgress().isDone() && event.getEntity() instanceof ServerPlayer player && GuideQuest.uses(event.getAdvancement().id())) {
                update(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                event.getPlayerList().getPlayers().forEach(Guide::update);
            }
        });
        NeoForge.EVENT_BUS.addListener(GuideCommands::register);
    }

    public static void action(ServerPlayer player, Identifier action) {
        ACTION.get().fire(player, action);
        Hints.action(player, action);
    }

    public static void did(LivingEntity who, String what) {
        if (who instanceof ServerPlayer player && player.connection != null) {
            action(player, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, what));
        }
    }

    private static AdvancementHolder advancement(ServerPlayer player, GuideQuest.Step step) {
        return player.level().getServer().getAdvancements().get(step.advancement());
    }

    private record Built(GuideQuest quest, GuideS2C.Quest sent, boolean done) {
    }

    public static void update(ServerPlayer player) {
        if (player.connection == null) {
            return;
        }
        Hints.update(player);
        State state = player.getData(STATE.get());
        boolean tutorialOff = !Features.on(Features.Feature.GUIDE) || state.skipped();
        Map<String, List<Built>> chains = new LinkedHashMap<>();
        for (GuideQuest quest : GuideQuest.all()) {
            if (quest.tutorial() && tutorialOff) {
                continue;
            }
            List<GuideS2C.Step> steps = new ArrayList<>();
            boolean done = true;
            String info = quest.info();
            for (GuideQuest.Step step : quest.steps()) {
                AdvancementHolder advancement = advancement(player, step);
                if (advancement != null) {
                    var progress = player.getAdvancements().getOrStartProgress(advancement);
                    boolean have = progress.isDone();
                    List<GuideS2C.Part> parts = new ArrayList<>();
                    for (GuideQuest.Part part : step.parts()) {
                        boolean got = have || !part.criteria().isEmpty() && part.criteria().stream().anyMatch(name -> {
                            var criterion = progress.getCriterion(name);
                            return criterion != null && criterion.isDone();
                        });
                        parts.add(new GuideS2C.Part(part.text(), got));
                    }
                    if (!have && done && !step.info().isEmpty()) {
                        info = step.info();
                    }
                    steps.add(new GuideS2C.Step(step.text(), have, List.copyOf(parts)));
                    done &= have;
                }
            }
            if (steps.isEmpty()) {
                continue;
            }
            boolean chained = !quest.chain().isEmpty();
            String title = chained ? chainTitle(quest.chain()) : quest.title();
            GuideS2C.Quest sent = new GuideS2C.Quest(title, chained ? quest.title() : "", steps,
                    quest.skill() == null ? "" : quest.skill().id(), (float) quest.xp(), info);
            chains.computeIfAbsent(chained ? quest.chain() : quest.id().toString(), key -> new ArrayList<>()).add(new Built(quest, sent, done));
        }
        List<GuideS2C.Quest> quests = new ArrayList<>();
        Set<String> hidden = new LinkedHashSet<>();
        boolean anyTutorial = false;
        boolean tutorialDone = true;
        for (List<Built> stages : chains.values()) {
            boolean earlier = true;
            Built current = null;
            Set<String> seen = new LinkedHashSet<>();
            for (Built stage : stages) {
                if (stage.quest().tutorial()) {
                    anyTutorial = true;
                    tutorialDone &= stage.done();
                }
                if (current != null) {
                    hidden.add(stage.quest().info());
                    continue;
                }
                seen.add(stage.quest().info());
                if (stage.done() && earlier) {
                    state = reward(player, state, stage.quest());
                } else {
                    current = stage;
                }
                earlier &= stage.done();
            }
            hidden.removeAll(seen);
            quests.add((current != null ? current : stages.getLast()).sent());
        }
        hidden.remove("");
        PacketDistributor.sendToPlayer(player, new GuideS2C(state.skipped(), quests, List.copyOf(hidden)));
        if (anyTutorial && tutorialDone) {
            did(player, "guide_finished");
        }
    }

    private static String chainTitle(String chain) {
        Identifier id = Identifier.parse(chain);
        return "guide." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    private static State reward(ServerPlayer player, State state, GuideQuest quest) {
        if (state.rewarded().contains(quest.id().toString())) {
            return state;
        }
        Set<String> rewarded = new TreeSet<>(state.rewarded());
        rewarded.add(quest.id().toString());
        State now = new State(state.skipped(), Set.copyOf(rewarded));
        player.setData(STATE.get(), now);
        if (quest.skill() != null) {
            Skills.gain(player, quest.skill(), quest.xp());
        }
        return now;
    }

    static void skip(ServerPlayer player, boolean skipped) {
        player.setData(STATE.get(), new State(skipped, player.getData(STATE.get()).rewarded()));
        update(player);
    }

    static boolean finish(ServerPlayer player, Identifier id) {
        boolean any = false;
        for (GuideQuest quest : GuideQuest.all()) {
            if (id != null && !quest.id().equals(id)) {
                continue;
            }
            for (GuideQuest.Step step : quest.steps()) {
                AdvancementHolder advancement = advancement(player, step);
                if (advancement != null) {
                    advancement.value().criteria().keySet().forEach(name -> player.getAdvancements().award(advancement, name));
                    any = true;
                }
            }
        }
        update(player);
        return any;
    }

    static void reset(ServerPlayer player) {
        for (GuideQuest quest : GuideQuest.all()) {
            for (GuideQuest.Step step : quest.steps()) {
                AdvancementHolder advancement = advancement(player, step);
                if (advancement != null && advancement.value().display().isEmpty()) {
                    advancement.value().criteria().keySet().forEach(name -> player.getAdvancements().revoke(advancement, name));
                }
            }
        }
        Hints.reset(player);
        skip(player, false);
    }
}
