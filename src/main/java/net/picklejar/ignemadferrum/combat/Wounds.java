package net.picklejar.ignemadferrum.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.equipment.PlayerEquipment;
import net.picklejar.ignemadferrum.equipment.Soiling;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.StatusS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Wounds and the wear of what is worn, as in Kingdom Come (the layers-and-penetration rules of the condition screen).
 *
 * <p>What a blow does to the body stays on its zone (head, torso, arms, legs, feet): a blunt blow leaves a bruise, a
 * cutting or stabbing one a cut (and, if hard, bleeding), a crushing one a broken bone. Bleeding drains health until
 * it clots (a light one by itself) or is bandaged; a broken leg slows and stops running, a broken arm weakens and
 * slows blows; bruises tire, cuts weaken. Bruises and cuts mend with time, a night's sleep mends more, and sets
 * bones.
 *
 * <p>Each worn layer the blow met wears: a little when it stopped it, more when it gave way, most when pierced. Worn
 * layers protect less (see {@code CombatDamage.WornLayer#condition}). Broken things stay on, protecting little.
 *
 * <p>The player's state is sent to their client for the status icons, the paper doll and the condition screen.
 */
public final class Wounds {
    public static final int ZONES = 5;
    public static final int HEAD = 0;
    public static final int TORSO = 1;
    public static final int ARMS = 2;
    public static final int LEGS = 3;
    public static final int FEET = 4;
    private static final int MAX_LEVEL = 3;
    private static final int BRUISE_MEND_TICKS = 20 * 60 * 3;
    private static final int CUT_MEND_TICKS = 20 * 60 * 5;
    private static final int CLOT_TICKS = 20 * 45;
    private static final Identifier LEG_FRACTURE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "broken_leg");
    private static final Identifier BURDEN = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "burden");
    // kg worn: burdened, heavily burdened
    public static final double BURDEN_AT = 28;
    public static final double HEAVY_BURDEN_AT = 38;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENT_TYPES.register("wounds",
            () -> AttachmentType.builder(() -> new State()).serialize(State.CODEC).build());

    // wounds per zone: bruises cuts 0..3, broken bones, bleeding 0..3. saved
    public static final class State {
        static final MapCodec<State> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.listOf().fieldOf("bruises").forGetter(state -> toList(state.bruises)),
                Codec.INT.listOf().fieldOf("cuts").forGetter(state -> toList(state.cuts)),
                Codec.INT.listOf().fieldOf("fractures").forGetter(state -> toList(state.fractures)),
                Codec.INT.fieldOf("bleeding").forGetter(state -> state.bleeding)
        ).apply(instance, State::new));

        final int[] bruises = new int[ZONES];
        final int[] cuts = new int[ZONES];
        final int[] fractures = new int[ZONES];
        int bleeding;
        long bleedingSince;
        int lastSentHash;

        State() {
        }

        State(List<Integer> bruises, List<Integer> cuts, List<Integer> fractures, int bleeding) {
            copy(bruises, this.bruises);
            copy(cuts, this.cuts);
            copy(fractures, this.fractures);
            this.bleeding = bleeding;
        }

        private static List<Integer> toList(int[] values) {
            return Arrays.stream(values).boxed().toList();
        }

        private static void copy(List<Integer> from, int[] to) {
            for (int i = 0; i < Math.min(from.size(), to.length); i++) {
                to[i] = from.get(i);
            }
        }

        int total(int[] values) {
            return Arrays.stream(values).sum();
        }
    }

    private Wounds() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(Wounds::onTick);
        NeoForge.EVENT_BUS.addListener(Wounds::onWakeUp);
        NeoForge.EVENT_BUS.addListener(Wounds::onMobTick);
    }

    // foes only bleed (0..3) and since when, nothing else
    private static final Map<LivingEntity, long[]> MOB_BLEEDING = ServerState.perServer(new WeakHashMap<>());

    // ticks per hp lost by bleed level
    private static int bleedInterval(int level) {
        return switch (level) {
            case 1 -> 120;
            case 2 -> 60;
            default -> 30;
        };
    }

    // bleed drains quietly, not a hit (no flinch no breath no xp). never kills a player alone, a foe it can
    private static void drain(LivingEntity body) {
        if (body.getHealth() > 1.0F) {
            body.setHealth(body.getHealth() - 1.0F);
        } else if (!(body instanceof Player)) {
            body.hurtServer((ServerLevel) body.level(), body.damageSources().generic(), 1.0F);
        }
    }

    // foes bleed from cuts too, light bleeding clots
    private static void onMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity body) || body instanceof Player || body.level().isClientSide()) {
            return;
        }
        long[] bleeding = MOB_BLEEDING.get(body);
        if (bleeding == null || !body.isAlive()) {
            return;
        }
        long now = body.level().getGameTime();
        if (now % bleedInterval((int) bleeding[0]) == 0) {
            drain(body);
        }
        if (bleeding[0] == 1 && now - bleeding[1] > CLOT_TICKS) {
            MOB_BLEEDING.remove(body);
        }
    }

    public static int bleeding(LivingEntity foe) {
        long[] bleeding = MOB_BLEEDING.get(foe);
        return bleeding == null ? 0 : (int) bleeding[0];
    }

    public static State of(Player player) {
        return player.getData(STATE.get());
    }

    public static int zoneOf(BodyPart part) {
        return switch (part) {
            case CROWN, FACE, SIDE_HEAD, NECK -> HEAD;
            case SHOULDER, CHEST, ABDOMEN -> TORSO;
            case ARM, HAND -> ARMS;
            case THIGH, KNEE, CALF -> LEGS;
            case FOOT -> FEET;
        };
    }

    // after a hit: wear what it met, wound if it got through
    static void afterHit(LivingEntity target, CombatDamage.Hit hit) {
        bleed(target, hit);
        for (CombatDamage.LayerHit layer : hit.worn()) {
            boolean broke = wear(layer.stack(), switch (layer.result()) {
                case CombatDamage.BLOCKED -> 1;
                case CombatDamage.WORN -> 2;
                default -> 3;
            });
            if (broke) {
                Guide.did(target, "clothes_broken");
            }
        }
        if (!(target instanceof Player player)) {
            // foe: deep cut bleeds
            if (HitFlow.wound(hit) == HitFlow.CUT && (hit.damage() >= 2.5 || target.getRandom().nextFloat() < 0.35F)) {
                long[] bleeding = MOB_BLEEDING.computeIfAbsent(target, t -> new long[]{0, t.level().getGameTime()});
                bleeding[0] = Math.min(MAX_LEVEL, bleeding[0] + (hit.damage() >= 6 ? 2 : 1));
            }
            return;
        }
        if (player.isCreative() || !Features.on(Features.Feature.WOUNDS)) {
            return;
        }
        if (target instanceof Player) {
            PlayerEquipment.of(player).setChanged();
        }
        State state = of(player);
        int zone = zoneOf(hit.part());
        String woundKind = switch (HitFlow.wound(hit)) {
            case HitFlow.BRUISE -> "bruise";
            case HitFlow.CUT -> "cut";
            case HitFlow.BROKEN -> "broken";
            default -> null;
        };
        if (woundKind != null && NeoForge.EVENT_BUS.post(new IafEvents.Wounded(player, woundKind,
                new String[] {"head", "torso", "arms", "legs", "feet"}[Math.clamp(zone, 0, 4)])).isCanceled()) {
            return;  // other mod said no
        }
        int bled = state.bleeding;
        switch (HitFlow.wound(hit)) {
            case HitFlow.BRUISE -> state.bruises[zone] = Math.min(MAX_LEVEL, state.bruises[zone] + 1);
            case HitFlow.CUT -> {
                state.cuts[zone] = Math.min(MAX_LEVEL, state.cuts[zone] + 1);
                Soiling.cut(player, zone, hit.damage());
                if (hit.damage() >= 2.5 || player.getRandom().nextFloat() < 0.35F) {
                    if (state.bleeding == 0) {
                        state.bleedingSince = player.level().getGameTime();
                    }
                    state.bleeding = Math.min(MAX_LEVEL, state.bleeding + (hit.damage() >= 6 ? 2 : 1));
                }
            }
            case HitFlow.BROKEN -> {
                state.fractures[zone] = 1;
                state.bruises[zone] = Math.min(MAX_LEVEL, state.bruises[zone] + 1);
            }
            default -> {
            }
        }
        if (state.bleeding > bled) {
            Guide.did(player, "bleeding");
        } else if (woundKind != null) {
            Guide.did(player, "wounded");
        }
    }

    public static void bruise(Player player, int zone) {
        if (player.isCreative() || !Features.on(Features.Feature.WOUNDS) || NeoForge.EVENT_BUS.post(new IafEvents.Wounded(player, "bruise",
                new String[] {"head", "torso", "arms", "legs", "feet"}[Math.clamp(zone, 0, 4)])).isCanceled()) {
            return;
        }
        State state = of(player);
        state.bruises[zone] = Math.min(MAX_LEVEL, state.bruises[zone] + 1);
    }

    // cut or stab that got through spills blood, hard one more
    private static void bleed(LivingEntity target, CombatDamage.Hit hit) {
        if (hit.damage() < 0.5 || hit.kind() == CombatDamage.STRIKE
                || !(target.level() instanceof ServerLevel level)) {
            return;
        }
        double height = switch (zoneOf(hit.part())) {
            case HEAD -> 0.88;
            case TORSO, ARMS -> 0.62;
            case LEGS -> 0.32;
            default -> 0.1;
        };
        int count = (int) Math.min(24, 4 + hit.damage() * 2.5);
        level.sendParticles(new DustParticleOptions(0x7A0C0C, 1.1F), target.getX(),
                target.getY() + target.getBbHeight() * height, target.getZ(), count, 0.18, 0.12, 0.18, 0.02);
        // drops and mist
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                        Blocks.NETHER_WART_BLOCK.defaultBlockState()), target.getX(),
                target.getY() + target.getBbHeight() * height, target.getZ(), count / 2 + 2, 0.15, 0.1, 0.15, 0.15);
        level.sendParticles(new DustParticleOptions(0x5A0808, 2.2F), target.getX(),
                target.getY() + target.getBbHeight() * height, target.getZ(), 3, 0.25, 0.15, 0.25, 0.01);
    }

    static boolean wear(ItemStack stack, int points) {
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return false;
        }
        boolean before = EquipmentItem.broken(stack);
        stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + points));
        return !before && EquipmentItem.broken(stack);
    }

    // anything a bandage helps (bleed or cut)
    public static boolean needsBandage(Player player) {
        State state = of(player);
        return state.bleeding > 0 || state.total(state.cuts) > 0;
    }

    // bandage: less bleeding, worst cut closes a bit. true if there was something
    public static boolean bandage(Player player) {
        State state = of(player);
        int worst = -1;
        for (int zone = 0; zone < ZONES; zone++) {
            if (state.cuts[zone] > 0 && (worst < 0 || state.cuts[zone] > state.cuts[worst])) {
                worst = zone;
            }
        }
        if (state.bleeding == 0 && worst < 0) {
            return false;
        }
        state.bleeding = Math.max(0, state.bleeding - 2);
        state.bleedingSince = player.level().getGameTime();
        if (worst >= 0) {
            state.cuts[worst]--;
        }
        return true;
    }

    // broken arm weakens hits, arm cuts a bit
    public static double attackMultiplier(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return 1.0;
        }
        State state = of(player);
        return (state.fractures[ARMS] > 0 ? 0.65 : 1.0) * (1 - 0.06 * state.cuts[ARMS]);
    }

    // broken arm = slower swings
    public static double swingSlowdown(LivingEntity entity) {
        return entity instanceof Player player && of(player).fractures[ARMS] > 0 ? 1.3 : 1.0;
    }

    // max stamina loss: bruises tire, cuts and broken rib weaken
    public static double staminaPenalty(Player player) {
        State state = of(player);
        return state.total(state.bruises) * 2 + state.total(state.cuts) * 3 + state.fractures[TORSO] * 15;
    }

    public static boolean legBroken(Player player) {
        State state = of(player);
        return state.fractures[LEGS] > 0 || state.fractures[FEET] > 0;
    }

    // everything worn (armour slots for outer head body legs feet)
    public static ItemStack worn(Player player, EquipmentSlotKind kind) {
        return kind.vanilla != null ? player.getItemBySlot(kind.vanilla) : PlayerEquipment.of(player).get(kind);
    }

    // weight kg and warmth
    public static EquipmentItem.Stats wornStats(Player player) {
        EquipmentItem.Stats total = EquipmentItem.Stats.NONE;
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (worn(player, kind).getItem() instanceof EquipmentItem item) {
                total = total.plus(Soiling.effective(worn(player, kind), item.stats()));
            }
        }
        return total;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!Features.on(Features.Feature.WOUNDS)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        State state = of(player);
        if (!player.isCreative() && state.bleeding > 0) {
            if (now % bleedInterval(state.bleeding) == 0 && player.getHealth() > 1.0F) {
                drain(player);  // quietly
                for (int zone = 0; zone < ZONES; zone++) {
                    if (state.cuts[zone] > 0) {
                        Soiling.bleeding(player, zone, state.bleeding);
                    }
                }
            }
            // light bleed clots
            if (state.bleeding == 1 && now - state.bleedingSince > CLOT_TICKS) {
                state.bleeding = 0;
            }
        }
        if (now % BRUISE_MEND_TICKS == 0) {
            mendOne(state.bruises);
        }
        if (now % CUT_MEND_TICKS == 0 && state.bleeding == 0) {
            mendOne(state.cuts);
        }
        if (now % 10 == 0) {
            applyEffects(player, state);
            sendStatus(player, state);
        }
    }

    private static void mendOne(int[] levels) {
        for (int zone = 0; zone < levels.length; zone++) {
            if (levels[zone] > 0) {
                levels[zone]--;
                return;
            }
        }
    }

    // broken leg slows and no sprint, heavy load slows
    private static void applyEffects(ServerPlayer player, State state) {
        boolean broken = legBroken(player) && !player.isCreative();
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), LEG_FRACTURE, broken ? -0.25 : 0);
        if (broken && player.isSprinting()) {
            player.setSprinting(false);
        }
        double weight = wornStats(player).weight();
        double carry = Skills.carryFactor(player);  // strong carry more
        double burden = player.isCreative() ? 0 : weight > HEAVY_BURDEN_AT * carry ? -0.18 : weight > BURDEN_AT * carry ? -0.08 : 0;
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), BURDEN, burden);
    }

    private static void setModifier(AttributeInstance attribute, Identifier id, double amount) {
        if (attribute == null) {
            return;
        }
        AttributeModifier current = attribute.getModifier(id);
        if (current != null && current.amount() == amount) {
            return;
        }
        attribute.removeModifier(id);
        if (amount != 0) {
            attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    // sleep: bruises gone, cuts close a bit, bones set
    private static void onWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.wakeImmediately()) {
            return;
        }
        State state = of(player);
        Arrays.fill(state.bruises, 0);
        Arrays.fill(state.fractures, 0);
        for (int zone = 0; zone < ZONES; zone++) {
            state.cuts[zone] = Math.max(0, state.cuts[zone] - 1);
        }
    }

    // for the client

    // pips: 0 none 1 whole 2 worn 3 damaged 4 broken
    public static int condition(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (!stack.isDamageableItem()) {
            return 1;
        }
        double whole = 1.0 - stack.getDamageValue() / (double) Math.max(1, stack.getMaxDamage());
        return whole > 0.75 ? 1 : whole > 0.4 ? 2 : whole > 0 ? 3 : 4;
    }

    private static void sendStatus(ServerPlayer player, State state) {
        int[] pips = new int[ZONES * 3];
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (kind.row < ZONES) {
                pips[kind.row * 3 + kind.column] = condition(worn(player, kind));
            }
        }
        EquipmentItem.Stats stats = wornStats(player);
        int flags = statusFlags(player, stats);
        StatusS2C packet = new StatusS2C(state.bruises.clone(), state.cuts.clone(), state.fractures.clone(),
                state.bleeding, pips, flags, (float) stats.weight(), (float) stats.warmth());
        int hash = packet.hash();
        if (hash != state.lastSentHash) {
            state.lastSentHash = hash;
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    // status icons (StatusS2C bits)
    private static int statusFlags(ServerPlayer player, EquipmentItem.Stats stats) {
        int flags = 0;
        BlockPos pos = player.blockPosition();
        // dirty bloody wet from the clothes
        double wet = Soiling.wetness(player);
        if (player.isInWaterOrRain() || wet >= Soiling.WET_AT) {
            flags |= StatusS2C.WET;
        }
        double dirt = Soiling.visible(player, Soiling.DIRT);
        if (dirt >= Soiling.DIRTY_AT) {
            flags |= dirt >= Soiling.FILTHY_AT ? StatusS2C.DIRTY | StatusS2C.FILTHY : StatusS2C.DIRTY;
        }
        double blood = Soiling.visible(player, Soiling.BLOOD);
        if (blood >= Soiling.BLOODY_AT) {
            flags |= blood >= Soiling.SOAKED_IN_BLOOD_AT ? StatusS2C.BLOODY | StatusS2C.SOAKED_IN_BLOOD : StatusS2C.BLOODY;
        }
        float temperature = player.level().getBiome(pos).value().getBaseTemperature();
        if (player.level().isDarkOutside()) {
            temperature -= 0.2F;
        }
        if (player.isInWaterOrRain() || wet >= 0.5) {
            temperature -= 0.2F;  // wet clothes chill
        }
        double needed = temperature < 0.0F ? 5 : temperature < 0.3F ? 3 : temperature < 0.6F ? 1 : 0;
        if (stats.warmth() < needed) {
            flags |= stats.warmth() + 2 < needed ? StatusS2C.COLD | StatusS2C.SEVERE_COLD : StatusS2C.COLD;
        }
        if (temperature > 1.2F && (stats.warmth() > 3 || stats.weight() > 15)) {
            flags |= StatusS2C.HEAT;
        }
        double carry = Skills.carryFactor(player);
        if (stats.weight() > BURDEN_AT * carry) {
            flags |= stats.weight() > HEAVY_BURDEN_AT * carry ? StatusS2C.BURDEN | StatusS2C.HEAVY_BURDEN : StatusS2C.BURDEN;
        }
        if (Stamina.winded(player)) {
            flags |= StatusS2C.EXHAUSTED | StatusS2C.SEVERE_EXHAUSTION;
        } else if (Stamina.ratio(player) < 0.35) {
            flags |= StatusS2C.EXHAUSTED;
        }
        // mail and plate clink
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (kind.layer >= 1 && kind.layer <= 2 && kind.zone < ZONES && worn(player, kind).getItem() instanceof EquipmentItem item
                    && item.stats().weight() >= 2 && item.stats().warmth() <= 1) {
                flags |= StatusS2C.NOISY;
                break;
            }
        }
        if (player.isCrouching() && player.level().getMaxLocalRawBrightness(pos) < 7) {
            flags |= StatusS2C.HIDDEN;
        }
        return flags;
    }
}
