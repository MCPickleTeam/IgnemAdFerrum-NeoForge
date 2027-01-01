package net.picklejar.epos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.smithing.StationView;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.entity.Downed;
import net.picklejar.epos.item.PickUp;
import net.picklejar.epos.network.PickUpC2S;
import net.picklejar.epos.settings.Features;
import org.jspecify.annotations.Nullable;

public final class GroundItems {
    private static final ContextKey<Float> FALLS = new ContextKey<>(Identifier.fromNamespaceAndPath(Epos.MODID, "falls"));
    private static final float FRAME = 0.5F;
    private static final float TUMBLES = 0.35F;
    private static final float APART = 0.14F;
    private static final float LAYER = 0.004F;

    private GroundItems() {
    }

    public static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(ItemEntityRenderer.class, (ItemEntity item, ItemEntityRenderState state) ->
{
            HandSize.fit(state.item, item.getItem(), item.level(), 1, false);
            state.setRenderData(FALLS, Features.on(Features.Feature.LYING_ITEMS) ? item.onGround() || item.isInWater() ? 0F : 1F : null);
        });
        event.registerEntityModifier(new com.google.common.reflect.TypeToken<ItemFrameRenderer<ItemFrame>>() { }, (ItemFrame frame, ItemFrameRenderState state) -> {
            if (state.mapId == null) {
                HandSize.fit(state.item, frame.getItem(), frame.level(), FRAME, false);
            }
        });
    }

    public static boolean submit(ItemEntityRenderState state, PoseStack pose, SubmitNodeCollector collector) {
        Float falls = state.getRenderData(FALLS);
        if (falls == null || state.item.isEmpty()) {
            return false;
        }
        AABB box = state.item.getModelBoundingBox();
        boolean flat = box.getZsize() < Math.min(box.getXsize(), box.getYsize()) * 0.6;
        float thick = (float) (flat ? box.getZsize() : box.getYsize());
        float lowest = (float) (flat ? -box.maxZ : box.minY);
        RandomSource random = RandomSource.create(Float.floatToIntBits(state.bobOffset));
        float turned = random.nextFloat() * 360;
        float lift = LAYER * (1 + random.nextInt(6));
        for (int i = 0; i < state.count; i++) {
            pose.pushPose();
            float aside = i == 0 ? 0 : APART;
            float up = flat ? i * Math.max(thick, LAYER) : 0;
            pose.translate((random.nextFloat() * 2 - 1) * aside, lift + up - lowest, (random.nextFloat() * 2 - 1) * aside);
            pose.mulPose(Axis.YP.rotationDegrees(turned + i * 47));
            if (falls > 0) {
                pose.mulPose(Axis.XP.rotation(state.ageInTicks * TUMBLES));
            }
            if (flat) {
                pose.mulPose(Axis.XP.rotationDegrees(90));
            }
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        return true;
    }

    static @Nullable ItemEntity aimed(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || !Features.on(Features.Feature.PICK_BY_HAND) || player.isSpectator() || player.isSecondaryUseActive()
                || player.isUsingItem() || Downed.is(player) || Captivity.bound(player) || CombatRose.inFight() || TalkView.talking() || StationView.working()) {
            return null;
        }
        Vec3 eye = player.getEyePosition();
        double reach = PickUp.reach(player);
        HitResult hit = minecraft.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.ENTITY) {
            reach = Math.min(reach, hit.getLocation().distanceTo(eye));
        } else if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            reach = Math.min(reach, hit.getLocation().distanceTo(eye) + 0.1);
        }
        Vec3 end = eye.add(player.getViewVector(1).scale(reach));
        ItemEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (ItemEntity item : minecraft.level.getEntitiesOfClass(ItemEntity.class, new AABB(eye, end).inflate(1), one -> one.isAlive() && !one.getItem().isEmpty())) {
            AABB grip = PickUp.grip(item);
            Optional<Vec3> point = grip.contains(eye) ? Optional.of(eye) : grip.clip(eye, end);
            if (point.isPresent() && point.get().distanceToSqr(eye) < best) {
                best = point.get().distanceToSqr(eye);
                nearest = item;
            }
        }
        return nearest;
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) {
            return;
        }
        ItemEntity item = aimed(Minecraft.getInstance());
        if (item != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
            ClientPacketDistributor.sendToServer(new PickUpC2S(item.getId()));
        }
    }
}
