package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class AnvilBlockEntity extends BlockEntity {
    private ItemStack piece = ItemStack.EMPTY;

    public AnvilBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.ANVIL_ENTITY.get(), pos, state);
    }

    public ItemStack piece() {
        return piece;
    }

    private ItemStack extra = ItemStack.EMPTY;

    public ItemStack extra() {
        return extra;
    }

    public boolean addExtra(ItemStack more) {
        AnvilWork.Work work = AnvilWork.of(piece);
        String with = work != null && work.with() != null ? work.with()
                : Shaping.forms(piece).stream().map(AnvilWork.Work::with).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        int withCount = work != null && work.with() != null ? work.withCount()
                : Shaping.forms(piece).stream().filter(form -> form.with() != null).mapToInt(AnvilWork.Work::withCount).max().orElse(1);
        if (piece.isEmpty() || with == null
                || !BuiltInRegistries.ITEM.getKey(more.getItem()).toString().equals(with)
                || extra.getCount() >= withCount) {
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

    public boolean join(ItemStack more) {
        AnvilWork.Work work = AnvilWork.of(piece);
        int most = Math.max(work == null ? 0 : work.inputCount(), Shaping.forms(piece).stream().mapToInt(AnvilWork.Work::inputCount).max().orElse(0));
        if (piece.isEmpty() || most == 0 || more.getItem() != piece.getItem() || piece.getCount() + more.getCount() > most) {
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

    public int streak;
    private float markX;
    private float markZ;
    private float markAngle;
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

    private boolean horn;

    public boolean horn() {
        return horn;
    }

    public double[] centre() {
        var facing = getBlockState().getValue(AnvilBlock.FACING);
        double along = horn ? -0.3 : 0.08;
        return new double[] {facing.getStepX() * along, facing.getStepZ() * along};
    }

    public void setHorn(boolean horn) {
        if (this.horn != horn && level != null) {
            this.horn = horn;
            newMark(level.getRandom());
        }
    }

    public void newMark(RandomSource random) {
        double[] centre = centre();
        float spread = horn ? 0.1F : 0.3F;
        markX = (float) centre[0] + (random.nextFloat() - 0.5F) * spread;
        markZ = (float) centre[1] + (random.nextFloat() - 0.5F) * spread;
        markAngle = random.nextFloat() * 180;
        changed();
    }

    public float accuracy(Vec3 hit) {
        double distance = Math.hypot(hit.x - (worldPosition.getX() + 0.5) - markX, hit.z - (worldPosition.getZ() + 0.5) - markZ);
        return (float) Math.clamp(1 - (distance - MARK_RADIUS * 0.5) / 0.15, 0, 1);
    }

    public long struckAt;
    public long laidAt;
    private boolean synced;

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            struckAt = System.currentTimeMillis();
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
        horn = input.getBooleanOr("Horn", false);
        markX = input.getFloatOr("MarkX", 0);
        markZ = input.getFloatOr("MarkZ", 0);
        markAngle = input.getFloatOr("MarkAngle", 0);
        if (synced && before.isEmpty() && !piece.isEmpty()) {
            laidAt = System.currentTimeMillis();
        }
        synced = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Piece", ItemStack.OPTIONAL_CODEC, piece);
        output.store("Extra", ItemStack.OPTIONAL_CODEC, extra);
        output.putBoolean("Horn", horn);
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
