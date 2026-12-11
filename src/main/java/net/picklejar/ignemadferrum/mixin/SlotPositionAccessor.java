package net.picklejar.ignemadferrum.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets a container screen lay the player's places out anew (only as many as can be carried, see Carrying). */
@Mixin(Slot.class)
public interface SlotPositionAccessor {
    @Mutable
    @Accessor("x")
    void iaf$setX(int x);

    @Mutable
    @Accessor("y")
    void iaf$setY(int y);
}
