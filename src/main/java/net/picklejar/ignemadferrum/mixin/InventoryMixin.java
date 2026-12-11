package net.picklejar.ignemadferrum.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.equipment.Carrying;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Picking things up only fills the places one can carry in ({@link Carrying}). */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow
    @Final
    public net.minecraft.world.entity.player.Player player;

    @Shadow
    public abstract ItemStack getItem(int slot);

    @Shadow
    public abstract int getSelectedSlot();

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void iaf$freeOpenSlot(CallbackInfoReturnable<Integer> cir) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (Carrying.open(player, i) && getItem(i).isEmpty()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("RETURN"), cancellable = true)
    private void iaf$roomOnlyInOpen(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int found = cir.getReturnValue();
        if (found < 0 || found >= Inventory.INVENTORY_SIZE || Carrying.open(player, found)) {
            return;
        }
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack there = getItem(i);
            if (Carrying.open(player, i) && !there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack)
                    && there.isStackable() && there.getCount() < there.getMaxStackSize()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }

    /**
     * In creative mode vanilla makes whatever does not fit vanish (with a full 36 places that was rare; with five it
     * is every pick-up): here it stays on the ground instead, as in survival.
     */
    @org.spongepowered.asm.mixin.injection.Redirect(method = "add(ILnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;hasInfiniteMaterials()Z"))
    private boolean iaf$keepWhatDoesNotFit(net.minecraft.world.entity.player.Player who) {
        return false;
    }

    @Inject(method = "getSuitableHotbarSlot", at = @At("RETURN"), cancellable = true)
    private void iaf$handsOnly(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() >= Carrying.hands()) {
            int selected = getSelectedSlot();
            cir.setReturnValue(selected < Carrying.hands() ? selected : 0);
        }
    }
}
