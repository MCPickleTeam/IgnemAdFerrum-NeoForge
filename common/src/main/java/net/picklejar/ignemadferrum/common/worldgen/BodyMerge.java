package net.picklejar.ignemadferrum.common.worldgen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * The single merge rule for biome bodies: maps merge by key, any other value replaces, {@code null} removes.
 * Lists are values, so a list replaces the whole list below it.
 */
public final class BodyMerge {
    private BodyMerge() {
    }

    public static JsonObject merge(JsonObject base, JsonObject over) {
        JsonObject result = base.deepCopy();
        for (Map.Entry<String, JsonElement> entry : over.entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            JsonElement existing = result.get(key);
            if (value.isJsonNull()) {
                result.remove(key);
            } else if (value.isJsonObject() && existing != null && existing.isJsonObject()) {
                result.add(key, merge(existing.getAsJsonObject(), value.getAsJsonObject()));
            } else {
                result.add(key, withoutNulls(value));
            }
        }
        return result;
    }

    private static JsonElement withoutNulls(JsonElement value) {
        if (!value.isJsonObject()) {
            return value.deepCopy();
        }
        return merge(new JsonObject(), value.getAsJsonObject());
    }
}
