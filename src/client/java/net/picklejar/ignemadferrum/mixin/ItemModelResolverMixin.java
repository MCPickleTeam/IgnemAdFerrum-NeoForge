package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.picklejar.ignemadferrum.client.ClientSettings;
import net.picklejar.ignemadferrum.client.smithing.HeatGlow;
import net.picklejar.ignemadferrum.smithing.Heat;
import net.picklejar.ignemadferrum.smithing.Quality;
import net.picklejar.ignemadferrum.smithing.Smithing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
    @Inject(method = "appendItemLayers", at = @At("TAIL"))
    private void iaf$heatGlow(ItemStackRenderState output, ItemStack item, ItemDisplayContext context, Level level,
            ItemOwner owner, int seed, CallbackInfo info) {
        int doneness = item.getOrDefault(net.picklejar.ignemadferrum.fire.Hearths.DONENESS.get(), 0);
        if (doneness > 0) {
            ((HeatGlow) output).iaf$tint(net.picklejar.ignemadferrum.fire.Doneness.tint(doneness));
        }
        if (item.has(Smithing.HEAT.get())) {
            int glow = Heat.glow(Heat.of(item, Smithing.clientNow));
            if (glow != -1) {
                ((HeatGlow) output).iaf$glow(glow);
                return;
            }
        }
        if (item.has(Smithing.QUALITY.get()) && ClientSettings.gradeLook) {
            int grade = Quality.grade(Quality.of(item));
            int grime = switch (grade) {
                case 0 -> 0xFF8C7C68;
                case 1 -> 0xFFA89A86;
                case 2 -> 0xFFCCC2B2;
                default -> -1;
            };
            if (grime != -1 || grade >= 6) {
                ((HeatGlow) output).iaf$grade(grime, grade >= 6, grade >= 7);
            }
        }
    }
}
