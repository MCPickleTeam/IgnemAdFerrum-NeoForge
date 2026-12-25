package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.LazyLoadedImage;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.ExtraCodecs;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public record CutTexture(Identifier texture, Map<Identifier, Cut> sprites) implements SpriteSource {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final MapCodec<CutTexture> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("texture").forGetter(CutTexture::texture),
            Codec.unboundedMap(Identifier.CODEC, Cut.CODEC).fieldOf("sprites").forGetter(CutTexture::sprites)
    ).apply(instance, CutTexture::new));

    @Override
    public void run(ResourceManager resources, Output output) {
        Identifier file = TEXTURE_ID_CONVERTER.idToFile(texture);
        resources.getResource(file).ifPresentOrElse(resource -> {
            LazyLoadedImage image = new LazyLoadedImage(file, resource, sprites.size());
            sprites.forEach((name, cut) -> output.add(name, new DiscardableLoader() {
                @Override
                public SpriteContents get(SpriteResourceLoader loader) {
                    try {
                        return cut.of(name, image.get());
                    } catch (IOException exception) {
                        LOGGER.error("Unable to cut {} from {}", name, file, exception);
                        return null;
                    } finally {
                        image.release();
                    }
                }

                @Override
                public void discard() {
                    image.release();
                }
            }));
        }, () -> LOGGER.warn("Unable to find texture {}", file));
    }

    @Override
    public MapCodec<CutTexture> codec() {
        return MAP_CODEC;
    }

    public record Cut(List<String> shape, int tint, int layers) {
        private static final char EMPTY = '.';
        private static final char KEPT = '#';
        private static final int PLAIN = -1;
        private static final int UNIT = 16;
        private static final int ACROSS = 7;
        private static final int DOWN = 3;
        private static final Codec<List<String>> SHAPE = Codec.STRING.listOf(1, 64).validate(rows ->
                rows.stream().allMatch(row -> row.length() == rows.size() && rows.size() % UNIT == 0 && row.chars().allMatch(mark -> mark == EMPTY || mark == KEPT))
                        ? DataResult.success(rows) : DataResult.error(() -> "Cut shape must be a square of # and dots, 16 or its multiple across"));
        public static final Codec<Cut> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                SHAPE.optionalFieldOf("shape", List.of()).forGetter(Cut::shape),
                ExtraCodecs.STRING_RGB_COLOR.optionalFieldOf("tint", PLAIN).forGetter(Cut::tint),
                Codec.intRange(1, 4).optionalFieldOf("layers", 1).forGetter(Cut::layers)
        ).apply(instance, Cut::new));

        private SpriteContents of(Identifier name, NativeImage from) {
            int whole = Math.min(from.getWidth(), from.getHeight());
            int size = shape.isEmpty() ? whole : whole * shape.size() / UNIT;
            NativeImage image = new NativeImage(size, size, true);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    image.setPixel(x, y, keeps(x, y, size) ? ARGB.multiply(pixel(from, x, y, whole), tint) : 0);
                }
            }
            return new SpriteContents(name, new FrameSize(size, size), image);
        }

        private int pixel(NativeImage from, int x, int y, int whole) {
            int found = 0;
            for (int i = 0; i < layers && ARGB.alpha(found) == 0; i++) {
                found = from.getPixel((x + i * ACROSS * whole / UNIT) % whole, (y + i * DOWN * whole / UNIT) % whole);
            }
            return found;
        }

        private boolean keeps(int x, int y, int size) {
            return shape.isEmpty() || shape.get(y * shape.size() / size).charAt(x * shape.size() / size) == KEPT;
        }
    }
}
