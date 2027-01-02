package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.Epos;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.furniture.ArmourStandBlock;
import net.picklejar.epos.furniture.StandBlockEntity;
import net.picklejar.epos.furniture.WeaponRackBlock;
import net.picklejar.epos.furniture.WeaponStandBlock;
import org.jspecify.annotations.Nullable;

public final class StandRenderer implements BlockEntityRenderer<StandBlockEntity, StandRenderer.State> {
    private static final Identifier LIMBS = Identifier.fromNamespaceAndPath(Epos.MODID, "armour_stand_limbs");
    private static final float PIXEL = 1 / 16.0F;
    private static final float FEET = 2 * PIXEL;
    private static final float DOWN = 1.501F;
    private final ItemModelResolver resolver;
    private static final HumanoidModel<HumanoidRenderState> FIGURE = new HumanoidModel<>(LayerDefinition.create(
            HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 32).bakeRoot());
    private static final HumanoidRenderState STILL = new HumanoidRenderState();

    public StandRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    private record Shown(ItemStackRenderState item, float x, float y, float z, float turn) {
    }

    public static final class State extends BlockEntityRenderState {
        final List<Shown> shown = new ArrayList<>();
        final ItemStackRenderState limbs = new ItemStackRenderState();
        List<String> worn = List.of();
        List<CarriedLayer.Piece> carried = List.of();
        float facing;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StandBlockEntity stand, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(stand, state, partialTicks, camera, breakProgress);
        state.facing = stand.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
        state.shown.clear();
        state.limbs.clear();
        state.worn = List.of();
        state.carried = List.of();
        if (stand.getBlockState().getBlock() instanceof ArmourStandBlock) {
            hang(state, stand);
            return;
        }
        for (int i = 0; i < stand.items().size(); i++) {
            ItemStack stack = stand.item(i);
            if (!stack.isEmpty()) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, stack, ItemDisplayContext.NONE, stand.getLevel(), null, i);
                HandSize.fit(item, stack, stand.getLevel(), 1, true);
                Laid laid = Laid.of(item);
                state.shown.add(stand.getBlockState().getBlock() instanceof WeaponStandBlock ? upright(item, laid, i)
                        : lying(item, laid, i, stand.getBlockState().getValue(WeaponRackBlock.WALL)));
            }
        }
    }

    static void hang(State state, StandBlockEntity stand) {
        state.worn = stand.worn();
        state.carried = CarriedLayer.pieces(stand, stand.carried());
        if (limbs(stand)) {
            ItemStack wood = new ItemStack(stand.getBlockState().getBlock());
            wood.set(DataComponents.ITEM_MODEL, LIMBS);
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.limbs, wood, ItemDisplayContext.NONE, stand.getLevel(), null, 0);
        }
    }

    private static boolean limbs(StandBlockEntity stand) {
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (kind.row >= 2 && kind.row <= 4 && !stand.item(kind.ordinal()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static Shown upright(ItemStackRenderState item, Laid laid, int place) {
        boolean back = place >= WeaponStandBlock.ROW;
        float x = (5.2F + 7.2F * (place % WeaponStandBlock.ROW)) * PIXEL;
        float base = (back ? 6.2F : 2) * PIXEL;
        float z = (back ? 3.83F : 10.83F) * PIXEL;
        return laid.headed() ? new Shown(item, x, base - laid.butt(), z, 45) : new Shown(item, x, base + laid.tip(), z, 225);
    }

    private static Shown lying(ItemStackRenderState item, Laid laid, int place, boolean wall) {
        boolean low = place == 1;
        float y = ((low ? 6.4F : 12.4F) + (wall ? 0 : 1)) * PIXEL;
        float z = (wall ? 2.7F : low ? 11.4F : 8.7F) * PIXEL;
        return new Shown(item, 0.5F + (low ? laid.middle() : -laid.middle()), y, z, low ? 135 : -45);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing));
        draw(state, pose, collector);
        for (Shown shown : state.shown) {
            pose.pushPose();
            pose.translate(shown.x() - 0.5F, shown.y(), shown.z() - 0.5F);
            pose.mulPose(Axis.ZP.rotationDegrees(shown.turn()));
            shown.item().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    static void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
        if (!state.limbs.isEmpty()) {
            pose.pushPose();
            pose.translate(0, 0.5F, 0);
            state.limbs.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (!state.worn.isEmpty() || !state.carried.isEmpty()) {
            pose.pushPose();
            pose.translate(0, FEET, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(-1, -1, 1);
            pose.translate(0, -DOWN, 0);
            FIGURE.setupAnim(STILL);
            WornLayer.draw(pose, collector, state.lightCoords, STILL, FIGURE, state.worn);
            CarriedLayer.draw(pose, collector, state.lightCoords, FIGURE, state.carried);
            pose.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(StandBlockEntity stand) {
        return new AABB(stand.getBlockPos()).inflate(1.5);
    }
}
