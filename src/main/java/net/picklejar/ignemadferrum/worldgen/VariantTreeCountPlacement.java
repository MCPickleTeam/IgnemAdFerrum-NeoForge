package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Trees per chunk: the biome's density times the tree factor of the biome variant at the chunk centre; the
 * fraction becomes one more tree with that probability. A variant's old trees take their share of that count: with
 * {@code variant} set this counts only those old trees (and only in that variant), without it only the rest.
 */
public final class VariantTreeCountPlacement extends PlacementModifier {
    public static final MapCodec<VariantTreeCountPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.0, 256.0).fieldOf("density").forGetter(placement -> placement.density),
            Codec.STRING.optionalFieldOf("variant").forGetter(placement -> placement.variant)
    ).apply(instance, VariantTreeCountPlacement::new));
    public static final PlacementModifierType<VariantTreeCountPlacement> TYPE = () -> CODEC;

    private final double density;
    private final Optional<String> variant;

    private VariantTreeCountPlacement(double density, Optional<String> variant) {
        this.density = density;
        this.variant = variant;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData.VariantSpec active = runtime.map().variantAt(pos.getX() + 8, pos.getZ() + 8, runtime.seed());
        double count;
        if (variant.isPresent()) {
            count = active != null && active.name().equals(variant.get())
                    ? density * active.treeFactor() * active.oldTreeChance() : 0.0;
        } else {
            count = active == null ? density : density * active.treeFactor() * (1.0 - active.oldTreeChance());
        }
        int whole = (int) Math.floor(count);
        if (random.nextDouble() < count - whole) {
            whole++;
        }
        return Stream.generate(() -> pos).limit(whole);
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
