package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import org.jspecify.annotations.Nullable;

public class DirtSlabBlock extends SlabBlock {
    public DirtSlabBlock(Properties properties) {
        super(properties);
    }

    static BlockState as(String id, BlockState state) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id)).withPropertiesOf(state);
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        return ability == ItemAbilities.SHOVEL_FLATTEN ? as("dirt_path_slab", state)
                : super.getToolModifiedState(state, context, ability, simulate);
    }
}
