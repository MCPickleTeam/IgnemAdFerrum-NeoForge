package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerClass;

/**
 * Server-side state for an active timed interaction.
 * Stores the full context needed to replay the vanilla interaction on completion.
 */
public class InteractionState {

    private final long startTick;
    private final int durationTicks;
    private final InteractionContext.Kind kind;
    private final TimerClass timerClass;

    // Block-specific fields
    private final BlockPos targetPos;
    private final BlockHitResult hitVec;

    // Entity-specific fields
    private final Identifier targetEntityId;
    private final int targetEntityIdNum; // numeric entity ID for lookup

    // Common fields
    private final InteractionHand hand;
    private final ItemStack itemInHand;

    // create from InteractionContext
    public InteractionState(long startTick, int durationTicks, InteractionContext context, TimerClass timerClass) {
        this.startTick = startTick;
        this.durationTicks = durationTicks;
        this.kind = context.kind();
        this.timerClass = timerClass;
        this.targetPos = context.targetPos();
        this.hitVec = context.hitResult();
        this.targetEntityId = context.targetEntity() != null ?
                BuiltInRegistries.ENTITY_TYPE.getKey(context.targetEntity().getType()) : null;
        this.targetEntityIdNum = context.targetEntity() != null ? context.targetEntity().getId() : -1;
        this.hand = context.hand();
        this.itemInHand = context.stack().copy();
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
    public InteractionContext.Kind getKind() { return kind; }
    public TimerClass getTimerClass() { return timerClass; }
    public BlockPos getTargetPos() { return targetPos; }
    public BlockHitResult getHitVec() { return hitVec; }
    public Identifier getTargetEntityId() { return targetEntityId; }
    public int getTargetEntityIdNum() { return targetEntityIdNum; }
    public InteractionHand getHand() { return hand; }
    public ItemStack getItemInHand() { return itemInHand; }
}
