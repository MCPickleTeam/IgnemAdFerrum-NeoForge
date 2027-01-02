package net.picklejar.epos.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.picklejar.epos.smithing.Edge;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Smithing;

public final class EdgeMark {
    private static final int WIDTH = 13;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;

    private EdgeMark() {
    }

    public static void register(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.forEach(item -> event.register(item, EdgeMark::render));
    }

    private static boolean render(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {
        if (stack.has(Smithing.EDGE.get()) && !Edge.broken(stack)) {
            int top = y + (stack.isBarVisible() ? 11 : 13);
            graphics.fill(x + 2, top, x + 2 + WIDTH, top + 2, BLACK);
            graphics.fill(x + 2, top, x + 2 + Math.round(WIDTH * Edge.of(stack)), top + 1, WHITE);
        }
        return false;
    }

    public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (Edge.broken(stack)) {
            event.getToolTip().add(Component.translatable("combat.epos.tooltip.broken").withStyle(ChatFormatting.RED));
            return;
        }
        float worn = ModularTools.isTool(stack) ? 0 : stack.getOrDefault(Smithing.WEAR.get(), 0.0F);
        if (worn > 0.005F) {
            event.getToolTip().add(Component.translatable("combat.epos.tooltip.head_worn", Math.round(worn * 100)).withStyle(ChatFormatting.RED));
        }
        if (ModularTools.isTool(stack) && stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1) {
            event.getToolTip().add(Component.translatable("combat.epos.tooltip.spent").withStyle(ChatFormatting.RED));
        }
        if (Edge.has(stack)) {
            long loses = Math.round((1 - Edge.keen(stack)) * 100);
            event.getToolTip().add(loses > 0
                    ? Component.translatable("combat.epos.tooltip.blunt", Math.round(Edge.of(stack) * 100), loses).withStyle(ChatFormatting.RED)
                    : Component.translatable("combat.epos.tooltip.edge", Math.round(Edge.of(stack) * 100)).withStyle(ChatFormatting.WHITE));
        }
    }
}
