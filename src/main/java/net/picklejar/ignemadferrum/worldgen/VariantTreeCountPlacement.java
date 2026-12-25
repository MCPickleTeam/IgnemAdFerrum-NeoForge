package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.picklejar.ignemadferrum.common.worldgen.Groves;

public final class VariantTreeCountPlacement extends PlacementModifier {
    public static final MapCodec<VariantTreeCountPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.0, 256.0).fieldOf("density").forGetter(placement -> placement.density),
            Codec.STRING.optionalFieldOf("variant").forGetter(placement -> placement.variant)
    ).apply(instance, VariantTreeCountPlacement::new));
    public static final PlacementModifierType<VariantTreeCountPlacement> TYPE = () -> CODEC;

    private static final int PART = 8;
    private static final double DENSEST = 32.0;

    private final double density;
    private final Optional<String> variant;

    private VariantTreeCountPlacement(double density, Optional<String> variant) {
        this.density = density;
        this.variant = variant;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        List<BlockPos> found = new ArrayList<>();
        for (int part = 0; part < 4; part++) {
            scatter(found, random, pos.offset(part % 2 * PART, 0, part / 2 * PART));
        }
        return found.stream();
    }

    private void scatter(List<BlockPos> found, RandomSource random, BlockPos corner) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData.VariantSpec active = runtime.map().variantAt(corner.getX() + PART / 2, corner.getZ() + PART / 2, runtime.seed());
        double whole = Math.min(DENSEST, active == null ? density : density * active.treeFactor());
        double old = active == null ? 0.0 : active.oldTreeChance();
        double part = variant.isEmpty() ? 1.0 - old : active != null && active.name().equals(variant.get()) ? old : 0.0;
        double share = Groves.share(whole);
        double tries = whole * part / share / 4.0;
        for (int left = (int) tries + (random.nextDouble() < tries - (int) tries ? 1 : 0); left > 0; left--) {
            BlockPos pos = corner.offset(random.nextInt(PART), 0, random.nextInt(PART));
            if (Groves.grows(runtime.seed(), pos.getX(), pos.getZ(), share, random.nextDouble())) {
                found.add(pos);
            }
        }
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
