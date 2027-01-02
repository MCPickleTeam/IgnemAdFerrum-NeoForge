package net.picklejar.epos.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.common.catalog.items.MetalCatalog;

public record Fitted(String item, int quality) {
    private static final Codec<Fitted> ONE = RecordCodecBuilder.create(part -> part.group(
            Codec.STRING.fieldOf("item").forGetter(Fitted::item),
            Codec.INT.optionalFieldOf("quality", Quality.DEFAULT).forGetter(Fitted::quality)).apply(part, Fitted::new));
    public static final Codec<Map<String, Fitted>> CODEC = Codec.unboundedMap(Codec.STRING, ONE);
    private static final StreamCodec<ByteBuf, Fitted> ONE_STREAM = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Fitted::item, ByteBufCodecs.VAR_INT, Fitted::quality, Fitted::new);
    public static final StreamCodec<ByteBuf, Map<String, Fitted>> STREAM_CODEC = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ONE_STREAM);

    static Fitted of(List<ItemStack> used) {
        int count = used.stream().mapToInt(ItemStack::getCount).sum();
        int quality = used.stream().mapToInt(part -> Quality.of(part) * part.getCount()).sum();
        return new Fitted(BuiltInRegistries.ITEM.getKey(used.getFirst().getItem()).toString(), Math.round(quality / (float) Math.max(1, count)));
    }

    public MetalCatalog metal() {
        return MetalCatalog.ofItem(item);
    }
}
