package net.picklejar.ignemadferrum.common.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TreeGrowthTest {
    @Test
    void everySpeciesGrowsAWholeTreeThatFitsTheWorld() throws Exception {
        JsonObject species = JsonParser.parseString(Files.readString(Path.of("worldgen-src/species.json"))).getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : species.entrySet()) {
            JsonObject spec = entry.getValue().getAsJsonObject();
            if (!spec.has("tree")) {
                continue;
            }
            for (int seed = 0; seed < 20; seed++) {
                TreeGrowth tree = grow(spec.getAsJsonObject("tree"), seed);
                assertTrue(tree.leaves().size() > 12, entry.getKey());
                assertEquals(tree.leaves(), TreeGrowth.distances(tree.wood().keySet(), tree.leaves().keySet()), entry.getKey());
                assertTrue(tree.leaves().values().stream().allMatch(far -> far <= TreeGrowth.LEAF_REACH), entry.getKey());
                for (TreeGrowth.Cell cell : tree.leaves().keySet()) {
                    assertTrue(Math.abs(cell.x()) <= 16 && Math.abs(cell.z()) <= 16, entry.getKey() + " " + cell);
                }
            }
        }
    }

    private static TreeGrowth grow(JsonObject tree, long seed) {
        JsonObject trunk = tree.getAsJsonObject("trunk");
        JsonObject crown = tree.getAsJsonObject("crown");
        JsonObject foliage = tree.getAsJsonObject("foliage");
        Random random = new Random(seed);
        TreeGrowth.Trunk stem = new TreeGrowth.Trunk(trunk.get("min_height").getAsInt(), trunk.get("max_height").getAsInt(),
                        trunk.get("thickness").getAsDouble(), trunk.get("bend").getAsDouble(), trunk.get("bare").getAsDouble(),
                trunk.get("youngest").getAsDouble());
        return TreeGrowth.grow(stem,
                new TreeGrowth.Crown(crown.get("spread").getAsDouble(),
                        crown.getAsJsonArray("outline").asList().stream().map(JsonElement::getAsDouble).toList(),
                        crown.get("limbs").getAsInt(), crown.get("pitch").getAsDouble(), crown.get("droop").getAsDouble(),
                        crown.get("wood").getAsBoolean()),
                new TreeGrowth.Foliage(foliage.get("width").getAsDouble(), foliage.get("height").getAsDouble(),
                        foliage.get("from").getAsDouble(), foliage.get("gaps").getAsDouble(),
                        foliage.has("curtain") ? foliage.get("curtain").getAsInt() : 0,
                        foliage.has("curtain_chance") ? foliage.get("curtain_chance").getAsDouble() : 0.0),
                stem.size(random::nextDouble), random::nextDouble);
    }
}
