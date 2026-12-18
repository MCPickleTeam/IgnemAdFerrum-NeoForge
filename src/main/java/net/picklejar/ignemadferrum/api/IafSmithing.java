package net.picklejar.ignemadferrum.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.smithing.Crucibles;
import net.picklejar.ignemadferrum.smithing.Metals;
import net.picklejar.ignemadferrum.smithing.Quality;

public final class IafSmithing {
    private IafSmithing() {
    }

    public record Metal(String id, List<String> items, float workMin, float workMax, float burns, float hardness) {
    }

    public record Share(float min, float max) {
    }

    public record Alloy(String id, String result, float melts, Map<String, Share> parts) {
    }

    public static int quality(ItemStack stack) {
        return Quality.of(stack);
    }

    public static int grade(ItemStack stack) {
        return Quality.grade(Quality.of(stack));
    }

    public static Component gradeName(ItemStack stack) {
        return Quality.name(Quality.of(stack));
    }

    public static float worth(ItemStack stack) {
        return Quality.factor(stack);
    }

    public static Optional<Metal> metal(ItemStack stack) {
        Metals.Metal metal = Metals.of(stack);
        if (metal == null) {
            return Optional.empty();
        }
        return Optional.of(new Metal(metal.id().toString(), List.copyOf(metal.items()), metal.workMin(), metal.workMax(),
                metal.burns(), metal.hardness()));
    }

    public static List<Alloy> alloys() {
        return Crucibles.alloysForApi();
    }
}
