package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Server-side state for an active timed interaction.
 * Stores the full context needed to replay the vanilla interaction on completion.
 * Supports both block and entity targets.
 */
public class InteractionState {

    public enum Type {
        BLOCK,
        ENTITY
    }

    private final long startTick;
    private final int durationTicks;
    private final Type type;

    // Block-specific fields
    private final BlockPos targetPos;
    private final BlockHitResult hitVec;

    // Entity-specific fields
    private final Identifier targetEntityId;
    private final int targetEntityIdNum; // numeric entity ID for lookup

    // Common fields
    private final InteractionHand hand;
    private final ItemStack itemInHand;

    public InteractionState(long startTick, int durationTicks, BlockPos targetPos,
                            BlockHitResult hitVec, InteractionHand hand, ItemStack itemInHand) {
        this.startTick = startTick;
        this.durationTicks = durationTicks;
        this.type = Type.BLOCK;
        this.targetPos = targetPos;
        this.hitVec = hitVec;
        this.targetEntityId = null;
        this.targetEntityIdNum = -1;
        this.hand = hand;
        this.itemInHand = itemInHand;
    }

    public InteractionState(long startTick, int durationTicks, Entity target,
                            InteractionHand hand, ItemStack itemInHand) {
        this.startTick = startTick;
        this.durationTicks = durationTicks;
        this.type = Type.ENTITY;
        this.targetPos = null;
        this.hitVec = null;
        this.targetEntityId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        this.targetEntityIdNum = target.getId();
        this.hand = hand;
        this.itemInHand = itemInHand;
    }

    public float progress(long currentTick) {
        long elapsed = currentTick - startTick;
        return Math.min(1.0f, (float) elapsed / durationTicks);
    }

    public boolean isComplete(long currentTick) {
        return progress(currentTick) >= 1.0f;
    }

    // Getters
    public long getStartTick() { return startTick; }
    public int getDurationTicks() { return durationTicks; }
    public Type getType() { return type; }
    public BlockPos getTargetPos() { return targetPos; }
    public BlockHitResult getHitVec() { return hitVec; }
    public Identifier getTargetEntityId() { return targetEntityId; }
    public int getTargetEntityIdNum() { return targetEntityIdNum; }
    public InteractionHand getHand() { return hand; }
    public ItemStack getItemInHand() { return itemInHand; }
}
