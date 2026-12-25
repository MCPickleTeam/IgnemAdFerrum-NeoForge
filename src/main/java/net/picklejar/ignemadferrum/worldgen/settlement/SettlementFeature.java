package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class SettlementFeature extends Feature<NoneFeatureConfiguration> {
    public SettlementFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (!level.getLevel().structureManager().shouldGenerateStructures()) {
            return false;
        }
        ChunkPos chunk = ChunkPos.containing(context.origin());
        Settlements.of(level.getLevel()).build(level, new BoundingBox(chunk.getMinBlockX(), level.getMinY(),
                chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ()));
        return true;
    }
}
