package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** An anvil with the piece lying on it (how far it has been worked travels with the piece). */
public class AnvilBlockEntity extends BlockEntity {
    private ItemStack piece = ItemStack.EMPTY;

    public AnvilBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.ANVIL_ENTITY.get(), pos, state);
    }

    public ItemStack piece() {
        return piece;
    }

    /** What lies on the piece to be welded in as it is finished (a plate on an ingot, nuggets on a blade to re-forge). */
    private ItemStack extra = ItemStack.EMPTY;

    public ItemStack extra() {
        return extra;
    }

    /** Lays this on the piece if the work picked for it takes it (as many as it takes); false if it does not. */
    public boolean addExtra(ItemStack more) {
        AnvilWork.Work work = AnvilWork.of(piece);
        if (piece.isEmpty() || work == null || work.with() == null
                || !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(more.getItem()).toString().equals(work.with())
                || extra.getCount() >= work.withCount()) {
            return false;
        }
        if (extra.isEmpty()) {
            extra = more.copyWithCount(1);
        } else {
            extra.grow(1);
        }
        more.shrink(1);
        changed();
        return true;
    }

    /** Takes what lies on the piece (welded in, or handed back). */
    public ItemStack takeExtra() {
        ItemStack was = extra;
        extra = ItemStack.EMPTY;
        changed();
        return was;
    }

    public void setPiece(ItemStack piece) {
        boolean fresh = this.piece.isEmpty() && !piece.isEmpty();
        if (fresh) {
            streak = 0;
        }
        this.piece = piece;
        if (fresh && level != null) {
            newMark(level.getRandom());
        }
        changed();
    }

    /**
     * Adds a piece to the one lying here when they are the same thing and the work wants more of them (three blooms
     * to weld): one heap, its heat and quality the mean of theirs. False if it does not join.
     */
    public boolean join(ItemStack more) {
        AnvilWork.Work work = AnvilWork.of(piece);
        if (piece.isEmpty() || work == null || more.getItem() != piece.getItem() || piece.getCount() + more.getCount() > work.inputCount()) {
            return false;
        }
        long now = level.getGameTime();
        int a = piece.getCount();
        int b = more.getCount();
        float heat = (Heat.of(piece, now) * a + Heat.of(more, now) * b) / (a + b);
        int quality = Math.round((Quality.of(piece) * a + Quality.of(more) * (float) b) / (a + b));
        piece.grow(b);
        Heat.set(piece, heat, now);
        Quality.set(piece, quality);
        changed();
        return true;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // ---- the mark: the spot where the next blow should fall, a small glowing ring on the piece

    /** The spot (blocks from the anvil's centre, east and south); the angle only turns the ring's look. */
    /** True blows in a row on the piece now (the rhythm kept); not saved. */
    public int streak;
    private float markX;
    private float markZ;
    private float markAngle;
    /** The ring's radius (blocks): a blow inside it is true. */
    public static final float MARK_RADIUS = 0.05F;

    public float markX() {
        return markX;
    }

    public float markZ() {
        return markZ;
    }

    public float markAngle() {
        return markAngle;
    }

    /** A new place for the next blow, somewhere on the piece. */
    public void newMark(net.minecraft.util.RandomSource random) {
        markX = (random.nextFloat() - 0.5F) * 0.3F;
        markZ = (random.nextFloat() - 0.5F) * 0.3F;
        markAngle = random.nextFloat() * 180;
        changed();
    }

    /** How near a point (in the world) is to the spot, 1 right on it .. 0 a hand's breadth (0.15 block) away or more. */
    public float accuracy(net.minecraft.world.phys.Vec3 hit) {
        double distance = Math.hypot(hit.x - (worldPosition.getX() + 0.5) - markX, hit.z - (worldPosition.getZ() + 0.5) - markZ);
        return (float) Math.clamp(1 - (distance - MARK_RADIUS * 0.5) / 0.15, 0, 1);
    }

    // ---- on the client: when the piece was last struck and when it was laid, for its bounce

    /** Client time (ms) of the last blow and of the piece being laid. */
    public long struckAt;
    public long laidAt;
    private boolean synced;

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            struckAt = System.currentTimeMillis();         // the piece jumps under the hammer
            return true;
        }
        return super.triggerEvent(id, data);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ItemStack before = piece;
        piece = input.read("Piece", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        extra = input.read("Extra", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        markX = input.getFloatOr("MarkX", 0);
        markZ = input.getFloatOr("MarkZ", 0);
        markAngle = input.getFloatOr("MarkAngle", 0);
        if (synced && before.isEmpty() && !piece.isEmpty()) {
            laidAt = System.currentTimeMillis();           // laid down just now: it drops and settles
        }
        synced = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Piece", ItemStack.OPTIONAL_CODEC, piece);
        output.store("Extra", ItemStack.OPTIONAL_CODEC, extra);
        output.putFloat("MarkX", markX);
        output.putFloat("MarkZ", markZ);
        output.putFloat("MarkAngle", markAngle);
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
        if (level != null && !piece.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY() + 1, pos.getZ(), piece);
        }
        if (level != null && !extra.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY() + 1, pos.getZ(), extra);
        }
    }
}
