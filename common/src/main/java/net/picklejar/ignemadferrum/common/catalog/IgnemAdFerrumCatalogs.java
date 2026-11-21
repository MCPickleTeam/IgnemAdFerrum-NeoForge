package net.picklejar.ignemadferrum.common.catalog;

import net.picklejar.ignemadferrum.common.catalog.blocks.OreBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.StorageBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.BuildingBlocks;
import net.picklejar.ignemadferrum.common.catalog.items.RawOreItems;
import net.picklejar.ignemadferrum.common.catalog.items.CoreItems;
import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;

/**
 * Bootstraps all catalog entries into the shared registries.
 */
public final class IgnemAdFerrumCatalogs {
    private static boolean initialized;

    private IgnemAdFerrumCatalogs() {}

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        BlockRegistry.registerCatalog(OreBlocks.Entry.values());
        BlockRegistry.registerCatalog(StorageBlocks.Entry.values());
        BlockRegistry.registerCatalog(BuildingBlocks.Entry.values());
        ItemRegistry.registerCatalog(RawOreItems.Entry.values());
        ItemRegistry.registerCatalog(CoreItems.Entry.values());
        initialized = true;
    }
}
