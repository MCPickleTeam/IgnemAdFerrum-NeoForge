package net.picklejar.epos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.epos.client.anim.EntityIdHolder;
import net.picklejar.epos.client.smithing.PieceLayers;
import net.picklejar.epos.equipment.Carried;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.network.CarriedS2C;
import net.picklejar.epos.smithing.HeadKinds;
import net.picklejar.epos.smithing.ModularTools;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class CarriedLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    private static final float PIXEL = 1 / 16.0F;
    private static final long KEPT_MS = 5000;
    private static final float BELT = 10.5F;
    private static final float GROUND = 24;
    private static final float FRONT = 2.7F;
    private static final float SIDE = 4.8F;
    private static final float ACROSS = 62;

    private static final Map<Integer, Hung> SEEN = new HashMap<>();
    private static final Map<Object, Hung> ELSEWHERE = new WeakHashMap<>();

    public record Piece(ItemStackRenderState item, Matrix4f place) {
    }

    private static final class Hung {
        private final List<ItemStack> stacks;
        private List<Piece> pieces;
        private long until;

        Hung(List<ItemStack> stacks) {
            this.stacks = stacks;
        }

        List<Piece> pieces() {
            long now = System.currentTimeMillis();
            if (pieces == null || now > until) {
                pieces = lay(stacks);
                until = now + KEPT_MS;
            }
            return pieces;
        }
    }

    public CarriedLayer(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    public static void install() {
        CarriedS2C.clientHandler = packet -> SEEN.put(packet.entityId(), new Hung(packet.items()));
    }

    public static void clear() {
        SEEN.clear();
        ELSEWHERE.clear();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            AvatarRenderer<?> renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                ((LivingEntityRenderer) renderer).addLayer(new CarriedLayer((RenderLayerParent) (Object) renderer));
            }
        }
    }

    static List<Piece> pieces(Object owner, List<ItemStack> stacks) {
        Hung hung = ELSEWHERE.get(owner);
        if (hung == null || hung.stacks != stacks) {
            hung = new Hung(stacks);
            ELSEWHERE.put(owner, hung);
        }
        return hung.pieces();
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        Hung hung = state instanceof EntityIdHolder holder ? SEEN.get(holder.epos$entityId()) : null;
        if (hung != null && !state.isInvisible) {
            draw(pose, collector, light, getParentModel(), hung.pieces());
        }
    }

    static void draw(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidModel<?> figure, List<Piece> pieces) {
        if (pieces.isEmpty()) {
            return;
        }
        pose.pushPose();
        figure.root().translateAndRotate(pose);
        figure.body.translateAndRotate(pose);
        pose.scale(-1, -1, 1);
        for (Piece piece : pieces) {
            pose.pushPose();
            pose.mulPose(piece.place());
            piece.item().submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    private static ItemStackRenderState item(ItemStack stack, boolean weapon) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStackRenderState item = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, minecraft.level, null, 0);
        if (weapon) {
            HandSize.fit(item, stack, minecraft.level, 1, true);
        }
        return item;
    }

    private static Matrix4f at(float x, float down, float z) {
        return new Matrix4f().translate(x * PIXEL, -down * PIXEL, z * PIXEL);
    }

    private static List<Piece> lay(List<ItemStack> stacks) {
        List<Piece> pieces = new ArrayList<>();
        int sheaths = 0;
        int pouches = 0;
        for (Carried.Spot spot : List.of(Carried.Spot.BAG, Carried.Spot.BELT)) {
            ItemStack bag = stacks.get(spot.ordinal());
            if (bag.isEmpty()) {
                continue;
            }
            TooHeavyTho.Holds holds = TooHeavyTho.holds(bag);
            ItemStackRenderState shown = item(bag, false);
            if (holds == null) {
                boolean large = TooHeavyTho.large(bag);
                pieces.add(new Piece(shown, large ? at(2, BELT - 1.5F, FRONT)
                        : at(pouches++ == 0 ? 2.3F : -2.3F, BELT, -FRONT).rotateY(Mth.PI)));
            } else if (!holds.sheath()) {
                pieces.add(new Piece(shown, at(0.5F, BELT - 0.5F, FRONT).rotateZ(-60 * Mth.DEG_TO_RAD)));
            } else {
                ItemStack blade = stacks.get((spot == Carried.Spot.BAG ? Carried.Spot.IN_BAG : Carried.Spot.IN_BELT).ordinal());
                sheathed(pieces, shown, blade, sheaths++ == 0 ? -SIDE : SIDE);
            }
        }
        ItemStack bare = stacks.get(Carried.Spot.BLADE.ordinal());
        if (!bare.isEmpty()) {
            sheathed(pieces, null, bare, sheaths == 0 ? -SIDE : SIDE);
        }
        ItemStack hip = stacks.get(Carried.Spot.HIP.ordinal());
        if (!hip.isEmpty()) {
            ItemStackRenderState shown = item(hip, true);
            Laid laid = Laid.of(shown);
            pieces.add(new Piece(shown, along(at(SIDE, BELT - 1, 2.3F).rotateY(Mth.HALF_PI), 75, laid.blade())));
        }
        ItemStack back = stacks.get(Carried.Spot.BACK.ordinal());
        if (!back.isEmpty()) {
            pieces.add(onBack(back, FRONT + 0.5F));
        }
        ItemStack bow = stacks.get(Carried.Spot.BOW.ordinal());
        if (!bow.isEmpty()) {
            pieces.add(HeadKinds.of(ModularTools.headKind(bow)).handle().equals("stock") ? onBack(bow, FRONT + 1) : around(bow));
        }
        return pieces;
    }

    private static Matrix4f along(Matrix4f point, float degrees, float middle) {
        return point.rotateZ((degrees - 45) * Mth.DEG_TO_RAD).translate(-middle / Mth.SQRT_OF_TWO, -middle / Mth.SQRT_OF_TWO, 0);
    }

    private static void sheathed(List<Piece> pieces, ItemStackRenderState sheath, ItemStack blade, float side) {
        ItemStackRenderState weapon = blade.isEmpty() ? null : item(blade, true);
        Laid laid = weapon == null ? null : Laid.of(weapon);
        float own = sheath == null ? 0 : depth(sheath);
        float length = laid == null ? own : laid.tip() - laid.mouth() + 0.5F * PIXEL;
        float slant = (float) Mth.clamp(Math.acos(Math.min(1, (GROUND - BELT - 2) * PIXEL / length)) * Mth.RAD_TO_DEG, 18, 68);
        Matrix4f mouth = at(side, BELT + 1, -3).rotateY(Mth.HALF_PI).rotateZ(-slant * Mth.DEG_TO_RAD);
        if (sheath != null) {
            pieces.add(new Piece(sheath, new Matrix4f(mouth).scale(1, own <= 0 ? 1 : length / own, 1)));
        }
        if (weapon != null) {
            if (sheath != null) {
                ((PieceLayers) weapon).epos$only(sprite -> !Laid.HEAD.matcher(sprite).find());
            }
            pieces.add(new Piece(weapon, along(mouth, -90, laid.mouth())));
        }
    }

    private static Piece onBack(ItemStack stack, float behind) {
        ItemStackRenderState shown = item(stack, true);
        Laid laid = Laid.of(shown);
        float half = (laid.tip() - laid.butt()) / 2 / PIXEL;
        float degrees = half > 15 ? 76 : ACROSS;
        float middle = Math.min(6, GROUND - 2 - half * Mth.sin(degrees * Mth.DEG_TO_RAD));
        boolean up = laid.headed() || HeadKinds.of(ModularTools.headKind(stack)).shoots();
        return new Piece(shown, along(at(0, middle, laid.headed() ? behind + 1.6F : behind), up ? degrees : degrees + 180, laid.middle()));
    }

    private static Piece around(ItemStack stack) {
        ItemStackRenderState shown = item(stack, true);
        float[] wood = {0};
        ((PieceLayers) shown).epos$quads((layer, quad) -> {
            if (quad.direction().getAxis() == Direction.Axis.Z) {
                return;
            }
            for (int i = 0; i < 4; i++) {
                Vector3f corner = new Vector3f(quad.position(i)).mulPosition(layer.pose());
                wood[0] = Math.max(wood[0], (corner.y - corner.x) / Mth.SQRT_OF_TWO);
            }
        });
        float deep = (2 * FRONT + 4) * PIXEL;
        return new Piece(shown, at(0, 7, -FRONT - 0.5F).rotateZ(52 * Mth.DEG_TO_RAD).rotateX(Mth.HALF_PI)
                .scale(0.95F, wood[0] <= 0 ? 1 : deep / wood[0], 1).rotateZ(-45 * Mth.DEG_TO_RAD));
    }

    private static float depth(ItemStackRenderState shown) {
        float[] low = {0};
        ((PieceLayers) shown).epos$quads((layer, quad) -> {
            for (int i = 0; i < 4; i++) {
                low[0] = Math.min(low[0], new Vector3f(quad.position(i)).mulPosition(layer.pose()).y);
            }
        });
        return -low[0];
    }
}
