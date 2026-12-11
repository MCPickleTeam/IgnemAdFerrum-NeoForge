package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The assembly bench (kept by its main half): the parts laid out on it in a row, to be put together into a weapon
 * (the assembling itself comes with the parts, stage D of docs/SMITHING.md).
 */
public class AssemblyBenchBlockEntity extends BlockEntity {
    /** One place: the piece worked on (a tool, or the part it begins with). */
    public static final int SLOTS = 1;
    private final NonNullList<ItemStack> parts = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    public AssemblyBenchBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.BENCH_ENTITY.get(), pos, state);
    }

    public NonNullList<ItemStack> parts() {
        return parts;
    }

    /** Lays a part on the bench, in the next free place; false if it is full. */
    public boolean lay(ItemStack part) {
        for (int i = 0; i < SLOTS; i++) {
            if (parts.get(i).isEmpty()) {
                parts.set(i, part);
                changed();
                return true;
            }
        }
        return false;
    }

    /** Lays a part on a given place, if it is free. */
    public boolean layAt(int place, ItemStack part) {
        if (place < 0 || place >= SLOTS || !parts.get(place).isEmpty()) {
            return false;
        }
        parts.set(place, part);
        this.slot = "";
        this.part = "";
        changed();
        return true;
    }

    /** Takes what lies on a place, or nothing. */
    public ItemStack takeAt(int place) {
        if (place < 0 || place >= SLOTS || parts.get(place).isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack part = parts.get(place);
        parts.set(place, ItemStack.EMPTY);
        this.slot = "";
        this.part = "";
        changed();
        return part;
    }

    /** Takes the last part laid, or nothing. */
    public ItemStack takeLast() {
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (!parts.get(i).isEmpty()) {
                ItemStack part = parts.get(i);
                parts.set(i, ItemStack.EMPTY);
                changed();
                return part;
            }
        }
        return ItemStack.EMPTY;
    }

    // ---- the work, as in Tetra: a slot of the piece picked in the book and what goes into it (a part in the
    // smith's things, by its item id; "" to take the module off), then done with a held right click (timed)
    private String slot = "";
    private String part = "";

    public ItemStack piece() {
        return parts.get(0);
    }

    /** The slot picked to work on ("" none) and the part for it ("" to take off what is there). */
    public String plannedSlot() {
        return slot;
    }

    public String plannedPart() {
        return part;
    }

    /** Picks what to do (picking the same again puts it away). */
    public void plan(String slot, String part) {
        boolean same = this.slot.equals(slot) && this.part.equals(part);
        this.slot = same ? "" : slot;
        this.part = same ? "" : part;
        changed();
    }

    /** Whether the bench can work this thing: a tool or a part of one, or mail (rings, a sheet, a garment). */
    public static boolean workable(ItemStack stack) {
        return ModularTools.workable(stack) || MailWork.workable(stack);
    }

    /** Whether the plan is a piece of mail work ("work" and the option's id) rather than a tool's slot. */
    private boolean mailPlan() {
        return slot.equals("work") && MailWork.workable(piece());
    }

    /** What kind the planned work is (for its time): head, handle, wrap, remove, or weave, garment, sew, mend; or null. */
    public String planned() {
        if (slot.isEmpty() || piece().isEmpty()) {
            return null;
        }
        if (mailPlan()) {
            MailWork.Option option = MailWork.option(piece(), part);
            return option == null ? null : option.kind();
        }
        if (!ModularTools.workable(piece()) || slot.equals("work")) {
            return null;
        }
        if (part.isEmpty()) {
            return ModularTools.in(ModularTools.asTool(piece()), slot) != null ? "remove" : null;
        }
        return ModularTools.takes(slot);
    }

    /** The planned part, found among what the smith can reach (their things, the shelf, the crates near), or null. */
    private ItemStack findPart(Stock stock) {
        return stock.find(stack -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(part)
                && ModularTools.fits(ModularTools.asTool(piece()), slot, stack));
    }

    /** Whether the planned work can be done by this smith now (what it needs within reach). */
    public boolean canWork(net.minecraft.world.entity.player.Player player) {
        String kind = planned();
        if (kind == null) {
            return false;
        }
        Stock stock = Stock.of(player, this);
        if (mailPlan()) {
            return MailWork.can(stock, piece(), part);
        }
        if (!part.isEmpty() && !ModularTools.open(ModularTools.asTool(piece()), slot)) {
            return false;                                      // what it rests on is not there (a wrap wants a handle, a guard a short grip)
        }
        return kind.equals("remove") || findPart(stock) != null;
    }

    /** Does the planned work: a part goes in (the one there comes out to the smith), a module comes off, mail is worked. */
    public boolean work(net.minecraft.world.entity.player.Player player) {
        if (!canWork(player)) {
            return false;
        }
        Stock stock = Stock.of(player, this);
        if (mailPlan()) {
            ItemStack after = MailWork.perform(player, stock, piece(), part);
            parts.set(0, after);
            // weaving goes on row after row: the plan stays while the sheet is not whole
            if (!(part.equals("row") && MailWork.isSheet(after) && MailWork.woven(after) < MailWork.ROWS) && !part.equals("begin")) {
                slot = "";
                part = "";
            } else {
                part = "row";
            }
            changed();
            return true;
        }
        ItemStack tool = ModularTools.asTool(piece());
        java.util.function.Consumer<ItemStack> back = player.getInventory()::placeItemBackInInventory;
        if (part.isEmpty()) {
            tool = ModularTools.remove(tool, slot, back);
        } else {
            ItemStack found = findPart(stock);
            ItemStack used = found.split(1);
            stock.changed();
            tool = ModularTools.install(tool, slot, used, back);
        }
        parts.set(0, ModularTools.collapse(tool));
        slot = "";
        part = "";
        changed();
        return true;
    }

    // ---- the shelf under the top: twelve places, eight of a thing in each, reached by the bench's work
    public static final int SHELF = 12;
    public static final int SHELF_STACK = 8;
    private final NonNullList<ItemStack> shelf = NonNullList.withSize(SHELF, ItemStack.EMPTY);
    /** Client time (ms) each shelf place was last filled (things drop onto it). */
    public final long[] shelvedAt = new long[SHELF];

    public NonNullList<ItemStack> shelf() {
        return shelf;
    }

    /** Puts what it can of this on a shelf place (up to eight, of one kind); the rest stays in the stack given. */
    public boolean shelve(int place, ItemStack stack) {
        if (place < 0 || place >= SHELF || stack.isEmpty()) {
            return false;
        }
        ItemStack there = shelf.get(place);
        if (!there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack)) {
            return false;
        }
        int room = Math.min(SHELF_STACK, stack.getMaxStackSize()) - there.getCount();
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) {
            return false;
        }
        if (there.isEmpty()) {
            shelf.set(place, stack.split(moved));
        } else {
            there.grow(moved);
            stack.shrink(moved);
        }
        changed();
        return true;
    }

    /** Takes all that lies on a shelf place. */
    public ItemStack unshelve(int place) {
        if (place < 0 || place >= SHELF) {
            return ItemStack.EMPTY;
        }
        ItemStack there = shelf.get(place);
        shelf.set(place, ItemStack.EMPTY);
        changed();
        return there;
    }


    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Client time (ms) each place was last filled, so a thing laid there drops and settles (0: long ago). */
    public final long[] laidAt = new long[SLOTS];
    private boolean synced;

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        boolean[] wasEmpty = new boolean[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            wasEmpty[i] = parts.get(i).isEmpty();
        }
        parts.clear();
        ContainerHelper.loadAllItems(input, parts);
        boolean[] shelfEmpty = new boolean[SHELF];
        for (int i = 0; i < SHELF; i++) {
            shelfEmpty[i] = shelf.get(i).isEmpty();
        }
        shelf.clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("Shelf"), shelf);
        for (int i = 0; i < SHELF; i++) {
            if (synced && shelfEmpty[i] && !shelf.get(i).isEmpty()) {
                shelvedAt[i] = System.currentTimeMillis();    // a thing dropped onto the shelf
            }
        }
        slot = input.getStringOr("plan_slot", "");
        part = input.getStringOr("plan_part", "");
        for (int i = 0; i < SLOTS; i++) {
            if (synced && wasEmpty[i] && !parts.get(i).isEmpty()) {
                laidAt[i] = System.currentTimeMillis();
            }
        }
        synced = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, parts, true);
        ContainerHelper.saveAllItems(output.child("Shelf"), shelf, true);
        output.putString("plan_slot", slot);
        output.putString("plan_part", part);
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
            Containers.dropContents(level, pos, parts);
            Containers.dropContents(level, pos, shelf);
        }
    }
}
