package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.HammerStrikeC2S;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity;
import net.picklejar.ignemadferrum.smithing.BloomeryBlock;
import net.picklejar.ignemadferrum.smithing.BloomeryBlockEntity;
import net.picklejar.ignemadferrum.smithing.FiberRackBlock;
import net.picklejar.ignemadferrum.smithing.FiberRackBlockEntity;
import net.picklejar.ignemadferrum.smithing.ForgeBlock;
import net.picklejar.ignemadferrum.smithing.ForgeBlockEntity;
import net.picklejar.ignemadferrum.smithing.ModularTools;
import net.picklejar.ignemadferrum.smithing.Hammers;
import net.picklejar.ignemadferrum.smithing.Heat;
import net.picklejar.ignemadferrum.smithing.MouldBlockEntity;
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
        event.registerBlockEntityRenderer(Smithing.FIBER_RACK_ENTITY.get(), FiberRackRenderer::new);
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


    // hammer left click = blow not mining, tell server
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()
                && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && Hammers.is(event.getEntity().getMainHandItem())) {
            ClientPacketDistributor.sendToServer(
                    strike(event.getPos()));
        }
    }

    // aimed at where the crosshair hits
    private static HammerStrikeC2S strike(BlockPos pos) {
        var hit = Minecraft.getInstance().hitResult;
        Vec3 at = hit != null ? hit.getLocation() : Vec3.atCenterOf(pos);
        // from the camera, not the eyes (leaning moves it) to the anvil face, so it lands where you see the mark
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
        return new HammerStrikeC2S(pos, at.x, at.y, at.z);
    }

    public static void onTooltip(ItemTooltipEvent event) {
        if (ModularTools.isPlain(event.getItemStack())) {
            ModularTools.describeParts(event.getItemStack(), event.getToolTip()::add);
        }
        if (!(event.getItemStack().getItem() instanceof TongsItem)) {
            Smithing.describe(event.getItemStack(), event.getToolTip()::add, event.getFlags().isAdvanced());
        }
    }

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

    // the feel like hands-on delight: stuff drops and bounces, struck piece squashes back, glowing mark

    // bounce height for something laid at this time
    static float drop(long laidAt) {
        float t = (System.currentTimeMillis() - laidAt) / 1000F;
        if (laidAt == 0 || t > 0.7F) {
            return 0;
        }
        return 0.25F * (float) Math.exp(-7 * t) * Math.abs((float) Math.cos(t * 11));
    }

    // squash 1 just hit .. 0
    static float squash(long struckAt) {
        float t = (System.currentTimeMillis() - struckAt) / 1000F;
        return struckAt == 0 || t > 0.5F ? 0 : (float) Math.exp(-t * 14);
    }

    public static final class PiecesState extends BlockEntityRenderState {
        final List<ItemStackRenderState> items = new ArrayList<>();
        final List<Float> drops = new ArrayList<>();
        Direction facing = Direction.NORTH;
        float squash;
        // forge bed top px
        float bedTop = 8;
        int count = 1;
        // bench shelf: what's on each spot and bounce
        final List<ItemStackRenderState> shelf = new ArrayList<>();
        final List<Float> shelfDrops = new ArrayList<>();
        // spot under cursor, -1 none
        int hover = -1;
        boolean marked;
        float markX;
        float markZ;
        float markAngle;
    }

    // pieces on the coals, one per quarter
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
            state.bedTop = 8 + forge.getBlockState().getValue(ForgeBlock.FILL);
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
                    pose.translate(0, 0.1, 0);  // 3d thing stands up
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));  // flat thing lies down
                }
                pose.scale(0.32F, 0.32F, 0.32F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    // parts on the bench in a row along both halves
    public static final class BenchRenderer implements BlockEntityRenderer<AssemblyBenchBlockEntity, PiecesState> {
        private final ItemModelResolver resolver;

        public BenchRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(AssemblyBenchBlockEntity bench, PiecesState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(bench, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            state.facing = bench.getBlockState().getValue(AssemblyBenchBlock.FACING);
            state.hover = bench.getBlockPos().equals(StationView.station()) ? StationView.hoveredPlace : -1;
            int seed = (int) bench.getBlockPos().asLong();
            for (int i = 0; i < bench.parts().size(); i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, bench.parts().get(i), ItemDisplayContext.FIXED, bench.getLevel(), null, seed + i);
                state.items.add(item);
                state.drops.add(drop(bench.laidAt[i]));
            }
            // shelf, 12 spots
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
        public AABB getRenderBoundingBox(AssemblyBenchBlockEntity bench) {
            return new AABB(bench.getBlockPos()).inflate(1.0);
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            // from this half to the other (right when facing)
            Direction along = state.facing.getCounterClockWise();
            if (state.hover >= 0) {
                // spot under cursor, lit a bit
                double o = 1.0;  // right half middle (left is workbench)
                float cx = (float) (0.5 + along.getStepX() * o);
                float cz = (float) (0.5 + along.getStepZ() * o);
                float h = 0.32F;
                float y = 16.05F / 16;
                collector.submitCustomGeometry(pose, RenderTypes.lightning(), (p, buffer) -> {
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
                double offset = 1.0;
                pose.pushPose();
                pose.translate(0.5 + along.getStepX() * offset, 16.1 / 16.0 + state.drops.get(i), 0.5 + along.getStepZ() * offset);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
                if (item.usesBlockLight()) {
                    pose.translate(0, 0.1, 0);  // 3d thing stands up
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));  // flat lies down
                }
                pose.scale(0.75F, 0.75F, 0.75F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            // shelf stuff side by side, a bit askew like stuff people put down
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

    // piece on the anvil: drops in, squashes per blow and springs back, next spot glows as a ring
    public static final class AnvilRenderer implements BlockEntityRenderer<AnvilBlockEntity, PiecesState> {
        private static final float FACE = 16.3F / 16;
        // heap positions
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
            // what's to be welded in (plate on ingot, nuggets on blade) on top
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
            state.marked = !anvil.piece().isEmpty() && Heat.burns(anvil.piece(), Smithing.clientNow);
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
            // heap of blooms, each a bit shifted and turned
            for (int n = 0; n < state.count; n++) {
                pose.pushPose();
                pose.translate(0.5 + PILE[n % PILE.length][0], FACE + state.drops.get(0) + s * 0.02 + n * 0.03,
                        0.5 + PILE[n % PILE.length][1]);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 90 + n * 47));  // along the anvil
                pose.mulPose(Axis.XP.rotationDegrees(90));
                // squash then spring back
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

        // mark: white ring with a dot, breathing
        private static void mark(PiecesState state, PoseStack pose, SubmitNodeCollector collector) {
            float pulse = (float) Math.sin(System.currentTimeMillis() / 180.0);
            int alpha = (int) (150 + 60 * pulse);
            float radius = AnvilBlockEntity.MARK_RADIUS * (1 + 0.12F * pulse);
            float ring = 0.012F;
            float y = FACE + 0.04F;
            float cx = 0.5F + state.markX;
            float cz = 0.5F + state.markZ;
            collector.submitCustomGeometry(pose, RenderTypes.lightning(), (p, buffer) -> {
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
                float d = 0.012F;  // dot
                quad(buffer, p, cx - d, cz - d, cx + d, cz - d, cx + d, cz + d, cx - d, cz + d, y, alpha);
            });
        }

        // flat white quad both faces
        private static void quad(VertexConsumer buffer, PoseStack.Pose p, float ax, float az, float bx, float bz,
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

    // bloomery charge piled on the flue top, charcoal and ore in turns, so you see how much
    public static final class BloomeryRenderer implements BlockEntityRenderer<BloomeryBlockEntity, PiecesState> {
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
        public void extractRenderState(BloomeryBlockEntity bloomery, PiecesState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(bloomery, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            if (bloomery.getBlockState().getValue(BloomeryBlock.STAGE) == 2) {
                return;  // done, its blooms now
            }
            List<ItemStack> ore = new ArrayList<>();
            for (ItemStack stack : bloomery.ore()) {
                if (!stack.isEmpty()) {
                    ore.add(stack);
                }
            }
            int coal = Math.min(bloomery.charcoal(), 8);
            ItemStack charcoal = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("charcoal")));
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

    // ingot in the clay mould glowing while it cools
    // drying rack: fiber bunch per peg flat on the wall, swings a bit when hung
    public static final class FiberRackRenderer implements BlockEntityRenderer<FiberRackBlockEntity, PiecesState> {
        private static final double[] PEG_X = {3.5 / 16, 8 / 16.0, 12.5 / 16};
        private final ItemModelResolver resolver;

        public FiberRackRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(FiberRackBlockEntity rack, PiecesState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(rack, state, partialTicks, camera, breakProgress);
            state.items.clear();
            state.drops.clear();
            state.facing = rack.getBlockState().getValue(FiberRackBlock.FACING);
            for (int i = 0; i < FiberRackBlockEntity.PEGS; i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, rack.hung().get(i), ItemDisplayContext.FIXED, rack.getLevel(), null, i);
                state.items.add(item);
                state.drops.add(drop(rack.hungAt[i]));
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
                pose.translate(0.5, 0, 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 180));  // front to us
                pose.translate(PEG_X[i] - 0.5, 8.5 / 16.0, 0.5 - 2.6 / 16.0);
                pose.mulPose(Axis.ZP.rotationDegrees(state.drops.get(i) * 120 + (i - 1) * 6));  // swing when just hung
                pose.scale(0.42F, 0.42F, 0.42F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    public static final class MouldRenderer implements BlockEntityRenderer<MouldBlockEntity, PiecesState> {
        private final ItemModelResolver resolver;

        public MouldRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public PiecesState createRenderState() {
            return new PiecesState();
        }

        @Override
        public void extractRenderState(MouldBlockEntity mould, PiecesState state, float partialTicks,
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
