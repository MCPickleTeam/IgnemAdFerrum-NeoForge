package net.picklejar.ignemadferrum.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.picklejar.ignemadferrum.client.smithing.StationBook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class GuiMixin {
    @WrapOperation(method = "extractOverlayMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"))
    private void iaf$besideTheSheet(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int colour, Operation<Void> original) {
        if (!StationBook.message(graphics, font, text, y, colour)) {
            original.call(graphics, font, text, x, y, width, colour);
        }
    }
}
