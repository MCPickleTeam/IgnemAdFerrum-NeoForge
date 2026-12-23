package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.MouseHandler;
import net.picklejar.ignemadferrum.client.smithing.StationView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void iaf$cursorAtStation(CallbackInfo ci) {
        if (StationView.working()) {
            ci.cancel();
        }
    }
}
