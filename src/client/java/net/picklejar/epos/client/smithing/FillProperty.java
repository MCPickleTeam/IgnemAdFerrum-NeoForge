package net.picklejar.epos.client.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.equipment.TooHeavyTho;
import org.jspecify.annotations.Nullable;

public record FillProperty() implements RangeSelectItemModelProperty {
    private static final MapCodec<FillProperty> CODEC = MapCodec.unit(new FillProperty());

    public static void register(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "fill"), CODEC);
    }

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return TooHeavyTho.fill(stack);
    }

    @Override
    public MapCodec<FillProperty> type() {
        return CODEC;
    }
}
