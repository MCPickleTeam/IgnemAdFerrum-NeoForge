package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.settings.Features;

public record Heat(float temperature, long at) {
    public static final Codec<Heat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("t").forGetter(Heat::temperature),
            Codec.LONG.fieldOf("at").forGetter(Heat::at)).apply(instance, Heat::new));
    public static final StreamCodec<ByteBuf, Heat> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Heat::temperature, ByteBufCodecs.VAR_LONG, Heat::at, Heat::new);

    public static final float AIR = 20.0F;
    private static final float TAU = 3600.0F;
    public static final float BURNS = 70.0F;

    public static float of(ItemStack stack, long now) {
        Heat heat = stack.get(Smithing.HEAT.get());
        if (heat == null) {
            return AIR;
        }
        if (!Features.on(Features.Feature.SMITHING_HEAT)) {
            return heat.temperature;
        }
        return AIR + (heat.temperature - AIR) * (float) Math.exp(-Math.max(0, now - heat.at) / TAU);
    }

    public static void set(ItemStack stack, float temperature, long now) {
        if (temperature < AIR + 15) {
            stack.remove(Smithing.HEAT.get());
        } else {
            stack.set(Smithing.HEAT.get(), new Heat(temperature, now));
        }
    }

    static void forget(ItemStack stack, long now) {
        if (stack.has(Smithing.HEAT.get()) && of(stack, now) < AIR + 15) {
            stack.remove(Smithing.HEAT.get());
        }
    }

    public static boolean burns(ItemStack stack, long now) {
        return stack.has(Smithing.HEAT.get()) && of(stack, now) >= BURNS;
    }

    public static final float[] STAGE_FROM = {0, 60, 150, 300, 480, 580, 730, 930, 1100, 1300, 1400, 1500};
    public static final int[] STAGE_COLOUR = {0xA0A0A0, 0xC9B79C, 0xD9A066, 0xE0803A, 0x8C1A10, 0xB0200E, 0xE8381A,
            0xFF7A1C, 0xFFC23A, 0xFFE89A, 0xFFF6DC, 0xFFFFFF};

    public static int stage(float temperature) {
        int stage = 0;
        for (int i = 0; i < STAGE_FROM.length; i++) {
            if (temperature >= STAGE_FROM[i]) {
                stage = i;
            }
        }
        return stage;
    }

    public static int glow(float temperature) {
        if (temperature < STAGE_FROM[4]) {
            return -1;
        }
        int stage = Math.min(stage(temperature), STAGE_FROM.length - 2);
        float t = Math.clamp((temperature - STAGE_FROM[stage]) / (STAGE_FROM[stage + 1] - STAGE_FROM[stage]), 0, 1);
        int a = STAGE_COLOUR[stage];
        int b = STAGE_COLOUR[stage + 1];
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
