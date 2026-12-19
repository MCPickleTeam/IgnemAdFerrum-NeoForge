package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class Stock {
    public static final int REACH = 3;
    private final List<ItemStack> stacks = new ArrayList<>();
    private final List<BlockEntity> holders = new ArrayList<>();

    private Stock() {
    }

    public static Stock of(Player player) {
        Stock stock = new Stock();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            stock.stacks.add(inventory.getItem(i));
        }
        return stock;
    }

    public static Stock of(Player player, AssemblyBenchBlockEntity bench) {
        Stock stock = of(player);
        if (bench == null) {
            return stock;
        }
        stock.stacks.addAll(bench.shelf());
        stock.holders.add(bench);
        var level = bench.getLevel();
        if (level != null) {
            BlockPos at = bench.getBlockPos();
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-REACH, -1, -REACH), at.offset(REACH, 1, REACH))) {
                if (level.getBlockEntity(pos) instanceof CrateBlockEntity crate) {
                    stock.stacks.addAll(crate.items());
                    stock.holders.add(crate);
                }
            }
        }
        return stock;
    }

    public int count(Predicate<ItemStack> what) {
        int count = 0;
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && what.test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public ItemStack find(Predicate<ItemStack> what) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && what.test(stack)) {
                return stack;
            }
        }
        return null;
    }

    public List<ItemStack> kinds(Predicate<ItemStack> what) {
        List<ItemStack> kinds = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && what.test(stack) && kinds.stream().noneMatch(k -> k.getItem() == stack.getItem())) {
                kinds.add(stack);
            }
        }
        return kinds;
    }

    public ItemStack take(Predicate<ItemStack> what, int count) {
        return take(what, count, used -> {
        });
    }

    public ItemStack take(Predicate<ItemStack> what, int count, Consumer<ItemStack> each) {
        int left = count;
        ItemStack first = null;
        for (ItemStack stack : stacks) {
            if (left <= 0) {
                break;
            }
            if (!stack.isEmpty() && what.test(stack)) {
                first = first == null ? stack.copyWithCount(1) : first;
                int used = Math.min(left, stack.getCount());
                each.accept(stack.copyWithCount(used));
                stack.shrink(used);
                left -= used;
            }
        }
        changed();
        return first;
    }

    public void changed() {
        for (BlockEntity holder : holders) {
            holder.setChanged();
            if (holder.getLevel() != null) {
                holder.getLevel().sendBlockUpdated(holder.getBlockPos(), holder.getBlockState(), holder.getBlockState(), 3);
            }
        }
    }
}
