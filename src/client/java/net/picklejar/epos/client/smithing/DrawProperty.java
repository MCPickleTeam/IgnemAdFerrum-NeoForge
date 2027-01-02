package net.picklejar.epos.client.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.Bows;
import org.jspecify.annotations.Nullable;

public record DrawProperty() implements RangeSelectItemModelProperty {
    private static final MapCodec<DrawProperty> CODEC = MapCodec.unit(new DrawProperty());

    public static void register(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "draw"), CODEC);
    }

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return Bows.drawn(stack, owner == null ? null : owner.asLivingEntity());
    }

    @Override
    public MapCodec<DrawProperty> type() {
        return CODEC;
    }
}
