package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Breaking a block of stony ore with a hammer, blow by blow (it cracks as it goes), into ore of the smaller sizes,
 * from the data packs ({@code data/<namespace>/smithing/crush/<id>.json}):
 * <pre>
 * { "block": "minecraft:raw_iron_block", "strikes": 5,
 *   "drops": [ { "item": "minecraft:raw_iron", "count": 3 }, { "item": "minecraft:raw_iron", "chance": 0.5 } ] }
 * </pre>
 */
public final class Crushing {
    private static final Map<String, Crush> CRUSHES = new HashMap<>();

    public static List<Crush> all() {
        return List.copyOf(CRUSHES.values());
    }

    // how far each block being broken has got (by place)
    private static final Map<BlockPos, Float> PROGRESS = ServerState.perServer(new HashMap<>());

    private Crushing() {
    }

    public record Drop(String item, int count, float chance) {
    }

    public record Crush(String block, float strikes, List<Drop> drops) {
    }

    // a hammer blow at a block: true if it is a block that breaks so (it took the blow)
    static boolean blow(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        Crush crush = CRUSHES.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if (crush == null) {
            return false;
        }
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        float progress = PROGRESS.getOrDefault(pos, 0.0F) + (0.85F + level.getRandom().nextFloat() * 0.3F) * (0.8F + 0.4F * skill);
        level.playSound(null, pos, state.getSoundType(level, pos, null).getHitSound(), SoundSource.BLOCKS, 1.0F, 0.6F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                10, 0.3, 0.1, 0.3, 0.1);
        Skills.gain(player, Skill.SMITHING, 1.0);
        if (progress < crush.strikes()) {
            PROGRESS.put(pos.immutable(), progress);
            level.destroyBlockProgress(player.getId(), pos, Math.min(9, (int) (progress / crush.strikes() * 10)));
            return true;
        }
        PROGRESS.remove(pos);
        level.destroyBlockProgress(player.getId(), pos, -1);
        level.destroyBlock(pos, false, player);
        for (Drop drop : crush.drops()) {
            for (int i = 0; i < drop.count(); i++) {
                if (level.getRandom().nextFloat() < drop.chance()) {
                    Block.popResource(level, pos, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(drop.item()))));
                }
            }
        }
        return true;
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Crush>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_crush");

        @Override
        protected Map<String, Crush> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Crush> found = new HashMap<>();
            for (var file : resources.listResources("smithing/crush", path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    List<Drop> drops = new ArrayList<>();
                    for (JsonElement e : json.getAsJsonArray("drops")) {
                        JsonObject d = e.getAsJsonObject();
                        drops.add(new Drop(d.get("item").getAsString(), d.has("count") ? d.get("count").getAsInt() : 1,
                                d.has("chance") ? d.get("chance").getAsFloat() : 1.0F));
                    }
                    Crush crush = new Crush(json.get("block").getAsString(), json.get("strikes").getAsFloat(), drops);
                    found.put(crush.block(), crush);
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad crushing " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, Crush> loaded, ResourceManager resources, ProfilerFiller profiler) {
            CRUSHES.clear();
            CRUSHES.putAll(loaded);
        }
    }
}
