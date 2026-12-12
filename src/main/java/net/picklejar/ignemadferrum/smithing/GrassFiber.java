package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * adds an item to some loot when its conditions hold: grass dropping green plant fiber now and then
 * (data/iaf/loot_modifiers/grass_fiber.json says which grass and how often).
 */
public final class GrassFiber {
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, IgnemAdFerrum.MODID);
    public static final Supplier<MapCodec<AddItem>> ADD_ITEM = LOOT_MODIFIERS.register("add_item", () -> AddItem.CODEC);

    private GrassFiber() {
    }

    public static void register(IEventBus modEventBus) {
        LOOT_MODIFIERS.register(modEventBus);
    }

    public static final class AddItem extends LootModifier {
        static final MapCodec<AddItem> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
                .and(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(modifier -> modifier.item))
                .apply(instance, AddItem::new));

        private final Item item;

        AddItem(LootItemCondition[] conditions, int priority, Item item) {
            super(conditions, priority);
            this.item = item;
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            loot.add(new ItemStack(item));
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return ADD_ITEM.get();
        }
    }
}
