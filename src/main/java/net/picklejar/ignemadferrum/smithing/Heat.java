package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * How hot a piece of metal is: its temperature (°C) at a moment (game time). It cools by itself towards the air,
 * reckoned when read, so nothing has to tick for it: T = air + (T0 - air) * e^(-(now - at) / τ).
 */
public record Heat(float temperature, long at) {
    public static final Codec<Heat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("t").forGetter(Heat::temperature),
            Codec.LONG.fieldOf("at").forGetter(Heat::at)).apply(instance, Heat::new));
    public static final StreamCodec<ByteBuf, Heat> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Heat::temperature, ByteBufCodecs.VAR_LONG, Heat::at, Heat::new);

    /** The air. */
    public static final float AIR = 20.0F;
    /** How fast a piece cools in the air (ticks for the heat above the air to fall to a third: about two minutes). */
    private static final float TAU = 2400.0F;
    /** Hot enough to burn a bare hand. */
    public static final float BURNS = 70.0F;

    /** A stack's temperature now. */
    public static float of(ItemStack stack, long now) {
        Heat heat = stack.get(Smithing.HEAT.get());
        if (heat == null) {
            return AIR;
        }
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SMITHING_HEAT)) {
            return heat.temperature;                           // cooling turned off: once heated it stays workable
        }
        return AIR + (heat.temperature - AIR) * (float) Math.exp(-Math.max(0, now - heat.at) / TAU);
    }

    /** Sets a stack's temperature now (gone once it is about as cool as the air). */
    public static void set(ItemStack stack, float temperature, long now) {
        if (temperature < AIR + 15) {
            stack.remove(Smithing.HEAT.get());
        } else {
            stack.set(Smithing.HEAT.get(), new Heat(temperature, now));
        }
    }

    /** Too hot to hold. */
    public static boolean burns(ItemStack stack, long now) {
        return stack.has(Smithing.HEAT.get()) && of(stack, now) >= BURNS;
    }

    /**
     * The stages of heat as a smith reads them by eye (the colours of glowing iron), with where each begins (°C) and
     * its colour: 0 cool, then warm, hot, very hot, faint red, dark red, bright red, orange, yellow, yellow-white,
     * white, dazzling white.
     */
    public static final float[] STAGE_FROM = {0, 60, 150, 300, 480, 580, 730, 930, 1100, 1300, 1400, 1500};
    public static final int[] STAGE_COLOUR = {0xA0A0A0, 0xC9B79C, 0xD9A066, 0xE0803A, 0x8C1A10, 0xB0200E, 0xE8381A,
            0xFF7A1C, 0xFFC23A, 0xFFE89A, 0xFFF6DC, 0xFFFFFF};

    /** The stage of a temperature (0 cool .. 11 dazzling white). */
    public static int stage(float temperature) {
        int stage = 0;
        for (int i = 0; i < STAGE_FROM.length; i++) {
            if (temperature >= STAGE_FROM[i]) {
                stage = i;
            }
        }
        return stage;
    }

    /**
     * The colour hot metal glows with, as an ARGB tint (blended smoothly between the stages from faint red up), or -1
     * below a red glow.
     */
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
