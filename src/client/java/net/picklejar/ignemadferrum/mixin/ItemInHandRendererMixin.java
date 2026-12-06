package net.picklejar.ignemadferrum.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.client.anim.FirstPersonSwing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swings, guards and stances of the weapon in first person. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void iaf$poseStart(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
            float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
            SubmitNodeCollector collector, int light, CallbackInfo info) {
        poseStack.pushPose();
        FirstPersonSwing.apply(poseStack, hand);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void iaf$poseEnd(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
            float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
            SubmitNodeCollector collector, int light, CallbackInfo info) {
        poseStack.popPose();
    }
}
