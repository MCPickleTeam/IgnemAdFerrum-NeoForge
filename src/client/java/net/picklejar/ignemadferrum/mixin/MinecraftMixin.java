package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.picklejar.ignemadferrum.client.smithing.StationView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    public HitResult hitResult;
    @Shadow
    public Entity crosshairPickEntity;

    @Inject(method = "pick", at = @At("TAIL"))
    private void iaf$aimFromStation(float partialTick, CallbackInfo ci) {
        HitResult aimed = StationView.aim(partialTick);
        if (aimed != null) {
            hitResult = aimed;
            crosshairPickEntity = null;
        }
    }
}
