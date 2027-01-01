package net.picklejar.epos.client.smithing;

import com.mojang.serialization.Codec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterSelectItemModelPropertyEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.ClientSettings;
import net.picklejar.epos.combat.WeaponWear;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.Smithing;

public record FinishProperty(String of) implements SelectItemModelProperty<String> {
    private static final Type<FinishProperty, String> TYPE = Type.create(
            Codec.STRING.fieldOf("of").xmap(FinishProperty::new, FinishProperty::of), Codec.STRING);

    public static void register(RegisterSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "finish"), TYPE);
    }

    @Override
    public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
        String shape = ModularTools.shape(stack);
        int step = of.equals("worn") ? worn(WeaponWear.whole(stack)) : shine(stack);
        return shape == null || step == 0 ? null : shape + "_" + of + step;
    }

    private static int worn(double whole) {
        return whole > 0.75 ? 0 : whole > 0.5 ? 1 : whole > 0.25 ? 2 : 3;
    }

    private static int shine(ItemStack stack) {
        return stack.has(Smithing.QUALITY.get()) && ClientSettings.gradeLook ? Math.clamp(Quality.grade(Quality.of(stack)) - 3, 0, 3) : 0;
    }

    @Override
    public Codec<String> valueCodec() {
        return Codec.STRING;
    }

    @Override
    public Type<FinishProperty, String> type() {
        return TYPE;
    }
}
