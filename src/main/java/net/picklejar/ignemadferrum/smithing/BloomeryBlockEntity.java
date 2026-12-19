package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

public class BloomeryBlockEntity extends BlockEntity {
    public static final int MAX_ORE = 8;
    public static final int MAX_CHARCOAL = 16;
    private static final int BASE_TICKS = 1200;
    private static final int OPEN_BLOWS = 3;
    private static final Map<String, Yield> YIELDS = new HashMap<>();

    public record Yield(String input, String bloom, float share, int time, String slag, String knowledge) {
    }

    public static List<Yield> yields() {
        return List.copyOf(YIELDS.values());
    }

    public int ticks() {
        int ticks = BASE_TICKS;
        for (ItemStack stack : ore) {
            Yield yield = stack.isEmpty() ? null : YIELDS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            ticks += yield == null ? 0 : yield.time();
        }
        return ticks;
    }

    public List<ItemStack> made() {
        return made;
    }

    private final NonNullList<ItemStack> ore = NonNullList.withSize(MAX_ORE, ItemStack.EMPTY);
    private int charcoal;
    private int left;
    private int total;
    private long doneAt;
    private final List<ItemStack> made = new java.util.ArrayList<>();
    private final List<ItemStack> slag = new java.util.ArrayList<>();
    private final List<String> learns = new java.util.ArrayList<>();

    public BloomeryBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.BLOOMERY_ENTITY.get(), pos, state);
    }

    public static boolean smelts(ItemStack stack) {
        return YIELDS.containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private int ores() {
        int n = 0;
        for (ItemStack stack : ore) {
            n += stack.isEmpty() ? 0 : 1;
        }
        return n;
    }

    private int stage() {
        return getBlockState().getValue(BloomeryBlock.STAGE);
    }

    public NonNullList<ItemStack> ore() {
        return ore;
    }

    public int charcoal() {
        return charcoal;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void setStage(int stage) {
        level.setBlock(worldPosition, getBlockState().setValue(BloomeryBlock.STAGE, stage), 3);
    }

    boolean addOre(ItemStack stack) {
        if (stage() != 0) {
            return false;
        }
        for (int i = 0; i < MAX_ORE; i++) {
            if (ore.get(i).isEmpty()) {
                ore.set(i, stack.split(1));
                changed();
                return true;
            }
        }
        return false;
    }

    boolean addCharcoal() {
        if (stage() != 0 || charcoal >= MAX_CHARCOAL) {
            return false;
        }
        charcoal++;
        changed();
        return true;
    }

    boolean ready() {
        int ores = ores();
        return stage() == 0 && ores > 0 && charcoal >= ores;
    }

    public float progress() {
        return stage() == 2 ? 1 : stage() == 1 && total > 0 ? 1 - left / (float) total : 0;
    }

    boolean light(Player player) {
        if (!ready()) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.6F);
            return false;
        }
        charcoal -= ores();
        total = left = ticks();
        setStage(1);
        changed();
        level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.8F, 0.8F);
        return true;
    }

    public void blow() {
        if (stage() == 1) {
            left = Math.max(0, left - 40);
            setChanged();
            if (level instanceof ServerLevel server) {
                Direction facing = getBlockState().getValue(BloomeryBlock.FACING);
                server.sendParticles(ParticleTypes.FLAME, worldPosition.getX() + 0.5 + facing.getStepX() * 0.55, worldPosition.getY() + 0.22,
                        worldPosition.getZ() + 0.5 + facing.getStepZ() * 0.55, 6, 0.08, 0.05, 0.08, 0.02);
                server.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.8,
                        worldPosition.getZ() + 0.5, 3, 0.1, 0.05, 0.1, 0.02);
                server.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.2F);
            }
        }
    }

    private void finish() {
        long now = level.getGameTime();
        made.clear();
        slag.clear();
        Map<String, Float> shares = new java.util.LinkedHashMap<>();
        Map<String, String> slags = new HashMap<>();
        for (int i = 0; i < MAX_ORE; i++) {
            ItemStack stack = ore.get(i);
            Yield yield = stack.isEmpty() ? null : YIELDS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            ore.set(i, ItemStack.EMPTY);
            if (yield == null) {
                continue;
            }
            shares.merge(yield.bloom(), yield.share(), Float::sum);
            slags.put(yield.bloom(), yield.slag());
            if (yield.knowledge() != null && !learns.contains(yield.knowledge())) {
                learns.add(yield.knowledge());
            }
        }
        for (var share : shares.entrySet()) {
            float sum = share.getValue();
            int blooms = (int) sum + (level.getRandom().nextFloat() < sum - (int) sum ? 1 : 0);
            for (int b = 0; b < blooms; b++) {
                ItemStack bloom = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(share.getKey())));
                Heat.set(bloom, 1100 + level.getRandom().nextFloat() * 100, now);
                made.add(bloom);
            }
            slag.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(slags.get(share.getKey()))), Math.max(1, blooms)));
        }
        level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.7F);
        setStage(2);
        changed();
    }

    ItemStack takeBloom(Player player) {
        if (stage() != 2) {
            return ItemStack.EMPTY;
        }
        long now = level.getGameTime();
        ItemStack bloom = made.isEmpty() ? ItemStack.EMPTY : made.remove(0);
        if (!bloom.isEmpty()) {
            Heat.set(bloom, Heat.of(bloom, now) - (now - doneAt) * 0.05F, now);
        }
        if (made.isEmpty()) {
            for (ItemStack piece : slag) {
                Heat.set(piece, 700, now);
                Block.popResource(level, worldPosition.relative(getBlockState().getValue(BloomeryBlock.FACING)), piece);
            }
            slag.clear();
            if (player instanceof ServerPlayer server) {
                net.picklejar.ignemadferrum.knowledge.Knowledge.grant(server, learns, "iaf:bloomery");
                Skills.gain(server, Skill.SMITHING, 12.0);
            }
            learns.clear();
            setStage(0);
        }
        changed();
        return bloom;
    }

    ItemStack takeBack() {
        if (stage() != 0) {
            return ItemStack.EMPTY;
        }
        for (int i = MAX_ORE - 1; i >= 0; i--) {
            if (!ore.get(i).isEmpty()) {
                ItemStack back = ore.get(i);
                ore.set(i, ItemStack.EMPTY);
                changed();
                return back;
            }
        }
        if (charcoal > 0) {
            charcoal--;
            changed();
            return new ItemStack(Items.CHARCOAL);
        }
        return ItemStack.EMPTY;
    }

    void spill() {
        Containers.dropContents(level, worldPosition, ore);
        ore.clear();
        if (charcoal > 0) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), new ItemStack(Items.CHARCOAL, charcoal));
            charcoal = 0;
        }
        made.forEach(piece -> Block.popResource(level, worldPosition, piece));
        slag.forEach(piece -> Block.popResource(level, worldPosition, piece));
        made.clear();
        slag.clear();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BloomeryBlockEntity bloomery) {
        if (state.getValue(BloomeryBlock.STAGE) != 1) {
            return;
        }
        bloomery.left--;
        if (level.getGameTime() % 20 == 0) {
            bloomery.changed();
        }
        if (bloomery.left <= 0) {
            bloomery.doneAt = level.getGameTime();
            bloomery.finish();
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.6F);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ore.clear();
        ContainerHelper.loadAllItems(input, ore);
        charcoal = input.getIntOr("Charcoal", 0);
        left = input.getIntOr("Left", 0);
        total = input.getIntOr("Total", 0);
        doneAt = input.getLongOr("DoneAt", 0L);
        made.clear();
        made.addAll(input.read("Made", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of()).stream().filter(s -> !s.isEmpty()).toList());
        slag.clear();
        slag.addAll(input.read("Slag", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of()).stream().filter(s -> !s.isEmpty()).toList());
        learns.clear();
        learns.addAll(input.read("Learns", com.mojang.serialization.Codec.STRING.listOf()).orElse(List.of()));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, ore, true);
        output.putInt("Charcoal", charcoal);
        output.putInt("Left", left);
        output.putInt("Total", total);
        output.putLong("DoneAt", doneAt);
        output.store("Made", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(made));
        output.store("Slag", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(slag));
        output.store("Learns", com.mojang.serialization.Codec.STRING.listOf(), List.copyOf(learns));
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
            spill();
        }
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Yield>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_bloomery");

        @Override
        protected Map<String, Yield> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Yield> found = new HashMap<>();
            for (var file : resources.listResources("smithing/bloomery", path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    Yield yield = new Yield(json.get("input").getAsString(), json.get("bloom").getAsString(),
                            json.has("share") ? json.get("share").getAsFloat() : 0.34F, json.has("time") ? json.get("time").getAsInt() : 900,
                            json.has("slag") ? json.get("slag").getAsString() : "iaf:slag",
                            json.has("knowledge") ? json.get("knowledge").getAsString() : null);
                    found.put(yield.input(), yield);
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad bloomery yield " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, Yield> loaded, ResourceManager resources, ProfilerFiller profiler) {
            YIELDS.clear();
            YIELDS.putAll(loaded);
        }
    }
}
