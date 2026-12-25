package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

public final class InVariantFilter extends PlacementFilter {
    public static final MapCodec<InVariantFilter> CODEC = ExtraCodecs.compactListCodec(Codec.STRING).fieldOf("variant")
            .xmap(InVariantFilter::new, filter -> filter.variants);
    public static final PlacementModifierType<InVariantFilter> TYPE = () -> CODEC;

    private final List<String> variants;

    private InVariantFilter(List<String> variants) {
        this.variants = variants;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData.VariantSpec active = runtime.map().variantAt(pos.getX(), pos.getZ(), runtime.seed());
        return active != null && variants.contains(active.name());
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
