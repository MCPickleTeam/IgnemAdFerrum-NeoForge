package net.picklejar.epos.client;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.picklejar.epos.combat.ArmorStats;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.DamageProfile;
import net.picklejar.epos.combat.FencingManualItem;
import net.picklejar.epos.combat.WeaponStats;
import net.picklejar.epos.equipment.EquipmentItem;
import net.picklejar.epos.item.Carrying;
import net.picklejar.epos.equipment.Soiling;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.smithing.Heft;
import net.picklejar.epos.smithing.ModularTools;

public final class CombatTooltips {
    private CombatTooltips() {
    }

    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (event.getContext().registries() != null) {
            Carrying.load(stack, event.getContext().registries()).forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
        }
        if (CombatData.isWeapon(stack)) {
            WeaponStats weapon = CombatData.weapon(stack);
            if (weapon.isTraining()) {
                lines.add(Component.translatable("combat.epos.tooltip.training").withStyle(ChatFormatting.GOLD));
            }
            lines.add(Component.translatable("combat.epos.tooltip.weapon").withStyle(ChatFormatting.GRAY));
            double base = stack.getAttributeModifiers().compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 1.0,
                    net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            double piercing = net.picklejar.epos.combat.CombatDamage.piercing(stack);
            DamageProfile panel = weapon.panel();
            blow(lines, "thrust", base, panel.thrust(), panel.total(), piercing);
            blow(lines, "slash", base, panel.slash(), panel.total(), piercing);
            blow(lines, "strike", base, panel.strike(), panel.total(), piercing);
            lines.add(Component.translatable("combat.epos.tooltip.impact", EquipmentItem.format(net.picklejar.epos.combat.Fittings.impact(stack)))
                    .withStyle(ChatFormatting.DARK_GRAY));
            if (ModularTools.isTool(stack)) {
                lines.add(Component.translatable("combat.epos.tooltip.weight", String.format(Locale.ROOT, "%.1f", Heft.of(stack).weight()),
                        String.format(Locale.ROOT, "%.2f", Heft.speed(stack))).withStyle(ChatFormatting.DARK_GRAY));
            }
            double holds = net.picklejar.epos.combat.WeaponWear.holds(stack);
            if (holds < 0.995) {
                lines.add(Component.translatable("combat.epos.tooltip.worn", Math.round((1 - holds) * 100)).withStyle(ChatFormatting.RED));
            }
            var holder = net.minecraft.client.Minecraft.getInstance().player;
            int need = Heft.need(stack);
            if (need > 1) {
                boolean weak = holder != null && Skills.level(holder, Skill.STRENGTH) < need;
                lines.add(Component.translatable(weak ? "combat.epos.tooltip.too_heavy" : "combat.epos.tooltip.need", need)
                        .withStyle(weak ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
            }
            if (!CombatData.isShield(stack)) {
                var fitted = net.picklejar.epos.combat.Fittings.of(stack);
                var player = net.minecraft.client.Minecraft.getInstance().player;
                double window = (player == null ? net.picklejar.epos.combat.Guard.PERFECT_WINDOW_TICKS
                        : net.picklejar.epos.skills.Skills.perfectWindow(player)) / 20.0 + fitted.window();
                lines.add(Component.translatable("combat.epos.tooltip.block", Math.round(fitted.block() * 100),
                        String.format(Locale.ROOT, "%.2f", fitted.cost()), String.format(Locale.ROOT, "%.2f", window))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            lines.add(Component.translatable("combat.epos.tooltip.reach",
                    String.format(Locale.ROOT, "%.1f", weapon.reach())).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.getItem() instanceof FencingManualItem manual && manual.combo() != null) {
            lines.add(FencingManualItem.blows(manual.combo()).copy()
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("combat.epos.manual.tooltip").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.getItem() instanceof EquipmentItem) {
            soil(lines, stack, Soiling.DIRT, "dirt", ChatFormatting.GOLD);
            soil(lines, stack, Soiling.BLOOD, "blood", ChatFormatting.DARK_RED);
            soil(lines, stack, Soiling.WET, "wet", ChatFormatting.AQUA);
        }
        ArmorStats armor = CombatData.armor(stack);
        if (!armor.parts().isEmpty()) {
            lines.add(Component.translatable("combat.epos.tooltip.defense").withStyle(ChatFormatting.GRAY));
            lines.add(profile(armor.defense(), ChatFormatting.BLUE));
            String covered = armor.parts().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(entry -> Component.translatable("combat.epos.part." + entry.getKey().id).getString()
                            + (entry.getValue().protection() < 0.999
                                    ? " " + Math.round(entry.getValue().protection() * 100) + "%" : ""))
                    .collect(Collectors.joining(", "));
            lines.add(Component.translatable("combat.epos.tooltip.covers", covered).withStyle(ChatFormatting.DARK_GRAY));
            if (armor.movementSpeedPenalty() > 0) {
                lines.add(Component.translatable("combat.epos.tooltip.movement",
                        Math.round(armor.movementSpeedPenalty() * 100)).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static void blow(List<Component> lines, String kind, double base, double weight, double total, double piercing) {
        if (weight <= 0 || total <= 0) {
            return;
        }
        lines.add(Component.translatable("combat.epos.tooltip.blow", Component.translatable("combat.epos.kind." + kind),
                String.format(Locale.ROOT, "%.1f", base * weight / total),
                (int) net.picklejar.epos.combat.CombatDamage.penetration(base, weight, piercing)).withStyle(ChatFormatting.BLUE));
    }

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
        text.append(Component.translatable("combat.epos.kind." + kind).getString()).append(' ')
                .append(EquipmentItem.format(value));
    }

    private static void soil(List<Component> lines, ItemStack stack, String key, String name, ChatFormatting colour) {
        double value = Soiling.get(stack, key);
        if (value >= 0.05) {
            lines.add(Component.translatable("condition.epos.soil." + name, Math.round(value * 100)).withStyle(colour));
        }
    }
}
