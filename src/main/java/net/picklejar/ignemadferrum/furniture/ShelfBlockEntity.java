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
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;

public class ShelfBlockEntity extends StockedBlockEntity {
    public static final int LAYER = 16;
    public static final float BLOCK_SIZE = 0.4F;
    public static final float BULKY = 0.2F;
    public static final TagKey<Item> BULKY_ITEMS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("iaf", "shelf/bulky"));
    public static final TagKey<Item> STACKED_ITEMS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("iaf", "shelf/stacked"));
    public static final int STACK = 9;
    public static final int STACK_ROW = 3;
    public static final float STACK_PIECE = 0.09F;
    public static final float STACK_BOARD = 0.045F;
    public static final float FLAT_SLICE = 0.032F;
    public static final int MOST_SLICES = 4;

    private final List<List<ItemStack>> cells = new ArrayList<>();
    public final long[] placedAt;
    private final Boarded place;
    private boolean synced;

    public ShelfBlockEntity(BlockPos pos, BlockState state) {
        super(Furniture.SHELF_ENTITY.get(), pos, state);
        place = (Boarded) state.getBlock();
        placedAt = new long[place.layout().cells()];
        for (int i = 0; i < placedAt.length; i++) {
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
        return Math.min(stacked(stack) ? STACK : LAYER, stack.getMaxStackSize());
    }

    public static final float BLOCK_MODEL = 0.25F;

    public static boolean bulky(ItemStack stack) {
        return stack.is(BULKY_ITEMS);
    }

    public static boolean stacked(ItemStack stack) {
        return stack.is(STACKED_ITEMS);
    }

    public static float thickness(ItemStack stack) {
        return stack.getItem() instanceof BlockItem ? STACK_PIECE : STACK_BOARD;
    }

    public static boolean upright(ItemStack stack) {
        return !stacked(stack) && (bulky(stack) || stack.getItem() instanceof BlockItem block && !fullBlock(block)
                && BuiltInRegistries.ITEM.getKey(block).equals(BuiltInRegistries.BLOCK.getKey(block.getBlock()))
                && !block.getBlock().defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
    }

    private static float shapeTop(ItemStack stack) {
        double top = ((BlockItem) stack.getItem()).getBlock().defaultBlockState()
                .getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y);
        return top > 0 && top <= 1 ? (float) top : 0.5F;
    }

    public static int pieces(ItemStack stack) {
        if (stacked(stack)) {
            return Math.min(STACK, stack.getCount());
        }
        if (fullBlock(stack.getItem()) || bulky(stack)) {
            return 1;
        }
        return Math.clamp((int) Math.ceil(stack.getCount() * (double) MOST_SLICES / LAYER), 1, MOST_SLICES);
    }

    public static float height(ItemStack stack) {
        if (stacked(stack)) {
            return thickness(stack) * ((pieces(stack) + STACK_ROW - 1) / STACK_ROW);
        }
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

    public Boarded.Layout layout() {
        return place.layout();
    }

    public Direction facing() {
        return place.facing(getBlockState());
    }

    private int cellAt(BlockHitResult hit) {
        return layout().cellAt(facing(), hit.getLocation().x - worldPosition.getX(), hit.getLocation().y - worldPosition.getY(),
                hit.getLocation().z - worldPosition.getZ());
    }

    static InteractionResult put(ItemStack stack, Level level, BlockPos pos, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf && shelf.put(shelf.cellAt(hit), stack)) {
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.5F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }

    static InteractionResult take(Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf) {
            ItemStack taken = shelf.take(shelf.cellAt(hit));
            if (!taken.isEmpty()) {
                player.getInventory().placeItemBackInInventory(taken);
                level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 1.4F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    public boolean put(int cell, ItemStack stack) {
        if (!lay(cell, stack)) {
            return false;
        }
        changed();
        return true;
    }

    @Override
    protected void fill(List<ItemStack> items, RandomSource random) {
        for (ItemStack stack : items) {
            int start = random.nextInt(placedAt.length);
            for (int i = 0; i < placedAt.length && !stack.isEmpty(); i++) {
                int cell = (start + i) % placedAt.length;
                if (cells.get(cell).isEmpty()) {
                    lay(cell, stack);
                }
            }
        }
    }

    private boolean lay(int cell, ItemStack stack) {
        List<ItemStack> pile = cells.get(cell);
        ItemStack top = pile.isEmpty() ? ItemStack.EMPTY : pile.getLast();
        if (!top.isEmpty() && ItemStack.isSameItemSameComponents(top, stack) && top.getCount() < layer(top)) {
            float below = height(pile) - height(top);
            int moved = Math.min(layer(top) - top.getCount(), stack.getCount());
            while (moved > 0 && below + height(top.copyWithCount(top.getCount() + moved)) > layout().room()) {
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
            while (count > 0 && below + height(stack.copyWithCount(count)) > layout().room()) {
                count--;
            }
            if (count <= 0) {
                return false;
            }
            ItemStack laid = stack.copyWithCount(count);
            pile.add(laid);
            stack.shrink(laid.getCount());
        }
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
        for (int i = 0; i < placedAt.length; i++) {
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
        for (int i = 0; i < placedAt.length; i++) {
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
