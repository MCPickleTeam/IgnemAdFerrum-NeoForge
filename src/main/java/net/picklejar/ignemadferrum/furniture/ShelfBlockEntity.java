package net.picklejar.ignemadferrum.furniture;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class ShelfBlockEntity extends BlockEntity {
    public static final int ALONG = 4;
    public static final int ROWS = 2;
    public static final float[] BOARDS = {5.0F / 16, 13.0F / 16};
    public static final int PER_BOARD = ALONG * ROWS;
    public static final int CELLS = PER_BOARD * BOARDS.length;
    public static final float ROOM = 7.0F / 16;
    public static final int LAYER = 16;
    public static final float BLOCK_SIZE = 0.4F;
    public static final float BULKY = 0.2F;
    public static final TagKey<Item> BULKY_ITEMS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("iaf", "shelf/bulky"));
    public static final float FLAT_SLICE = 0.032F;
    public static final int MOST_SLICES = 4;

    private final List<List<ItemStack>> cells = new ArrayList<>();
    public final long[] placedAt = new long[CELLS];
    private boolean synced;

    public ShelfBlockEntity(BlockPos pos, BlockState state) {
        super(Furniture.SHELF_ENTITY.get(), pos, state);
        for (int i = 0; i < CELLS; i++) {
            cells.add(new ArrayList<>());
        }
    }

    public List<ItemStack> cell(int cell) {
        return cells.get(cell);
    }

    public static boolean fullBlock(Item item) {
        return item instanceof BlockItem block
                && block.getBlock().defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    public static int layer(ItemStack stack) {
        return Math.min(LAYER, stack.getMaxStackSize());
    }

    public static final float BLOCK_MODEL = 0.25F;

    public static boolean bulky(ItemStack stack) {
        return stack.is(BULKY_ITEMS);
    }

    public static boolean upright(ItemStack stack) {
        return bulky(stack) || stack.getItem() instanceof BlockItem block && !fullBlock(block)
                && BuiltInRegistries.ITEM.getKey(block).equals(BuiltInRegistries.BLOCK.getKey(block.getBlock()))
                && !block.getBlock().defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    private static float shapeTop(ItemStack stack) {
        double top = ((BlockItem) stack.getItem()).getBlock().defaultBlockState()
                .getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y);
        return top > 0 && top <= 1 ? (float) top : 0.5F;
    }

    public static int pieces(ItemStack stack) {
        if (fullBlock(stack.getItem()) || bulky(stack)) {
            return 1;
        }
        return Math.clamp((int) Math.ceil(stack.getCount() * (double) MOST_SLICES / LAYER), 1, MOST_SLICES);
    }

    public static float height(ItemStack stack) {
        if (bulky(stack)) {
            return BULKY;
        }
        if (fullBlock(stack.getItem())) {
            return BLOCK_SIZE / 2;
        }
        if (upright(stack)) {
            return shapeTop(stack) * BLOCK_MODEL;
        }
        return pieces(stack) * FLAT_SLICE;
    }

    private static float height(List<ItemStack> pile) {
        float sum = 0;
        for (ItemStack layer : pile) {
            sum += height(layer);
        }
        return sum;
    }

    private static double along(Direction facing, double x, double z) {
        Direction along = facing.getClockWise();
        return along.getAxis() == Direction.Axis.X ? (along.getStepX() > 0 ? x : 1 - x) : (along.getStepZ() > 0 ? z : 1 - z);
    }

    private static double across(Direction facing, double x, double z) {
        return facing.getAxis() == Direction.Axis.X ? (facing.getStepX() > 0 ? x : 1 - x) : (facing.getStepZ() > 0 ? z : 1 - z);
    }

    public static int cellAt(Direction facing, double x, double y, double z) {
        int board = 0;
        for (int b = 1; b < BOARDS.length; b++) {
            if (y >= BOARDS[b] - 1.0 / 16) {
                board = b;
            }
        }
        int a = Math.clamp((int) Math.floor(along(facing, x, z) * ALONG), 0, ALONG - 1);
        int row = across(facing, x, z) >= 0.5 ? 1 : 0;
        return board * PER_BOARD + a * ROWS + row;
    }

    public static float board(int cell) {
        return BOARDS[cell / PER_BOARD];
    }

    private static double[] place(Direction facing, double a, double c) {
        Direction along = facing.getClockWise();
        double ax = along.getStepX() == 0 ? 0 : along.getStepX() > 0 ? a : 1 - a;
        double az = along.getStepZ() == 0 ? 0 : along.getStepZ() > 0 ? a : 1 - a;
        double cx = facing.getStepX() == 0 ? 0 : facing.getStepX() > 0 ? c : 1 - c;
        double cz = facing.getStepZ() == 0 ? 0 : facing.getStepZ() > 0 ? c : 1 - c;
        return new double[] {ax + cx, az + cz};
    }

    public static double[] spot(Direction facing, int cell) {
        int inBoard = cell % PER_BOARD;
        return place(facing, (inBoard / ROWS + 0.5) / ALONG, inBoard % ROWS == 1 ? 10.5 / 16 : 5.5 / 16);
    }

    public boolean put(int cell, ItemStack stack) {
        List<ItemStack> pile = cells.get(cell);
        ItemStack top = pile.isEmpty() ? ItemStack.EMPTY : pile.getLast();
        if (!top.isEmpty() && ItemStack.isSameItemSameComponents(top, stack) && top.getCount() < layer(top)) {
            float below = height(pile) - height(top);
            int moved = Math.min(layer(top) - top.getCount(), stack.getCount());
            while (moved > 0 && below + height(top.copyWithCount(top.getCount() + moved)) > ROOM) {
                moved--;
            }
            if (moved <= 0) {
                return false;
            }
            top.grow(moved);
            stack.shrink(moved);
        } else {
            float below = height(pile);
            int count = Math.min(stack.getCount(), layer(stack));
            while (count > 0 && below + height(stack.copyWithCount(count)) > ROOM) {
                count--;
            }
            if (count <= 0) {
                return false;
            }
            ItemStack laid = stack.copyWithCount(count);
            pile.add(laid);
            stack.shrink(laid.getCount());
        }
        changed();
        return true;
    }

    public ItemStack take(int cell) {
        List<ItemStack> pile = cells.get(cell);
        if (pile.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack top = pile.removeLast();
        changed();
        return top;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        for (int i = 0; i < CELLS; i++) {
            int before = cells.get(i).size();
            cells.get(i).clear();
            cells.get(i).addAll(input.read("Cell" + i, ItemStack.CODEC.listOf()).orElse(List.of()).stream().map(ItemStack::copy).toList());
            if (synced && cells.get(i).size() > before) {
                placedAt[i] = System.currentTimeMillis();
            }
        }
        synced = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        for (int i = 0; i < CELLS; i++) {
            if (!cells.get(i).isEmpty()) {
                output.store("Cell" + i, ItemStack.CODEC.listOf(), cells.get(i));
            }
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        return output.buildResult();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            for (List<ItemStack> pile : cells) {
                for (ItemStack stack : pile) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                }
            }
        }
    }
}
