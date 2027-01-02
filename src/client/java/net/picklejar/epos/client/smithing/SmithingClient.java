package net.picklejar.epos.client.smithing;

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
import net.minecraft.core.component.DataComponents;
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
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.HandSize;
import net.picklejar.epos.client.StillItems;
import net.picklejar.epos.client.PaperUi;
import net.picklejar.epos.network.HammerStrikeC2S;
import net.picklejar.epos.smithing.AnvilBlock;
import net.picklejar.epos.smithing.AnvilBlockEntity;
import net.picklejar.epos.smithing.AssemblyBenchBlock;
import net.picklejar.epos.smithing.AssemblyBenchBlockEntity;
import net.picklejar.epos.smithing.BloomeryBlock;
import net.picklejar.epos.smithing.BloomeryBlockEntity;
import net.picklejar.epos.smithing.FiberRackBlock;
import net.picklejar.epos.smithing.FiberRackBlockEntity;
import net.picklejar.epos.smithing.ForgeBlock;
import net.picklejar.epos.smithing.ForgeBlockEntity;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Hammers;
import net.picklejar.epos.smithing.Heat;
import net.picklejar.epos.smithing.Forging;
import net.picklejar.epos.smithing.Metals;
import net.picklejar.epos.smithing.MouldBlockEntity;
import net.picklejar.epos.smithing.Shaping;
import net.picklejar.epos.smithing.Smithing;
import net.picklejar.epos.smithing.TongsItem;
import org.jspecify.annotations.Nullable;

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
        event.registerBlockEntityRenderer(net.picklejar.epos.furniture.Furniture.STAND_ENTITY.get(), net.picklejar.epos.client.StandRenderer::new);
        event.registerBlockEntityRenderer(net.picklejar.epos.furniture.Furniture.SHELF_ENTITY.get(), net.picklejar.epos.client.ShelfRenderer::new);
        event.registerBlockEntityRenderer(net.picklejar.epos.furniture.LyingItems.ENTITY.get(), net.picklejar.epos.client.LyingItemsRenderer::new);
        net.picklejar.epos.client.SignItemRenderer.register(event);
    }

    public static void registerProperties(RegisterConditionalItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "crucible_filled"), Filled.MAP_CODEC);
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "pole"), Pole.MAP_CODEC);
        event.register(Identifier.fromNamespaceAndPath(Epos.MODID, "blade"), Blade.MAP_CODEC);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            Smithing.clientNow = level.getGameTime();
        }
    }

    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()
                && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && Hammers.is(event.getEntity().getMainHandItem())) {
            if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof AnvilBlock) {
                StationView.enter(event.getPos());
            } else {
                var hit = Minecraft.getInstance().hitResult;
                ClientPacketDistributor.sendToServer(strike(event.getPos(), hit != null ? hit.getLocation() : Vec3.atCenterOf(event.getPos())));
            }
        }
    }

    static void strikeAtCursor(BlockPos pos) {
        Vec3 at = StationView.face(0.25);
        if (at != null && Hammers.is(Minecraft.getInstance().player.getMainHandItem())) {
            HammerHand.aimed(at);
            ClientPacketDistributor.sendToServer(strike(pos, at));
        }
    }

    private static HammerStrikeC2S strike(BlockPos pos, Vec3 at) {
        Vec3 from = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        float markX = 0;
        float markZ = 0;
        if (Minecraft.getInstance().level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) {
            markX = anvil.markX();
            markZ = anvil.markZ();
            var mark = AnvilMark.last(anvil);
            if (mark != null && mark.seedX() == markX && mark.seedZ() == markZ) {
                double fall = from.y - (pos.getY() + mark.y());
                double k = fall > 0.1 ? (from.y - at.y) / fall : 1;
                markX = (float) (from.x + (pos.getX() + 0.5 + mark.x() - from.x) * k - pos.getX() - 0.5);
                markZ = (float) (from.z + (pos.getZ() + 0.5 + mark.z() - from.z) * k - pos.getZ() - 0.5);
            }
        }
        var mc = Minecraft.getInstance();
        return new HammerStrikeC2S(pos, at.x, at.y, at.z, markX, markZ, mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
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

    public record Pole() implements ConditionalItemModelProperty {
        public static final MapCodec<Pole> MAP_CODEC = MapCodec.unit(new Pole());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            return ModularTools.isPole(stack);
        }

        @Override
        public MapCodec<Pole> type() {
            return MAP_CODEC;
        }
    }

    public record Blade() implements ConditionalItemModelProperty {
        public static final MapCodec<Blade> MAP_CODEC = MapCodec.unit(new Blade());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            return ModularTools.isBlade(stack);
        }

        @Override
        public MapCodec<Blade> type() {
            return MAP_CODEC;
        }
    }

    static float drop(long laidAt) {
        float t = (System.currentTimeMillis() - laidAt) / 1000F;
        if (laidAt == 0 || t > 0.7F) {
            return 0;
        }
        return 0.25F * (float) Math.exp(-7 * t) * Math.abs((float) Math.cos(t * 11));
    }

    static float squash(long struckAt) {
        float t = (System.currentTimeMillis() - struckAt) / 1000F;
        return struckAt == 0 || t > 0.5F ? 0 : (float) Math.exp(-t * 14);
    }

    public static final class PiecesState extends BlockEntityRenderState {
        final List<ItemStackRenderState> items = new ArrayList<>();
        final List<Float> drops = new ArrayList<>();
        Direction facing = Direction.NORTH;
        float squash;
        float bedTop = 8;
        double offX;
        double offZ;
        int count = 1;
        final List<ItemStackRenderState> shelf = new ArrayList<>();
        final List<Float> shelfDrops = new ArrayList<>();
        int hover = -1;
        boolean marked;
        BenchScene.Stage stage;
        float markX;
        float markZ;
        float markY;
        float markRadius;
        List<float[]> later = List.of();
        float wave;
        float turn;
        AnvilGrip grip;
        ItemStackRenderState tongs;
        org.joml.Matrix4f move = new org.joml.Matrix4f();
        int flash;
        float fades;
        float struckX;
        float struckZ;
        boolean unfit;
        float layers = 1;
        boolean loose;
        int laid;
    }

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
                    pose.translate(0, 0.1, 0);
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                }
                pose.scale(0.32F, 0.32F, 0.32F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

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
            boolean here = StationView.working() && bench.getBlockPos().equals(StationView.station());
            state.hover = !here || !bench.piece().isEmpty() && !StationTray.lifted(bench.getBlockPos()) ? -1
                    : !StationTray.offering() ? here && !StationTray.ready().isEmpty() ? 1 : 0 : StationView.hoveredPlace >= 0 ? 2 : 1;
            int seed = (int) bench.getBlockPos().asLong();
            for (int i = 0; i < bench.parts().size(); i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, StationTray.lifted(bench.getBlockPos()) ? ItemStack.EMPTY : bench.parts().get(i), ItemDisplayContext.FIXED, bench.getLevel(), null, seed + i);
                state.items.add(item);
                state.drops.add(drop(bench.laidAt[i]));
            }
            state.stage = BenchScene.stage(bench, resolver);
            if (state.stage != null) {
                state.items.clear();
                state.drops.clear();
            }
            ItemStack ready = here ? StationTray.ready() : ItemStack.EMPTY;
            if (!ready.isEmpty()) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, ready, ItemDisplayContext.FIXED, bench.getLevel(), null, seed);
                state.items.add(item);
                state.drops.add(0.14F + 0.02F * (float) Math.sin(System.currentTimeMillis() / 300.0));
            }
            state.shelf.clear();
            state.shelfDrops.clear();
            for (int i = 0; i < bench.shelf().size(); i++) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, bench.shelf().get(i), ItemDisplayContext.FIXED, bench.getLevel(), null, seed + 100 + i);
                HandSize.fit(item, bench.shelf().get(i), bench.getLevel(), 0.5F, true);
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
            Direction along = state.facing.getCounterClockWise();
            if (state.hover >= 0) {
                float cx = 0.5F + along.getStepX();
                float cz = 0.5F + along.getStepZ();
                float pulse = state.hover == 1 ? 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 180.0) : 0;
                float size = state.hover == 2 ? 0.40F : 0.36F + 0.02F * pulse;
                int ink = PaperUi.accent() & 0xFFFFFF;
                int line = state.hover == 0 ? 0x90 : 0xE0;
                int fill = state.hover == 2 ? 0x70 : state.hover == 1 ? 0x28 + (int) (0x20 * pulse) : 0x14;
                collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (p, buffer) -> {
                    diamond(buffer, p, cx, cz, 0, size - 0.03F, fill << 24 | ink);
                    diamond(buffer, p, cx, cz, size - 0.03F, size, line << 24 | ink);
                    diamond(buffer, p, cx, cz, size - 0.065F, size - 0.055F, line << 24 | ink);
                });
            }
            for (int i = 0; i < state.items.size(); i++) {
                ItemStackRenderState item = state.items.get(i);
                if (item.isEmpty()) {
                    continue;
                }
                pose.pushPose();
                place(state, item, pose, state.drops.get(i));
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            if (state.stage != null) {
                pose.pushPose();
                pose.translate(0.5 + along.getStepX(), 16.1 / 16.0, 0.5 + along.getStepZ());
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
                BenchScene.submit(state.stage, pose, collector, state.lightCoords);
                for (BenchScene.Ring ring : state.stage.rings()) {
                    AnvilRenderer.ring(pose, collector, ring.at().x, ring.at().z, ring.at().y, ring.radius(), ring.alpha(), ring.colour());
                }
                pose.popPose();
            }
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
                    pose.translate(0, 0.1, 0);
                } else {
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                }
                pose.scale(0.5F, 0.5F, 0.5F);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }

        private static void place(PiecesState state, ItemStackRenderState item, PoseStack pose, float drop) {
            Direction along = state.facing.getCounterClockWise();
            pose.translate(0.5 + along.getStepX(), 16.1 / 16.0 + drop, 0.5 + along.getStepZ());
            pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
            if (item.usesBlockLight()) {
                pose.translate(0, 0.1, 0);
            } else {
                pose.mulPose(Axis.XP.rotationDegrees(90));
            }
            pose.scale(0.75F, 0.75F, 0.75F);
        }
    }

    private static void diamond(VertexConsumer buffer, PoseStack.Pose p, float cx, float cz, float inner, float outer, int colour) {
        float y = 16.06F / 16;
        int[][] tips = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int i = 0; i < 4; i++) {
            int[] a = tips[i];
            int[] b = tips[(i + 1) % 4];
            buffer.addVertex(p, cx + a[0] * inner, y, cz + a[1] * inner).setColor(colour);
            buffer.addVertex(p, cx + a[0] * outer, y, cz + a[1] * outer).setColor(colour);
            buffer.addVertex(p, cx + b[0] * outer, y, cz + b[1] * outer).setColor(colour);
            buffer.addVertex(p, cx + b[0] * inner, y, cz + b[1] * inner).setColor(colour);
        }
    }

    public static final class AnvilRenderer implements BlockEntityRenderer<AnvilBlockEntity, PiecesState> {
        static final float FACE = 16.3F / 16;
        private static final float STEP = 0.026F;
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
            state.shelf.clear();
            if (!anvil.extra().isEmpty()) {
                ItemStackRenderState extra = new ItemStackRenderState();
                resolver.updateForTopItem(extra, anvil.extra(), ItemDisplayContext.FIXED, anvil.getLevel(), null, 7);
                state.shelf.add(extra);
            }
            state.drops.clear();
            state.facing = anvil.getBlockState().getValue(AnvilBlock.FACING);
            double[] centre = anvil.centre();
            state.offX = centre[0];
            state.offZ = centre[1];
            ItemStackRenderState item = new ItemStackRenderState();
            resolver.updateForTopItem(item, anvil.piece(), ItemDisplayContext.FIXED, anvil.getLevel(), null, 0);
            state.items.add(item);
            state.drops.add(drop(anvil.laidAt));
            state.squash = squash(anvil.struckAt);
            state.layers = Shaping.shown(anvil.piece());
            state.loose = anvil.piece().getCount() > 1;
            state.count = layers(state.layers);
            state.laid = anvil.extra().isEmpty() ? 0 : Math.min(3, anvil.extra().getCount());
            state.marked = !anvil.piece().isEmpty() && Heat.burns(anvil.piece(), Smithing.clientNow);
            ItemStack tongs = AnvilGrip.tongs(anvil);
            state.turn = 0;
            state.grip = null;
            state.tongs = null;
            if (!tongs.isEmpty() && state.drops.get(0) == 0) {
                PoseStack placed = new PoseStack();
                place(state, placed, 0, 0);
                state.grip = AnvilGrip.of(anvil, item, placed.last(), state.layers, state.loose, 90 - state.facing.toYRot());
                state.turn = state.grip.turn();
                state.tongs = new ItemStackRenderState();
                resolver.updateForTopItem(state.tongs, tongs, ItemDisplayContext.NONE, anvil.getLevel(), null, 0);
            }
            state.move = AnvilGrip.moved(state.grip, FACE, anvil.struckAt);
            if (state.marked && state.drops.get(0) == 0) {
                PoseStack placed = new PoseStack();
                place(state, placed, 0, 0);
                var mark = AnvilMark.of(anvil, item, placed.last(), FACE + 0.04F + STEP * (state.count + state.laid - 1), 0.01F + STEP * (state.count + state.laid - 1), state.turn);
                state.markX = mark.x();
                state.markZ = mark.z();
                state.markY = mark.y();
                state.markRadius = anvil.target().spec().radius();
                state.later = mark.later();
                var mc = Minecraft.getInstance();
                double time = mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
                state.wave = Forging.wave(time, anvil.markX(), anvil.markZ(), mc.player == null ? 0 : Forging.skill(mc.player));
                state.fades = (System.currentTimeMillis() - anvil.struckAt) / 450F;
                state.flash = state.fades < 1 ? anvil.flash : 0;
                var struck = AnvilMark.struck(anvil);
                state.struckX = struck == null ? mark.x() : struck.x();
                state.struckZ = struck == null ? mark.z() : struck.z();
                var metal = Metals.of(anvil.piece());
                float heat = Heat.of(anvil.piece(), Smithing.clientNow);
                state.unfit = metal != null && (heat < metal.workMin() || heat > metal.workMax());
            }
        }

        @Override
        public void submit(PiecesState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            ItemStackRenderState item = state.items.isEmpty() ? null : state.items.get(0);
            if (item == null || item.isEmpty()) {
                return;
            }
            pose.pushPose();
            pose.mulPose(state.move);
            if (state.grip != null) {
                pose.pushPose();
                state.grip.place(pose, FACE + STEP * (state.count - 1) / 2);
                state.tongs.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            for (int n = 0; n < state.count; n++) {
                pose.pushPose();
                place(state, pose, n, state.squash);
                item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            for (int n = 0; n < state.laid; n++) {
                double[] off = PILE[(n + 1) % PILE.length];
                pose.pushPose();
                pose.translate(0.5 + state.offX + off[0], FACE + STEP * (state.count + n), 0.5 + state.offZ + off[1]);
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 90 + (n + 1) * 47));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.4F, 0.4F, 0.4F);
                state.shelf.get(0).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            if (state.marked && state.drops.get(0) == 0) {
                mark(state, pose, collector);
            }
            pose.popPose();
        }

        private static int layers(float amount) {
            int whole = (int) (amount + 0.02F);
            return Math.clamp(whole + (amount - whole > 0.02F ? 1 : 0), 1, 4);
        }

        private static void place(PiecesState state, PoseStack pose, int n, float s) {
            double[] off = PILE[state.loose ? n % PILE.length : 0];
            float part = Math.clamp(state.layers - n, 0.25F, 1);
            float size = 0.4F * (float) Math.sqrt(part > 0.98F ? 1 : part);
            pose.translate(0.5 + state.offX + off[0], FACE + state.drops.get(0) + s * 0.02 + n * STEP, 0.5 + state.offZ + off[1]);
            pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 90 + state.turn + (state.loose ? n * 47 : 0)));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(size * (1 + 0.22F * s), size * (1 + 0.22F * s), 0.4F * (1 - 0.55F * s));
        }

        private static void mark(PiecesState state, PoseStack pose, SubmitNodeCollector collector) {
            float pulse = state.wave;
            int alpha = (int) (170 + 50 * pulse);
            float least = state.markRadius * 0.55F;
            float radius = least + state.markRadius * 0.6F * (1 + pulse);
            int colour = state.unfit ? 0x7FA8FF : pulse < NOW ? 0x8CF58C : 0xFFFFFF;
            int grade = switch (state.flash) {
                case 1 -> 0x50E65A;
                case 2 -> 0xF0C83C;
                case 3 -> 0xE6463C;
                default -> 0;
            };
            if (grade != 0) {
                ring(pose, collector, 0.5F + state.struckX, 0.5F + state.struckZ, state.markY, state.markRadius * (1 + 1.4F * state.fades), (int) (240 * (1 - state.fades)), grade);
            }
            for (float[] next : state.later) {
                ring(pose, collector, 0.5F + next[0], 0.5F + next[1], state.markY, state.markRadius * 0.7F, LATER_ALPHA, 0xFFFFFF);
            }
            ring(pose, collector, 0.5F + state.markX, 0.5F + state.markZ, state.markY, least, 110, colour);
            ring(pose, collector, 0.5F + state.markX, 0.5F + state.markZ, state.markY, radius, alpha, colour);
        }

        private static final float NOW = -0.55F;
        private static final int LATER_ALPHA = 80;

        private static void ring(PoseStack pose, SubmitNodeCollector collector, float cx, float cz, float y, float radius, int alpha, int colour) {
            float ring = 0.012F;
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
                    quad(buffer, p, ix, iz, ox, oz, px, pz, jx, jz, y, alpha, colour);
                }
                float d = 0.012F;
                quad(buffer, p, cx - d, cz - d, cx + d, cz - d, cx + d, cz + d, cx - d, cz + d, y, alpha, colour);
            });
        }

        private static void quad(VertexConsumer buffer, PoseStack.Pose p, float ax, float az, float bx, float bz,
                float cx, float cz, float dx, float dz, float y, int alpha, int colour) {
            int red = colour >> 16 & 0xFF;
            int green = colour >> 8 & 0xFF;
            int blue = colour & 0xFF;
            buffer.addVertex(p, ax, y, az).setColor(red, green, blue, alpha);
            buffer.addVertex(p, bx, y, bz).setColor(red, green, blue, alpha);
            buffer.addVertex(p, cx, y, cz).setColor(red, green, blue, alpha);
            buffer.addVertex(p, dx, y, dz).setColor(red, green, blue, alpha);
            buffer.addVertex(p, dx, y, dz).setColor(red, green, blue, alpha);
            buffer.addVertex(p, cx, y, cz).setColor(red, green, blue, alpha);
            buffer.addVertex(p, bx, y, bz).setColor(red, green, blue, alpha);
            buffer.addVertex(p, ax, y, az).setColor(red, green, blue, alpha);
        }
    }

    public static final class BloomeryRenderer implements BlockEntityRenderer<BloomeryBlockEntity, PiecesState> {
        private static final float TOP = 16.6F / 16;
        private static final double[][] CELLS = {{-0.07, -0.07}, {0.07, 0.06}, {0.06, -0.07}, {-0.06, 0.07}};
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
            state.facing = bloomery.getBlockState().getValue(BloomeryBlock.FACING);
            state.shelf.clear();
            if (bloomery.getBlockState().getValue(BloomeryBlock.STAGE) == 2) {
                for (ItemStack bloom : bloomery.made()) {
                    ItemStackRenderState item = new ItemStackRenderState();
                    resolver.updateForTopItem(item, bloom, ItemDisplayContext.FIXED, bloomery.getLevel(), null, state.shelf.size());
                    state.shelf.add(item);
                }
                return;
            }
            state.squash = bloomery.progress();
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
                pose.translate(0.5 + cell[0], TOP + (k / CELLS.length) * 0.07 * (1 - state.squash), 0.5 + cell[1]);
                pose.mulPose(Axis.YP.rotationDegrees(k * 53));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.2F, 0.2F, 0.2F);
                state.items.get(k).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            for (int k = 0; k < Math.min(3, state.shelf.size()); k++) {
                pose.pushPose();
                pose.translate(0.5 + state.facing.getStepX() * (0.3 - k * 0.07), 0.16 + k * 0.02, 0.5 + state.facing.getStepZ() * (0.3 - k * 0.07));
                pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + k * 40));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.22F, 0.22F, 0.22F);
                state.shelf.get(k).submit(pose, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }

    public static final class FiberRackRenderer implements BlockEntityRenderer<FiberRackBlockEntity, FiberRackRenderer.RackState> {
        private static final double[] PEG_X = {3.5 / 16, 8 / 16.0, 12.5 / 16};
        private static final long FALL_MS = 700;
        private final ItemModelResolver resolver;

        public FiberRackRenderer(BlockEntityRendererProvider.Context context) {
            resolver = context.itemModelResolver();
        }

        @Override
        public RackState createRenderState() {
            return new RackState();
        }

        @Override
        public void extractRenderState(FiberRackBlockEntity rack, RackState state, float partialTicks,
                Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(rack, state, partialTicks, camera, breakProgress);
            Direction facing = rack.getBlockState().getValue(FiberRackBlock.FACING);
            long signature = facing.ordinal();
            for (ItemStack hung : rack.hung()) {
                signature = StillItems.sign(signature, hung);
            }
            state.still = StillItems.of(rack, signature, state.lightCoords, resolver, () -> {
                List<Hung> all = new ArrayList<>();
                for (int i = 0; i < FiberRackBlockEntity.PEGS; i++) {
                    if (!rack.hung().get(i).isEmpty()) {
                        all.add(new Hung(rack.hung().get(i), i, facing, rack.hungAt[i]));
                    }
                }
                return all;
            });
        }

        @Override
        public void submit(RackState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            state.still.submit(pose, collector, state.lightCoords);
        }

        public static final class RackState extends BlockEntityRenderState {
            StillItems still;
        }

        private static final float PEGGED = 0.6F;

        private record Hung(ItemStack stack, int seed, Direction facing, long hungAt) implements StillItems.Placed {
            @Override
            public float drop() {
                return SmithingClient.drop(hungAt);
            }

            @Override
            public boolean falling() {
                return hungAt != 0 && System.currentTimeMillis() - hungAt <= FALL_MS;
            }

            @Override
            public float around() {
                return PEGGED;
            }

            @Override
            public void at(PoseStack pose, ItemStackRenderState item, float drop, Runnable each) {
                boolean worn = stack.has(DataComponents.EQUIPPABLE);
                var box = item.getModelBoundingBox();
                double half = PEGGED * (worn ? box.getYsize() : Math.max(box.getXsize(), box.getYsize()) * Math.sqrt(2)) / 2;
                pose.pushPose();
                pose.translate(0.5, 0, 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180));
                pose.translate(PEG_X[seed] - 0.5, Math.max(8.5 / 16.0, half + 0.03), 0.5 - 2.6 / 16.0);
                pose.mulPose(Axis.ZP.rotationDegrees((worn ? 0 : 135) + drop * 120 + (seed - 1) * 6));
                pose.scale(PEGGED, PEGGED, PEGGED);
                each.run();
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
