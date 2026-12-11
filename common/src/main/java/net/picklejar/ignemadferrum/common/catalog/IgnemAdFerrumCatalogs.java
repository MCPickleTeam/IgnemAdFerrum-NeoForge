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
        String namespace = "iaf";
        BlockRegistry.registerCatalog(namespace, OreBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, StorageBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, BuildingBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, net.picklejar.ignemadferrum.common.catalog.blocks.SmithingBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, net.picklejar.ignemadferrum.common.catalog.blocks.StonyOreBlocks.Entry.values());
        ItemRegistry.registerCatalog(namespace, RawOreItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, CoreItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, net.picklejar.ignemadferrum.common.catalog.items.GearItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, net.picklejar.ignemadferrum.common.catalog.items.SpecialItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, net.picklejar.ignemadferrum.common.catalog.items.SmithingItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog.definitions());
        RemovedVanillaGear.contribute();
        OreSmelting.contribute();
        initialized = true;
    }
}
