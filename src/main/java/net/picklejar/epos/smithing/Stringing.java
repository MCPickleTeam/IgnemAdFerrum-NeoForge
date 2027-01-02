package net.picklejar.epos.smithing;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.combat.Stamina;
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.StringS2C;
import net.picklejar.epos.registry.ModSounds;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import org.jspecify.annotations.Nullable;

public final class Stringing {
    public static final String SLOT = "string";
    private static final int WAITS = 60;
    private static final float EASE_MS = 130;

    record Pull(float clicks, float drain) {
        private static final float EVEN = 14;
        private static final float FEWEST = 4;
        private static final float CASUAL = 8;
        private static final float BREATH = 0.9F;
        private static final float LASTS = 0.04F;
        private static final float QUICK = 3.3F;

        static Pull of(int strength, int vitality, float stiff, boolean easy) {
            float spare = strength - stiff + (easy ? CASUAL : 0);
            return new Pull(spare < 0 ? EVEN - 6 * spare : Math.max(FEWEST, EVEN - 0.55F * spare),
                    BREATH / (1 + LASTS * (strength - 1) + LASTS * (vitality - 1)));
        }

        float gain() {
            return 1 / clicks;
        }

        boolean possible(double stamina) {
            return clicks * QUICK <= stamina / drain;
        }

        static int needed(int vitality, float stiff, boolean easy, double stamina) {
            int strength = 1;
            while (strength < Skills.MAX_LEVEL && !of(strength, vitality, stiff, easy).possible(stamina)) {
                strength++;
            }
            return strength;
        }
    }

    private static final class Session {
        private final ItemStack weapon;
        private final InteractionHand hand;
        private float bend;
        private int clicks;
        private int ticks;
        private int quiet;

        private Session(ItemStack weapon, InteractionHand hand) {
            this.weapon = weapon;
            this.hand = hand;
        }
    }

    private record Shown(float from, float to, long at, long began, InteractionHand hand) {
        private float now() {
            float part = Math.min(1, (System.currentTimeMillis() - at) / EASE_MS);
            return Mth.lerp(part * (2 - part), from, to);
        }
    }

    private static final Map<UUID, Session> SESSIONS = ServerState.perServer(new HashMap<>());
    private static final Map<Integer, Shown> SHOWN = new ConcurrentHashMap<>();

    private Stringing() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Stringing::onUse);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                tick(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                stop(player);
            }
        });
    }

    private static void onUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack held = event.getItemStack();
        ModularTools.Module limbs = ModularTools.isTool(held) ? null : ModularTools.of(held);
        if (limbs == null || !limbs.slot().equals(ToolSlots.HEAD)) {
            return;
        }
        Player player = event.getEntity();
        ItemStack bow = ModularTools.whole(held.copyWithCount(1));
        if (!(bow.getItem() instanceof Bows.Bow) || !wants(bow, other(player, event.getHand()))) {
            return;
        }
        ItemStack rest = held.copyWithCount(held.getCount() - 1);
        if (ModularTools.knowsKind(player, bow)) {
            player.setItemInHand(event.getHand(), bow);
            if (!rest.isEmpty() && !player.level().isClientSide()) {
                player.getInventory().placeItemBackInInventory(rest);
            }
        }
        event.setCancellationResult(begin(player, event.getHand(), bow));
        event.setCanceled(true);
    }

    private static ItemStack other(LivingEntity archer, InteractionHand hand) {
        return archer.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
    }

    public static boolean strung(ItemStack weapon) {
        return ModularTools.in(weapon, SLOT) != null;
    }

    private static boolean wants(ItemStack weapon, ItemStack string) {
        ModularTools.Module fresh = ModularTools.shooter(weapon) == null ? null : ModularTools.of(string);
        return fresh != null && ModularTools.fits(weapon, SLOT, string)
                && (!fresh.item().equals(ModularTools.in(weapon, SLOT)) || ModularTools.partWear(weapon, SLOT) > string.getOrDefault(Smithing.WEAR.get(), 0F));
    }

    public static boolean going(@Nullable LivingEntity archer) {
        return archer != null && (archer.level().isClientSide() ? SHOWN.containsKey(archer.getId()) : SESSIONS.containsKey(archer.getUUID()));
    }

    public static float bend(LivingEntity archer) {
        Shown shown = SHOWN.get(archer.getId());
        return shown == null ? 0 : shown.now();
    }

    public static InteractionHand hand(LivingEntity archer) {
        Shown shown = SHOWN.get(archer.getId());
        return shown == null ? InteractionHand.MAIN_HAND : shown.hand();
    }

    public static float seconds(LivingEntity archer) {
        Shown shown = SHOWN.get(archer.getId());
        return shown == null ? 0 : (System.currentTimeMillis() - shown.began()) / 1000F;
    }

    public static void show(StringS2C packet) {
        if (packet.bend() < 0) {
            SHOWN.remove(packet.entityId());
            return;
        }
        long now = System.currentTimeMillis();
        Shown before = SHOWN.get(packet.entityId());
        SHOWN.put(packet.entityId(), new Shown(before == null ? 0 : before.now(), packet.bend(), now, before == null ? now : before.began(),
                packet.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
    }

    public static void clear() {
        SHOWN.clear();
    }

    private static Pull pull(ServerPlayer archer, ItemStack weapon) {
        return Pull.of(Skills.level((Player) archer, Skill.STRENGTH), Skills.level((Player) archer, Skill.VITALITY), Bows.stiff(weapon), SimpleSmithing.on());
    }

    static @Nullable InteractionResult begin(Player player, InteractionHand hand, ItemStack weapon) {
        if (CrossbowItem.isCharged(weapon)) {
            return null;
        }
        if (!wants(weapon, other(player, hand))) {
            if (strung(weapon)) {
                return null;
            }
            tell(player, Component.translatable("smithing.epos.by_hand_string"));
            return InteractionResult.FAIL;
        }
        if (!ModularTools.knowsKind(player, weapon)) {
            tell(player, Component.translatable("smithing.epos.slot_unknown"));
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer archer) {
            if (!SESSIONS.containsKey(archer.getUUID())) {
                if (Stamina.winded(archer)) {
                    return InteractionResult.FAIL;
                }
                SESSIONS.put(archer.getUUID(), new Session(weapon, hand));
                tell(archer, Component.translatable("smithing.epos.string_pull"));
            }
            click(archer);
        }
        return InteractionResult.CONSUME;
    }

    public static void click(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.clicks > 3 + session.ticks * 0.75F) {
            return;
        }
        session.clicks++;
        session.quiet = 0;
        session.bend += pull(player, session.weapon).gain();
        if (session.bend >= 0.999F) {
            finish(player, session);
            return;
        }
        sound(player, ModSounds.BOW_CREAK.get(), 0.35F + 0.35F * session.bend, 0.75F + 0.55F * session.bend);
        send(player, session.bend, session.hand);
    }

    private static void tick(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        session.ticks++;
        if (!player.isAlive() || player.getItemInHand(session.hand) != session.weapon || !wants(session.weapon, other(player, session.hand)) || ++session.quiet > WAITS) {
            stop(player);
            return;
        }
        Pull pull = pull(player, session.weapon);
        Stamina.spend(player, pull.drain());
        if (Stamina.winded(player)) {
            float stiff = Bows.stiff(session.weapon);
            boolean weak = !pull.possible(Stamina.pool(player));
            stop(player);
            sound(player, ModSounds.BOW_SLIPPED.get(), 0.8F, 0.95F + 0.1F * player.getRandom().nextFloat());
            tell(player, weak ? Component.translatable("smithing.epos.string_stiff", Pull.needed(Skills.level((Player) player, Skill.VITALITY), stiff, SimpleSmithing.on(), Stamina.pool(player)))
                    : Component.translatable("smithing.epos.string_slipped"));
        }
    }

    private static void finish(ServerPlayer player, Session session) {
        ItemStack string = other(player, session.hand);
        if (player.getItemInHand(session.hand) != session.weapon || !wants(session.weapon, string)) {
            stop(player);
            return;
        }
        SESSIONS.remove(player.getUUID());
        send(player, -1, session.hand);
        ItemStack done = ModularTools.install(session.weapon, SLOT, string.copyWithCount(1), old -> player.getInventory().placeItemBackInInventory(old));
        string.consume(1, player);
        player.setItemInHand(session.hand, done);
        sound(player, ModSounds.BOW_STRUNG.get(), 1, 1.12F - 0.012F * Math.min(20, Bows.stiff(done)));
        Guide.did(player, "strung");
    }

    private static void stop(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null) {
            return;
        }
        send(player, -1, session.hand);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i) == session.weapon) {
                player.getInventory().setItem(i, ModularTools.collapse(session.weapon));
            }
        }
    }

    private static void send(ServerPlayer player, float bend, InteractionHand hand) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new StringS2C(player.getId(), bend, hand == InteractionHand.OFF_HAND));
    }

    private static void tell(Player player, Component text) {
        if (player instanceof ServerPlayer one) {
            one.sendOverlayMessage(text);
        }
    }

    private static void sound(LivingEntity archer, SoundEvent sound, float volume, float pitch) {
        if (!archer.level().isClientSide()) {
            archer.level().playSound(null, archer.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
        }
    }

    static void describe(ItemStack stack, Consumer<Component> tooltip) {
        ModularTools.Module part = ModularTools.isTool(stack) ? null : ModularTools.of(stack);
        if (part != null ? part.slot().equals(SLOT) : ModularTools.shoots(stack) && !strung(stack)) {
            tooltip.accept(Component.translatable("smithing.epos.by_hand_string").withColor(0xA0A0A0));
        }
    }
}
