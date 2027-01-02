package net.picklejar.epos.client;

import net.picklejar.epos.smithing.Edge;
import net.picklejar.epos.furniture.Seat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.GrindstoneBlock;
import net.picklejar.epos.smithing.GrindstoneBlockEntity;
import org.jspecify.annotations.Nullable;

public final class GrindstoneRenderer implements BlockEntityRenderer<GrindstoneBlockEntity, GrindstoneRenderer.State> {
    private static final Identifier WHEEL = Identifier.fromNamespaceAndPath(Epos.MODID, "grindstone_wheel");
    private static final float AXLE = 2 / 16.0F;
    private static final float RADIUS = 6 / 16.0F;
    private static final float TOUCH = 52;
    private static final float LEAN = 10;
    private static final float SPARE = 0.05F;
    private final ItemModelResolver resolver;

    private static @Nullable LivingEntity sitter(GrindstoneBlockEntity stone) {
        BlockPos stool = stone.getBlockPos().relative(stone.getBlockState().getValue(GrindstoneBlock.FACING));
        for (Seat seat : stone.getLevel().getEntitiesOfClass(Seat.class, new AABB(stool))) {
            if (seat.getFirstPassenger() instanceof LivingEntity sitter) {
                return sitter;
            }
        }
        return null;
    }

    public GrindstoneRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState wheel = new ItemStackRenderState();
        float angle;
        float facing;
        final ItemStackRenderState blade = new ItemStackRenderState();
        float contact;
        float aside;
        float along;
        boolean lifted;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GrindstoneBlockEntity stone, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(stone, state, partialTicks, camera, breakProgress);
        state.angle = stone.angle(partialTicks);
        state.facing = stone.getBlockState().getValue(GrindstoneBlock.FACING).toYRot();
        ItemStack wheel = new ItemStack(stone.getBlockState().getBlock());
        wheel.set(DataComponents.ITEM_MODEL, WHEEL);
        state.blade.clear();
        LivingEntity sitter = sitter(stone);
        if (sitter != null && Edge.has(sitter.getMainHandItem())) {
            resolver.updateForTopItem(state.blade, sitter.getMainHandItem(), ItemDisplayContext.NONE, stone.getLevel(), null, 0);
            HandSize.fit(state.blade, sitter.getMainHandItem(), stone.getLevel(), 1, true);
            state.along = sitter == Minecraft.getInstance().player ? GrindView.along(stone, sitter.getViewYRot(partialTicks)) : stone.along();
            state.lifted = sitter == Minecraft.getInstance().player ? !Minecraft.getInstance().options.keyUse.isDown() : !stone.pressed();
        }
        if (!state.blade.isEmpty()) {
            Laid laid = Laid.of(state.blade);
            state.contact = Mth.lerp(Mth.lerp(state.along, SPARE, 1 - SPARE), laid.blade(), laid.bladeEnd());
            state.aside = laid.aside();
        }
        resolver.updateForTopItem(state.wheel, wheel, ItemDisplayContext.NONE, stone.getLevel(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing));
        if (!state.blade.isEmpty()) {
            pose.pushPose();
            pose.translate(0, AXLE, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-TOUCH));
            pose.translate(state.contact, 0, RADIUS + (state.lifted ? 0.14F : 0.02F));
            pose.mulPose(Axis.XP.rotationDegrees(LEAN));
            pose.translate(0, -state.aside, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(135));
            state.blade.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.translate(0, AXLE, 0);
        pose.mulPose(Axis.XP.rotationDegrees(state.angle));
        pose.translate(0, -AXLE, 0);
        state.wheel.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
