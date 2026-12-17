package net.picklejar.ignemadferrum.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;
import com.mojang.serialization.Codec;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.handler.ServerState;

/**
 * Combos, as in Kingdom Come: two blows that land one after another in certain directions, followed by a third from the
 * right side, become a combo: the third swing is a special move (its own animation) that hits harder and comes round
 * the foe's guard. A blocked or missed blow, or too long a pause, breaks the chain. Only the cross cut is known from
 * the start; the others are learned from fencing manuals (and kept through death).
 */
public final class Combos {
    // a combo: its two opening blows, the finishing direction, its animation, length (ticks) and damage
    public record Combo(String id, List<AttackDirection> opening, AttackDirection finish, String animation,
                        int durationTicks, double damage) {}

    public static final List<Combo> ALL = List.of(
            new Combo("cross_cut", List.of(AttackDirection.RIGHT, AttackDirection.LEFT), AttackDirection.RIGHT,
                    "combo_right", 18, 1.35),
            new Combo("counter_cut", List.of(AttackDirection.LEFT, AttackDirection.RIGHT), AttackDirection.LEFT,
                    "combo_left", 18, 1.35),
            new Combo("smash", List.of(AttackDirection.LEFT, AttackDirection.RIGHT), AttackDirection.TOP,
                    "combo_smash", 20, 1.5),
            new Combo("false_edge", List.of(AttackDirection.TOP, AttackDirection.THRUST), AttackDirection.RIGHT,
                    "combo_falseedge_strike", 26, 1.45),
            new Combo("strong_edge", List.of(AttackDirection.THRUST, AttackDirection.THRUST), AttackDirection.TOP,
                    "combo_strong_edge", 24, 1.5));

    // the longest pause between blows of one chain
    private static final int CHAIN_TICKS = 50;

    private record Landed(AttackDirection direction, long time) {}

    private static final Map<UUID, Deque<Landed>> CHAINS = ServerState.perServer(new HashMap<>());

    // the combo every fighter knows; the rest are learned
    private static final String KNOWN_FROM_START = "cross_cut";

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Set<String>>> LEARNED = ATTACHMENT_TYPES.register("combos",
            () -> AttachmentType.<Set<String>>builder(() -> new TreeSet<>())
                    .serialize(Codec.STRING.listOf().<Set<String>>xmap(TreeSet::new, List::copyOf).fieldOf("learned"))
                    .copyOnDeath().build());

    private Combos() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }

    public static Combo byId(String id) {
        for (Combo combo : ALL) {
            if (combo.id().equals(id)) {
                return combo;
            }
        }
        return null;
    }

    // whether the player knows a combo
    public static boolean knows(Player player, Combo combo) {
        return combo.id().equals(KNOWN_FROM_START) || player.getData(LEARNED).contains(combo.id());
    }

    // the player learns a combo; false if they knew it already
    static boolean learn(Player player, Combo combo) {
        if (knows(player, combo)) {
            return false;
        }
        Set<String> learned = new TreeSet<>(player.getData(LEARNED));
        learned.add(combo.id());
        player.setData(LEARNED, learned);
        return true;
    }

    // a blow landed: it joins the chain
    static void landed(Player player, AttackDirection direction) {
        Deque<Landed> chain = CHAINS.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
        chain.addLast(new Landed(direction, player.level().getGameTime()));
        while (chain.size() > 2) {
            chain.removeFirst();
        }
    }

    // a blow was blocked or missed: the chain breaks
    static void broken(Player player) {
        CHAINS.remove(player.getUUID());
    }

    // the combo this swing completes, if the two blows before it opened one (the chain is used up then)
    static Combo starting(Player player, AttackDirection direction) {
        Deque<Landed> chain = CHAINS.get(player.getUUID());
        if (chain == null || chain.size() < 2) {
            return null;
        }
        long now = player.level().getGameTime();
        Landed first = chain.peekFirst();
        Landed second = chain.peekLast();
        if (now - second.time() > CHAIN_TICKS || second.time() - first.time() > CHAIN_TICKS) {
            CHAINS.remove(player.getUUID());
            return null;
        }
        for (Combo combo : ALL) {
            if (combo.finish() == direction && knows(player, combo) && combo.opening().get(0) == first.direction()
                    && combo.opening().get(1) == second.direction()) {
                CHAINS.remove(player.getUUID());
                return combo;
            }
        }
        return null;
    }

    public static int index(Combo combo) {
        return ALL.indexOf(combo);
    }
}
