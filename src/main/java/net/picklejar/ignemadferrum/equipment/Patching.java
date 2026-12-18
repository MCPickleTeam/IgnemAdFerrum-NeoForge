package net.picklejar.ignemadferrum.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Patching {
    public record Patch(String patch, float amount) {
        public static final Codec<Patch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("patch").forGetter(Patch::patch),
                Codec.FLOAT.fieldOf("amount").forGetter(Patch::amount)).apply(instance, Patch::new));
    }

    public static final DataMapType<Item, Patch> PATCHES = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "patches"), Registries.ITEM, Patch.CODEC).synced(Patch.CODEC, true).build();

    private Patching() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(PATCHES));
    }

    public static Patch of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(PATCHES);
    }

    public static ItemStack patched(ItemStack piece) {
        Patch patch = of(piece);
        ItemStack result = piece.copy();
        if (patch != null) {
            result.setDamageValue(Math.max(0, piece.getDamageValue() - Math.round(piece.getMaxDamage() * patch.amount())));
        }
        return result;
    }
}
