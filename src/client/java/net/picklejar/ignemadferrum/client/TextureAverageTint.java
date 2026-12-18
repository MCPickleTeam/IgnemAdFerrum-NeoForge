package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class TextureAverageTint implements ItemTintSource {
    public static final MapCodec<TextureAverageTint> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Identifier.CODEC.fieldOf("texture").forGetter(TextureAverageTint::texture)).apply(i, TextureAverageTint::new));

    private final Identifier texture;
    private int color = -1;
    private boolean done;

    public TextureAverageTint(Identifier texture) {
        this.texture = texture;
    }

    public Identifier texture() {
        return texture;
    }

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        if (!done) {
            done = true;
            color = average();
        }
        return color;
    }

    private int average() {
        Identifier file = texture.withPath(path -> "textures/" + path + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(file); NativeImage image = NativeImage.read(in)) {
            int size = Math.min(image.getWidth(), image.getHeight());
            long r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int pixel = image.getPixel(x, y);
                    if (ARGB.alpha(pixel) > 0) {
                        r += ARGB.red(pixel);
                        g += ARGB.green(pixel);
                        b += ARGB.blue(pixel);
                        n++;
                    }
                }
            }
            if (n == 0) {
                return -1;
            }
            float lift = 1.15F;
            return ARGB.color(255, Math.min(255, (int) (r / n * lift)), Math.min(255, (int) (g / n * lift)), Math.min(255, (int) (b / n * lift)));
        } catch (Exception e) {
            return -1;
        }
    }

    @Override
    public MapCodec<TextureAverageTint> type() {
        return MAP_CODEC;
    }
}
