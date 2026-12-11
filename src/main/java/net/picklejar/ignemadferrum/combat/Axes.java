package net.picklejar.ignemadferrum.combat;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ToolMaterial;

/**
 * Axes that are weapons too (listed in the catalog, made by the {@code iaf:axe} factory): they fell and strip wood as
 * any axe does, and fight by their combat data (combat/weapons). The rusty axe is the first, in place of the vanilla
 * axes.
 */
final class Axes {
    /** Rusted iron: wears sooner than good iron and cuts no harder than stone. */
    static final ToolMaterial RUSTY_IRON = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 180, 4.5F, 1.0F, 5,
            ItemTags.IRON_TOOL_MATERIALS);

    private Axes() {
    }

    static void register() {
        // a blow of 1 (a fist) + 1 (the material) + 3.5: half a point over the short sword
        ItemFactories.register("iaf:axe", (entry, properties) -> new AxeItem(RUSTY_IRON, 3.5F, -2.6F, properties));
    }
}
