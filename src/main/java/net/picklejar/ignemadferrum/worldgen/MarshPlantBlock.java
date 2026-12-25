package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.MapCodec;
import dev.theroer.datacraft.neoforge.block.WaterBasedPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class MarshPlantBlock extends WaterBasedPlantBlock {
    private static final MapCodec<MarshPlantBlock> CODEC = simpleCodec(MarshPlantBlock::new);
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("iaf", "marsh_plant_ground"));

    public MarshPlantBlock(Properties properties) {
        super(properties.noCollision());
    }

    @Override
    public MapCodec<MarshPlantBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos)
                || !state.getValue(WATERLOGGED) && level.getBlockState(pos.below()).is(GROUND);
    }
}
