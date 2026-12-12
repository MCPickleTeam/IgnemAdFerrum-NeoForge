package net.picklejar.ignemadferrum.registry;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.theroer.datacraft.neoforge.registry.NeoForgeCatalogAdapter;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.catalog.IgnemAdFerrumCatalogs;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.WorldgenSettings;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Bridges catalog definitions with NeoForge registration/runtime.
 */
public final class ModCatalogContent {
    private static NeoForgeCatalogAdapter adapter;

    private ModCatalogContent() {}

    // builds the catalog adapter and registers its block/item definitions,
    // lazily on first use from the mod constructor
    private static NeoForgeCatalogAdapter adapter() {
        if (adapter == null) {
            IgnemAdFerrumCatalogs.bootstrap();
            adapter = new NeoForgeCatalogAdapter(IgnemAdFerrum.MODID);
            adapter.registerCatalogs();
        }
        return adapter;
    }

    public static void register(IEventBus bus) {
        adapter().register(bus);
    }

    public static void registerWorldgen(IEventBus bus) {
        adapter().registerWorldgen(bus);
    }

    public static void registerWorldgen(IEventBus bus, Function<BlockEntry, WorldgenSettings> provider) {
        adapter().registerWorldgen(bus, provider);
    }

    // register for runtime recipe and loot table generation.
    // Should be called with the game event bus (not mod event bus)
    public static void registerRuntimeData(IEventBus bus) {
        adapter().registerRuntimeData(bus);
    }

    public static void populateCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().identifier().getNamespace().equals(IgnemAdFerrum.MODID)) {
            return;  // our things go only into our own tabs, never the vanilla ones
        }
        adapter().populateTabs(event);
    }

    public static Supplier<Block> requireBlock(String id) {
        return adapter().block(id)
                .orElseThrow(() -> new IllegalStateException("Unknown catalog block id: " + id));
    }

    public static Supplier<Item> requireItem(String id) {
        return adapter().item(id)
                .orElseThrow(() -> new IllegalStateException("Unknown catalog item id: " + id));
    }

    public static Optional<Supplier<Block>> block(String id) {
        return adapter().block(id);
    }

    public static Optional<Supplier<Item>> item(String id) {
        return adapter().item(id);
    }

    public static Collection<Supplier<Block>> blocks() {
        return adapter().blocks();
    }

    public static Collection<Supplier<Item>> items() {
        return adapter().items();
    }
}
