package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Quality {
    private record Grade(int from, String name, int colour, float factor) {
    }

    private static final JsonObject DATA = load();
    public static final int DEFAULT = DATA.get("default").getAsInt();
    private static final List<Grade> GRADES = grades();
    private static final JsonObject ROLL = DATA.getAsJsonObject("roll");
    private static final JsonObject EFFECTS = DATA.getAsJsonObject("effects");

    private Quality() {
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
                    Integer.parseInt(grade.get("colour").getAsString().replace("#", ""), 16), grade.get("factor").getAsFloat()));
        });
        return grades;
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
