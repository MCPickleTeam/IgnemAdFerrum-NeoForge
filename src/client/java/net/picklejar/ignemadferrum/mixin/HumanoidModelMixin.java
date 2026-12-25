package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.picklejar.ignemadferrum.client.WornLayer;
import net.picklejar.ignemadferrum.client.anim.BannerPose;
import net.picklejar.ignemadferrum.client.anim.CombatAnimator;
import net.picklejar.ignemadferrum.client.anim.EntityIdHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void iaf$combatAnimation(HumanoidRenderState state, CallbackInfo info) {
        BannerPose.apply((HumanoidModel<?>) (Object) this, state);
        if (state instanceof AvatarRenderState avatar) {
            CombatAnimator.apply((HumanoidModel<?>) (Object) this, avatar.id);
            if ((Object) this instanceof PlayerModel player) {
                WornLayer.hideCoveredSkin(player, avatar.id);
            }
        } else if (state instanceof EntityIdHolder holder && holder.iaf$entityId() >= 0) {
            CombatAnimator.apply((HumanoidModel<?>) (Object) this, holder.iaf$entityId());
        }
    }
}
