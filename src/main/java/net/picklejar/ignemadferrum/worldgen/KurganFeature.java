package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

public final class KurganFeature extends Feature<KurganConfiguration> {
    private static final TagKey<Block> GROUND =
            TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("substrate_overworld"));
    private static final int MAX_GROUND_SPREAD = 3;

    public KurganFeature(Codec<KurganConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<KurganConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        KurganConfiguration config = context.config();
        BlockPos origin = context.origin();
        int radius = config.minRadius() + random.nextInt(Math.max(1, config.maxRadius() - config.minRadius() + 1));
        double height = radius * (0.35 + random.nextDouble() * 0.1);

        int centreGround = ground(level, origin.getX(), origin.getY(), origin.getZ());
        if (flooded(level, origin.getX(), centreGround, origin.getZ())) {
            return false;
        }
        if (!level.getBlockState(new BlockPos(origin.getX(), centreGround, origin.getZ())).is(GROUND)) {
            return false;
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int g = ground(level, origin.getX() + (int) Math.round(Math.cos(a) * radius), centreGround,
                    origin.getZ() + (int) Math.round(Math.sin(a) * radius));
            if (Math.abs(g - centreGround) > MAX_GROUND_SPREAD || flooded(level, origin.getX() + (int) Math.round(Math.cos(a) * radius), g,
                    origin.getZ() + (int) Math.round(Math.sin(a) * radius))) {
                return false;
            }
        }

        if (level.getLevel().structureManager().shouldGenerateStructures()
                && Settlements.of(level.getLevel()).keeps(origin.getX(), origin.getZ(), radius)) {
            return false;
        }

        double phase = random.nextDouble() * Math.PI * 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double angle = Math.atan2(dz, dx);
                double rim = radius * (1.0 + 0.08 * Math.sin(angle * 3 + phase));
                double d = Math.sqrt(dx * dx + dz * dz) / rim;
                if (d >= 1.0) {
                    continue;
                }
                int mound = (int) Math.round(height * Math.pow(Math.cos(d * Math.PI / 2), 1.3));
                if (mound <= 0) {
                    continue;
                }
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int g = ground(level, x, centreGround, z);
                int topY = centreGround + mound;
                for (int y = g + 1; y <= topY; y++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (solid(level, pos, state)) {
                        break;
                    }
                    level.setBlock(pos, y == topY ? config.top() : config.fill(), 2);
                }
                pos.set(x, g, z);
                if (g < topY && level.getBlockState(pos).is(config.top().getBlock())) {
                    level.setBlock(pos, config.fill(), 2);
                }
                pos.set(x, topY + 1, z);
                BlockState above = level.getBlockState(pos);
                if (!above.isAir() && !solid(level, pos, above)) {
                    level.removeBlock(pos, false);
                }
            }
        }

        if (random.nextFloat() < config.idolChance()) {
            int summit = centreGround + Mth.floor(height + 0.5);
            for (int y = 1; y <= 2; y++) {
                pos.set(origin.getX(), summit + y, origin.getZ());
                level.setBlock(pos, config.idol(), 2);
            }
        }
        return true;
    }

    private static boolean solid(WorldGenLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && !state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean flooded(WorldGenLevel level, int x, int ground, int z) {
        return !level.getFluidState(new BlockPos(x, ground + 1, z)).isEmpty();
    }

    private static int ground(WorldGenLevel level, int x, int nearY, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, nearY + 8, z);
        for (int i = 0; i < 32; i++) {
            BlockState state = level.getBlockState(pos);
            if (solid(level, pos, state) && !state.is(BlockTags.LEAVES)) {
                return pos.getY();
            }
            pos.move(0, -1, 0);
        }
        return nearY - 24;
    }
}
