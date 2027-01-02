package net.picklejar.epos.faction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.talk.Demands;
import net.picklejar.epos.worldgen.MappedLand;
import net.picklejar.epos.worldgen.settlement.Settlements;
import org.jspecify.annotations.Nullable;

public final class Villages extends SavedData {
    private static final int SMALLEST = 5;
    private static final float DEAD = -100;
    private static final float FORGETS_THE_DEAD = 2;
    private static final float RUMOUR = 0.5F;
    private static final int RUMOUR_EVERY = 600;
    private static final float TRAVELS = 0.25F;
    private static final float LEAST = 0.25F;
    private static final long DAY = 24000;
    private static final double NEIGHBOURS = 96;

    private static final Codec<Villages> CODEC = Codec.unboundedMap(Codec.STRING, Village.CODEC).xmap(Villages::new, all -> Map.copyOf(all.villages));
    private static final SavedDataType<Villages> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Epos.MODID, "villages"), Villages::new, CODEC);

    private static Supplier<AttachmentType<Map<String, Float>>> standings;

    private final Map<String, Village> villages;

    private record Resident(Optional<BlockPos> home, long buried, Map<UUID, Float> opinions) {
        private static final Codec<Resident> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.optionalFieldOf("home").forGetter(Resident::home),
                Codec.LONG.optionalFieldOf("buried", -1L).forGetter(Resident::buried),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.FLOAT).xmap(map -> (Map<UUID, Float>) new HashMap<>(map), map -> map)
                        .fieldOf("opinions").forGetter(Resident::opinions)
        ).apply(instance, Resident::new));

        private float opinion(UUID of, long day) {
            float opinion = opinions.getOrDefault(of, 0.0F);
            return buried < 0 ? opinion : Math.min(0, opinion + FORGETS_THE_DEAD * (day - buried));
        }
    }

    private record Ledger(float told, int fine) {
        private static final Ledger CLEAN = new Ledger(0, 0);
        private static final Codec<Ledger> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("told").forGetter(Ledger::told),
                Codec.INT.fieldOf("fine").forGetter(Ledger::fine)
        ).apply(instance, Ledger::new));
    }

    private record Village(Identifier faction, Map<UUID, Resident> people, Map<UUID, Ledger> ledgers) {
        private static final Codec<Village> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("faction").forGetter(Village::faction),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Resident.CODEC).xmap(map -> (Map<UUID, Resident>) new HashMap<>(map), map -> map)
                        .fieldOf("people").forGetter(Village::people),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Ledger.CODEC).xmap(map -> (Map<UUID, Ledger>) new HashMap<>(map), map -> map)
                        .fieldOf("ledgers").forGetter(Village::ledgers)
        ).apply(instance, Village::new));

        private Ledger ledger(UUID of) {
            return ledgers.getOrDefault(of, Ledger.CLEAN);
        }

        private float standing(UUID of, long day) {
            return average(people.values().stream().map(one -> one.opinion(of, day)).toList());
        }
    }

    private Villages() {
        this(Map.of());
    }

    private Villages(Map<String, Village> villages) {
        this.villages = new HashMap<>(villages);
    }

    static void attachments(DeferredRegister<AttachmentType<?>> attachments) {
        standings = attachments.register("village_standing", () -> AttachmentType.<Map<String, Float>>builder(() -> Map.of())
                .serialize(Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("villages"))
                .sync((holder, to) -> holder == to, ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT))
                .copyOnDeath().build());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % RUMOUR_EVERY == 0) {
                of(player.level()).spread(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                of(player.level()).settle(player);
            }
        });
    }

    static float average(List<Float> opinions) {
        float sum = 0;
        for (float opinion : opinions) {
            sum += opinion;
        }
        return sum / Math.max(SMALLEST, opinions.size());
    }

    public static Villages of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static String key(int x, int z) {
        return x + " " + z;
    }

    public static CompletableFuture<String> around(ServerLevel level, BlockPos home, Identifier faction) {
        String apart = "~" + faction;
        if (!MappedLand.is(level)) {
            return CompletableFuture.completedFuture(apart);
        }
        return CompletableFuture.supplyAsync(() -> Settlements.of(level).visited(home.getX(), home.getZ()).stream().findFirst()
                .map(site -> key(site.centre().getX(), site.centre().getZ())).orElse(apart), Util.backgroundExecutor()).exceptionally(failure -> {
                    Epos.LOGGER.warn("Nobody knows whose home it is", failure);
                    return apart;
                });
    }

    public static @Nullable Float shown(Player player, int x, int z) {
        return player.getData(standings.get()).get(key(x, z));
    }

    private static long day(ServerLevel level) {
        return level.getGameTime() / DAY;
    }

    public void lives(String village, Person person) {
        Village at = villages.computeIfAbsent(village, key -> new Village(person.faction(), new HashMap<>(), new HashMap<>()));
        if (!at.people.containsKey(person.getUUID())) {
            at.people.put(person.getUUID(), new Resident(person.hasHome() ? Optional.of(person.getHomePosition()) : Optional.empty(), -1, new HashMap<>()));
            setDirty();
        }
    }

    public void thinks(String village, Person person, ServerPlayer player, float opinion) {
        Village at = villages.get(village);
        if (at == null || !at.people.containsKey(person.getUUID())) {
            return;
        }
        Float before = at.people.get(person.getUUID()).opinions.put(player.getUUID(), opinion);
        if (before == null || before != opinion) {
            setDirty();
            show(player, village, at);
        }
    }

    public void dies(String village, Person person, @Nullable ServerPlayer killer) {
        Village at = villages.get(village);
        if (at == null || at.people.remove(person.getUUID()) == null) {
            return;
        }
        if (killer != null) {
            Map<UUID, Float> blame = new HashMap<>();
            blame.put(killer.getUUID(), DEAD);
            at.people.put(person.getUUID(), new Resident(Optional.empty(), day(killer.level()), blame));
            show(killer, village, at);
        }
        setDirty();
    }

    public float standing(@Nullable String village, ServerPlayer player) {
        Village at = villages.get(village);
        return at == null ? 0 : at.standing(player.getUUID(), day(player.level()));
    }

    public List<BlockPos> homes(@Nullable String village) {
        Village at = villages.get(village);
        List<BlockPos> homes = new ArrayList<>();
        if (at != null) {
            at.people.values().forEach(one -> one.home.ifPresent(homes::add));
        }
        return homes;
    }

    public @Nullable String near(BlockPos place) {
        String nearest = null;
        double least = NEIGHBOURS * NEIGHBOURS;
        for (Map.Entry<String, Village> village : villages.entrySet()) {
            for (Resident one : village.getValue().people.values()) {
                double distance = one.home.map(place::distSqr).orElse(Double.MAX_VALUE);
                if (distance < least) {
                    least = distance;
                    nearest = village.getKey();
                }
            }
        }
        return nearest;
    }

    public int fine(@Nullable String village, ServerPlayer player) {
        Village at = villages.get(village);
        return at == null ? 0 : at.ledger(player.getUUID()).fine;
    }

    public void fine(@Nullable String village, ServerPlayer player, int fine) {
        Village at = villages.get(village);
        if (at != null) {
            at.ledgers.put(player.getUUID(), new Ledger(at.ledger(player.getUUID()).told, Math.max(0, fine)));
            setDirty();
            if (fine <= 0) {
                Demands.settled(village, player);
            }
        }
    }

    private void settle(ServerPlayer player) {
        villages.keySet().forEach(village -> {
            if (fine(village, player) > 0) {
                fine(village, player, 0);
            }
        });
    }

    private void show(ServerPlayer player, String village, Village at) {
        Map<String, Float> all = new HashMap<>(player.getData(standings.get()));
        float standing = at.standing(player.getUUID(), day(player.level()));
        Float before = all.put(village, standing);
        if (before == null || before != standing) {
            player.setData(standings.get(), Map.copyOf(all));
        }
    }

    private void spread(ServerPlayer player) {
        villages.forEach((name, at) -> {
            float standing = at.standing(player.getUUID(), day(player.level()));
            Ledger ledger = at.ledger(player.getUUID());
            float step = rumour(standing - ledger.told);
            if (step != 0) {
                at.ledgers.put(player.getUUID(), new Ledger(ledger.told + step, ledger.fine));
                setDirty();
                show(player, name, at);
                Reputation.change(player, at.faction, step * RUMOUR);
            }
        });
    }

    static float rumour(float untold) {
        float size = Math.abs(untold);
        return size < 0.05F ? 0 : Math.copySign(Math.min(size, Math.max(LEAST, size * TRAVELS)), untold);
    }
}
