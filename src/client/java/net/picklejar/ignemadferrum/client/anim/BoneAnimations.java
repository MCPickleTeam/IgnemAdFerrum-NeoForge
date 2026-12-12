package net.picklejar.ignemadferrum.client.anim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keyframed body animations in the Bedrock/GeckoLib json format (the combat animations of Kingdom Come Combat, MIT):
 * every file in {@code assets/iaf/player_animations/} may hold several named animations, each moving bones
 * ({@code head}, {@code body}, {@code rightArm}, ...) by rotation (degrees) and position (pixels) keyframes, eased
 * Catmull-Rom between keys. Loaded on first use and again after a resource reload.
 */
public final class BoneAnimations {
    private static final Logger LOGGER = LoggerFactory.getLogger("iaf/animations");
    private static Map<String, Animation> animations;

    // a pose of one bone at a moment: rotation in degrees, position in pixels (either may be missing)
    public record BonePose(float[] rotation, float[] position) {}

    public static final class Animation {
        public final float length;
        public final boolean loop;
        final Map<String, Channel[]> bones = new HashMap<>();

        Animation(float length, boolean loop) {
            this.length = length;
            this.loop = loop;
        }

        // the bone's pose at seconds into the animation, or null if the animation does not move it
        public BonePose sample(String bone, float seconds) {
            Channel[] channels = bones.get(bone);
            if (channels == null) {
                return null;
            }
            float time = loop && length > 0 ? seconds % length : Math.min(seconds, length);
            return new BonePose(channels[0] == null ? null : channels[0].sample(time),
                    channels[1] == null ? null : channels[1].sample(time));
        }
    }

    // one animated value of a bone: keys sorted by time, each with the value it arrives at and leaves with
    static final class Channel {
        final float[] times;
        final float[][] pre;
        final float[][] post;

        Channel(float[] times, float[][] pre, float[][] post) {
            this.times = times;
            this.pre = pre;
            this.post = post;
        }

        float[] sample(float time) {
            int count = times.length;
            if (count == 1 || time <= times[0]) {
                return post[0].clone();
            }
            if (time >= times[count - 1]) {
                return pre[count - 1].clone();
            }
            int i = 0;
            while (i < count - 2 && time >= times[i + 1]) {
                i++;
            }
            float span = times[i + 1] - times[i];
            float t = span <= 0 ? 1 : (time - times[i]) / span;
            float[] p0 = post[Math.max(0, i - 1)];
            float[] p1 = post[i];
            float[] p2 = pre[i + 1];
            float[] p3 = pre[Math.min(count - 1, i + 2)];
            float[] out = new float[3];
            for (int axis = 0; axis < 3; axis++) {
                out[axis] = catmullRom(p0[axis], p1[axis], p2[axis], p3[axis], t);
            }
            return out;
        }

        private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
            float t2 = t * t;
            float t3 = t2 * t;
            return 0.5F * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2
                    + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
        }
    }

    private BoneAnimations() {
    }

    public static void clear() {
        animations = null;
    }

    public static Animation get(String name) {
        if (animations == null) {
            animations = load();
        }
        return animations.get(name);
    }

    private static Map<String, Animation> load() {
        Map<String, Animation> loaded = new HashMap<>();
        // players' and humanoids' clips, and the creatures' own (mob_animations: the bog cancer...)
        Map<Identifier, Resource> files = new HashMap<>(Minecraft.getInstance().getResourceManager()
                .listResources("player_animations", id -> id.getPath().endsWith(".json")));
        files.putAll(Minecraft.getInstance().getResourceManager()
                .listResources("mob_animations", id -> id.getPath().endsWith(".json")));
        for (Map.Entry<Identifier, Resource> file : files.entrySet()) {
            if (!file.getKey().getNamespace().equals(IgnemAdFerrum.MODID)) {
                continue;
            }
            try (Reader reader = file.getValue().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("animations").entrySet()) {
                    loaded.put(entry.getKey(), read(entry.getValue().getAsJsonObject()));
                }
            } catch (Exception exception) {
                LOGGER.warn("Could not read animations {}: {}", file.getKey(), exception.toString());
            }
        }
        LOGGER.info("Loaded {} body animations", loaded.size());
        return loaded;
    }

    private static Animation read(JsonObject json) {
        boolean loop = json.has("loop") && json.get("loop").isJsonPrimitive()
                && (json.get("loop").getAsJsonPrimitive().isBoolean() ? json.get("loop").getAsBoolean()
                        : "loop".equals(json.get("loop").getAsString()));
        Animation animation = new Animation(json.has("animation_length") ? json.get("animation_length").getAsFloat() : 0,
                loop);
        if (json.has("bones")) {
            for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                JsonObject channels = bone.getValue().getAsJsonObject();
                animation.bones.put(bone.getKey(), new Channel[]{channel(channels.get("rotation")),
                        channel(channels.get("position"))});
            }
        }
        return animation;
    }

    private static Channel channel(JsonElement json) {
        if (json == null) {
            return null;
        }
        if (json.isJsonArray() || json.isJsonObject() && json.getAsJsonObject().has("vector")) {
            // a still channel: one value, as a bare vector or {"vector": [...]}
            float[] value = vector(json);
            return new Channel(new float[]{0}, new float[][]{value}, new float[][]{value});
        }
        List<Map.Entry<String, JsonElement>> keys = new ArrayList<>(json.getAsJsonObject().entrySet());
        keys.sort((a, b) -> Float.compare(Float.parseFloat(a.getKey()), Float.parseFloat(b.getKey())));
        float[] times = new float[keys.size()];
        float[][] pre = new float[keys.size()][];
        float[][] post = new float[keys.size()][];
        for (int i = 0; i < keys.size(); i++) {
            times[i] = Float.parseFloat(keys.get(i).getKey());
            JsonElement key = keys.get(i).getValue();
            if (key.isJsonArray()) {
                pre[i] = post[i] = vector(key);
            } else {
                JsonObject object = key.getAsJsonObject();
                float[] after = object.has("post") ? vector(object.get("post"))
                        : object.has("vector") ? vector(object.get("vector")) : new float[3];
                post[i] = after;
                pre[i] = object.has("pre") ? vector(object.get("pre")) : after;
            }
        }
        return new Channel(times, pre, post);
    }

    private static float[] vector(JsonElement json) {
        JsonElement value = json.isJsonObject() ? json.getAsJsonObject().get("vector") : json;
        float[] out = new float[3];
        if (value != null && value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            for (int i = 0; i < 3 && i < array.size(); i++) {
                try {
                    out[i] = array.get(i).getAsFloat();
                } catch (RuntimeException molang) {
                    out[i] = 0;  // expressions are not used by these animations
                }
            }
        }
        return out;
    }
}
