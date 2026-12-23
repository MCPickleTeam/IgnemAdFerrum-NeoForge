package net.picklejar.ignemadferrum.client.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.picklejar.ignemadferrum.client.WornLayer;
import net.picklejar.ignemadferrum.client.smithing.HammerHand;
import net.picklejar.ignemadferrum.client.smithing.StationArms;
import net.picklejar.ignemadferrum.combat.CombatData;

public final class FirstPersonBody {
    private static final float NECK_DOWN = 0.22F;
    private static final float NECK_BACK = -0.40F;
    private static final float SCALE = 0.8F;

    private FirstPersonBody() {
    }

    public static void onRenderHand(RenderHandEvent event) {
        if (StationArms.renderBench(event)) {
            return;
        }
        if (HammerHand.render(event)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        if (player == null || !CombatAnimator.armed(player) || player.isScoping()) {
            return;
        }
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (player.getOffhandItem().isEmpty()
                    || CombatData.isShield(player.getOffhandItem())) {
                event.setCanceled(true);
            }
            return;
        }
        event.setCanceled(true);
        render(event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight(), player);
    }

    private static void render(PoseStack poseStack, SubmitNodeCollector collector, int light,
            AbstractClientPlayer player) {
        Minecraft minecraft = Minecraft.getInstance();
        AvatarRenderer<AbstractClientPlayer> renderer = minecraft.getEntityRenderDispatcher().getPlayerRenderer(player);
        PlayerModel model = renderer.getModel();
        model.root().getAllParts().forEach(part -> part.resetPose());
        CombatAnimator.applyTo(model, player);

        Identifier skin = player.getSkin().body().texturePath();
        poseStack.pushPose();
        poseStack.translate(0.0F, -NECK_DOWN, NECK_BACK);
        poseStack.scale(-SCALE, -SCALE, SCALE);

        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        model.rightArm.visible = true;
        model.leftArm.visible = true;
        model.rightSleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        model.leftSleeve.visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        WornLayer.hideCoveredSkin(model, player.getId());
        collector.submitModelPart(model.rightArm, poseStack, RenderTypes.entityTranslucent(skin), light,
                OverlayTexture.NO_OVERLAY, null);
        collector.submitModelPart(model.leftArm, poseStack, RenderTypes.entityTranslucent(skin), light,
                OverlayTexture.NO_OVERLAY, null);
        WornLayer.submitFirstPersonArms(player.getId(), model, poseStack, collector, light);

        ItemStack shield = player.getOffhandItem();
        if (CombatData.isShield(shield)) {
            poseStack.pushPose();
            model.leftArm.translateAndRotate(poseStack);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate(-1.0F / 16.0F, 2.0F / 16.0F, -10.0F / 16.0F);
            minecraft.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, shield,
                    ItemDisplayContext.THIRD_PERSON_LEFT_HAND, poseStack, collector, light);
            poseStack.popPose();
        }
        ItemStack weapon = player.getMainHandItem();
        model.rightArm.translateAndRotate(poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(1.0F / 16.0F, 2.0F / 16.0F, -10.0F / 16.0F);
        CombatAnimator.applyItemPose(poseStack, player.getId());
        minecraft.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, weapon,
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, poseStack, collector, light);
        poseStack.popPose();
        poseStack.popPose();
    }
}
