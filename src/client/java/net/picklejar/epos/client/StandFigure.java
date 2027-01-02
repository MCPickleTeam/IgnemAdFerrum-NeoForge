package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.picklejar.epos.furniture.StandBlockEntity;
import org.jspecify.annotations.Nullable;

public final class StandFigure extends PictureInPictureRenderer<StandFigure.Shown> {
    private static final float TALL = 2.15F;

    public record Shown(StandRenderer.State stand, ItemStackRenderState wood, float turn, int x0, int y0, int x1, int y1, float scale,
            @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
    }

    private StandFigure(MultiBufferSource.BufferSource buffers) {
        super(buffers);
    }

    public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(Shown.class, StandFigure::new);
    }

    static void show(GuiGraphicsExtractor graphics, StandBlockEntity stand, float turn, int x0, int y0, int x1, int y1) {
        StandRenderer.State state = new StandRenderer.State();
        StandRenderer.hang(state, stand);
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        ItemStackRenderState wood = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(wood, new ItemStack(stand.getBlockState().getBlock()), ItemDisplayContext.NONE,
                stand.getLevel(), null, 0);
        ScreenRectangle scissor = graphics.peekScissorStack();
        graphics.submitPictureInPictureRenderState(new Shown(state, wood, turn, x0, y0, x1, y1, (y1 - y0) / TALL, scissor,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor)));
    }

    @Override
    public Class<Shown> getRenderStateClass() {
        return Shown.class;
    }

    @Override
    protected void renderToTexture(Shown shown, PoseStack pose) {
        var renderer = Minecraft.getInstance().gameRenderer;
        renderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        var features = renderer.getFeatureRenderDispatcher();
        pose.translate(0, -0.06F, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.mulPose(Axis.YP.rotationDegrees(180 + shown.turn()));
        pose.pushPose();
        pose.translate(0, 1, 0);
        shown.wood().submit(pose, features.getSubmitNodeStorage(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        StandRenderer.draw(shown.stand(), pose, features.getSubmitNodeStorage());
        features.renderAllFeatures();
    }

    @Override
    protected String getTextureLabel() {
        return "armour stand";
    }
}
