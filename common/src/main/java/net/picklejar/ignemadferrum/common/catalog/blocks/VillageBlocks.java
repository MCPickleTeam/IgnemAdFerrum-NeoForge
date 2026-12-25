package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

import java.util.List;

public final class VillageBlocks {
    private VillageBlocks() {}

    public enum Entry implements BlockDefinition {
        DAUB(BlockEntry.builder("daub").factory("iaf:daub").ownModel().baseBlock("minecraft:packed_mud").strength(1.0F, 2.0F).dropSelf()
                .mineableWith(MineableTool.PICKAXE)
                .craftingRecipe(RecipePresets.shaped("daub", 1, List.of("CS", "SC"), 'C', "minecraft:clay_ball", 'S', "straw_sheaf"))),
        CHIMNEY(BlockEntry.builder("chimney").factory("iaf:chimney").ownModel().baseBlock("minecraft:bricks").strength(2.0F, 6.0F)
                .mineableWith(MineableTool.PICKAXE).dropSelf()
                .craftingRecipe(RecipePresets.shaped("chimney", 1, List.of("B B", "B B"), 'B', "minecraft:brick"))),
        BRICK_CHIMNEY(BlockEntry.builder("brick_chimney").factory("iaf:brick_chimney").ownModel().baseBlock("minecraft:bricks").strength(2.0F, 6.0F)
                .mineableWith(MineableTool.PICKAXE).dropSelf()),
        STRAW_BED(BlockEntry.builder("straw_bed").factory("iaf:straw_bed").ownModel().baseBlock("minecraft:hay_block").strength(0.2F, 0.2F)
                .mineableWith(MineableTool.HOE).flammable(60, 20)
                .craftingRecipe(RecipePresets.shaped("straw_bed", 1, List.of("SSS"), 'S', "straw_sheaf"))),
        LIMEWASH(BlockEntry.builder("limewash").texture("daub").baseBlock("minecraft:packed_mud").strength(1.0F, 2.0F).dropSelf()
                .mineableWith(MineableTool.PICKAXE)
                .craftingRecipe(RecipePresets.shaped("limewash", 1, List.of("CD"), 'C', "minecraft:clay_ball", 'D', "daub"))
                .derivedShapes(List.of(BlockEntry.DerivedShapeSpec.stairs("limewash"), BlockEntry.DerivedShapeSpec.slab("limewash")))),
        STRAW_LITTER(BlockEntry.builder("straw_litter").factory("iaf:straw_litter").ownModel().baseBlock("minecraft:hay_block").strength(0, 0).dropSelf()
                .blockTag("iaf:gathered").flammable(60, 60)),
        THATCH(BlockEntry.builder("thatch").baseBlock("minecraft:hay_block").strength(0.5F, 0.5F).dropSelf()
                .mineableWith(MineableTool.HOE).flammable(60, 20)
                .craftingRecipe(RecipePresets.shaped("thatch", 1, List.of("SS", "SS"), 'S', "straw_sheaf"))
                .derivedShapes(List.of(BlockEntry.DerivedShapeSpec.stairs("thatch"),
                        BlockEntry.DerivedShapeSpec.slab("thatch"))));

        private final BlockEntry entry;

        Entry(BlockEntry.Builder builder) {
            this.entry = builder.creativeTab(CatalogTabs.STONE_IAF).build();
        }

        @Override
        public String id() {
            return entry.id();
        }

        @Override
        public BlockEntry toEntry() {
            return entry;
        }
    }
}
