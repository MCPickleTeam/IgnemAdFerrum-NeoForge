package net.picklejar.ignemadferrum.compat.jei;

import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.smithing.MailWork;

abstract class Craft<T> implements IRecipeCategory<T> {
    static final int WIDTH = 150;
    static final int TEXT = 0xFF404040;

    private final IRecipeType<T> type;
    private final IDrawable icon;
    private final int height;
    final ItemStack station;

    Craft(IGuiHelper gui, IRecipeType<T> type, String station, int height) {
        this.type = type;
        this.station = stack(station, 1);
        this.icon = gui.createDrawableItemStack(this.station);
        this.height = height;
    }

    @Override
    public IRecipeType<T> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.iaf." + type.getUid().getPath());
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    static ItemStack stack(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
    }

    static List<ItemStack> stacks(String id, int count) {
        if (!id.startsWith("#")) {
            return List.of(stack(id, count));
        }
        return BuiltInRegistries.ITEM.getOrThrow(ItemTags.create(Identifier.parse(id.substring(1)))).stream()
                .map(item -> new ItemStack(item, count)).toList();
    }

    static List<ItemStack> stacks(MailWork.Need need) {
        return stacks(need.item(), need.count());
    }

    static IRecipeSlotBuilder in(IRecipeLayoutBuilder builder, int x, int y, List<ItemStack> stacks) {
        return builder.addInputSlot(x, y).addItemStacks(stacks).setStandardSlotBackground();
    }

    static IRecipeSlotBuilder out(IRecipeLayoutBuilder builder, int x, int y, ItemStack stack) {
        return builder.addOutputSlot(x, y).add(stack).setStandardSlotBackground();
    }

    // 0..1, over and over
    static float cycle(int millis) {
        return (System.currentTimeMillis() % millis) / (float) millis;
    }

    static void item(GuiGraphicsExtractor graphics, ItemStack stack, float x, float y, float scale, float degrees) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().rotate(degrees * Mth.DEG_TO_RAD);
        graphics.pose().scale(scale);
        graphics.item(stack, -8, -8);
        graphics.pose().popMatrix();
    }

    static void text(GuiGraphicsExtractor graphics, String text, int x, int y) {
        graphics.text(Minecraft.getInstance().font, text, x, y, TEXT, false);
    }

    static void centered(GuiGraphicsExtractor graphics, String text, int x, int y) {
        text(graphics, text, x - Minecraft.getInstance().font.width(text) / 2, y);
    }

    // raised slowly, down fast; returns how hard the thing under it is hit right now (1..0)
    static float hammer(GuiGraphicsExtractor graphics, float x, float y) {
        float t = cycle(1100);
        float raised = t < 0.6F ? Mth.sin(t / 0.6F * Mth.HALF_PI) : Math.max(0, 1 - (t - 0.6F) / 0.12F);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 13, y + 5);
        graphics.pose().rotate((raised * 55 - 80) * Mth.DEG_TO_RAD);
        graphics.item(IafJei.hammer(), -2, -14);
        graphics.pose().popMatrix();
        return t < 0.72F ? 0 : Math.max(0, 1 - (t - 0.72F) / 0.15F);
    }

    static void fire(GuiGraphicsExtractor graphics, int left, int right, int bottom) {
        long step = System.currentTimeMillis() / 110;
        for (int x = left; x < right; x += 2) {
            int tall = 4 + (int) (Mth.frac(Mth.sin(x * 12.99F + step % 1000 * 78.23F) * 437.58F) * 7);
            graphics.fill(x, bottom - tall, x + 2, bottom, 0xFFD8581C);
            graphics.fill(x, bottom - tall * 2 / 3, x + 2, bottom, 0xFFF09A2C);
            graphics.fill(x, bottom - tall / 3, x + 2, bottom, 0xFFFFE08A);
        }
    }

    static String percent(float share) {
        return Math.round(share * 100) + "%";
    }

    static String time(int ticks) {
        int seconds = ticks / 20;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }
}
