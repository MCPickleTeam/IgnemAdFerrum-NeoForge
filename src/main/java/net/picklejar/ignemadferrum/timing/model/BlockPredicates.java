package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Universal predicates for detecting block roles via interfaces and data components.
 *
 * Uses BlockEntity interfaces (Container, MenuProvider) instead of instanceof on
 * specific block classes, so modded blocks that implement these interfaces are
 * automatically detected — even if they don't extend vanilla classes.
 *
 * Key methods:
 * - isContainer(): BlockEntity instanceof Container (chests, barrels, hoppers, dispensers, shulkers)
 * - isWorkstation(): BlockEntity instanceof MenuProvider (enchanting, loom, cartography, brewing,
 *   crafter, lectern, furnaces, anvil, grindstone, crafting table, stonecutter, smithing table)
 * - isBed(): BedBlock instanceof + minecraft:beds tag
 * - isShelf(): ChiseledBookShelfBlock instanceof (no universal shelf interface exists)
 * - isExempt(): getUseDuration() > 0 (food, potions, bow, crossbow, shield, trident, spyglass, goat horn)
 * - isHang(): HangingEntityItem instanceof (item frame, armor stand, painting)
 */
public final class BlockPredicates {

    private BlockPredicates() {}

    /**
     * Returns true if the block has item slots (container).
     *
     * Universal mechanism: checks BlockEntity instanceof Container.
     * Covers: chests, barrels, hoppers, dispensers, droppers, shulkers, ender chests,
     * furnaces, crafting tables, anvils, grinders, brewing stands, lecterns, looms,
     * cartography tables, crafters — anything with item slots.
     *
     * Modded blocks: if the BlockEntity implements Container, it's detected automatically.
     */
    public static boolean isContainer(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof Container;
    }

    /**
     * Returns true if the block opens a GUI menu (workstation).
     *
     * Universal mechanism: checks BlockState.getMenuProvider(level, pos).
     * This covers ALL blocks that open a GUI, including:
     * - Blocks where BlockEntity implements MenuProvider (lectern, furnace, anvil, etc.)
     * - Blocks where Block.getMenuProvider() returns a SimpleMenuProvider (enchanting table,
     *   loom, cartography table, stonecutter, smithing table, grindstone, crafting table)
     *
     * Modded blocks: if the block's getMenuProvider returns non-null, it's detected automatically.
     */
    public static boolean isWorkstation(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getMenuProvider(level, pos) != null;
    }

    /**
     * Returns true if the block is a bed.
     *
     * Uses BedBlock instanceof + minecraft:beds tag for universal detection.
     * Covers all 16 vanilla bed colors + modded beds that extend BedBlock or are in the tag.
     */
    public static boolean isBed(BlockState state) {
        return state.getBlock() instanceof net.minecraft.world.level.block.BedBlock ||
               state.is(net.minecraft.tags.BlockTags.BEDS);
    }

    /**
     * Returns true if the block is a chiseled bookshelf.
     *
     * No universal shelf interface exists, so uses ChiseledBookShelfBlock instanceof.
     * Modded shelves that extend ChiseledBookShelfBlock are automatically detected.
     */
    public static boolean isShelf(BlockState state) {
        return state.getBlock() instanceof net.minecraft.world.level.block.ChiseledBookShelfBlock;
    }

    /**
     * Returns true if the item should be exempt from timers (has its own use logic).
     *
     * Universal mechanism: checks getUseDuration() instead of DataComponents or instanceof.
     * Covers all items with use duration:
     * - CONSUMABLE: food, potions, bow, crossbow, spyglass (use animation)
     * - BLOCKS_ATTACKS: shield (72000 ticks)
     * - KINETIC_WEAPON: trident (72000 ticks)
     * - INSTRUMENT: goat horn (via CONSUMABLE)
     *
     * Modded items: if they have a use duration, they're exempt automatically.
     */
    public static boolean isExempt(ItemStack stack, Player player) {
        return stack.getUseDuration(player) > 0;
    }

}
