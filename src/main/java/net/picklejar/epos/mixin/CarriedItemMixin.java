package net.picklejar.epos.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.picklejar.epos.equipment.RightHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CarriedItemMixin {
    @ModifyExpressionValue(method = "handleSetCarriedItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getSelectionSize()I"))
    private int epos$rightHand(int size, @Local(argsOnly = true) ServerboundSetCarriedItemPacket packet) {
        return packet.getSlot() == RightHand.PLACE ? RightHand.PLACE + 1 : size;
    }

    @ModifyExpressionValue(method = "handleEditBook",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;isHotbarSlot(I)Z"))
    private boolean epos$bookInRightHand(boolean hotbar, @Local(argsOnly = true) ServerboundEditBookPacket packet) {
        return hotbar || packet.slot() == RightHand.PLACE;
    }
}
