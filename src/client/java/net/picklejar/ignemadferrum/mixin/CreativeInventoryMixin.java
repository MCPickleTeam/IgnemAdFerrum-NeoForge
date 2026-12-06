package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.network.OpenInventoryC2S;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The creative screen's own inventory tab (vanilla armour places) gives way to the layered inventory, as in survival:
 * picking it opens the mod's inventory; reopening the creative screen on it shows the first item tab instead.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeInventoryMixin {
    private boolean iaf$ready;

    @Shadow
    private void selectTab(CreativeModeTab tab) {
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void iaf$afterInit(CallbackInfo info) {
        iaf$ready = true;
    }

    @Inject(method = "selectTab", at = @At("HEAD"), cancellable = true)
    private void iaf$layeredInventory(CreativeModeTab tab, CallbackInfo info) {
        if (tab.getType() != CreativeModeTab.Type.INVENTORY) {
            return;
        }
        info.cancel();
        if (iaf$ready && Minecraft.getInstance().player != null) {
            ClientPacketDistributor.sendToServer(OpenInventoryC2S.INSTANCE);
        } else {
            selectTab(CreativeModeTabs.getDefaultTab());
        }
    }
}
