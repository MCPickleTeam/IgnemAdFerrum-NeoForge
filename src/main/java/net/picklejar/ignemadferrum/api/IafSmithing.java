package net.picklejar.ignemadferrum.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.smithing.Crucibles;
import net.picklejar.ignemadferrum.smithing.Metals;
import net.picklejar.ignemadferrum.smithing.Quality;

/**
 * Read-only view of IAF smithing: the quality of forged things, the metal a stack is of, and the alloys a crucible
 * can pour. Metals and alloys come from the data packs ({@code data/<ns>/smithing/metals}, {@code .../alloys}).
 *
 * @since 0.5.4
 */
public final class IafSmithing {
    private IafSmithing() {
    }

    /** a metal: its items (ids or #tags), the heat it's worked at, the heat that burns it, how hard it works */
    public record Metal(String id, List<String> items, float workMin, float workMax, float burns, float hardness) {
    }

    /** the share range of one metal in an alloy (0..1) */
    public record Share(float min, float max) {
    }

    /** an alloy: the ingot it pours, where it melts, and each metal in it (by its ingot id) with its share */
    public record Alloy(String id, String result, float melts, Map<String, Share> parts) {
    }

    /** the quality of a forged thing, 0..100 ({@value Quality#DEFAULT} if it was never forged) */
    public static int quality(ItemStack stack) {
        return Quality.of(stack);
    }

    /** the grade of a stack's quality: 0 terrible .. 7 legendary */
    public static int grade(ItemStack stack) {
        return Quality.grade(Quality.of(stack));
    }

    /** the grade's name, translated */
    public static Component gradeName(ItemStack stack) {
        return Quality.name(Quality.of(stack));
    }

    /** how much of its worth the stack has for its quality: 0.6 terrible .. 1.6 legendary */
    public static float worth(ItemStack stack) {
        return Quality.factor(stack);
    }

    /** the metal a stack is of, or empty */
    public static Optional<Metal> metal(ItemStack stack) {
        Metals.Metal metal = Metals.of(stack);
        if (metal == null) {
            return Optional.empty();
        }
        return Optional.of(new Metal(metal.id().toString(), List.copyOf(metal.items()), metal.workMin(), metal.workMax(),
                metal.burns(), metal.hardness()));
    }

    /** every alloy the crucibles know */
    public static List<Alloy> alloys() {
        return Crucibles.alloysForApi();
    }
}
