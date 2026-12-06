package net.picklejar.ignemadferrum.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.equipment.Carrying;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In every screen, the player's shut inventory places ({@link Carrying}) are hidden and take nothing. */
@Mixin(Slot.class)
public abstract class SlotMixin {
    @Shadow
    @Final
    public Container container;

    @Shadow
    public abstract int getContainerSlot();

    private boolean iaf$shut() {
        return container instanceof Inventory inventory && !Carrying.open(inventory.player, getContainerSlot());
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void iaf$mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (iaf$shut()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void iaf$isActive(CallbackInfoReturnable<Boolean> cir) {
        if (iaf$shut()) {
            cir.setReturnValue(false);
        }
    }
}
