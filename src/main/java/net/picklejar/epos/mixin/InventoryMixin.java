package net.picklejar.epos.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.equipment.RightHand;
import net.picklejar.epos.equipment.TooHeavyTho;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow
    @Final
    public Player player;

    @Shadow
    public abstract ItemStack getItem(int slot);

    @Shadow
    public abstract int getSelectedSlot();

    @Shadow
    private int selected;

    @Shadow
    public abstract void setItem(int slot, ItemStack stack);

    @Inject(method = "setSelectedSlot", at = @At("HEAD"), cancellable = true)
    private void epos$selectRightHand(int slot, CallbackInfo info) {
        if (slot == RightHand.PLACE) {
            selected = slot;
            info.cancel();
        }
    }

    @Inject(method = "getSelectedItem", at = @At("HEAD"), cancellable = true)
    private void epos$inRightHand(CallbackInfoReturnable<ItemStack> cir) {
        if (selected == RightHand.PLACE) {
            cir.setReturnValue(getItem(selected));
        }
    }

    @Inject(method = "setSelectedItem", at = @At("HEAD"), cancellable = true)
    private void epos$intoRightHand(ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (selected == RightHand.PLACE) {
            ItemStack before = getItem(selected);
            setItem(selected, stack);
            cir.setReturnValue(before);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void epos$tickRightHand(CallbackInfo info) {
        ItemStack held = getItem(RightHand.PLACE);
        if (!held.isEmpty()) {
            held.inventoryTick(player.level(), player, selected == RightHand.PLACE ? EquipmentSlot.MAINHAND : null);
        }
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void epos$freeOpenSlot(CallbackInfoReturnable<Integer> cir) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (TooHeavyTho.open(player, i) && !TooHeavyTho.onlyFor(player, i) && getItem(i).isEmpty()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("RETURN"), cancellable = true)
    private void epos$roomOnlyInOpen(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int found = cir.getReturnValue();
        if (found < 0 || found >= Inventory.INVENTORY_SIZE || TooHeavyTho.open(player, found)) {
            return;
        }
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack there = getItem(i);
            if (TooHeavyTho.open(player, i) && !there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack)
                    && there.isStackable() && there.getCount() < there.getMaxStackSize()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }

    @ModifyExpressionValue(method = {"add(ILnet/minecraft/world/item/ItemStack;)Z", "addResource(Lnet/minecraft/world/item/ItemStack;)I",
            "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getFreeSlot()I"))
    private int epos$freeForIt(int found, @Local(argsOnly = true) ItemStack stack) {
        return TooHeavyTho.free(player, stack);
    }

    @ModifyExpressionValue(method = "add(ILnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;hasInfiniteMaterials()Z"))
    private boolean epos$keepWhatDoesNotFit(boolean infinite) {
        return infinite && !TooHeavyTho.limited();
    }

    @Inject(method = "getSuitableHotbarSlot", at = @At("RETURN"), cancellable = true)
    private void epos$handsOnly(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() >= TooHeavyTho.hands()) {
            int selected = getSelectedSlot();
            cir.setReturnValue(selected < TooHeavyTho.hands() ? selected : 0);
        }
    }
}
