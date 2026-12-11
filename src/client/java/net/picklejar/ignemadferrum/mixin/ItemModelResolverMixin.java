package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.picklejar.ignemadferrum.client.smithing.HeatGlow;
import net.picklejar.ignemadferrum.smithing.Heat;
import net.picklejar.ignemadferrum.smithing.Smithing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Any item hot enough to glow is drawn glowing (its colour by its heat), whatever it is and wherever it is drawn. */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
    @Inject(method = "appendItemLayers", at = @At("TAIL"))
    private void iaf$heatGlow(ItemStackRenderState output, ItemStack item, ItemDisplayContext context, Level level,
            ItemOwner owner, int seed, CallbackInfo info) {
        if (item.has(Smithing.HEAT.get())) {
            int glow = Heat.glow(Heat.of(item, Smithing.clientNow));
            if (glow != -1) {
                ((HeatGlow) output).iaf$glow(glow);
                return;                                        // hot: its glow is all one sees
            }
        }
        if (item.has(Smithing.QUALITY.get()) && net.picklejar.ignemadferrum.client.ClientSettings.gradeLook) {
            // how well it was made shows: the low grades dull and grimy, the high ones gleaming
            int grade = net.picklejar.ignemadferrum.smithing.Quality.grade(net.picklejar.ignemadferrum.smithing.Quality.of(item));
            int grime = switch (grade) {
                case 0 -> 0xFF8C7C68;                          // terrible: dark, brown with grime and rust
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
