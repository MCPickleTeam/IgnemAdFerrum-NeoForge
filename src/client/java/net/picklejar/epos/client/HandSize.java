package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.picklejar.epos.client.smithing.PieceLayers;
import org.jspecify.annotations.Nullable;

public final class HandSize {
    private static final float BODY = 0.9375F;
    private static final ItemStackRenderState HELD = new ItemStackRenderState();

    private HandSize() {
    }

    public static void fit(ItemStackRenderState shown, ItemStack stack, @Nullable Level level, float around, boolean thin) {
        if (shown.isEmpty() || around <= 0) {
            return;
        }
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(HELD, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, level, null, 0);
        float size = factor(((PieceLayers) HELD).epos$size(), ((PieceLayers) shown).epos$size(), around);
        ((PieceLayers) shown).epos$resize(size, thin ? Math.min(1, size) : size);
    }

    static float factor(float held, float shown, float around) {
        return held <= 0 || shown <= 0 ? 1 : held * BODY / (shown * around);
    }
}
