package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockPredicates {
    private BlockPredicates() {}

    public static boolean isContainer(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof Container;
    }

    public static boolean isWorkstation(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getMenuProvider(level, pos) != null;
    }

    public static boolean isBed(BlockState state) {
        return state.getBlock() instanceof BedBlock ||
               state.is(BlockTags.BEDS);
    }

    public static boolean isExempt(ItemStack stack, Player player) {
        return stack.getUseDuration(player) > 0;
    }

}
