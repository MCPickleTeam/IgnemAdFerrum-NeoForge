package net.picklejar.ignemadferrum.client.smithing;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.client.ClientSettings;
import net.picklejar.ignemadferrum.network.StationActionC2S;
import net.picklejar.ignemadferrum.mixin.ClientInputAccessor;
import net.picklejar.ignemadferrum.network.StationC2S;
import net.picklejar.ignemadferrum.network.StationS2C;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock;
import net.picklejar.ignemadferrum.smithing.Hammers;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.picklejar.ignemadferrum.smithing.Smithing;
import net.picklejar.ignemadferrum.smithing.Stations;
import org.lwjgl.glfw.GLFW;

public final class StationView {
    private static final float LEAN_MS = 280;
    private static final double ARRIVED = 0.2;
    private static final double RISE = 0.3;
    private static final float ASIDE = (float) Math.toRadians(12);
    private static final long ARRIVAL_MS = 3000;
    private static final long ASK_AGAIN_MS = 1000;
    private static final double SIGHT = 6;
    private static final double EDGE = 8;
    private static final net.neoforged.neoforge.client.settings.IKeyConflictContext AT_STATION = new net.neoforged.neoforge.client.settings.IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return working();
        }

        @Override
        public boolean conflicts(net.neoforged.neoforge.client.settings.IKeyConflictContext other) {
            return other == this;
        }
    };
    public static final KeyMapping MODE_KEY = new KeyMapping("key.iaf.station_mode", AT_STATION,
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_TAB, IgnemAdFerrumClient.KEYS);
    private static BlockPos station;
    private static Direction facing = Direction.NORTH;
    private static boolean anvil;
    private static long since;
    private static boolean leaving;
    private static final Map<Integer, BlockPos> WORKERS = new HashMap<>();
    private static Vec3 spot = Vec3.ZERO;
    private static Vec3 glideFrom;
    private static long glideSince;
    private static float glideMs;
    private static float yawFrom;
    private static float pitchFrom;
    private static boolean turning;
    private static boolean horn;
    private static final double TO_HORN = 0.38;
    private static final float TURN_MS = 250;
    private static boolean released;
    private static boolean freed;
    private static boolean fresh;
    private static long asked;
    public static int hoveredPlace = -1;

    private StationView() {
    }

    public static void enter(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        long now = System.currentTimeMillis();
        if (level != null && !working() && now - asked > ASK_AGAIN_MS && Stations.isStation(level.getBlockState(pos))) {
            asked = now;
            ClientPacketDistributor.sendToServer(new StationC2S(pos, true));
        }
    }

    public static void receive(StationS2C packet) {
        var player = Minecraft.getInstance().player;
        if (packet.at()) {
            WORKERS.put(packet.entityId(), packet.station());
        } else {
            WORKERS.remove(packet.entityId(), packet.station());
        }
        if (player == null || player.getId() != packet.entityId()) {
            return;
        }
        if (packet.at()) {
            begin(packet);
        } else if (working() && station.equals(packet.station())) {
            close();
        }
    }

    public static BlockPos stationOf(int entityId) {
        return WORKERS.get(entityId);
    }

    private static void begin(StationS2C packet) {
        var player = Minecraft.getInstance().player;
        var state = player.level().getBlockState(packet.station());
        if (state.getBlock() instanceof AssemblyBenchBlock) {
            anvil = false;
            facing = state.getValue(AssemblyBenchBlock.FACING);
        } else if (state.getBlock() instanceof AnvilBlock) {
            anvil = true;
            facing = state.getValue(AnvilBlock.FACING);
        } else {
            ClientPacketDistributor.sendToServer(new StationC2S(packet.station(), false));
            return;
        }
        station = packet.station();
        since = System.currentTimeMillis();
        leaving = false;
        Smithing.clientStation = station;
        spot = packet.spot();
        glideFrom = player.getEyePosition();
        glideSince = since;
        glideMs = packet.ticks() * 50F;
        yawFrom = player.getYRot();
        pitchFrom = player.getXRot();
        turning = true;
        horn = onHorn();
        released = false;
        asked = 0;
        Minecraft mc = Minecraft.getInstance();
        while (mc.options.keyUse.consumeClick()) {
            continue;
        }
        mc.options.keyUse.setDown(false);
        if (mc.screen == null) {
            mc.mouseHandler.releaseMouse();
        }
        freed = true;
        ClientPacketDistributor.sendToServer(new StationC2S(station, true));
    }

    public static void leave() {
        if (working()) {
            BlockPos left = station;
            close();
            ClientPacketDistributor.sendToServer(new StationC2S(left, false));
        }
    }

    private static void close() {
        StationBook.forget();
        StationTray.forget();
        HammerHand.forget();
        StationArms.forget();
        leaving = true;
        turning = false;
        since = System.currentTimeMillis();
        Smithing.clientStation = null;
        hoveredPlace = -1;
    }

    public static void clear() {
        StationBook.forget();
        StationTray.forget();
        HammerHand.forget();
        freed = false;
        asked = 0;
        station = null;
        leaving = false;
        turning = false;
        glideFrom = null;
        Smithing.clientStation = null;
        hoveredPlace = -1;
        WORKERS.clear();
    }

    private static double glide() {
        if (glideFrom == null) {
            return 1;
        }
        double t = glideMs <= 0 ? 1 : (System.currentTimeMillis() - glideSince) / glideMs;
        if (t >= 1) {
            glideFrom = null;
            return 1;
        }
        return t * t * (3 - 2 * t);
    }

    public static boolean movesCamera() {
        return blend() > 0 || glide() < 1 || turning;
    }

    public static Vec3 camera(Vec3 from) {
        double glide = glide();
        Vec3 eye = turning ? spot.add(0, Minecraft.getInstance().player.getEyeHeight(), 0) : from;
        Vec3 at = eye.add(lean(eye));
        return glide >= 1 ? at : glideFrom.lerp(at, glide);
    }

    public static HitResult aim(float partialTick) {
        var player = Minecraft.getInstance().player;
        if (!working() || player == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return null;
        }
        Vec3 from = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        Vec3 to = from.add(cursor().scale(player.blockInteractionRange()));
        if (turning || StationTray.over(mouseX(), mouseY()) || StationBook.over(mouseX(), mouseY())) {
            return BlockHitResult.miss(to, Direction.UP, BlockPos.containing(to));
        }
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }

    public static double mouseX() {
        Minecraft mc = Minecraft.getInstance();
        return mc.mouseHandler.getScaledXPos(mc.getWindow());
    }

    public static double mouseY() {
        Minecraft mc = Minecraft.getInstance();
        return mc.mouseHandler.getScaledYPos(mc.getWindow());
    }

    public static Vec3 cursor() {
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        float x = (float) (2 * mouseX() / mc.getWindow().getGuiScaledWidth() - 1);
        float y = (float) (1 - 2 * mouseY() / mc.getWindow().getGuiScaledHeight());
        Vector3f way = camera.getViewRotationProjectionMatrix(new Matrix4f()).invert().transformProject(new Vector3f(x, y, 0.5F));
        if (way.dot(camera.forwardVector()) < 0) {
            way.negate();
        }
        return new Vec3(way).normalize();
    }

    static boolean covered(Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f at = camera.getViewRotationProjectionMatrix(new Matrix4f()).transformProject(point.subtract(camera.position()).toVector3f());
        double x = (at.x + 1) / 2 * mc.getWindow().getGuiScaledWidth();
        double y = (1 - at.y) / 2 * mc.getWindow().getGuiScaledHeight();
        for (int i = 0; i < 9; i++) {
            double px = x + (i % 3 - 1) * EDGE;
            double py = y + (i / 3 - 1) * EDGE;
            if (StationBook.over(px, py) || StationTray.over(px, py)) {
                return true;
            }
        }
        return false;
    }

    static Vec3 onPlane(double y) {
        Vec3 from = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        Vec3 way = cursor();
        double k = Math.abs(way.y) < 1e-4 ? -1 : (y - from.y) / way.y;
        return k <= 0 || k > SIGHT ? null : from.add(way.scale(k));
    }

    static Vec3 onTable() {
        return onPlane(station.getY() + 1.0);
    }

    static Vec3 forward() {
        Vec3 way = target().subtract(spot);
        return Math.abs(way.x) > Math.abs(way.z) ? new Vec3(Math.signum(way.x), 0, 0) : new Vec3(0, 0, Math.signum(way.z));
    }

    public static Vec3 onTop() {
        double height = 1.0;
        if (Minecraft.getInstance().level.getBlockEntity(station) instanceof AnvilBlockEntity block) {
            var mark = AnvilMark.last(block);
            height = mark == null || block.piece().isEmpty() ? height : mark.y();
        }
        return onPlane(station.getY() + height);
    }

    public static Vec3 face(double slack) {
        Vec3 at = onTop();
        return at == null || Math.abs(at.x - station.getX() - 0.5) > 0.5 + slack || Math.abs(at.z - station.getZ() - 0.5) > 0.5 + slack
                ? null : at;
    }

    public static void onFrame(RenderFrameEvent.Pre event) {
        var player = Minecraft.getInstance().player;
        if (!turning || !working() || player == null) {
            return;
        }
        double glide = glide();
        Vec3 to = gaze(spot.add(0, player.getEyeHeight(), 0));
        player.setYRot(Mth.rotLerp((float) glide, yawFrom, yawTo(to)));
        player.setXRot(Mth.lerp((float) glide, pitchFrom, pitchTo(to)));
        turning = glide < 1 || player.position().distanceTo(spot) > ARRIVED && System.currentTimeMillis() - glideSince < ARRIVAL_MS;
    }

    private static boolean onHorn() {
        return Minecraft.getInstance().level.getBlockEntity(station) instanceof AnvilBlockEntity block && block.horn();
    }

    private static void follow(net.minecraft.world.entity.player.Player player) {
        if (horn == onHorn()) {
            return;
        }
        horn = !horn;
        glideFrom = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        glideSince = System.currentTimeMillis();
        glideMs = TURN_MS;
        yawFrom = player.getYRot();
        pitchFrom = player.getXRot();
        turning = true;
    }

    private static Vec3 gaze(Vec3 eye) {
        Vec3 focus = horn ? target().subtract(facing.getStepX() * TO_HORN, 0, facing.getStepZ() * TO_HORN) : target();
        return focus.subtract(ClientSettings.stationLean ? eye.add(0, RISE, 0) : eye).yRot(ASIDE);
    }

    private static float yawTo(Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-to.x, to.z));
    }

    private static float pitchTo(Vec3 to) {
        return (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
    }

    public static void onMovement(MovementInputUpdateEvent event) {
        if (!working()) {
            return;
        }
        Input keys = event.getInput().keyPresses;
        boolean moving = keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump();
        if (!moving) {
            released = true;
        } else if (released) {
            leave();
        } else {
            event.getInput().keyPresses = new Input(false, false, false, false, false, keys.shift(), false);
            ((ClientInputAccessor) event.getInput()).iaf$setMoveVector(Vec2.ZERO);
        }
    }

    public static BlockPos station() {
        return station;
    }

    public static boolean working() {
        return station != null && !leaving;
    }

    public static boolean isAnvil() {
        return anvil;
    }

    public static double blend() {
        if (station == null) {
            return 0;
        }
        double t = Math.min(1, (System.currentTimeMillis() - since) / LEAN_MS);
        if (leaving) {
            t = 1 - t;
            if (t <= 0) {
                station = null;
                return 0;
            }
        }
        return t * t * (3 - 2 * t);
    }

    public static Vec3 target() {
        if (anvil) {
            return Vec3.atBottomCenterOf(station).add(0, 1.0, 0);
        }
        Direction along = facing.getCounterClockWise();
        return Vec3.atBottomCenterOf(station).add(along.getStepX(), 1.0, along.getStepZ());
    }

    public static Vec3 lean(Vec3 from) {
        double b = ClientSettings.stationLean ? blend() : 0;
        if (b <= 0) {
            return Vec3.ZERO;
        }
        return new Vec3(0, RISE, 0).scale(b);
    }

    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (freed && !working()) {
            freed = false;
            if (mc.screen == null) {
                mc.mouseHandler.grabMouse();
            }
        }
        var player = mc.player;
        if (station == null || leaving || player == null) {
            return;
        }
        var block = player.level().getBlockState(station).getBlock();
        if (!player.isAlive() || !(block instanceof AnvilBlock || block instanceof AssemblyBenchBlock)) {
            leave();
            return;
        }
        while (MODE_KEY.consumeClick()) {
            if (!anvil) {
                ClientPacketDistributor.sendToServer(
                        new StationActionC2S(station, "craft", ""));
            }
        }
        if (turning) {
            return;
        }
        follow(player);
        if (turning) {
            return;
        }
        Vec3 to = gaze(player.getEyePosition());
        player.setYRot(yawTo(to));
        player.setXRot(pitchTo(to));
        hover();
    }

    private static void hover() {
        Minecraft mc = Minecraft.getInstance();
        hoveredPlace = -1;
        if (anvil) {
            HammerHand.aimed(onTop());
        } else if (mc.screen == null && !StationTray.over(mouseX(), mouseY()) && !StationBook.over(mouseX(), mouseY())) {
            Vec3 at = onTable();
            hoveredPlace = at == null || AssemblyBenchBlock.craftingHalf(mc.level.getBlockState(station), station, at)
                    || at.distanceTo(target()) > 0.72 ? -1 : AssemblyBenchBlock.placeAt(mc.level.getBlockState(station), station, at);
        }
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        boolean again = event.isUseItem() && !fresh;
        if (event.isUseItem()) {
            fresh = false;
        }
        if (working() && (turning || again && !anvil && StationTray.wouldLay())) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (working() && event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            event.setCanceled(true);
        }
    }

    public static void onFov(ComputeFovModifierEvent event) {
        double b = ClientSettings.stationLean ? blend() : 0;
        if (b > 0) {
            event.setNewFovModifier((float) (event.getNewFovModifier() * (1 - 0.12 * b)));
        }
    }

    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (working() && event.getNewScreen() instanceof PauseScreen) {
            event.setCanceled(true);
            leave();
        } else if (working() && !anvil && event.getNewScreen() instanceof CraftingScreen crafting
                && !(crafting instanceof BenchCraftingScreen)) {
            event.setNewScreen(new BenchCraftingScreen(crafting.getMenu(), Minecraft.getInstance().player.getInventory(), crafting.getTitle()));
        } else if (working() && event.getNewScreen() != null && !(event.getNewScreen() instanceof BenchCraftingScreen)) {
            leave();
        }
    }

    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!working() || Minecraft.getInstance().screen != null || event.getScrollDeltaY() == 0
                || Minecraft.getInstance().hasShiftDown()) {
            return;
        }
        int by = event.getScrollDeltaY() > 0 ? -1 : 1;
        if (!StationTray.scroll(by)) {
            if (!StationBook.listed()) {
                return;
            }
            StationBook.scroll(by);
        }
        event.setCanceled(true);
    }

    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!working() || Minecraft.getInstance().screen != null) {
            return;
        }
        hover();
        if (event.getAction() == GLFW.GLFW_RELEASE && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            StationTray.release();
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            fresh = true;
        }
        if (turning) {
            event.setCanceled(true);
            return;
        }
        boolean left = event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        boolean right = event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (!anvil && !StationTray.carrying() && (left || right) && !StationBook.over(mouseX(), mouseY()) && BenchMark.stroke()) {
            event.setCanceled(true);
            return;
        }
        if (!anvil && hoveredPlace >= 0) {
            StationArms.press();
        }
        if (left && StationTray.press() || (left || right) && StationBook.click(mouseX(), mouseY())
                || (left || right && hoveredPlace >= 0) && StationTray.layReady()) {
            event.setCanceled(true);
            return;
        }
        if (left && anvil) {
            SmithingClient.strikeAtCursor(station);
            event.setCanceled(true);
            return;
        }
        boolean wheel = event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        if (!wheel && event.getButton() != (anvil ? GLFW.GLFW_MOUSE_BUTTON_RIGHT : GLFW.GLFW_MOUSE_BUTTON_LEFT)) {
            return;
        }
        if (anvil && !wheel) {
            var player = Minecraft.getInstance().player;
            boolean busy = !Hammers.is(player.getMainHandItem()) || TongsItem.in(player, ItemStack.EMPTY) != null;
            if (player.isShiftKeyDown()) {
                ClientPacketDistributor.sendToServer(new StationActionC2S(station, "turn", ""));
                event.setCanceled(true);
                return;
            }
            if (busy && !StationBook.pointing()) {
                return;
            }
        }
        if (!wheel && BenchMark.motion() != null) {
            event.setCanceled(true);
            return;
        }
        StationBook.activate();
        event.setCanceled(true);
    }
}
