package net.picklejar.ignemadferrum.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.SpearItem;

/**
 * A spear raised to throw: in third person turned point forward over the raised arm, as the vanilla trident is when
 * thrown (its own model, by the item model condition {@code iaf:drawing_throw}).
 */
public final class SpearDraw {
    private SpearDraw() {
    }

    /** True while the holder draws this spear back to throw it. */
    public record Drawing() implements ConditionalItemModelProperty {
        public static final MapCodec<Drawing> MAP_CODEC = MapCodec.unit(new Drawing());

        @Override
        public boolean get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
            return owner != null && owner.getUseItem() == stack && SpearItem.drawing(owner);
        }

        @Override
        public MapCodec<Drawing> type() {
            return MAP_CODEC;
        }
    }

    public static void registerProperties(RegisterConditionalItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "drawing_throw"), Drawing.MAP_CODEC);
    }
}
