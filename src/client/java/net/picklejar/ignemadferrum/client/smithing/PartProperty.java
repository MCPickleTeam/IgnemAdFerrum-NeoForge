package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterSelectItemModelPropertyEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.ModularTools;

public record PartProperty(String slot) implements SelectItemModelProperty<String> {
    private static final Type<PartProperty, String> TYPE = Type.create(
            Codec.STRING.fieldOf("slot").xmap(PartProperty::new, PartProperty::slot), Codec.STRING);

    public static void register(RegisterSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "part"), TYPE);
    }

    @Override
    public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
        return ModularTools.keyIn(stack, slot);
    }

    @Override
    public Codec<String> valueCodec() {
        return Codec.STRING;
    }

    @Override
    public Type<PartProperty, String> type() {
        return TYPE;
    }

}
