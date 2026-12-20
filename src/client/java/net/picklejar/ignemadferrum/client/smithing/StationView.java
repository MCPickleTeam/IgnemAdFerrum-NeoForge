package net.picklejar.ignemadferrum.client.smithing;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.client.ClientSettings;
import net.picklejar.ignemadferrum.network.StationActionC2S;
import net.picklejar.ignemadferrum.network.StationC2S;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock;
import net.picklejar.ignemadferrum.smithing.Hammers;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.smithing.Smithing;
import org.lwjgl.glfw.GLFW;

public final class StationView {
    private static final float LEAN_MS = 280;
    private static final float HOLD_YAW = 55;
    private static final float HOLD_PITCH = 40;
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
    public static int hoveredPlace = -1;

    private StationView() {
    }

    public static void enter(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level == null || (station != null && !leaving)) {
            return;
        }
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof AssemblyBenchBlock) {
            anvil = false;
            facing = state.getValue(AssemblyBenchBlock.FACING);
        } else if (state.getBlock() instanceof AnvilBlock) {
            anvil = true;
            facing = state.getValue(AnvilBlock.FACING);
        } else {
            return;
        }
        station = pos.immutable();
        since = System.currentTimeMillis();
        leaving = false;
        Smithing.clientStation = station;
        ClientPacketDistributor.sendToServer(new StationC2S(station, true));
    }

    public static void leave() {
        StationBook.forget();
        if (station != null && !leaving) {
            leaving = true;
            since = System.currentTimeMillis();
            Smithing.clientStation = null;
            ClientPacketDistributor.sendToServer(new StationC2S(station, false));
        }
        hoveredPlace = -1;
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
        return Vec3.atBottomCenterOf(station).add(along.getStepX() * 0.5, 1.0, along.getStepZ() * 0.5);
    }

    public static Vec3 lean(Vec3 from) {
        double b = ClientSettings.stationLean ? blend() : 0;
        if (b <= 0) {
            return Vec3.ZERO;
        }
        Vec3 to = target().subtract(from);
        Vec3 flat = new Vec3(to.x, 0, to.z);
        double reach = Math.min(0.35, Math.max(0, flat.length() - 0.55));
        Vec3 forward = flat.lengthSqr() < 1e-6 ? Vec3.ZERO : flat.normalize().scale(reach);
        return forward.add(0, -0.18, 0).scale(b);
    }

    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (station == null || leaving || player == null) {
            return;
        }
        var keys = player.input.keyPresses;
        var block = player.level().getBlockState(station).getBlock();
        if (keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump()
                || player.distanceToSqr(station.getCenter()) > 20 || !(block instanceof AnvilBlock || block instanceof AssemblyBenchBlock)) {
            leave();
            return;
        }
        while (MODE_KEY.consumeClick()) {
            if (!anvil) {
                ClientPacketDistributor.sendToServer(
                        new StationActionC2S(station, "craft", ""));
            }
        }
        Vec3 to = target().subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        float dy = Mth.wrapDegrees(player.getYRot() - yaw);
        if (Math.abs(dy) > HOLD_YAW) {
            player.setYRot(yaw + Math.copySign(HOLD_YAW, dy));
        }
        player.setXRot(Mth.clamp(player.getXRot(), Math.max(-90, pitch - HOLD_PITCH), Math.min(90, pitch + HOLD_PITCH)));
        hoveredPlace = -1;
        if (!anvil && mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof AssemblyBenchBlock) {
            hoveredPlace = AssemblyBenchBlock.placeAt(mc.level.getBlockState(station), station, hit.getLocation());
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
        if (!working() || Minecraft.getInstance().screen != null || event.getScrollDeltaY() == 0) {
            return;
        }
        StationBook.scroll(event.getScrollDeltaY() > 0 ? -1 : 1);
        event.setCanceled(true);
    }

    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!working() || Minecraft.getInstance().screen != null || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        boolean wheel = event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        if (!wheel && event.getButton() != (anvil ? GLFW.GLFW_MOUSE_BUTTON_RIGHT : GLFW.GLFW_MOUSE_BUTTON_LEFT)) {
            return;
        }
        if (anvil && !wheel) {
            var player = Minecraft.getInstance().player;
            boolean busy = !Hammers.is(player.getMainHandItem()) || TongsItem.in(player, ItemStack.EMPTY) != null;
            if (player.isShiftKeyDown() || busy && !StationBook.pointing()) {
                return;
            }
        }
        StationBook.activate();
        event.setCanceled(true);
    }
}
