package net.picklejar.ignemadferrum.furniture;

import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public final class Furniture {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IgnemAdFerrum.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShelfBlockEntity>> SHELF_ENTITY =
            BLOCK_ENTITIES.register("shelf", () -> new BlockEntityType<>(ShelfBlockEntity::new,
                    BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof Boarded).collect(Collectors.toSet())));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StrawBedBlock.Straw>> STRAW_BED_ENTITY =
            BLOCK_ENTITIES.register("straw_bed", () -> new BlockEntityType<>(StrawBedBlock.Straw::new,
                    BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof StrawBedBlock).collect(Collectors.toSet())));

    private Furniture() {
    }

    public static void register(IEventBus modEventBus) {
        BlockFactories.register("iaf:shelf", (entry, properties) -> new ShelfBlock(properties));
        BlockFactories.register("iaf:table", (entry, properties) -> new TableBlock(properties));
        BlockFactories.register("iaf:chair", (entry, properties) -> new SeatBlock(properties, true));
        BlockFactories.register("iaf:stool", (entry, properties) -> new SeatBlock(properties, false));
        BlockFactories.register("iaf:bench", (entry, properties) -> new BenchBlock(properties));
        Seat.register();
        BlockFactories.register("iaf:straw_bed", (entry, properties) -> new StrawBedBlock(properties));
        BlockFactories.register("iaf:dirt_slab", (entry, properties) -> new DirtSlabBlock(properties));
        BlockFactories.register("iaf:dirt_path_slab", (entry, properties) -> new PathSlabBlock(properties));
        BlockFactories.register("iaf:slab", (entry, properties) -> new SlabBlock(properties));
        BlockFactories.register("iaf:stairs", (entry, properties) -> new StairBlock(Blocks.WHITE_WOOL.defaultBlockState(), properties));
        BlockFactories.register("iaf:chimney", (entry, properties) -> new ChimneyBlock(properties, 14.0));
        BlockFactories.register("iaf:brick_chimney", (entry, properties) -> new ChimneyBlock(properties, 16.0));
        BlockFactories.register("iaf:daub", (entry, properties) -> new DaubBlock(properties));
        SignItem.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(EventPriority.LOWEST, (ModifyDefaultComponentsEvent event) -> {
            int size = Math.clamp(ModConfigs.getInstall().getBlockStackSize(), 1, 99);
            event.modifyMatching((item, components) -> ShelfBlockEntity.fullBlock(item)
                    && components.getOrDefault(DataComponents.MAX_STACK_SIZE, 1) > size,
                    (builder, context, item) -> builder.set(DataComponents.MAX_STACK_SIZE, size));
        });
    }
}
