package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What the smith can reach while working at the assembly bench: the things on them, the bench's own shelf below its top,
 * and the crates standing near it (within a few blocks). The bench takes what a work needs from any of them, the smith's
 * own things first. The stacks are the live ones: taking shrinks them where they lie.
 */
public final class Stock {
    /** How far from the bench a crate may stand and still be reached. */
    public static final int REACH = 3;
    private final List<ItemStack> stacks = new ArrayList<>();
    private final List<BlockEntity> holders = new ArrayList<>();

    private Stock() {
    }

    /** The smith's things alone (no bench at hand). */
    public static Stock of(Player player) {
        Stock stock = new Stock();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            stock.stacks.add(inventory.getItem(i));
        }
        return stock;
    }

    /** The smith's things, the bench's shelf and the crates near it. */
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

    /** The first stack of this (live), or null. */
    public ItemStack find(Predicate<ItemStack> what) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && what.test(stack)) {
                return stack;
            }
        }
        return null;
    }

    /** All the different things here that pass (one stack of each kind, for a book to list). */
    public List<ItemStack> kinds(Predicate<ItemStack> what) {
        List<ItemStack> kinds = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && what.test(stack) && kinds.stream().noneMatch(k -> k.getItem() == stack.getItem())) {
                kinds.add(stack);
            }
        }
        return kinds;
    }

    /** Takes so many of this, from wherever they lie; gives the first thing taken (null if none). */
    public ItemStack take(Predicate<ItemStack> what, int count) {
        int left = count;
        ItemStack first = null;
        for (ItemStack stack : stacks) {
            if (left <= 0) {
                break;
            }
            if (!stack.isEmpty() && what.test(stack)) {
                first = first == null ? stack.copyWithCount(1) : first;
                int used = Math.min(left, stack.getCount());
                stack.shrink(used);
                left -= used;
            }
        }
        changed();
        return first;
    }

    /** The bench and crates taken from are saved and shown again. */
    public void changed() {
        for (BlockEntity holder : holders) {
            holder.setChanged();
            if (holder.getLevel() != null) {
                holder.getLevel().sendBlockUpdated(holder.getBlockPos(), holder.getBlockState(), holder.getBlockState(), 3);
            }
        }
    }
}
