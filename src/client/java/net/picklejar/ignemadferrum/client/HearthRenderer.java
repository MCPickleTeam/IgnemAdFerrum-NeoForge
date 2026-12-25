package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.fire.HearthBlock;
import net.picklejar.ignemadferrum.fire.HearthBlockEntity;
import net.picklejar.ignemadferrum.fire.Hearths;
import org.jspecify.annotations.Nullable;

public final class HearthRenderer implements BlockEntityRenderer<HearthBlockEntity, HearthRenderer.State> {
    private static final float RADIUS = 0.36F;
    private static final float LEAN = 26F;
    private final ItemModelResolver resolver;

    public HearthRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final List<ItemStackRenderState> brushwood = new ArrayList<>();
        final List<ItemStackRenderState> pieces = new ArrayList<>();
        final List<Float> angles = new ArrayList<>();
        final List<Boolean> sprite = new ArrayList<>();
        final List<ItemStackRenderState> food = new ArrayList<>();
        Direction facing = Direction.NORTH;
        int seed;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HearthBlockEntity hearth, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(hearth, state, partialTicks, camera, breakProgress);
        state.brushwood.clear();
        state.pieces.clear();
        state.angles.clear();
        state.sprite.clear();
        state.food.clear();
        state.facing = hearth.getBlockState().getValue(CampfireBlock.FACING);
        state.seed = (int) hearth.getBlockPos().asLong();
        ItemStack twigs = new ItemStack(Hearths.item("brushwood"));
        boolean embers = hearth.getBlockState().getValue(HearthBlock.EMBERS);
        for (int i = 0; i < hearth.brushwood() && !embers; i++) {
            ItemStackRenderState one = new ItemStackRenderState();
            resolver.updateForTopItem(one, twigs, ItemDisplayContext.FIXED, hearth.getLevel(), null, state.seed + i);
            state.brushwood.add(one);
        }
        float capacity = Math.max(1, Hearths.capacity);
        float used = 0;
        for (ItemStack piece : embers ? List.<ItemStack>of() : hearth.pieces()) {
            Hearths.Fuel fuel = Hearths.fuel(piece);
            int size = fuel == null ? 1 : fuel.size();
            ItemStackRenderState one = new ItemStackRenderState();
            resolver.updateForTopItem(one, piece, ItemDisplayContext.FIXED, hearth.getLevel(), null, state.seed + 7 + state.pieces.size());
            state.pieces.add(one);
            state.angles.add((used + size / 2F) / capacity * 360F);
            state.sprite.add(!one.usesBlockLight());
            used += size;
        }
        for (int slot = 0; slot < hearth.getItems().size(); slot++) {
            ItemStackRenderState one = new ItemStackRenderState();
            resolver.updateForTopItem(one, hearth.getItems().get(slot), ItemDisplayContext.FIXED, hearth.getLevel(), null, state.seed + 40 + slot);
            state.food.add(one);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        for (int i = 0; i < state.brushwood.size(); i++) {
            pose.pushPose();
            pose.translate(0.5F, 0.575F + i * 0.07F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(i * 97F + (state.seed & 31)));
            pose.translate(i == 0 ? 0 : 0.1F, 0, 0);
            pose.scale(1.15F, 1.15F, 1.15F);
            state.brushwood.get(i).submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        for (int i = 0; i < state.pieces.size(); i++) {
            pose.pushPose();
            pose.translate(0.5F, 0.04F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(state.angles.get(i) + state.facing.toYRot()));
            pose.translate(0, 0, RADIUS);
            pose.mulPose(Axis.XP.rotationDegrees(-LEAN));
            if (state.sprite.get(i)) {
                pose.translate(0, 0.42F, 0);
                pose.scale(0.8F, 0.8F, 0.8F);
                pose.mulPose(Axis.ZP.rotationDegrees(-45));
            } else {
                pose.translate(0, 0.4F, 0);
                pose.scale(0.8F, 0.8F, 0.8F);
            }
            state.pieces.get(i).submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        for (int slot = 0; slot < state.food.size(); slot++) {
            ItemStackRenderState item = state.food.get(slot);
            if (item.isEmpty()) {
                continue;
            }
            pose.pushPose();
            pose.translate(0.5F, 0.44921875F, 0.5F);
            Direction direction = Direction.from2DDataValue((slot + state.facing.get2DDataValue()) % 4);
            pose.mulPose(Axis.YP.rotationDegrees(-direction.toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            pose.translate(-0.3125F, -0.3125F, 0.0F);
            pose.scale(0.375F, 0.375F, 0.375F);
            item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
