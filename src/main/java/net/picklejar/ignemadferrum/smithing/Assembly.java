package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Assembly(Map<String, Part> parts) {
    public record Part(String item, int quality) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("item").forGetter(Part::item),
                Codec.INT.optionalFieldOf("quality", -1).forGetter(Part::quality),
                Codec.BOOL.optionalFieldOf("rusty", false).forGetter(part -> false))
                .apply(instance, (item, quality, rusty) -> new Part(rusty ? rusted.apply(item) : item, quality)));
        static final StreamCodec<ByteBuf, Part> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Part::item,
                ByteBufCodecs.VAR_INT, Part::quality, Part::new);
    }

    static UnaryOperator<String> rusted = UnaryOperator.identity();

    public static final Assembly EMPTY = new Assembly(Map.of());
    public static final Codec<Assembly> CODEC = Codec.unboundedMap(Codec.STRING, Part.CODEC).xmap(Assembly::new, Assembly::parts);
    public static final StreamCodec<ByteBuf, Assembly> STREAM_CODEC =
            ByteBufCodecs.<ByteBuf, String, Part, Map<String, Part>>map(HashMap::new, ByteBufCodecs.STRING_UTF8, Part.STREAM_CODEC)
                    .map(Assembly::new, Assembly::parts);

    public Assembly {
        parts = Map.copyOf(parts);
    }

    public Part get(String slot) {
        return parts.get(slot);
    }

    public Assembly with(String slot, Part part) {
        Map<String, Part> changed = new HashMap<>(parts);
        if (part == null) {
            changed.remove(slot);
        } else {
            changed.put(slot, part);
        }
        return new Assembly(changed);
    }

    static Assembly fromLegacy(Map<String, String> keys, String secondHalf, Map<String, Integer> qualities, Set<String> rusty,
            int toolQuality, UnaryOperator<String> items) {
        Map<String, String> found = new HashMap<>(keys);
        if (secondHalf != null) {
            found.putIfAbsent("head", secondHalf);
        }
        found.replace("handle", "stick", "handle");
        if (found.remove("wrap", "twine")) {
            found.putIfAbsent("binding", "lashing");
        }
        Map<String, Part> parts = new HashMap<>();
        found.forEach((slot, key) -> {
            int quality = qualities != null ? qualities.getOrDefault(slot, -1) : slot.equals("head") ? toolQuality : -1;
            parts.put(slot, new Part(rusty.contains(slot) ? rusted.apply(items.apply(key)) : items.apply(key), quality));
        });
        return new Assembly(parts);
    }
}
