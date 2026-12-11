package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.ForgeBlockEntity;
import net.picklejar.ignemadferrum.smithing.Heat;
import net.picklejar.ignemadferrum.smithing.Smithing;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import org.jspecify.annotations.Nullable;

/** The smithy on the client: pieces seen lying in the forge and on the anvil (glowing when hot), the tongs' model. */
public final class SmithingClient {

    private SmithingClient() {
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Smithing.FORGE_ENTITY.get(), ForgeRenderer::new);
        event.registerBlockEntityRenderer(Smithing.ANVIL_ENTITY.get(), AnvilRenderer::new);
        event.registerBlockEntityRenderer(Smithing.BENCH_ENTITY.get(), BenchRenderer::new);
        event.registerBlockEntityRenderer(Smithing.BLOOMERY_ENTITY.get(), BloomeryRenderer::new);
        event.registerBlockEntityRenderer(Smithing.MOULD_ENTITY.get(), MouldRenderer::new);
    }

    public static void registerProperties(RegisterConditionalItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "tongs_holding"), Holding.MAP_CODEC);
        event.register(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "crucible_filled"), Filled.MAP_CODEC);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            Smithing.clientNow = level.getGameTime();
        }
    }


    /** A left click at a block with a hammer is a blow, not mining: the server is told (the mining is stopped). */
    public static void onLeftClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()
                && event.getAction() == net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START
                && net.picklejar.ignemadferrum.smithing.Hammers.is(event.getEntity().getMainHandItem())) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                    strike(event.getPos()));
        }
    }

    /** A blow at a block, aimed where the crosshair meets it. */
    private static net.picklejar.ignemadferrum.network.HammerStrikeC2S strike(net.minecraft.core.BlockPos pos) {
        var hit = Minecraft.getInstance().hitResult;
        Vec3 at = hit != null ? hit.getLocation() : Vec3.atCenterOf(pos);
        // where the crosshair truly points: from the camera (leaning in over the work moves it off the eyes) to the
        // anvil's face, so the blow falls on the mark one sees under the crosshair
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 from = camera.position();
        Vec3 look = Vec3.directionFromRotation(camera.xRot(), camera.yRot());
        double top = at.y;
        if (Math.abs(look.y) > 1e-4) {
            double k = (top - from.y) / look.y;
            if (k > 0 && k < 6) {
                Vec3 onFace = from.add(look.scale(k));
                if (Math.abs(onFace.x - (pos.getX() + 0.5)) < 0.75 && Math.abs(onFace.z - (pos.getZ() + 0.5)) < 0.75) {
                    at = onFace;
                }
            }
        }
        return new net.picklejar.ignemadferrum.network.HammerStrikeC2S(pos, at.x, at.y, at.z);
    }

    public static void onTooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof TongsItem)) {
            Smithing.describe(event.getItemStack(), event.getToolTip()::add, event.getFlags().isAdvanced());
        }
    }

    /** True while a crucible holds a charge. */
    public record Filled() implements ConditionalItemModelProperty {
        public static final MapCodec<Filled> MAP_CODEC = MapCodec.unit(new Filled());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            return stack.has(Smithing.CHARGE.get());
        }

        @Override
        public MapCodec<Filled> type() {
            return MAP_CODEC;
        }
    }

    /** True while the tongs hold a piece. */
    public record Holding() implements ConditionalItemModelProperty {
        public static final MapCodec<Holding> MAP_CODEC = MapCodec.unit(new Holding());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            return !TongsItem.held(stack).isEmpty();
        }

        @Override
        public MapCodec<Holding> type() {
            return MAP_CODEC;
        }
    }

    // ---- the feel of it, as Hands-On Delight gives its stations: things drop onto a place and settle with a little
    // bounce, a struck piece squashes and springs back, the mark where to strike glows on the piece

    /** How high (blocks) a thing laid at this client time still floats above its place, bouncing as it settles. */
    static float drop(long laidAt) {
        float t = (System.currentTimeMillis() - laidAt) / 1000F;
        if (laidAt == 0 || t > 0.7F) {
            return 0;
        }
        return 0.25F * (float) Math.exp(-7 * t) * Math.abs((float) Math.cos(t * 11));
    }

    /** How much a piece struck at this client time is still squashed (1 just struck .. 0 settled). */
    static float squash(long struckAt) {
        float t = (System.currentTimeMillis() - struckAt) / 1000F;
        return struckAt == 0 || t > 0.5F ? 0 : (float) Math.exp(-t * 14);
    }

    public static final class PiecesState extends BlockEntityRenderState {
        final List<ItemStackRenderState> items = new ArrayList<>();
        final List<Float> drops = new ArrayList<>();
        Direction facing = Direction.NORTH;
        float squash;
        /** The forge bed's top, in pixels (the pieces lie on it). */
        float bedTop = 8;
        /** How many pieces lie heaped. */
        int count = 1;
        /** A bench's shelf: what lies on each place, and how high it still bounces. */
        final java.util.List<ItemStackRenderState> shelf = new java.util.ArrayList<>();
        final java.util.List<Float> shelfDrops = new java.util.ArrayList<>();
        /** The place of a bench under the station cursor (-1 none). */
        int hover = -1;
        boolean marked;
        float markX;
        float markZ;
        float markAngle;
    }

    /** The pieces lying on the coals, one in each quarter, dropping in when laid. */
    public static final class ForgeRenderer implements BlockEntityRenderer<ForgeBlockEntity, PiecesState> {
        private final ItemModelResolver resolver;

        public ForgeRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(ForgeBlockEntity forge, PiecesState state, float partialTicks, Vec3 camera,
                ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(forge, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            int seed = (int) forge.getBlockPos().asLong();
            state.bedTop = 8 + forge.getBlockState().getValue(net.picklejar.ignemadferrum.smithing.ForgeBlock.FILL);
            for (int i = 0; i < ForgeBlockEntity.SLOTS; i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, forge.pieces().get(i), ItemDisplayContext.FIXED, forge.getLevel(), null, seed + i);
                state.items.add(item);
                state.drops.add(drop(forge.laidAt[i]));
            }
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            for (int i = 0; i < state.items.size(); i++) {
                ItemStackRenderState item = state.items.get(i);
                if (item.isEmpty()) {
                    continue;
                }
                pose.pushPose();
                pose.translate(0.3 + (i % 2) * 0.4, (state.bedTop + 0.6) / 16.0 + state.drops.get(i), 0.3 + (i / 2) * 0.4);
                pose.mulPose(Axis.YP.rotationDegrees(i * 70));
                if (item.usesBlockLight()) {
                    pose.translate(0, 0.1, 0);                 // a thing in 3D (a crucible) stands up
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));  // a flat thing lies down
                }
                pose.scale(0.32F, 0.32F, 0.32F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    /** The parts lying on the assembly bench in a row along both its halves, dropping in when laid. */
    public static final class BenchRenderer implements BlockEntityRenderer<net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity, PiecesState> {
        private final ItemModelResolver resolver;

        public BenchRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity bench, PiecesState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(bench, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            state.facing = bench.getBlockState().getValue(net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock.FACING);
            state.hover = bench.getBlockPos().equals(StationView.station()) ? StationView.hoveredPlace : -1;
            int seed = (int) bench.getBlockPos().asLong();
            for (int i = 0; i < bench.parts().size(); i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, bench.parts().get(i), ItemDisplayContext.FIXED, bench.getLevel(), null, seed + i);
                state.items.add(item);
                state.drops.add(drop(bench.laidAt[i]));
            }
            // the shelf under the top: what lies on each of its twelve places
            state.shelf.clear();
            state.shelfDrops.clear();
            for (int i = 0; i < bench.shelf().size(); i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, bench.shelf().get(i), ItemDisplayContext.FIXED, bench.getLevel(), null, seed + 100 + i);
                state.shelf.add(item);
                state.shelfDrops.add(drop(bench.shelvedAt[i]));
            }
        }

        @Override
        public net.minecraft.world.phys.AABB getRenderBoundingBox(net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity bench) {
            return new net.minecraft.world.phys.AABB(bench.getBlockPos()).inflate(1.0);
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            // along the bench: from this half towards the other (to the right of one facing it)
            Direction along = state.facing.getCounterClockWise();
            if (state.hover >= 0) {
                // the place under the station cursor, softly lit
                double o = 1.0;                                // the middle of the right half (the left is a workbench)
                float cx = (float) (0.5 + along.getStepX() * o);
                float cz = (float) (0.5 + along.getStepZ() * o);
                float h = 0.32F;
                float y = 16.05F / 16;
                collector.submitCustomGeometry(pose, net.minecraft.client.renderer.rendertype.RenderTypes.lightning(), (p, buffer) -> {
                    buffer.addVertex(p, cx - h, y, cz - h).setColor(255, 240, 200, 70);
                    buffer.addVertex(p, cx - h, y, cz + h).setColor(255, 240, 200, 70);
                    buffer.addVertex(p, cx + h, y, cz + h).setColor(255, 240, 200, 70);
                    buffer.addVertex(p, cx + h, y, cz - h).setColor(255, 240, 200, 70);
                });
            }
            for (int i = 0; i < state.items.size(); i++) {
                ItemStackRenderState item = state.items.get(i);
                if (item.isEmpty()) {
                    continue;
                }
                double offset = 1.0;                           // the piece lies in the middle of the right half
                pose.pushPose();
                pose.translate(0.5 + along.getStepX() * offset, 16.1 / 16.0 + state.drops.get(i), 0.5 + along.getStepZ() * offset);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
                if (item.usesBlockLight()) {
                    pose.translate(0, 0.1, 0);                 // a thing in 3D (a crucible) stands up
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));  // a flat thing lies down
                }
                pose.scale(0.75F, 0.75F, 0.75F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            // things on the shelf, side by side along it, lying on the board (a little askew, as things put down are)
            for (int i = 0; i < state.shelf.size(); i++) {
                ItemStackRenderState item = state.shelf.get(i);
                if (item.isEmpty()) {
                    continue;
                }
                double offset = -0.5 + (i + 0.5) * (2.0 / state.shelf.size());
                pose.pushPose();
                pose.translate(0.5 + along.getStepX() * offset, 4.15 / 16.0 + state.shelfDrops.get(i), 0.5 + along.getStepZ() * offset);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + (i % 3 - 1) * 9));
                if (item.usesBlockLight()) {
                    pose.translate(0, 0.06, 0);
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                }
                pose.scale(0.3F, 0.3F, 0.3F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    /**
     * The piece lying on the anvil's face: it drops in when laid, squashes under each blow and springs back, and the
     * spot where the next blow should fall glows on it as a small ring.
     */
    public static final class AnvilRenderer implements BlockEntityRenderer<AnvilBlockEntity, PiecesState> {
        private static final float FACE = 16.3F / 16;
        /** Where the pieces of a heap lie (blocks from the middle). */
        private static final double[][] PILE = {{0, 0}, {0.06, -0.05}, {-0.06, 0.04}, {0.02, 0.07}};
        private final ItemModelResolver resolver;

        public AnvilRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(AnvilBlockEntity anvil, PiecesState state, float partialTicks, Vec3 camera,
                ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(anvil, state, partialTicks, camera, breakProgress);
            state.items.clear();
            // what lies on the piece to be welded in (a plate on the ingot, nuggets on a blade): shown on top of it
            state.shelf.clear();
            if (!anvil.extra().isEmpty()) {
                ItemStackRenderState extra = new ItemStackRenderState();
                resolver.updateForTopItem(extra, anvil.extra(), ItemDisplayContext.FIXED, anvil.getLevel(), null, 7);
                state.shelf.add(extra);
            }
            state.drops.clear();
            state.facing = anvil.getBlockState().getValue(AnvilBlock.FACING);
            ItemStackRenderState item = new ItemStackRenderState();
            resolver.updateForTopItem(item, anvil.piece(), ItemDisplayContext.FIXED, anvil.getLevel(), null, 0);
            state.items.add(item);
            state.drops.add(drop(anvil.laidAt));
            state.squash = squash(anvil.struckAt);
            state.count = Math.min(4, anvil.piece().getCount());
            state.marked = !anvil.piece().isEmpty() && net.picklejar.ignemadferrum.smithing.Heat.burns(anvil.piece(), Smithing.clientNow);
            state.markX = anvil.markX();
            state.markZ = anvil.markZ();
            state.markAngle = anvil.markAngle();
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            ItemStackRenderState item = state.items.isEmpty() ? null : state.items.get(0);
            if (item == null || item.isEmpty()) {
                return;
            }
            float s = state.squash;
            // a heap (blooms laid one on another to be welded): each piece seen, a little shifted and turned
            for (int n = 0; n < state.count; n++) {
                pose.pushPose();
                pose.translate(0.5 + PILE[n % PILE.length][0], FACE + state.drops.get(0) + s * 0.02 + n * 0.03,
                        0.5 + PILE[n % PILE.length][1]);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 90 + n * 47));   // along the anvil face
                pose.mulPose(Axis.XP.rotationDegrees(90));
                // flattened and spread by the blow, then springing back
                pose.scale(0.4F * (1 + 0.22F * s), 0.4F * (1 + 0.22F * s), 0.4F * (1 - 0.55F * s));
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            if (!state.shelf.isEmpty()) {
                pose.pushPose();
                pose.translate(0.5, FACE + 0.035 * (state.count + 1), 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 90 + 25));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.36F, 0.36F, 0.36F);
                state.shelf.get(0).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            if (state.marked && state.drops.get(0) == 0) {
                mark(state, pose, collector);
            }
        }

        /** The mark: a small white ring with a dot in it on the spot to strike, softly breathing. */
        private static void mark(PiecesState state, PoseStack pose, SubmitNodeCollector collector) {
            float pulse = (float) Math.sin(System.currentTimeMillis() / 180.0);
            int alpha = (int) (150 + 60 * pulse);
            float radius = AnvilBlockEntity.MARK_RADIUS * (1 + 0.12F * pulse);
            float ring = 0.012F;
            float y = FACE + 0.04F;
            float cx = 0.5F + state.markX;
            float cz = 0.5F + state.markZ;
            collector.submitCustomGeometry(pose, net.minecraft.client.renderer.rendertype.RenderTypes.lightning(), (p, buffer) -> {
                int segments = 16;
                for (int s = 0; s < segments; s++) {
                    double a = 2 * Math.PI * s / segments;
                    double b = 2 * Math.PI * (s + 1) / segments;
                    float ix = cx + (float) Math.cos(a) * (radius - ring);
                    float iz = cz + (float) Math.sin(a) * (radius - ring);
                    float ox = cx + (float) Math.cos(a) * (radius + ring);
                    float oz = cz + (float) Math.sin(a) * (radius + ring);
                    float jx = cx + (float) Math.cos(b) * (radius - ring);
                    float jz = cz + (float) Math.sin(b) * (radius - ring);
                    float px = cx + (float) Math.cos(b) * (radius + ring);
                    float pz = cz + (float) Math.sin(b) * (radius + ring);
                    quad(buffer, p, ix, iz, ox, oz, px, pz, jx, jz, y, alpha);
                }
                float d = 0.012F;                                  // the dot in the middle
                quad(buffer, p, cx - d, cz - d, cx + d, cz - d, cx + d, cz + d, cx - d, cz + d, y, alpha);
            });
        }

        /** A flat white quad, both faces. */
        private static void quad(com.mojang.blaze3d.vertex.VertexConsumer buffer, PoseStack.Pose p, float ax, float az, float bx, float bz,
                float cx, float cz, float dx, float dz, float y, int alpha) {
            buffer.addVertex(p, ax, y, az).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, bx, y, bz).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, cx, y, cz).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, dx, y, dz).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, dx, y, dz).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, cx, y, cz).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, bx, y, bz).setColor(255, 255, 255, alpha);
            buffer.addVertex(p, ax, y, az).setColor(255, 255, 255, alpha);
        }
    }

    /**
     * The bloomery's charge seen piled on the top of its flue, layer by layer, charcoal and ore turn about (as
     * Hands-On Delight piles a station's layers), so how much is in it shows.
     */
    public static final class BloomeryRenderer implements BlockEntityRenderer<net.picklejar.ignemadferrum.smithing.BloomeryBlockEntity, PiecesState> {
        private static final float TOP = 23.1F / 16;
        private static final double[][] CELLS = {{-0.09, -0.09}, {0.09, 0.08}, {0.08, -0.09}, {-0.08, 0.09}};
        private final ItemModelResolver resolver;

        public BloomeryRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(net.picklejar.ignemadferrum.smithing.BloomeryBlockEntity bloomery, PiecesState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(bloomery, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            if (bloomery.getBlockState().getValue(net.picklejar.ignemadferrum.smithing.BloomeryBlock.STAGE) == 2) {
                return;                                        // done: what is in it has become blooms
            }
            java.util.List<ItemStack> ore = new ArrayList<>();
            for (ItemStack stack : bloomery.ore()) {
                if (!stack.isEmpty()) {
                    ore.add(stack);
                }
            }
            int coal = Math.min(bloomery.charcoal(), 8);
            ItemStack charcoal = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("charcoal")));
            int seed = (int) bloomery.getBlockPos().asLong();
            for (int i = 0; i < Math.max(ore.size(), coal); i++) {
                for (ItemStack stack : new ItemStack[] {i < coal ? charcoal : ItemStack.EMPTY, i < ore.size() ? ore.get(i) : ItemStack.EMPTY}) {
                    if (stack.isEmpty()) {
                        continue;
                    }
                    ItemStackRenderState item = new ItemStackRenderState();
                    resolver.updateForTopItem(item, stack, ItemDisplayContext.FIXED, bloomery.getLevel(), null, seed + state.items.size());
                    state.items.add(item);
                }
            }
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            for (int k = 0; k < state.items.size(); k++) {
                double[] cell = CELLS[k % CELLS.length];
                pose.pushPose();
                pose.translate(0.5 + cell[0], TOP + (k / CELLS.length) * 0.035, 0.5 + cell[1]);
                pose.mulPose(Axis.YP.rotationDegrees(k * 53));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.24F, 0.24F, 0.24F);
                state.items.get(k).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    /** The ingot set in a clay mould, glowing as it cools (the heat glows by itself), poured in with a settle. */
    public static final class MouldRenderer implements BlockEntityRenderer<net.picklejar.ignemadferrum.smithing.MouldBlockEntity, PiecesState> {
        private final ItemModelResolver resolver;

        public MouldRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(net.picklejar.ignemadferrum.smithing.MouldBlockEntity mould, PiecesState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(mould, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            ItemStackRenderState item = new ItemStackRenderState();
            resolver.updateForTopItem(item, mould.ingot(), ItemDisplayContext.FIXED, mould.getLevel(), null, 0);
            state.items.add(item);
            state.drops.add(drop(mould.laidAt) * 0.3F);
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            ItemStackRenderState item = state.items.isEmpty() ? null : state.items.get(0);
            if (item == null || item.isEmpty()) {
                return;
            }
            pose.pushPose();
            pose.translate(0.5, 1.3 / 16.0 + state.drops.get(0), 0.5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.42F, 0.42F, 0.42F);
            item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
