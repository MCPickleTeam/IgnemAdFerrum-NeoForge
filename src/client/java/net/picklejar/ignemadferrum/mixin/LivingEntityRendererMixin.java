package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.picklejar.ignemadferrum.client.anim.EntityIdHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records which entity a humanoid render state belongs to. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void iaf$rememberEntity(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo info) {
        if (state instanceof EntityIdHolder holder) {
            holder.iaf$setEntityId(entity.getId());
        }
    }
}
