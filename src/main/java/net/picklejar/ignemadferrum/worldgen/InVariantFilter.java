package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/** Places a feature only where the named biome variant is active (a variant's own boulders, flowers and so on). */
public final class InVariantFilter extends PlacementFilter {
    public static final MapCodec<InVariantFilter> CODEC = Codec.STRING.fieldOf("variant")
            .xmap(InVariantFilter::new, filter -> filter.variant);
    public static final PlacementModifierType<InVariantFilter> TYPE = () -> CODEC;

    private final String variant;

    private InVariantFilter(String variant) {
        this.variant = variant;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData.VariantSpec active = runtime.map().variantAt(pos.getX(), pos.getZ(), runtime.seed());
        return active != null && active.name().equals(variant);
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
