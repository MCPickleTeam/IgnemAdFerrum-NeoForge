package net.picklejar.ignemadferrum.mixin;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.picklejar.ignemadferrum.equipment.Soiling;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * How one looks, as charisma in Kingdom Come: a villager asks more of a trader in dirty clothes, and much more of
 * one covered in blood (up to a third more for the filthiest and bloodiest).
 */
@Mixin(Villager.class)
public abstract class VillagerMixin {
    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void iaf$looks(Player player, CallbackInfo ci) {
        double dirt = Soiling.visible(player, Soiling.DIRT);
        double blood = Soiling.visible(player, Soiling.BLOOD);
        double share = (dirt >= Soiling.DIRTY_AT ? dirt * 0.15 : 0) + (blood >= Soiling.BLOODY_AT ? blood * 0.25 : 0);
        if (share <= 0) {
            return;
        }
        for (MerchantOffer offer : ((Villager) (Object) this).getOffers()) {
            int more = (int) Math.ceil(offer.getBaseCostA().getCount() * share);
            if (more > 0) {
                offer.addToSpecialPriceDiff(more);
            }
        }
    }
}
