package net.picklejar.epos.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;

public final class SmithingBlocks {
    private SmithingBlocks() {
    }

    public enum Entry implements BlockDefinition {
        FORGE("forge", "epos:forge", "minecraft:bricks", 3.0F, MineableTool.PICKAXE),
        BELLOWS("bellows", "epos:bellows", "minecraft:oak_planks", 1.5F, MineableTool.AXE),
        SMITHING_ANVIL("smithing_anvil", "epos:smithing_anvil", "minecraft:anvil", 5.0F, MineableTool.PICKAXE),
        ASSEMBLY_BENCH("assembly_bench", "epos:assembly_bench", "minecraft:oak_planks", 2.5F, MineableTool.AXE),
        BLOOMERY("bloomery", "epos:bloomery", "minecraft:terracotta", 2.5F, MineableTool.PICKAXE),
        INGOT_MOULD("ingot_mould", "epos:ingot_mould", "minecraft:terracotta", 1.0F, MineableTool.PICKAXE),
        MILLSTONE("millstone", "epos:millstone", "minecraft:stone", 2.5F, MineableTool.PICKAXE),
        GRINDSTONE("grindstone", "epos:grindstone", "minecraft:oak_planks", 2.0F, MineableTool.AXE),
        ARMOUR_STAND("armour_stand", "epos:armour_stand", "minecraft:oak_planks", 1.0F, MineableTool.AXE),
        WEAPON_RACK("weapon_rack", "epos:weapon_rack", "minecraft:oak_planks", 1.0F, MineableTool.AXE),
        WEAPON_STAND("weapon_stand", "epos:weapon_stand", "minecraft:oak_planks", 1.5F, MineableTool.AXE),
        BENCH_CRATE("bench_crate", "epos:bench_crate", "minecraft:barrel", 2.0F, MineableTool.AXE),
        FIBER_RACK("fiber_rack", "epos:fiber_rack", "minecraft:oak_planks", 0.5F, MineableTool.AXE),
        HAND_LOOM("hand_loom", "epos:work_frame", "minecraft:oak_planks", 1.5F, MineableTool.AXE),
        HIDE_FRAME("hide_frame", "epos:work_frame", "minecraft:oak_planks", 1.0F, MineableTool.AXE);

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
                    .mineableWith(tool).dropSelf().build();
        }
    }
}
