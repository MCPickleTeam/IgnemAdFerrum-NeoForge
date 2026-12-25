package net.picklejar.ignemadferrum.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;

public final class MapDescriptorLoader {
    private MapDescriptorLoader() {
    }

    public static MapDescriptor load(ResourceManager manager, Identifier descriptorId) throws IOException {
        var resource = manager.getResource(descriptorId);
        if (resource.isEmpty()) {
            Identifier jsonId = Identifier.tryParse(descriptorId.getNamespace() + ":" + descriptorId.getPath() + ".json");
            resource = jsonId == null ? Optional.empty() : manager.getResource(jsonId);
        }
        if (resource.isEmpty()) {
            throw new IOException("Map descriptor not found: " + descriptorId);
        }

        try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject origin = root.getAsJsonObject("origin");
            JsonObject spawn = root.getAsJsonObject("spawn");
            String map = root.get("map").getAsString();
            Identifier mapId = Identifier.tryParse(map);
            if (mapId == null) {
                throw new IllegalArgumentException("Invalid map identifier: " + map);
            }
            return new MapDescriptor(mapId.toString(), root.get("blocks_per_pixel").getAsInt(),
                    origin.get("x").getAsInt(), origin.get("z").getAsInt(),
                    new MapDescriptor.SpawnPixel(spawn.get("pixel_x").getAsInt(), spawn.get("pixel_z").getAsInt()),
                    Optional.ofNullable(root.getAsJsonObject("rivers")).map(MapDescriptorLoader::rivers), 1);
        }
    }

    private static MapDescriptor.Rivers rivers(JsonObject json) {
        return new MapDescriptor.Rivers(Integer.parseInt(json.get("color").getAsString().substring(1), 16),
                json.get("level").getAsInt(),
                json.get("narrowest").getAsDouble(), json.get("widening").getAsDouble(),
                json.get("depth").getAsDouble(), json.get("deepening").getAsDouble(),
                json.get("valley").getAsDouble(), json.get("winding").getAsDouble(),
                json.getAsJsonArray("bed").asList().stream().map(JsonElement::getAsString).toList(),
                json.getAsJsonArray("bank").asList().stream().map(JsonElement::getAsString).toList(),
                json.getAsJsonArray("marsh").asList().stream().map(JsonElement::getAsString).toList(),
                json.getAsJsonArray("cliff").asList().stream().map(JsonElement::getAsString).toList());
    }
}
