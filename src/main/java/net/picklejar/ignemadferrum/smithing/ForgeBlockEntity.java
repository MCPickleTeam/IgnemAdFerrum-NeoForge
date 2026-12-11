package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A forge: charcoal (or coal) burning, up to four pieces lying in it. A fire just lit is about 450 °C and fades:
 * left alone it sinks to embers (250 °C) within a minute and then dies. The bellows keep it alive and blow it hotter,
 * up to about 1400 °C, and it sinks back as the air dies down; so a smith pumps them now and then. The pieces come to its heat; a
 * piece left long in a fire hotter than its metal bears is burnt (its quality falls).
 */
public class ForgeBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    public static final int MAX_FUEL = 16;
    /** How long one piece of charcoal burns, in ticks (faster with air). */
    private static final int BURN_TICKS = 1600;
    /** A fire with no life left in it (embers), and what a lively fire adds; the bellows add more while they blow. */
    private static final float EMBERS = 450.0F;            // charcoal left without air glows on, dull red, and burns down
    private static final float LIVELY = 400.0F;
    private static final float BLOWN = 750.0F;
    /** How fast the fire loses its life without air (per tick: from lively to embers in about a minute). */
    private static final float FADING = 1.0F / 1200;

    private final NonNullList<ItemStack> pieces = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int fuel;
    /** The ash at the bottom of the bed, a piece of it for each piece of coal burnt. */
    private int ash;
    private int burn;
    private float temperature = Heat.AIR;
    private float air;
    /** How lively the fire is (0 embers, 1 roaring): the bellows keep it up, without them it fades and goes out. */
    private float vigour;
    private int synced = -1;

    public ForgeBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.FORGE_ENTITY.get(), pos, state);
    }

    public NonNullList<ItemStack> pieces() {
        return pieces;
    }

    public float temperature() {
        return temperature;
    }

    public boolean burning() {
        return burn > 0;
    }

    public int fuel() {
        return fuel;
    }

    /** A pump of the bellows. */
    public void blow() {
        air = Math.min(1.0F, air + 0.16F);
        vigour = Math.min(1.0F, vigour + 0.06F);
        setChanged();
    }

    public int ash() {
        return ash;
    }

    /** How much the bed holds now: the coal, the one burning, the ash. */
    private int bed() {
        return fuel + ash + (burn > 0 ? 1 : 0);
    }

    /**
     * Digs out the top layer of the bed (a shovel): coal while there is coal on top (not while it burns), then the
     * ash under it; what comes out, or empty if nothing can.
     */
    public ItemStack dig() {
        if (fuel > 0) {
            if (burn > 0) {
                return ItemStack.EMPTY;                        // a live fire is not dug out
            }
            int n = Math.min(2, fuel);
            fuel -= n;
            changed();
            return new ItemStack(Items.CHARCOAL, n);
        }
        if (ash > 0 && burn <= 0) {
            int n = Math.min(2, ash);
            ash -= n;
            changed();
            return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("iaf", "ash")), n);
        }
        return ItemStack.EMPTY;
    }

    /** The bed as the block shows it: its height in layers and whether ash lies on top. */
    void showBed() {
        if (level == null) {
            return;
        }
        BlockState state = getBlockState();
        int fill = Math.min(8, (bed() + 1) / 2);
        boolean ashTop = fill > 0 && fuel == 0 && burn <= 0;
        if (state.getValue(ForgeBlock.FILL) != fill || state.getValue(ForgeBlock.ASH) != ashTop) {
            level.setBlock(worldPosition, state.setValue(ForgeBlock.FILL, fill).setValue(ForgeBlock.ASH, ashTop), 3);
        }
    }

    public boolean addFuel() {
        if (bed() >= MAX_FUEL) {
            return false;
        }
        fuel++;
        changed();
        return true;
    }

    /** Set alight (needs fuel). */
    public boolean light() {
        if (burn > 0 || fuel <= 0) {
            return false;
        }
        fuel--;
        burn = BURN_TICKS;
        vigour = 0.5F;
        changed();
        return true;
    }

    /** Lays a piece in the fire; false if there is no room. */
    public boolean put(ItemStack piece) {
        return put(piece, -1);
    }

    /**
     * Lays a piece in the fire, in the quarter looked at if it is free (else the first free one); false if there is
     * no room.
     */
    public boolean put(ItemStack piece, int quarter) {
        if (quarter >= 0 && quarter < SLOTS && pieces.get(quarter).isEmpty()) {
            pieces.set(quarter, piece);
            changed();
            return true;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (pieces.get(i).isEmpty()) {
                pieces.set(i, piece);
                changed();
                return true;
            }
        }
        return false;
    }

    /** Takes out the piece in the quarter looked at, or else the one nearest to it; or nothing. */
    public ItemStack take(int quarter) {
        int best = -1;
        if (quarter >= 0 && quarter < SLOTS && !pieces.get(quarter).isEmpty()) {
            best = quarter;
        } else {
            for (int i = 0; i < SLOTS; i++) {
                if (!pieces.get(i).isEmpty() && (best < 0 || Math.abs(i - quarter) < Math.abs(best - quarter))) {
                    best = i;
                }
            }
        }
        if (best < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack piece = pieces.get(best);
        pieces.set(best, ItemStack.EMPTY);
        changed();
        return piece;
    }

    /** What lies in a quarter of the fire (empty if nothing). */
    public ItemStack at(int quarter) {
        return quarter >= 0 && quarter < SLOTS ? pieces.get(quarter) : ItemStack.EMPTY;
    }

    /** Something in it changed (a crucible filled): told to clients. */
    public void touch() {
        changed();
    }

    /** The quarter of the fire a point of the block (in the world) lies in, as the pieces lie (see the renderer). */
    public int quarterAt(net.minecraft.world.phys.Vec3 hit) {
        double x = hit.x - worldPosition.getX();
        double z = hit.z - worldPosition.getZ();
        return (x < 0.5 ? 0 : 1) + (z < 0.5 ? 0 : 2);
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ForgeBlockEntity forge) {
        long now = level.getGameTime();
        if (forge.burn > 0) {
            forge.burn -= 1 + (int) (forge.air * 1.5F);
            if (forge.burn <= 0) {
                forge.ash++;                                   // the piece burnt is ash at the bottom
                if (forge.fuel > 0) {
                    forge.fuel--;
                    forge.burn += BURN_TICKS;
                }
                forge.changed();
            }
        }
        if (forge.burn > 0) {
            // without air the fire sinks to embers, the slower the deeper its bed (a deep bed of coal holds its heat); it
            // does not go out: the embers smoulder on, burning the coal down to ash
            forge.vigour = Math.max(0, forge.vigour - FADING / (1 + forge.fuel / 4.0F));
        }
        float target = forge.burn > 0 ? EMBERS + forge.vigour * LIVELY + forge.air * BLOWN : Heat.AIR;
        forge.temperature += (target - forge.temperature) * (target > forge.temperature ? 0.004F : 0.0015F);
        forge.air *= 0.988F;
        if (now % 10 == 0) {
            for (int i = 0; i < SLOTS; i++) {
                ItemStack piece = forge.pieces.get(i);
                if (piece.isEmpty()) {
                    continue;
                }
                float t = Heat.of(piece, now);
                t += (forge.temperature - t) * 0.02F;
                Heat.set(piece, t, now);
                Crucibles.heat(piece, t, 10);                  // a crucible: its metal melts, its iron cements
                // a rusty ingot held at working heat a while: the rust scales off, plain iron left (10-15 worse)
                if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(piece.getItem()).toString().equals("iaf:rusty_iron_ingot") && t >= 800) {
                    float baked = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + 10;
                    if (baked >= 200) {
                        ItemStack iron = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
                        Quality.set(iron, Math.max(0, Quality.of(piece) - 10 - level.getRandom().nextInt(6)));
                        Heat.set(iron, t, now);
                        forge.pieces.set(i, iron);
                        ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.02);
                        forge.changed();
                        continue;
                    }
                    piece.set(Smithing.WORK.get(), baked);
                }
                // old armour: its leather and cloth burn out, the shaped parts are left
                var left = Salvage.burn(piece, t, 10, now, level.getRandom());
                if (left != null) {
                    forge.pieces.set(i, left.get(0));
                    for (int k = 1; k < left.size(); k++) {
                        if (!forge.put(left.get(k))) {
                            net.minecraft.world.level.block.Block.popResource(level, pos.above(), left.get(k));
                        }
                    }
                    ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.02);
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 0.8F);
                    forge.changed();
                    continue;
                }
                Metals.Metal metal = Metals.of(piece);
                if (metal != null && t > metal.burns()) {
                    Quality.add(piece, -1);                         // burnt
                    ((ServerLevel) level).sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.0,
                            pos.getZ() + 0.5, 1, 0.2, 0.05, 0.2, 0);
                }
            }
            int glow = ForgeBlock.glowOf(forge.temperature, forge.burn > 0);
            if (state.getValue(ForgeBlock.GLOW) != glow) {
                level.setBlock(pos, state.setValue(ForgeBlock.GLOW, glow), 3);
            }
            forge.showBed();
            int shown = Math.round(forge.temperature / 25);
            if (shown != forge.synced) {
                forge.synced = shown;
                forge.changed();
            } else {
                forge.setChanged();
            }
        }
    }

    /** Client time (ms) each place was last filled, so a thing laid there drops and settles (0: long ago). */
    public final long[] laidAt = new long[SLOTS];
    private boolean loadedOnce;

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        boolean[] wasEmpty = new boolean[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            wasEmpty[i] = pieces.get(i).isEmpty();
        }
        pieces.clear();
        net.minecraft.world.ContainerHelper.loadAllItems(input, pieces);
        for (int i = 0; i < SLOTS; i++) {
            if (loadedOnce && wasEmpty[i] && !pieces.get(i).isEmpty()) {
                laidAt[i] = System.currentTimeMillis();
            }
        }
        loadedOnce = true;
        fuel = input.getIntOr("Fuel", 0);
        ash = input.getIntOr("Ash", 0);
        burn = input.getIntOr("Burn", 0);
        temperature = input.getFloatOr("Temperature", Heat.AIR);
        air = input.getFloatOr("Air", 0);
        vigour = input.getFloatOr("Vigour", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        net.minecraft.world.ContainerHelper.saveAllItems(output, pieces, true);
        output.putInt("Fuel", fuel);
        output.putInt("Ash", ash);
        output.putInt("Burn", burn);
        output.putFloat("Temperature", temperature);
        output.putFloat("Air", air);
        output.putFloat("Vigour", vigour);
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
            Containers.dropContents(level, pos, pieces);
            if (fuel > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.CHARCOAL, fuel));
            }
            if (ash > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("iaf", "ash")), ash));
            }
        }
    }
}
