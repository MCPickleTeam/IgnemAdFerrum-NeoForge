package net.picklejar.ignemadferrum.client;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.picklejar.ignemadferrum.combat.ArmorStats;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.combat.DamageProfile;
import net.picklejar.ignemadferrum.combat.FencingManualItem;
import net.picklejar.ignemadferrum.combat.WeaponStats;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;
import net.picklejar.ignemadferrum.equipment.Soiling;

/**
 * Combat values in item tooltips, for any item that has them (vanilla ones too): for a weapon, how its blows split
 * into thrust, strike and slash and how hard it hits; for a worn piece, its defense against each and what it covers.
 */
public final class CombatTooltips {
    private CombatTooltips() {
    }

    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (CombatData.isWeapon(stack)) {
            WeaponStats weapon = CombatData.weapon(stack);
            if (weapon.isTraining()) {
                lines.add(Component.translatable("combat.iaf.tooltip.training").withStyle(ChatFormatting.GOLD));
            }
            lines.add(Component.translatable("combat.iaf.tooltip.weapon").withStyle(ChatFormatting.GRAY));
            lines.add(profile(weapon.panel(), ChatFormatting.BLUE));
            lines.add(Component.translatable("combat.iaf.tooltip.impact", EquipmentItem.format(weapon.baseImpact()))
                    .withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable("combat.iaf.tooltip.reach",
                    String.format(Locale.ROOT, "%.1f", weapon.reach())).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.getItem() instanceof FencingManualItem manual && manual.combo() != null) {
            lines.add(FencingManualItem.blows(manual.combo()).copy()
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("combat.iaf.manual.tooltip").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.getItem() instanceof EquipmentItem) {
            soil(lines, stack, Soiling.DIRT, "dirt", ChatFormatting.GOLD);
            soil(lines, stack, Soiling.BLOOD, "blood", ChatFormatting.DARK_RED);
            soil(lines, stack, Soiling.WET, "wet", ChatFormatting.AQUA);
        }
        ArmorStats armor = CombatData.armor(stack);
        if (!armor.parts().isEmpty()) {
            lines.add(Component.translatable("combat.iaf.tooltip.defense").withStyle(ChatFormatting.GRAY));
            lines.add(profile(armor.defense(), ChatFormatting.BLUE));
            String covered = armor.parts().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(entry -> Component.translatable("combat.iaf.part." + entry.getKey().id).getString()
                            + (entry.getValue().protection() < 0.999
                                    ? " " + Math.round(entry.getValue().protection() * 100) + "%" : ""))
                    .collect(Collectors.joining(", "));
            lines.add(Component.translatable("combat.iaf.tooltip.covers", covered).withStyle(ChatFormatting.DARK_GRAY));
            if (armor.movementSpeedPenalty() > 0) {
                lines.add(Component.translatable("combat.iaf.tooltip.movement",
                        Math.round(armor.movementSpeedPenalty() * 100)).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    // "Thrust x · Strike y · Slash z", leaving out the kinds at zero
    private static Component profile(DamageProfile profile, ChatFormatting colour) {
        StringBuilder text = new StringBuilder();
        append(text, "thrust", profile.thrust());
        append(text, "strike", profile.strike());
        append(text, "slash", profile.slash());
        return Component.literal(" " + text).withStyle(colour);
    }

    private static void append(StringBuilder text, String kind, double value) {
        if (value <= 0) {
            return;
        }
        if (!text.isEmpty()) {
            text.append("  ");
        }
        text.append(Component.translatable("combat.iaf.kind." + kind).getString()).append(' ')
                .append(EquipmentItem.format(value));
    }


    // a line for dirt, blood or wet on a worn thing, if there is a noticeable amount
    private static void soil(List<Component> lines, ItemStack stack, String key, String name, ChatFormatting colour) {
        double value = Soiling.get(stack, key);
        if (value >= 0.05) {
            lines.add(Component.translatable("condition.iaf.soil." + name, Math.round(value * 100)).withStyle(colour));
        }
    }
}
