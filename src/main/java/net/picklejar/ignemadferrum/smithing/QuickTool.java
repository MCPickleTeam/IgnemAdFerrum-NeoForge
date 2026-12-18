package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.RecipeMatcher;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.guide.Guide;

public final class QuickTool extends CustomRecipe {
    public static final MapCodec<QuickTool> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients),
            Codec.STRING.fieldOf("head").forGetter(recipe -> recipe.head),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("parts", Map.of()).forGetter(recipe -> recipe.parts),
            Codec.INT.optionalFieldOf("quality", 15).forGetter(recipe -> recipe.quality)).apply(instance, QuickTool::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuickTool> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), recipe -> recipe.ingredients,
            ByteBufCodecs.STRING_UTF8, recipe -> recipe.head,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), recipe -> new HashMap<>(recipe.parts),
            ByteBufCodecs.VAR_INT, recipe -> recipe.quality,
            QuickTool::new);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, IgnemAdFerrum.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<QuickTool>> SERIALIZER =
            SERIALIZERS.register("quick_tool", () -> new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC));

    private final List<Ingredient> ingredients;
    private final String head;
    private final Map<String, String> parts;
    private final int quality;

    public QuickTool(List<Ingredient> ingredients, String head, Map<String, String> parts, int quality) {
        this.ingredients = ingredients;
        this.head = head;
        this.parts = parts;
        this.quality = quality;
    }

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemCraftedEvent event) -> {
            ItemStack made = event.getCrafting();
            if (ModularTools.isTool(made) && ModularTools.finished(made)) {
                Guide.did(event.getEntity(), ModularTools.axeHead(made) ? "crafted_axe" : "crafted_tool");
            }
        });
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.ingredientCount() != ingredients.size()) {
            return false;
        }
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : input.items()) {
            if (!item.isEmpty()) {
                items.add(item);
            }
        }
        return RecipeMatcher.findMatches(items, ingredients) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack part = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(head)));
        Quality.set(part, quality);
        ItemStack tool = ModularTools.asTool(part);
        for (Map.Entry<String, String> entry : parts.entrySet()) {
            tool = ModularTools.install(tool, entry.getKey(), new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.getValue()))), old -> {
            });
        }
        return tool;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredients);
    }

    @Override
    public List<RecipeDisplay> display() {
        return List.of(new ShapelessCraftingRecipeDisplay(ingredients.stream().map(Ingredient::display).toList(),
                new SlotDisplay.ItemSlotDisplay(BuiltInRegistries.ITEM.getValue(Identifier.parse(head))),
                new SlotDisplay.ItemSlotDisplay(net.minecraft.world.item.Items.CRAFTING_TABLE)));
    }

    @Override
    public RecipeSerializer<QuickTool> getSerializer() {
        return SERIALIZER.get();
    }
}
