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

/**
 * First person with a weapon in hand, as in Kingdom Come: instead of the floating vanilla item, the player's own arms
 * (with their skin and sleeves) hold the weapon, posed by the same combat animations the body plays in third person:
 * the guard of the picked direction, the swings, the blocks, the staggers. The arms hang from the shoulders just
 * under the eye and turn with the view.
 */
public final class FirstPersonBody {
    /** Where the neck sits from the eye, in blocks: a little down, and forward (negative back) so the hands come
     * into view low in the middle, as they do in Kingdom Come. */
    private static final float NECK_DOWN = 0.22F;
    private static final float NECK_BACK = -0.40F;
    /** The arms drawn a little smaller than life, so a swing does not fill the view. */
    private static final float SCALE = 0.8F;

    private FirstPersonBody() {
    }

    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        if (player == null || !CombatAnimator.armed(player) || player.isScoping()) {
            return;
        }
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (player.getOffhandItem().isEmpty()
                    || net.picklejar.ignemadferrum.combat.CombatData.isShield(player.getOffhandItem())) {
                event.setCanceled(true);                       // the left arm (and its shield) is drawn with the right one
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
        // model space: y down, front towards -z; flipped like an entity so it stands upright facing the view
        poseStack.scale(-SCALE, -SCALE, SCALE);

        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        model.rightArm.visible = true;
        model.leftArm.visible = true;
        model.rightSleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        model.leftSleeve.visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        net.picklejar.ignemadferrum.client.WornLayer.hideCoveredSkin(model, player.getId());
        collector.submitModelPart(model.rightArm, poseStack, RenderTypes.entityTranslucent(skin), light,
                OverlayTexture.NO_OVERLAY, null);
        collector.submitModelPart(model.leftArm, poseStack, RenderTypes.entityTranslucent(skin), light,
                OverlayTexture.NO_OVERLAY, null);
        // what is worn on the arms, over them
        net.picklejar.ignemadferrum.client.WornLayer.submitFirstPersonArms(player.getId(), model, poseStack, collector, light);

        // a shield in the left hand, held by the animated arm as the third-person hand holds it (it rises with the guard)
        ItemStack shield = player.getOffhandItem();
        if (net.picklejar.ignemadferrum.combat.CombatData.isShield(shield)) {
            poseStack.pushPose();
            model.leftArm.translateAndRotate(poseStack);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate(-1.0F / 16.0F, 2.0F / 16.0F, -10.0F / 16.0F);
            minecraft.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, shield,
                    ItemDisplayContext.THIRD_PERSON_LEFT_HAND, poseStack, collector, light);
            poseStack.popPose();
        }
        // the weapon in the right hand, placed as the third-person hand holds it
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
