package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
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

/**
 * A bloomery: a clay furnace where stony ore and charcoal burn together for a long while and the iron in the ore
 * gathers into blooms, the stone running off as slag. Ore and charcoal go in by hand (at least as much charcoal as
 * ore), flint and steel sets it going (not always at the first strike); bellows set against it speed it up. When it
 * is done its mouth glows white, and a few hammer blows break it open: out fall the blooms, hot, and the slag.
 * What each ore yields is data ({@code data/<namespace>/smithing/bloomery/<id>.json}):
 * <pre>
 * { "input": "minecraft:raw_iron", "bloom": "iaf:iron_bloom", "blooms": 2, "extra": 0.3, "slag": "iaf:slag" }
 * </pre>
 */
public class BloomeryBlockEntity extends BlockEntity {
    public static final int MAX_ORE = 8;
    public static final int MAX_CHARCOAL = 16;
    // how long it works: a base, and more for each ore (ticks)
    private static final int BASE_TICKS = 600;
    private static final int PER_ORE_TICKS = 200;
    private static final int OPEN_BLOWS = 3;
    private static final Map<String, Yield> YIELDS = new HashMap<>();

    public record Yield(String input, String bloom, int blooms, float extra, String slag) {
    }

    public static List<Yield> yields() {
        return List.copyOf(YIELDS.values());
    }

    public static int ticks(int ores) {
        return BASE_TICKS + PER_ORE_TICKS * ores;
    }

    private final NonNullList<ItemStack> ore = NonNullList.withSize(MAX_ORE, ItemStack.EMPTY);
    private int charcoal;
    private int left;
    private int total;
    private int blows;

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

    // what is loaded, for the client to show it piled on the top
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

    // flint and steel: it catches (or not), if there is ore and charcoal enough for it
    void light(Player player) {
        int ores = ores();
        if (stage() != 0 || ores == 0 || charcoal < ores) {
            Smithing.tell(player, ores == 0 ? "smithing.iaf.bloomery_no_ore" : "smithing.iaf.bloomery_no_charcoal");
            return;
        }
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        if (level.getRandom().nextFloat() < 0.45F + 0.45F * skill) {
            charcoal -= ores;
            changed();
            total = left = ticks(ores);
            setStage(1);
            level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.8F, 0.8F);
        } else {
            Smithing.tell(player, "smithing.iaf.light_failed");
        }
        setChanged();
    }

    // the bellows at it: it works faster
    public void blow() {
        if (stage() == 1) {
            left = Math.max(0, left - 40);
            setChanged();
        }
    }

    // a hammer blow at it: once done, it is broken open after a few
    void strike(ServerPlayer player) {
        ServerLevel server = (ServerLevel) level;
        server.playSound(null, worldPosition, SoundEvents.DECORATED_POT_HIT, SoundSource.BLOCKS, 1.0F, 0.7F);
        if (stage() != 2) {
            return;
        }
        blows++;
        server.destroyBlockProgress(player.getId(), worldPosition, Math.min(9, blows * 3));
        if (blows < OPEN_BLOWS) {
            setChanged();
            return;
        }
        // broken open: the blooms fall out glowing, and the slag
        server.destroyBlockProgress(player.getId(), worldPosition, -1);
        server.playSound(null, worldPosition, SoundEvents.DECORATED_POT_SHATTER, SoundSource.BLOCKS, 1.0F, 0.8F);
        server.sendParticles(ParticleTypes.LAVA, worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0);
        long now = level.getGameTime();
        for (int i = 0; i < MAX_ORE; i++) {
            ItemStack stack = ore.get(i);
            Yield yield = stack.isEmpty() ? null : YIELDS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            if (yield == null) {
                continue;
            }
            int blooms = yield.blooms() + (level.getRandom().nextFloat() < yield.extra() ? 1 : 0);
            for (int b = 0; b < blooms; b++) {
                ItemStack bloom = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(yield.bloom())));
                Heat.set(bloom, 1100 + level.getRandom().nextFloat() * 100, now);
                Block.popResource(level, worldPosition.above(), bloom);
            }
            ItemStack slag = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(yield.slag())));
            Heat.set(slag, 900, now);
            Block.popResource(level, worldPosition.above(), slag);
            ore.set(i, ItemStack.EMPTY);
        }
        blows = 0;
        Skills.gain(player, Skill.SMITHING, 12.0);
        setStage(0);
        changed();
    }

    // what it holds and how far along it is
    Component describe() {
        return switch (stage()) {
            case 1 -> Component.translatable("smithing.iaf.bloomery_working", Math.round(100 - 100.0F * left / Math.max(1, total)));
            case 2 -> Component.translatable("smithing.iaf.bloomery_done");
            default -> Component.translatable("smithing.iaf.bloomery_state", ores(), charcoal);
        };
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BloomeryBlockEntity bloomery) {
        if (state.getValue(BloomeryBlock.STAGE) != 1) {
            return;
        }
        bloomery.left--;
        if (level.getGameTime() % 20 == 0) {
            ((ServerLevel) level).sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 1, 0.1, 0, 0.1, 0.01);
            bloomery.setChanged();
        }
        if (bloomery.left <= 0) {
            bloomery.setStage(2);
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
        blows = input.getIntOr("Blows", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, ore, true);
        output.putInt("Charcoal", charcoal);
        output.putInt("Left", left);
        output.putInt("Total", total);
        output.putInt("Blows", blows);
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
            Containers.dropContents(level, pos, ore);
            if (charcoal > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.CHARCOAL, charcoal));
            }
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
                            json.has("blooms") ? json.get("blooms").getAsInt() : 1, json.has("extra") ? json.get("extra").getAsFloat() : 0,
                            json.has("slag") ? json.get("slag").getAsString() : "iaf:slag");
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
