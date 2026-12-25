package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.StandingSignRenderer;
import net.minecraft.client.renderer.blockentity.state.HangingSignRenderState;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.blockentity.state.StandingSignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.ignemadferrum.furniture.SignItem;
import org.jspecify.annotations.Nullable;

public final class SignItemRenderer {
    private static final float FILL = 0.95F;
    private static final float THIN = 0.12F;

    private final ItemModelResolver resolver;
    private final Font font;

    private SignItemRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
        font = context.font();
    }

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockEntityType.SIGN, Standing::new);
        event.registerBlockEntityRenderer(BlockEntityType.HANGING_SIGN, Hanging::new);
    }

    private void extract(SignBlockEntity sign, SignRenderState state, ItemStackRenderState item) {
        state.frontText = wrapped(state.frontText, state);
        state.backText = wrapped(state.backText, state);
        resolver.updateForTopItem(item, SignItem.on(sign), ItemDisplayContext.GUI, sign.getLevel(), null, 0);
    }

    private SignText wrapped(SignText text, SignRenderState state) {
        for (int line = 0; line < SignText.LINES; line++) {
            Component words = text.getMessage(line, state.isTextFilteringEnabled);
            if (font.width(words) <= state.maxTextLineWidth) {
                continue;
            }
            List<FormattedText> parts = font.getSplitter().splitLines(words, state.maxTextLineWidth, words.getStyle());
            for (int i = 0; i < parts.size() && line + i < SignText.LINES; i++) {
                if (i > 0 && !blank(text, line + i, state)) {
                    break;
                }
                text = text.setMessage(line + i, Component.literal(parts.get(i).getString()).withStyle(words.getStyle()));
            }
        }
        return text;
    }

    private static boolean blank(SignText text, int line, SignRenderState state) {
        return text.getMessage(line, state.isTextFilteringEnabled).getString().isEmpty();
    }

    private static void submit(SignRenderState state, ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector) {
        if (!item.isEmpty()) {
            side(state, item, state.frontText, state.transformations.frontText(), pose, collector);
            side(state, item, state.backText, state.transformations.backText(), pose, collector);
        }
    }

    private static void side(SignRenderState state, ItemStackRenderState item, SignText text, Transformation place, PoseStack pose,
            SubmitNodeCollector collector) {
        int from = 0;
        int room = 0;
        for (int line = 0, run = 0; line < SignText.LINES; line++) {
            run = blank(text, line, state) ? run + 1 : 0;
            if (run > room) {
                room = run;
                from = line + 1 - run;
            }
        }
        if (room == 0) {
            room = SignText.LINES;
        }
        float size = room * state.textLineHeight * FILL;
        pose.pushPose();
        pose.mulPose(place);
        pose.translate(0.0F, (from + room / 2.0F - SignText.LINES / 2.0F) * state.textLineHeight, 0.0F);
        pose.scale(size, -size, size * THIN);
        item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    private static final class Standing extends StandingSignRenderer {
        private final SignItemRenderer items;

        private Standing(BlockEntityRendererProvider.Context context) {
            super(context);
            items = new SignItemRenderer(context);
        }

        private static final class State extends StandingSignRenderState {
            private final ItemStackRenderState item = new ItemStackRenderState();
        }

        @Override
        public StandingSignRenderState createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(SignBlockEntity sign, StandingSignRenderState state, float partialTicks, Vec3 camera,
                ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            super.extractRenderState(sign, state, partialTicks, camera, breakProgress);
            items.extract(sign, state, ((State) state).item);
        }

        @Override
        public void submit(StandingSignRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, pose, collector, camera);
            SignItemRenderer.submit(state, ((State) state).item, pose, collector);
        }
    }

    private static final class Hanging extends HangingSignRenderer {
        private final SignItemRenderer items;

        private Hanging(BlockEntityRendererProvider.Context context) {
            super(context);
            items = new SignItemRenderer(context);
        }

        private static final class State extends HangingSignRenderState {
            private final ItemStackRenderState item = new ItemStackRenderState();
        }

        @Override
        public HangingSignRenderState createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(SignBlockEntity sign, HangingSignRenderState state, float partialTicks, Vec3 camera,
                ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            super.extractRenderState(sign, state, partialTicks, camera, breakProgress);
            items.extract(sign, state, ((State) state).item);
        }

        @Override
        public void submit(HangingSignRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, pose, collector, camera);
            SignItemRenderer.submit(state, ((State) state).item, pose, collector);
        }
    }
}
