package net.picklejar.ignemadferrum.combat;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ToolMaterial;

final class Axes {
    static final ToolMaterial RUSTY_IRON = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 180, 4.5F, 1.0F, 5,
            ItemTags.IRON_TOOL_MATERIALS);

    private Axes() {
    }

    static void register() {
        ItemFactories.register("iaf:axe", (entry, properties) -> new AxeItem(RUSTY_IRON, 3.5F, -2.6F, properties));
    }
}
