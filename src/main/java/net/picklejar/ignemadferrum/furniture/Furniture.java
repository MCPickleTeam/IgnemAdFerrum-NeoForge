package net.picklejar.ignemadferrum.furniture;

import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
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
                    BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof ShelfBlock).collect(Collectors.toSet())));

    private Furniture() {
    }

    public static void register(IEventBus modEventBus) {
        BlockFactories.register("iaf:shelf", (entry, properties) -> new ShelfBlock(properties));
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(EventPriority.LOWEST, (ModifyDefaultComponentsEvent event) -> {
            int size = Math.clamp(ModConfigs.getGameplay().getBlockStackSize(), 1, 99);
            event.modifyMatching((item, components) -> ShelfBlockEntity.fullBlock(item)
                    && components.getOrDefault(DataComponents.MAX_STACK_SIZE, 1) > size,
                    (builder, context, item) -> builder.set(DataComponents.MAX_STACK_SIZE, size));
        });
    }
}
