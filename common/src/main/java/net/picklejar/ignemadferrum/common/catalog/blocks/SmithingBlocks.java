package net.picklejar.ignemadferrum.common.catalog.blocks;

import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;
import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.MineableTool;

/**
 * The smithy: the forge, its bellows, the anvil, the assembly bench. Blocks of the mod's own classes (factories in smithing/Smithing) with
 * models made by hand (tools/texgen/smithy.ps1). recipes in data/iaf/recipe (docs/PROGRESSION.md).
 */
public final class SmithingBlocks {
    private static final CreativeTabEntry SMITHING = CatalogTabs.SMITHING_IAF;

    private SmithingBlocks() {
    }

    public enum Entry implements BlockDefinition {
        FORGE("forge", "iaf:forge", "minecraft:bricks", 3.0F, MineableTool.PICKAXE),
        BELLOWS("bellows", "iaf:bellows", "minecraft:oak_planks", 1.5F, MineableTool.AXE),
        SMITHING_ANVIL("smithing_anvil", "iaf:smithing_anvil", "minecraft:anvil", 5.0F, MineableTool.PICKAXE),
        // two blocks long: weapons are put together on it from their parts
        ASSEMBLY_BENCH("assembly_bench", "iaf:assembly_bench", "minecraft:oak_planks", 2.5F, MineableTool.AXE),
        // a tub of water to cool and quench hot pieces in
        QUENCH_TUB("quench_tub", "iaf:quench_tub", "minecraft:barrel", 2.0F, MineableTool.AXE),
        // a clay furnace where stony ore becomes blooms and slag
        BLOOMERY("bloomery", "iaf:bloomery", "minecraft:terracotta", 2.5F, MineableTool.PICKAXE),
        // a clay mould a molten crucible pours ingots into (model to come)
        INGOT_MOULD("ingot_mould", "iaf:ingot_mould", "minecraft:terracotta", 1.0F, MineableTool.PICKAXE),
        // a hand millstone (quern): grinds charcoal to dust, grain and the like, by Create's milling recipes too
        MILLSTONE("millstone", "iaf:millstone", "minecraft:stone", 2.5F, MineableTool.PICKAXE),
        // a crate in the bench's make: 6 by 6 places of sixteen; the bench near it takes from it
        BENCH_CRATE("bench_crate", "iaf:bench_crate", "minecraft:barrel", 2.0F, MineableTool.AXE),
        // a little board with pegs on the wall: green plant fiber hung on it dries
        FIBER_RACK("fiber_rack", "iaf:fiber_rack", "minecraft:oak_planks", 0.5F, MineableTool.AXE);

        private final String id;
        private final String factory;
        private final String base;
        private final float hardness;
        private final MineableTool tool;

        Entry(String id, String factory, String base, float hardness, MineableTool tool) {
            this.id = id;
            this.factory = factory;
            this.base = base;
            this.hardness = hardness;
            this.tool = tool;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id).factory(factory).ownModel().baseBlock(base).strength(hardness, hardness * 2)
                    .mineableWith(tool).dropSelf().creativeTab(SMITHING)
                    .build();
        }
    }
}
