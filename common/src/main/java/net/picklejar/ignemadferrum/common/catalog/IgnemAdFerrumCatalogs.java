package net.picklejar.ignemadferrum.common.catalog;

import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;
import net.picklejar.ignemadferrum.common.catalog.blocks.BuildingBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.LitterBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.ShelfBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.FireBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.OreBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.SmithingBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.StonyOreBlocks;
import net.picklejar.ignemadferrum.common.catalog.blocks.StorageBlocks;
import net.picklejar.ignemadferrum.common.catalog.items.CoreItems;
import net.picklejar.ignemadferrum.common.catalog.items.GearItems;
import net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog;
import net.picklejar.ignemadferrum.common.catalog.items.RawOreItems;
import net.picklejar.ignemadferrum.common.catalog.items.SmithingItems;
import net.picklejar.ignemadferrum.common.catalog.items.SpecialItems;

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
        BlockRegistry.registerCatalog(namespace, SmithingBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, StonyOreBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, LitterBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, FireBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, ShelfBlocks.definitions());
        ItemRegistry.registerCatalog(namespace, RawOreItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, CoreItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, GearItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, SpecialItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, SmithingItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, MetalCatalog.definitions());
        RemovedVanillaGear.contribute();
        OreSmelting.contribute();
        initialized = true;
    }
}
