package net.picklejar.ignemadferrum.equipment;

import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Something worn in one place of the layered equipment: clothing, under-armour, armour or an accessory. How it
 * protects is in the combat data (like any armour); here is how warm it is and what it weighs.
 */
public final class EquipmentItem extends Item {
    // how warm it keeps its wearer and what it weighs (kg); its protection is in the combat data
    public record Stats(double warmth, double weight) {
        public static final Stats NONE = new Stats(0, 0);

        public Stats plus(Stats other) {
            return new Stats(warmth + other.warmth, weight + other.weight);
        }
    }

    public static final double BROKEN_SHARE = 0.1;

    private final EquipmentSlotKind kind;
    private final Stats stats;

    public EquipmentItem(Properties properties, EquipmentSlotKind kind, Stats stats) {
        super(properties.stacksTo(1));
        this.kind = kind;
        this.stats = stats;
    }

    public EquipmentSlotKind kind() {
        return kind;
    }

    public Stats stats() {
        return stats;
    }

    public static boolean broken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("equipment.iaf.place." + kind.ghost()).withStyle(ChatFormatting.GRAY));
        if (broken(stack)) {
            tooltip.accept(Component.translatable("equipment.iaf.broken").withStyle(ChatFormatting.RED));
        }
        line(tooltip, "warmth", stats.warmth);
        if (stats.weight > 0) {
            tooltip.accept(Component.translatable("equipment.iaf.stat.weight_value", format(stats.weight))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void line(Consumer<Component> tooltip, String stat, double value) {
        if (value != 0) {
            tooltip.accept(Component.translatable("equipment.iaf.stat." + stat).append(": +" + format(value))
                    .withStyle(ChatFormatting.BLUE));
        }
    }

    public static String format(double value) {
        return value == Math.rint(value) ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
    }
}
