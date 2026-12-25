package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.furniture.ShelfBlockEntity;
import net.picklejar.ignemadferrum.wood.ChoppingBlock;
import net.picklejar.ignemadferrum.wood.ChoppingBlockEntity;
import org.jspecify.annotations.Nullable;

public final class ChoppingBlockRenderer implements BlockEntityRenderer<ChoppingBlockEntity, ChoppingBlockRenderer.State> {
    private static final float LOG = 0.62F;
    private static final float PIECE = 0.7F;
    private static final float SPREAD = 0.17F;
    private final ItemModelResolver resolver;

    public ChoppingBlockRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        int count;
        boolean log;
        int turn;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ChoppingBlockEntity block, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(block, state, partialTicks, camera, breakProgress);
        state.count = block.held().getCount();
        state.log = ShelfBlockEntity.fullBlock(block.held().getItem());
        state.turn = (int) (block.getBlockPos().asLong() & 63);
        resolver.updateForTopItem(state.item, block.held(), ItemDisplayContext.NONE, block.getLevel(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float size = state.log ? LOG : PIECE;
        for (int i = 0; i < state.count; i++) {
            pose.pushPose();
            pose.translate(0.5F, (float) ChoppingBlock.TOP / 16 + size / 2, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(state.turn));
            if (state.count > 1) {
                pose.translate((i % 3 - 1) * SPREAD * 1.4F, 0, (i / 3 - 1) * SPREAD * 1.2F);
            }
            pose.scale(size, size, size);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
