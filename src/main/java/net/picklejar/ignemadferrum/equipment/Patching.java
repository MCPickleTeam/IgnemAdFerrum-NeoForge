package net.picklejar.ignemadferrum.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Patching {
    public record Patch(Ingredient patch, float amount) {
        public static final Codec<Patch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Ingredient.CODEC.fieldOf("patch").forGetter(Patch::patch),
                Codec.FLOAT.fieldOf("amount").forGetter(Patch::amount)).apply(instance, Patch::new));
    }

    public static final DataMapType<Item, Patch> PATCHES = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "patches"), Registries.ITEM, Patch.CODEC).synced(Patch.CODEC, true).build();

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, IgnemAdFerrum.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PatchRecipe>> SERIALIZER = SERIALIZERS.register("patching",
            () -> new RecipeSerializer<>(MapCodec.unit(PatchRecipe.INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, PatchRecipe>unit(PatchRecipe.INSTANCE)));

    private Patching() {
    }

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(PATCHES));
    }

    public static final class PatchRecipe extends CustomRecipe {
        public static final PatchRecipe INSTANCE = new PatchRecipe();

        private record Found(ItemStack worn, Patch patch, int patches) {
        }

        private static Found find(CraftingInput input) {
            ItemStack worn = ItemStack.EMPTY;
            Patch patch = null;
            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);
                Patch own = stack.isEmpty() ? null : stack.typeHolder().getData(PATCHES);
                if (own != null && stack.isDamaged()) {
                    if (!worn.isEmpty()) {
                        return null;
                    }
                    worn = stack;
                    patch = own;
                }
            }
            if (worn.isEmpty()) {
                return null;
            }
            int patches = 0;
            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);
                if (stack.isEmpty() || stack == worn) {
                    continue;
                }
                if (!patch.patch().test(stack)) {
                    return null;
                }
                patches++;
            }
            return patches == 0 ? null : new Found(worn, patch, patches);
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return find(input) != null;
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            Found found = find(input);
            if (found == null) {
                return ItemStack.EMPTY;
            }
            ItemStack mended = found.worn().copyWithCount(1);
            int restored = Math.round(mended.getMaxDamage() * found.patch().amount() * found.patches());
            mended.setDamageValue(Math.max(0, mended.getDamageValue() - restored));
            return mended;
        }

        @Override
        public RecipeSerializer<PatchRecipe> getSerializer() {
            return SERIALIZER.get();
        }
    }
}
