package net.picklejar.ignemadferrum.client;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.List;

public record BoundModel(BlockStateModel base, BlockStateModel band, int every) implements DynamicBlockStateModel {
    public static void register(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bound"), Unbaked.CODEC);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> parts) {
        base.collectParts(level, pos, state, random, parts);
        if (state.hasProperty(BlockStateProperties.AXIS) && Math.floorMod(pos.get(state.getValue(BlockStateProperties.AXIS)), every) == 0) {
            band.collectParts(level, pos, state, random, parts);
        }
    }

    @Override
    public Material.Baked particleMaterial() {
        return base.particleMaterial();
    }

    @Override
    public int materialFlags() {
        return base.materialFlags() | band.materialFlags();
    }

    public record Unbaked(BlockStateModel.Unbaked base, BlockStateModel.Unbaked band, int every) implements CustomUnbakedBlockStateModel {
        private static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("base").forGetter(Unbaked::base),
                BlockStateModel.Unbaked.CODEC.fieldOf("band").forGetter(Unbaked::band),
                ExtraCodecs.POSITIVE_INT.fieldOf("every").forGetter(Unbaked::every)).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> codec() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            base.resolveDependencies(resolver);
            band.resolveDependencies(resolver);
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new BoundModel(base.bake(baker), band.bake(baker), every);
        }
    }
}
