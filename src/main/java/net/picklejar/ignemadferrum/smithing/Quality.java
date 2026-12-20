package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Quality {
    private record Grade(int from, String name, int colour, float factor, double xp, float wear) {
    }

    private static final JsonObject DATA = load();
    public static final int DEFAULT = DATA.get("default").getAsInt();
    private static final List<Grade> GRADES = grades();
    private static final JsonObject ROLL = DATA.getAsJsonObject("roll");
    private static final JsonObject EFFECTS = DATA.getAsJsonObject("effects");
    private static final TreeMap<Integer, float[]> CRAFT = craft();

    private Quality() {
    }

    public static JsonObject forging() {
        return DATA.has("forging") ? DATA.getAsJsonObject("forging") : new JsonObject();
    }

    private static JsonObject load() {
        JsonObject merged = new JsonObject();
        try {
            var found = Quality.class.getClassLoader().getResources("iaf_smithing/quality.json");
            while (found.hasMoreElements()) {
                try (var reader = new InputStreamReader(found.nextElement().openStream(), StandardCharsets.UTF_8)) {
                    JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(entry -> merged.add(entry.getKey(), entry.getValue()));
                }
            }
        } catch (Exception exception) {
            IgnemAdFerrum.LOGGER.warn("Bad iaf_smithing/quality.json: " + exception.getMessage());
        }
        return merged;
    }

    private static List<Grade> grades() {
        List<Grade> grades = new ArrayList<>();
        DATA.getAsJsonArray("grades").forEach(element -> {
            JsonObject grade = element.getAsJsonObject();
            grades.add(new Grade(grade.get("from").getAsInt(), grade.get("name").getAsString(),
                    Integer.parseInt(grade.get("colour").getAsString().replace("#", ""), 16), grade.get("factor").getAsFloat(),
                    grade.has("xp") ? grade.get("xp").getAsDouble() : 0, grade.has("wear") ? grade.get("wear").getAsFloat() : 1.0F));
        });
        return grades;
    }

    private static TreeMap<Integer, float[]> craft() {
        TreeMap<Integer, float[]> levels = new TreeMap<>();
        DATA.getAsJsonObject("craft").entrySet().forEach(entry -> {
            JsonObject weights = entry.getValue().getAsJsonObject();
            float[] shares = new float[GRADES.size()];
            float sum = 0;
            for (int i = 0; i < shares.length; i++) {
                String name = GRADES.get(i).name();
                shares[i] = weights.has(name) ? weights.get(name).getAsFloat() : 0;
                sum += shares[i];
            }
            for (int i = 0; i < shares.length; i++) {
                shares[i] /= sum;
            }
            levels.put(Integer.parseInt(entry.getKey()), shares);
        });
        return levels;
    }

    public static float[] craftChances(int level) {
        var low = CRAFT.floorEntry(level);
        var high = CRAFT.ceilingEntry(level);
        if (low == null || high == null) {
            return (low == null ? high : low).getValue().clone();
        }
        float part = low.getKey().equals(high.getKey()) ? 0 : (level - low.getKey()) / (float) (high.getKey() - low.getKey());
        float[] chances = new float[GRADES.size()];
        for (int i = 0; i < chances.length; i++) {
            chances[i] = low.getValue()[i] + (high.getValue()[i] - low.getValue()[i]) * part;
        }
        return chances;
    }

    public static int middle(int grade) {
        int next = grade + 1 < GRADES.size() ? GRADES.get(grade + 1).from() : 100;
        return (GRADES.get(grade).from() + next) / 2;
    }

    public static void craft(ItemStack stack, int level, RandomSource random) {
        float[] chances = craftChances(level);
        float left = random.nextFloat();
        int grade = 0;
        for (int i = 0; i < chances.length; i++) {
            if (chances[i] > 0) {
                grade = i;
                left -= chances[i];
                if (left < 0) {
                    break;
                }
            }
        }
        set(stack, middle(grade));
    }

    public static int of(ItemStack stack) {
        Integer quality = stack.get(Smithing.QUALITY.get());
        return quality == null ? DEFAULT : quality;
    }

    public static void set(ItemStack stack, int quality) {
        stack.set(Smithing.QUALITY.get(), Math.clamp(quality, 0, 100));
    }

    public static void add(ItemStack stack, int amount) {
        set(stack, of(stack) + amount);
    }

    public static int grade(int quality) {
        int grade = 0;
        for (int i = 0; i < GRADES.size(); i++) {
            if (quality >= GRADES.get(i).from()) {
                grade = i;
            }
        }
        return grade;
    }

    public static float wear(ItemStack stack) {
        return GRADES.get(grade(of(stack))).wear();
    }

    public static double xp(int quality) {
        return GRADES.get(grade(quality)).xp();
    }

    public static double xp(ItemStack stack) {
        return GRADES.get(grade(of(stack))).xp();
    }

    public static float factor(int quality) {
        return GRADES.get(grade(quality)).factor();
    }

    public static float factor(ItemStack stack) {
        return factor(of(stack));
    }

    public static float effect(String what, float factor) {
        float share = EFFECTS.has(what) ? EFFECTS.get(what).getAsFloat() : 0;
        return 1 - share + share * factor;
    }

    public static Component gradeName(int grade) {
        return Component.translatable("smithing.iaf.quality." + GRADES.get(grade).name());
    }

    public static int gradeColour(int grade) {
        return GRADES.get(grade).colour();
    }

    public static int from(String name) {
        return GRADES.stream().filter(grade -> grade.name().equals(name)).mapToInt(Grade::from).findFirst().orElse(100);
    }

    public static Component name(int quality) {
        Grade grade = GRADES.get(grade(quality));
        return Component.translatable("smithing.iaf.quality." + grade.name()).withColor(grade.colour());
    }

    public static void roll(ItemStack stack, float skill, RandomSource random) {
        int quality = of(stack);
        int grade = grade(quality);
        float rise = (ROLL.get("rise").getAsFloat() + ROLL.get("rise_skill").getAsFloat() * skill) * (1.0F - grade / ROLL.get("rise_drop").getAsFloat());
        float fall = Math.max(ROLL.get("fall_min").getAsFloat(), ROLL.get("fall").getAsFloat() - ROLL.get("fall_skill").getAsFloat() * skill);
        float r = random.nextFloat();
        if (r < rise && grade < GRADES.size() - 1) {
            set(stack, GRADES.get(grade + 1).from() + random.nextInt(3));
        } else if (r > 1 - fall && grade > 0) {
            set(stack, GRADES.get(grade).from() - 1 - random.nextInt(3));
        }
    }
}
