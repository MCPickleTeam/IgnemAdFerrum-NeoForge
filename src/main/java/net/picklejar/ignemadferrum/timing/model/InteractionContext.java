package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.server.level.ServerPlayer;

/**
 * Context for a single interaction event. Contains all information needed to resolve
 * the timer binding and execute the interaction.
 * 
 * On the server side, player is a ServerPlayer. On the client side, it may be a LocalPlayer.
 * The TimerResolver uses player.level() and player.pick(), which work for both.
 */
public record InteractionContext(
        Kind kind,
        Player player,
        InteractionHand hand,
        ItemStack stack,
        BlockPos targetPos,
        BlockHitResult hitResult,
        Entity targetEntity
) {
    /**
     * Type of interaction being performed.
     */
    public enum Kind {
        /** Right-click on a block with empty hand or non-item-on-block item. */
        BLOCK_USE,
        /** Right-click on a block with an item that acts on the block (hoe, shovel, frame, etc.). */
        ITEM_ON_BLOCK,
        /** Right-click on an entity with empty hand. */
        ENTITY_USE,
        /** Right-click on an entity with an item (shears on sheep, bucket on cow, etc.). */
        ENTITY_ITEM
    }

    public InteractionContext {
        // Validate: at least one target must be set
        if (targetPos == null && targetEntity == null) {
            throw new IllegalArgumentException("targetPos or targetEntity must be set for " + kind);
        }
    }

    /**
     * Whether this interaction has a block target.
     */
    public boolean hasBlockTarget() {
        return targetPos != null;
    }

    /**
     * Whether this interaction has an entity target.
     */
    public boolean hasEntityTarget() {
        return targetEntity != null;
    }

}
