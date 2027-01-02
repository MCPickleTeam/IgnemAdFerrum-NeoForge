package net.picklejar.epos.furniture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.NpcRecipes;
import net.picklejar.epos.smithing.Arms;
import org.jspecify.annotations.Nullable;

public final class GearLoot extends LootPoolSingletonContainer {
    public static final ContextKey<Identifier> LAND = new ContextKey<>(Identifier.fromNamespaceAndPath(Epos.MODID, "land"));
    public static final ContextKeySet HOUSE = new ContextKeySet.Builder().required(LootContextParams.ORIGIN).optional(LAND).build();
    private static final DeferredRegister<MapCodec<? extends LootPoolEntryContainer>> TYPES =
            DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, Epos.MODID);

    public static final MapCodec<GearLoot> CODEC = RecordCodecBuilder.<GearLoot>mapCodec(instance -> instance.group(
            Codec.STRING.optionalFieldOf("by").forGetter(loot -> loot.by),
            Codec.STRING.listOf().optionalFieldOf("pieces", List.of()).forGetter(loot -> List.copyOf(loot.pieces)),
            Identifier.CODEC.optionalFieldOf("arms").forGetter(loot -> loot.arms)
    ).and(singletonFields(instance)).apply(instance, GearLoot::new)).validate(loot -> loot.by.isPresent() == loot.arms.isPresent()
            ? DataResult.error(() -> "epos:gear needs either 'by' or 'arms'") : DataResult.success(loot));

    private final Optional<String> by;
    private final Set<String> pieces;
    private final Optional<Identifier> arms;

    private GearLoot(Optional<String> by, List<String> pieces, Optional<Identifier> arms, int weight, int quality,
            List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
        this.by = by;
        this.pieces = Set.copyOf(pieces);
        this.arms = arms;
    }

    static void register(IEventBus modEventBus) {
        TYPES.register("gear", () -> CODEC);
        TYPES.register(modEventBus);
    }

    @Override
    public MapCodec<GearLoot> codec() {
        return CODEC;
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> output, LootContext context) {
        ItemStack stack;
        if (arms.isPresent()) {
            Identifier land = context.getOptionalParameter(LAND);
            NpcRecipes.Recipe local = land == null ? null : NpcRecipes.get(land.withSuffix("_warrior"));
            stack = Arms.make(arms.get(), context.getRandom(), local == null ? null : local.faction());
        } else {
            NpcRecipes.Recipe wearer = NpcRecipes.get(wearer(by.orElseThrow(), context.getOptionalParameter(LAND)));
            stack = wearer == null ? ItemStack.EMPTY : wearer.piece(pieces, context.getRandom());
        }
        if (!stack.isEmpty()) {
            output.accept(stack);
        }
    }

    static @Nullable Identifier wearer(String by, @Nullable Identifier land) {
        if (by.contains(":")) {
            return Identifier.parse(by);
        }
        return land == null ? null : land.withSuffix("_" + by);
    }
}
