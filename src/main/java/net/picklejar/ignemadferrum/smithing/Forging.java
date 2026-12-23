package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

public final class Forging {
    public static final List<String> BANDS = List.of("good", "fine", "masterwork");
    public static final int MASTER = 3;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Map<String, Integer>>> REACHED = ATTACHMENT_TYPES.register("forging_bands",
            () -> AttachmentType.<Map<String, Integer>>builder(() -> new HashMap<>())
                    .serialize(Codec.unboundedMap(Codec.STRING, Codec.INT).<Map<String, Integer>>xmap(HashMap::new, Map::copyOf).fieldOf("reached"))
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT))
                    .build());

    private static final Supplier<AttachmentType<Map<String, Integer>>> GUESSES = ATTACHMENT_TYPES.register("forging_guesses",
            () -> AttachmentType.<Map<String, Integer>>builder(() -> new HashMap<>())
                    .serialize(Codec.unboundedMap(Codec.STRING, Codec.INT).<Map<String, Integer>>xmap(HashMap::new, Map::copyOf).fieldOf("guesses"))
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT))
                    .build());

    private Forging() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }

    private static JsonObject data() {
        return Quality.forging();
    }

    private static float number(String key, float fallback) {
        JsonElement value = data().get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsFloat() : fallback;
    }

    private static float between(String key, float from, float to, float share) {
        JsonElement value = data().get(key);
        if (value != null && value.isJsonArray() && value.getAsJsonArray().size() >= 2) {
            JsonArray pair = value.getAsJsonArray();
            from = pair.get(0).getAsFloat();
            to = pair.get(1).getAsFloat();
        }
        return from + (to - from) * share;
    }

    public static float skill(Player player) {
        return (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
    }

    public static float period(float skill) {
        return between("pulse", 24, 28, skill);
    }

    public static float wave(double time, float seedX, float seedZ, float skill) {
        double phase = (seedX * 7.3 + seedZ * 3.1) * Math.PI;
        return (float) Math.sin(time / period(skill) * 2 * Math.PI + phase);
    }

    public static float rhythm(double time, float seedX, float seedZ, float skill) {
        return (1 - wave(time, seedX, seedZ, skill)) / 2;
    }

    public static boolean sweet(Metals.Metal metal, float heat) {
        float low = between("sweet", 0.55F, 0.8F, 0);
        float high = between("sweet", 0.55F, 0.8F, 1);
        float range = metal.workMax() - metal.workMin();
        return heat >= metal.workMin() + low * range && heat <= metal.workMin() + high * range;
    }

    public static float score(float rhythm, float aim, boolean sweet) {
        return Math.min(1, number("rhythm", 0.65F) * rhythm + (1 - number("rhythm", 0.65F)) * aim) + (sweet ? number("sweet_bonus", 0.25F) : 0);
    }

    public static float craft(ItemStack piece) {
        return piece.getOrDefault(Smithing.CRAFT.get(), number("craft_start", 0.5F));
    }

    public static void blow(ItemStack piece, float score, RandomSource random) {
        if (!piece.has(Smithing.DICE.get())) {
            piece.set(Smithing.DICE.get(), random.nextLong());
        }
        float keep = number("craft_keep", 0.85F);
        piece.set(Smithing.CRAFT.get(), craft(piece) * keep + score * (1 - keep));
    }

    public static void refine(ItemStack piece, float score) {
        Float was = piece.get(Smithing.CRAFT.get());
        float keep = number("craft_keep", 0.85F);
        piece.set(Smithing.CRAFT.get(), was == null ? score : was * keep + score * (1 - keep));
    }

    public static int refined(String stage, int before, float craft) {
        int grade = craft < between("refine", 0.6F, 1.1F, 0) ? -1 : craft >= between("refine", 0.6F, 1.1F, 1) ? 1 : 0;
        if (!"finish".equals(stage)) {
            return grade;
        }
        if (before > 0 && grade > 0) {
            return 1;
        }
        return grade < 0 || before < 0 && grade == 0 ? -1 : 0;
    }

    public static void purity(ItemStack stack, int purity) {
        if (purity == 0) {
            stack.remove(Smithing.PURITY.get());
        } else {
            stack.set(Smithing.PURITY.get(), purity);
        }
    }

    public static int purity(ItemStack stack) {
        Integer own = stack.get(Smithing.PURITY.get());
        if (own != null) {
            return own;
        }
        Metals.Metal metal = Metals.of(stack);
        JsonObject metals = data().getAsJsonObject("purity_metals");
        return metal != null && metals != null && metals.has(metal.id().toString()) ? metals.get(metal.id().toString()).getAsInt() : 0;
    }

    public static void mix(ItemStack piece, int own, ItemStack added, int amount) {
        if (!piece.has(Smithing.DICE.get()) && added.has(Smithing.DICE.get())) {
            piece.set(Smithing.DICE.get(), added.get(Smithing.DICE.get()));
        }
        int mixed = (int) Math.floor((purity(piece) * own + purity(added) * (float) amount) / (own + amount));
        if (mixed == 0) {
            piece.remove(Smithing.PURITY.get());
        } else {
            piece.set(Smithing.PURITY.get(), mixed);
        }
        if (added.has(Smithing.CRAFT.get()) || piece.has(Smithing.CRAFT.get())) {
            piece.set(Smithing.CRAFT.get(), (craft(piece) * own + craft(added) * amount) / (own + amount));
        }
    }

    private static int hash(String form, String trait) {
        int h = (form + "/" + trait).hashCode();
        h ^= h >>> 16;
        h *= 0x45d9f3b;
        return h ^ h >>> 16;
    }

    public static float best(String form, String trait, float[] range) {
        float mid = (range[0] + range[1]) / 2;
        float half = (range[1] - range[0]) / 2;
        float u = (Math.floorMod(hash(form, trait), 2001) - 1000) / 1000F;
        return mid + u * number("best", 0.6F) * half;
    }

    private static float width(int level) {
        JsonObject bands = data().getAsJsonObject("bands");
        String name = BANDS.get(level - 1);
        float[] fallback = {0.45F, 0.25F, 0.12F};
        return bands != null && bands.has(name) ? bands.get(name).getAsFloat() : fallback[level - 1];
    }

    public static float[] band(String form, String trait, float[] range, int level) {
        float at = best(form, trait, range);
        float reach = width(level) * (range[1] - range[0]) / 2;
        return new float[] {Math.max(range[0], at - reach), Math.min(range[1], at + reach)};
    }

    public static int level(String form, String trait, float value, float[] range) {
        if (value < range[0] || value > range[1]) {
            return 0;
        }
        int found = 0;
        for (int level = 1; level <= MASTER; level++) {
            float[] band = band(form, trait, range, level);
            if (value >= band[0] && value <= band[1]) {
                found = level;
            }
        }
        return found;
    }

    public static float form(String form, Map<String, Float> shape, Map<String, float[]> target) {
        float sum = 0;
        for (var range : target.entrySet()) {
            sum += level(form, range.getKey(), shape.getOrDefault(range.getKey(), 0F), range.getValue());
        }
        return target.isEmpty() ? 0 : sum / target.size();
    }

    public static boolean all(String form, Map<String, Float> shape, Map<String, float[]> target, int level) {
        for (var range : target.entrySet()) {
            if (level(form, range.getKey(), shape.getOrDefault(range.getKey(), 0F), range.getValue()) < level) {
                return false;
            }
        }
        return !target.isEmpty();
    }

    public static float expected(Player player, ItemStack piece, String form, Map<String, Float> shape, Map<String, float[]> target) {
        JsonObject purity = data().getAsJsonObject("purity");
        int pure = purity(piece);
        float bonus = purity == null || pure == 0 ? 0 : purity.has(pure < 0 ? "dirty" : "clean") ? purity.get(pure < 0 ? "dirty" : "clean").getAsFloat() : 0;
        return number("base", 25) + number("craft", 35) * craft(piece) + number("form", 5) * form(form, shape, target)
                + number("level", 1.0F) * Skills.level(player, Skill.SMITHING) + bonus;
    }

    public static float spread(float skill) {
        return between("spread", 6, 2, skill);
    }

    public static float wander(float skill) {
        return between("wander", 0.35F, 0.08F, skill);
    }

    public static int quality(Player player, ItemStack piece, String form, Map<String, Float> shape, Map<String, float[]> target, RandomSource fallback) {
        Long dice = piece.get(Smithing.DICE.get());
        RandomSource random = dice == null ? fallback : RandomSource.create(dice ^ form.hashCode());
        float skill = skill(player);
        float center = expected(player, piece, form, shape, target);
        int quality = Math.round(center + (float) random.nextGaussian() * spread(skill));
        boolean open = all(form, shape, target, MASTER);
        return Math.clamp(quality, 0, open ? 100 : Quality.from("legendary") - 1);
    }

    public static int bandFrom(int level) {
        return Quality.from(BANDS.get(level - 1));
    }

    public static float scale() {
        return number("scale", 0.1F);
    }

    public static int needed() {
        return Math.max(1, Math.round(number("guesses", 3)));
    }

    public static int guesses(Player player, String form) {
        return player.getData(GUESSES).getOrDefault(form, 0);
    }

    public static void guess(ServerPlayer player, String form, int add, int need, String item) {
        int was = guesses(player, form);
        int now = Math.min(need, Math.max(was, was + add));
        if (now == was) {
            return;
        }
        Map<String, Integer> all = new HashMap<>(player.getData(GUESSES));
        all.put(form, now);
        player.setData(GUESSES, all);
        if (net.picklejar.ignemadferrum.knowledge.Knowledge.off()) {
            return;
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new net.picklejar.ignemadferrum.network.NoticeS2C(
                "smithing.iaf.guess", now >= need ? "smithing.iaf.guess_done" : "smithing.iaf.guess_more", List.of(String.valueOf(now), String.valueOf(need), "smithing.iaf.form." + form), now >= need ? item : ""));
    }

    private static final String ASSEMBLY = "assembly/";

    static List<String> assemblies(Player player) {
        return player.getData(GUESSES).keySet().stream().filter(key -> key.startsWith(ASSEMBLY)).map(key -> key.substring(ASSEMBLY.length())).toList();
    }

    static boolean guessAssembly(Player player, String kind) {
        Map<String, Integer> all = new HashMap<>(player.getData(GUESSES));
        if (all.put(ASSEMBLY + kind, 1) != null) {
            return false;
        }
        player.setData(GUESSES, all);
        return true;
    }

    static void closeAssembly(Player player, String kind) {
        Map<String, Integer> all = new HashMap<>(player.getData(GUESSES));
        if (all.remove(ASSEMBLY + kind) != null) {
            player.setData(GUESSES, all);
        }
    }

    public static Map<String, Integer> reached(Player player) {
        return player.getData(REACHED);
    }

    public static int known(Player player, String form, String trait) {
        return reached(player).getOrDefault(form + "/" + trait, 0);
    }

    public static void learn(ServerPlayer player, String form, Map<String, Float> shape, Map<String, float[]> target) {
        Map<String, Integer> now = new HashMap<>(reached(player));
        boolean changed = false;
        for (var range : target.entrySet()) {
            int level = level(form, range.getKey(), shape.getOrDefault(range.getKey(), 0F), range.getValue());
            String key = form + "/" + range.getKey();
            if (level > now.getOrDefault(key, 0)) {
                now.put(key, level);
                changed = true;
            }
        }
        if (changed) {
            player.setData(REACHED, now);
        }
    }
}
