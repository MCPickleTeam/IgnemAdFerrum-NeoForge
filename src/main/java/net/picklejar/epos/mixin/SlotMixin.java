package net.picklejar.epos.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.item.Carrying;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
public abstract class SlotMixin {
    @Shadow
    @Final
    public Container container;

    @Shadow
    public abstract int getContainerSlot();

    private boolean epos$shut() {
        return container instanceof Inventory inventory && !TooHeavyTho.open(inventory.player, getContainerSlot());
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void epos$mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (epos$shut() || container instanceof Inventory inventory && !TooHeavyTho.takes(inventory.player, getContainerSlot(), stack) || !(container instanceof Inventory) && Carrying.kept(stack)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void epos$isActive(CallbackInfoReturnable<Boolean> cir) {
        if (epos$shut()) {
            cir.setReturnValue(false);
        }
    }
}
