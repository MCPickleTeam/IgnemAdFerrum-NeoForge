package net.picklejar.epos.furniture;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.smithing.ModularTools;

public interface Stand {
    TagKey<Item> RACKED = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("epos", "racked"));

    int places();

    default BlockPos keeper(BlockState state, BlockPos pos) {
        return pos;
    }

    List<Integer> toPut(ItemStack stack, Vec3 at);

    List<Integer> toTake(Vec3 at);

    static boolean weapon(ItemStack stack) {
        return ModularTools.isTool(stack) || stack.is(RACKED);
    }

    static Vec3 aimed(BlockPos keeper, BlockState state, BlockHitResult hit) {
        Vec3 from = hit.getLocation().subtract(keeper.getX() + 0.5, keeper.getY(), keeper.getZ() + 0.5);
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        return from.yRot((float) Math.toRadians(facing.toYRot())).add(0.5, 0, 0.5);
    }

    static InteractionResult put(Stand stand, ItemStack stack, BlockState state, Level level, BlockPos pos, InteractionHand hand, BlockHitResult hit) {
        BlockPos keeper = stand.keeper(state, pos);
        if (stack.isEmpty() || hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(keeper) instanceof StandBlockEntity kept)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        for (int place : stand.toPut(stack, aimed(keeper, state, hit))) {
            if (kept.item(place).isEmpty()) {
                if (!level.isClientSide()) {
                    kept.set(place, stack.split(1));
                    level.playSound(null, keeper, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.7F, 1.0F);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    static InteractionResult take(Stand stand, BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos keeper = stand.keeper(state, pos);
        if (level.getBlockEntity(keeper) instanceof StandBlockEntity kept) {
            for (int place : stand.toTake(aimed(keeper, state, hit))) {
                if (!kept.item(place).isEmpty()) {
                    if (!level.isClientSide()) {
                        ItemStack taken = Theft.taken(player, kept.set(place, ItemStack.EMPTY));
                        if (player.getMainHandItem().isEmpty()) {
                            player.setItemInHand(InteractionHand.MAIN_HAND, taken);
                        } else {
                            player.getInventory().placeItemBackInInventory(taken);
                        }
                        level.playSound(null, keeper, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return InteractionResult.PASS;
    }
}
