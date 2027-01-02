package net.picklejar.epos.client.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterSelectItemModelPropertyEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.Upgrades;

public record FittedProperty(String look) implements SelectItemModelProperty<String> {
    private static final Type<FittedProperty, String> TYPE = Type.create(
            Codec.STRING.fieldOf("look").xmap(FittedProperty::new, FittedProperty::look), Codec.STRING);

    public static void register(RegisterSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "fitted"), TYPE);
    }

    @Override
    public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
        return Upgrades.metalOf(stack, look);
    }

    @Override
    public Codec<String> valueCodec() {
        return Codec.STRING;
    }

    @Override
    public Type<FittedProperty, String> type() {
        return TYPE;
    }

}
