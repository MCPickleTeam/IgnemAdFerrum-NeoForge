package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Server-side state for an active timed interaction.
 * Stores the full context needed to replay the vanilla interaction on completion.
 */
public record InteractionState(
        long startTick,
        int durationTicks,
        BlockPos targetPos,
        BlockHitResult hitVec,
        InteractionHand hand,
        ItemStack itemInHand
) {
    public float progress(long currentTick) {
        long elapsed = currentTick - startTick;
        return Math.min(1.0f, (float) elapsed / durationTicks);
    }

    public boolean isComplete(long currentTick) {
        return progress(currentTick) >= 1.0f;
    }
}
