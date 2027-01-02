package net.picklejar.epos.common.catalog;

import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;
import net.picklejar.epos.common.catalog.blocks.BuildingBlocks;
import net.picklejar.epos.common.catalog.blocks.ColumnBlocks;
import net.picklejar.epos.common.catalog.blocks.LitterBlocks;
import net.picklejar.epos.common.catalog.blocks.Rocks;
import net.picklejar.epos.common.catalog.blocks.ShelfBlocks;
import net.picklejar.epos.common.catalog.blocks.FireBlocks;
import net.picklejar.epos.common.catalog.blocks.FurnitureBlocks;
import net.picklejar.epos.common.catalog.blocks.GlassBlocks;
import net.picklejar.epos.common.catalog.blocks.GroundBlocks;
import net.picklejar.epos.common.catalog.blocks.MasonryBlocks;
import net.picklejar.epos.common.catalog.blocks.OreBlocks;
import net.picklejar.epos.common.catalog.blocks.PunishmentBlocks;
import net.picklejar.epos.common.catalog.blocks.SmithingBlocks;
import net.picklejar.epos.common.catalog.blocks.StonyOreBlocks;
import net.picklejar.epos.common.catalog.blocks.StorageBlocks;
import net.picklejar.epos.common.catalog.blocks.VillageBlocks;
import net.picklejar.epos.common.catalog.blocks.VatBlocks;
import net.picklejar.epos.common.catalog.blocks.WoodBlocks;
import net.picklejar.epos.common.catalog.blocks.WoolBlocks;
import net.picklejar.epos.common.catalog.items.CoinItems;
import net.picklejar.epos.common.catalog.items.CoreItems;
import net.picklejar.epos.common.catalog.items.GearItems;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import net.picklejar.epos.common.catalog.items.RawOreItems;
import net.picklejar.epos.common.catalog.items.SmithingItems;
import net.picklejar.epos.common.catalog.items.BookItems;
import net.picklejar.epos.common.catalog.items.FoodItems;
import net.picklejar.epos.common.catalog.items.MaterialItems;
import net.picklejar.epos.common.catalog.items.SpawnEggItems;
import net.picklejar.epos.common.catalog.items.ToolItems;

public final class EposCatalogs {
    private static boolean initialized;

    private EposCatalogs() {}

    public static synchronized void bootstrap() {
        if (initialized) {
            return;
        }
        String namespace = "epos";
        CatalogTabs.byKind();
        BlockRegistry.registerCatalog(namespace, OreBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, StorageBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, BuildingBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, ColumnBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, MasonryBlocks.definitions());
        BlockRegistry.registerCatalog(namespace, SmithingBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, PunishmentBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, StonyOreBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, LitterBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, FireBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, VatBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, VillageBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, ShelfBlocks.definitions());
        BlockRegistry.registerCatalog(namespace, FurnitureBlocks.definitions());
        BlockRegistry.registerCatalog(namespace, GroundBlocks.Entry.values());
        BlockRegistry.registerCatalog(namespace, WoodBlocks.blocks());
        BlockRegistry.registerCatalog(namespace, WoolBlocks.definitions());
        BlockRegistry.registerCatalog(namespace, GlassBlocks.definitions());
        ItemRegistry.registerCatalog(namespace, RawOreItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, CoreItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, CoinItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, GearItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, MaterialItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, FoodItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, ToolItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, SpawnEggItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, BookItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, SmithingItems.Entry.values());
        ItemRegistry.registerCatalog(namespace, net.picklejar.epos.common.catalog.items.BowItems.definitions());
        ItemRegistry.registerCatalog(namespace, WoodBlocks.planks());
        ItemRegistry.registerCatalog(namespace, VatBlocks.Liquids.values());
        ItemRegistry.registerCatalog(namespace, Rocks.items());
        ItemRegistry.registerCatalog(namespace, GlassBlocks.mosaics());
        ItemRegistry.registerCatalog(namespace, MetalCatalog.definitions());
        RemovedVanillaGear.contribute();
        WoodBlocks.contribute();
        Rocks.contribute();
        GlassBlocks.contribute();
        OreSmelting.contribute();
        initialized = true;
    }
}
