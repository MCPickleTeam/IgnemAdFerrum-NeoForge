package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerPlayer;

public record InteractionContext(
        Kind kind,
        Player player,
        InteractionHand hand,
        ItemStack stack,
        BlockPos targetPos,
        BlockHitResult hitResult,
        Entity targetEntity
) {
    public enum Kind {
        BLOCK_USE,
        ITEM_ON_BLOCK,
        ENTITY_USE,
        ENTITY_ITEM
    }

    public InteractionContext {
        if (targetPos == null && targetEntity == null) {
            throw new IllegalArgumentException("targetPos or targetEntity must be set for " + kind);
        }
    }

    public boolean hasBlockTarget() {
        return targetPos != null;
    }

    public boolean hasEntityTarget() {
        return targetEntity != null;
    }

}
