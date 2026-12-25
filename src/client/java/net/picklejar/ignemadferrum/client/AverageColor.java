package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

public final class AverageColor {
    private static final Map<SpriteContents, Integer> SPRITES = new WeakHashMap<>();

    private AverageColor() {
    }

    public static int of(BlockState state) {
        SpriteContents sprite = Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite().contents();
        return SPRITES.computeIfAbsent(sprite, contents -> of(contents.getOriginalImage(), 1.0F));
    }

    public static int of(NativeImage image, float lift) {
        int size = Math.min(image.getWidth(), image.getHeight());
        long r = 0;
        long g = 0;
        long b = 0;
        long n = 0;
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
        return n == 0 ? -1 : ARGB.color(255, lifted(r, n, lift), lifted(g, n, lift), lifted(b, n, lift));
    }

    private static int lifted(long sum, long count, float lift) {
        return Math.min(255, (int) (sum / count * lift));
    }
}
