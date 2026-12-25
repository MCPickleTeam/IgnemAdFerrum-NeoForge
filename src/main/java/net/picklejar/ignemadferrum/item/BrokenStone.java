package net.picklejar.ignemadferrum.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class BrokenStone extends LootModifier {
    public record Rock(Item rock, int count) {
        public static final Codec<Rock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("rock").forGetter(Rock::rock),
                Codec.intRange(1, 64).optionalFieldOf("count", 4).forGetter(Rock::count)).apply(instance, Rock::new));
    }

    public static final DataMapType<Block, Rock> ROCKS = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "rocks"), Registries.BLOCK, Rock.CODEC).build();

    private static final MapCodec<BrokenStone> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, BrokenStone::new));
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, IgnemAdFerrum.MODID);
    private static final Supplier<MapCodec<BrokenStone>> TYPE = LOOT_MODIFIERS.register("broken_stone", () -> CODEC);

    private BrokenStone(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    public static void register(IEventBus modEventBus) {
        LOOT_MODIFIERS.register(modEventBus);
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(ROCKS));
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        Rock rock = state == null ? null : state.typeHolder().getData(ROCKS);
        if (rock != null) {
            loot.replaceAll(stack -> stack.getItem() instanceof BlockItem
                    ? new ItemStack(rock.rock(), rock.count() * stack.getCount()) : stack);
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return TYPE.get();
    }
}
