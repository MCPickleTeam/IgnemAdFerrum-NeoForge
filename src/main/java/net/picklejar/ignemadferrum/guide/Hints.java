package net.picklejar.ignemadferrum.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.HintsS2C;

public final class Hints {
    private static final List<String> KINDS = List.of("pickup", "craft", "use_block", "break_block");

    private record Match(String kind, String what, HintsS2C.Hint hint) {
        boolean item(ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }
            if (what.startsWith("#")) {
                return stack.is(TagKey.create(Registries.ITEM, Identifier.parse(what.substring(1))));
            }
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(what);
        }

        boolean block(BlockState state) {
            if (what.startsWith("#")) {
                Identifier tag = Identifier.parse(what.substring(1));
                return state.is(TagKey.create(Registries.BLOCK, tag)) || item(new ItemStack(state.getBlock().asItem()));
            }
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(what);
        }
    }

    private static volatile Map<Identifier, List<HintsS2C.Hint>> byAction = Map.of();
    private static volatile List<Match> matches = List.of();
    private static volatile Map<Identifier, HintsS2C.Hint> byId = Map.of();
    private static Supplier<AttachmentType<List<Identifier>>> seen;

    private Hints() {
    }

    static void register(DeferredRegister<AttachmentType<?>> types) {
        seen = types.register("hints", () -> AttachmentType.<List<Identifier>>builder(() -> List.of())
                .serialize(Identifier.CODEC.listOf().fieldOf("seen")).copyOnDeath().build());
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Post event) -> {
            if (event.getPlayer() instanceof ServerPlayer player) {
                fire(player, "pickup", match -> match.item(event.getOriginalStack()));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemCraftedEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                fire(player, "craft", match -> match.item(event.getCrafting()));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                BlockState state = event.getLevel().getBlockState(event.getPos());
                fire(player, "use_block", match -> match.block(state));
            }
        });
        NeoForge.EVENT_BUS.addListener((BreakBlockEvent event) -> {
            if (event.getPlayer() instanceof ServerPlayer player) {
                fire(player, "break_block", match -> match.block(event.getState()));
            }
        });
    }

    private static void fire(ServerPlayer player, String kind, Predicate<Match> test) {
        for (Match match : matches) {
            if (match.kind().equals(kind) && !seen(player, match.hint().id()) && test.test(match)) {
                show(player, match.hint());
            }
        }
    }

    private static boolean seen(ServerPlayer player, Identifier id) {
        return player.getData(seen.get()).contains(id);
    }

    private static void show(ServerPlayer player, HintsS2C.Hint hint) {
        List<Identifier> now = new ArrayList<>(player.getData(seen.get()));
        if (!now.contains(hint.id())) {
            now.add(hint.id());
            player.setData(seen.get(), List.copyOf(now));
        }
        PacketDistributor.sendToPlayer(player, new HintsS2C(true, List.of(hint)));
    }

    static void action(ServerPlayer player, Identifier action) {
        for (HintsS2C.Hint hint : byAction.getOrDefault(action, List.of())) {
            if (!seen(player, hint.id())) {
                show(player, hint);
            }
        }
    }

    static Collection<Identifier> ids() {
        return byId.keySet();
    }

    static List<Identifier> seenBy(ServerPlayer player) {
        return player.getData(seen.get());
    }

    static boolean force(ServerPlayer player, Identifier id) {
        HintsS2C.Hint hint = byId.get(id);
        if (hint == null) {
            return false;
        }
        show(player, hint);
        return true;
    }

    static void markAll(ServerPlayer player) {
        player.setData(seen.get(), List.copyOf(byId.keySet()));
        update(player);
    }

    static void update(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new HintsS2C(false,
                player.getData(seen.get()).stream().filter(byId::containsKey).map(byId::get).toList()));
    }

    static void reset(ServerPlayer player) {
        player.setData(seen.get(), List.of());
        update(player);
    }

    private record Loaded(Map<Identifier, List<HintsS2C.Hint>> byAction, List<Match> matches) {
    }

    static final class Loader extends SimplePreparableReloadListener<Loaded> {
        static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hints");
        private static final String FOLDER = "hints";

        @Override
        protected Loaded prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, List<HintsS2C.Hint>> found = new HashMap<>();
            List<Match> matched = new ArrayList<>();
            resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                String path = file.getPath();
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (json.has("enabled") && !json.get("enabled").getAsBoolean()) {
                        return;
                    }
                    Identifier id = Identifier.fromNamespaceAndPath(file.getNamespace(), path.substring(FOLDER.length() + 1, path.length() - 5));
                    HintsS2C.Hint hint = new HintsS2C.Hint(id, json.has("chapter") ? Identifier.parse(json.get("chapter").getAsString()).toString() : id.toString(),
                            json.has("page") ? json.get("page").getAsInt() : 0);
                    if (json.has("action")) {
                        found.computeIfAbsent(Identifier.parse(json.get("action").getAsString()), action -> new ArrayList<>()).add(hint);
                    }
                    for (String kind : KINDS) {
                        if (json.has(kind)) {
                            var value = json.get(kind);
                            if (value.isJsonArray()) {
                                value.getAsJsonArray().forEach(one -> matched.add(new Match(kind, one.getAsString(), hint)));
                            } else {
                                matched.add(new Match(kind, value.getAsString(), hint));
                            }
                        }
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad hint " + file + ": " + exception.getMessage());
                }
            });
            return new Loaded(found, matched);
        }

        @Override
        protected void apply(Loaded loaded, ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, HintsS2C.Hint> ids = new HashMap<>();
            loaded.byAction().values().forEach(hints -> hints.forEach(hint -> ids.put(hint.id(), hint)));
            loaded.matches().forEach(match -> ids.put(match.hint().id(), match.hint()));
            byAction = Map.copyOf(loaded.byAction());
            matches = List.copyOf(loaded.matches());
            byId = Map.copyOf(ids);
        }
    }
}
