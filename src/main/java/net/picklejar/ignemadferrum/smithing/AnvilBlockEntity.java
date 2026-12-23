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

    public int weld;

    public boolean takesMetal(ItemStack more) {
        if (piece.isEmpty() || more.isEmpty() || !Shaping.shapes(piece)) {
            return false;
        }
        Metals.Metal metal = Metals.of(piece);
        int amount = Amounts.one(more);
        return metal != null && amount > 0 && metal.equals(Metals.of(more))
                && (extra.isEmpty() || extra.getItem() == more.getItem() && Amounts.one(extra) == amount
                        && extra.getCount() < extra.getMaxStackSize())
                && Amounts.total(piece) + Amounts.total(extra) + amount <= Shaping.most(piece);
    }

    private void warm(ItemStack more) {
        long now = level.getGameTime();
        int count = extra.getCount();
        Heat.set(extra, (Heat.of(extra, now) * count + Heat.of(more, now)) / (count + 1), now);
    }

    public boolean addExtra(ItemStack more) {
        if (Shaping.shapes(piece)) {
            if (!takesMetal(more)) {
                return false;
            }
            if (extra.isEmpty()) {
                extra = more.copyWithCount(1);
                weld = 0;
            } else {
                warm(more);
                extra.grow(1);
            }
            more.shrink(1);
            changed();
            return true;
        }
        AnvilWork.Work work = AnvilWork.of(piece);
        String with = work == null ? null : work.with();
        int withCount = work == null ? 1 : work.withCount();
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
        weld = 0;
        changed();
        return was;
    }

    public void welded() {
        extra.shrink(1);
        if (extra.isEmpty()) {
            extra = ItemStack.EMPTY;
        }
        weld = 0;
        changed();
    }

    public void setPiece(ItemStack piece) {
        boolean fresh = this.piece.isEmpty() && !piece.isEmpty();
        if (fresh) {
            streak = 0;
            String form = piece.get(Smithing.FORM.get());
            if (form != null && !piece.has(Smithing.ACTION.get()) && Shaping.target(form) != null) {
                horn = Shaping.horn(form);
            }
        }
        this.piece = piece;
        if (level != null && !piece.isEmpty() && (fresh || !level.isClientSide() && !aim().equals(target.spec()))) {
            newTarget(level.getRandom());
        }
        changed();
    }

    public boolean join(ItemStack more) {
        AnvilWork.Work work = AnvilWork.of(piece);
        int most = work == null || Shaping.shapes(piece) ? 0 : work.inputCount();
        if (piece.isEmpty() || most == 0 || more.getItem() != piece.getItem() || piece.getCount() + more.getCount() > most) {
            return false;
        }
        long now = level.getGameTime();
        int a = piece.getCount();
        int b = more.getCount();
        float heat = (Heat.of(piece, now) * a + Heat.of(more, now) * b) / (a + b);
        Forging.mix(piece, a, more, b);
        piece.grow(b);
        Heat.set(piece, heat, now);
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
    private final Target target = new Target();
    private static final double REACH = 0.36;

    public Target target() {
        return target;
    }

    public float markX() {
        return target.current().x();
    }

    public float markZ() {
        return target.current().z();
    }

    private Target.Spec aim() {
        Shaping.Action action = Shaping.action(piece.getOrDefault(Smithing.ACTION.get(), ""));
        return action == null ? Target.Spec.DEFAULT : action.target();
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

    public void turn() {
        if (level != null && !level.isClientSide() && !piece.isEmpty()) {
            setHorn(!horn);
            level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.9F);
        }
    }

    public void setHorn(boolean horn) {
        if (this.horn != horn && level != null) {
            this.horn = horn;
            newTarget(level.getRandom());
        }
    }

    public void nextMark(RandomSource random) {
        if (aim().equals(target.spec()) && target.next()) {
            changed();
        } else {
            newTarget(random);
        }
    }

    private void newTarget(RandomSource random) {
        double[] centre = centre();
        float spread = horn ? 0.1F : 0.3F;
        target.roll(aim(), () -> new Target.Point((float) centre[0] + (random.nextFloat() - 0.5F) * spread,
                (float) centre[1] + (random.nextFloat() - 0.5F) * spread));
        changed();
    }

    public void seen(float x, float z) {
        double[] centre = centre();
        if (Math.hypot(x - centre[0], z - centre[1]) <= REACH) {
            target.seen(new Target.Point(x, z));
        }
    }

    public float accuracy(Vec3 hit) {
        return target.accuracy(hit.x - (worldPosition.getX() + 0.5), hit.z - (worldPosition.getZ() + 0.5));
    }

    public long struckAt;
    public int flash;
    public long laidAt;
    private boolean synced;

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            struckAt = System.currentTimeMillis();
            flash = data;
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
        weld = input.getIntOr("Weld", 0);
        target.load(input);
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
        output.putInt("Weld", weld);
        target.save(output);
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
