package net.picklejar.epos.client.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

public record TrimTint() implements ItemTintSource {
    public static final MapCodec<TrimTint> MAP_CODEC = MapCodec.unit(new TrimTint());

    @Override
    public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        var color = trim == null ? null : trim.material().value().description().getStyle().getColor();
        return color == null ? -1 : 0xFF000000 | color.getValue();
    }

    @Override
    public MapCodec<TrimTint> type() {
        return MAP_CODEC;
    }
}
