package net.picklejar.ignemadferrum.client.smithing;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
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
import net.picklejar.ignemadferrum.network.StationC2S;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock;
import net.picklejar.ignemadferrum.smithing.Smithing;
import org.lwjgl.glfw.GLFW;

/**
 * Working at a station (an anvil, the assembly bench), as in Kingdom Come: the view stays in the eyes, the smith only
 * leans in over the work (the view a little forward and down, a little narrower), the hands and the hammer seen. The
 * look is held round the station; the work is done as in the world, where one looks (a left click strikes with the
 * hammer, a right click lays, takes, grips with the tongs). The station's book lies at the left over the game
 * ({@link StationBook}): the mouse wheel goes through its rows, a left click at the bench picks one (on an anvil the
 * wheel picks the form at once, the left click being the hammer's). A step, a jump or Escape steps away.
 */
public final class StationView {
    /** How long leaning in or out takes (ms). */
    private static final float LEAN_MS = 280;
    /** How far the look may stray from the station (degrees, sideways and up or down). */
    private static final float HOLD_YAW = 55;
    private static final float HOLD_PITCH = 40;
    /** Switches the bench between its workbench (the crafting grid) and the assembly bench. */
    public static final net.minecraft.client.KeyMapping MODE_KEY = new net.minecraft.client.KeyMapping("key.iaf.station_mode",
            org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, net.minecraft.client.KeyMapping.Category.GAMEPLAY);
    private static BlockPos station;
    private static Direction facing = Direction.NORTH;
    private static boolean anvil;
    private static long since;
    private static boolean leaving;
    /** The place of the bench looked at (-1 none), for the bench renderer to light. */
    public static int hoveredPlace = -1;

    private StationView() {
    }

    /** Steps up to a station (a right click on it with a hammer or empty hands). */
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

    /** Whether the player works at a station now (not leaning out). */
    public static boolean working() {
        return station != null && !leaving;
    }

    public static boolean isAnvil() {
        return anvil;
    }

    /** How far the smith leans in, 0 upright .. 1 over the work (eased). */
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

    /** The middle of the station's top. */
    public static Vec3 target() {
        if (anvil) {
            return Vec3.atBottomCenterOf(station).add(0, 1.0, 0);
        }
        Direction along = facing.getCounterClockWise();
        return Vec3.atBottomCenterOf(station).add(along.getStepX() * 0.5, 1.0, along.getStepZ() * 0.5);
    }

    /** How the view moves when leaning in, from where it would be: towards the work and down a little. */
    public static Vec3 lean(Vec3 from) {
        double b = net.picklejar.ignemadferrum.client.ClientSettings.stationLean ? blend() : 0;
        if (b <= 0) {
            return Vec3.ZERO;
        }
        Vec3 to = target().subtract(from);
        Vec3 flat = new Vec3(to.x, 0, to.z);
        double reach = Math.min(0.35, Math.max(0, flat.length() - 0.55));     // never over the work itself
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
            leave();                                           // stepped away
            return;
        }
        // the bench's workbench, by its key
        while (MODE_KEY.consumeClick()) {
            if (!anvil) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                        new net.picklejar.ignemadferrum.network.StationActionC2S(station, "craft", ""));
            }
        }
        // the look held round the station
        Vec3 to = target().subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        float dy = Mth.wrapDegrees(player.getYRot() - yaw);
        if (Math.abs(dy) > HOLD_YAW) {
            player.setYRot(yaw + Math.copySign(HOLD_YAW, dy));
        }
        player.setXRot(Mth.clamp(player.getXRot(), Math.max(-90, pitch - HOLD_PITCH), Math.min(90, pitch + HOLD_PITCH)));
        // the place of the bench looked at
        hoveredPlace = -1;
        if (!anvil && mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof AssemblyBenchBlock) {
            hoveredPlace = AssemblyBenchBlock.placeAt(mc.level.getBlockState(station), station, hit.getLocation());
        }
    }

    /** Leaning in narrows the view a little, as looking closely at the work. */
    public static void onFov(ComputeFovModifierEvent event) {
        double b = net.picklejar.ignemadferrum.client.ClientSettings.stationLean ? blend() : 0;
        if (b > 0) {
            event.setNewFovModifier((float) (event.getNewFovModifier() * (1 - 0.12 * b)));
        }
    }

    /** Escape steps away from the station instead of opening the pause menu. */
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (working() && event.getNewScreen() instanceof PauseScreen) {
            event.setCanceled(true);
            leave();
        } else if (working() && !anvil && event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen crafting
                && !(crafting instanceof BenchCraftingScreen)) {
            // the bench's workbench: the crafting grid over the bench, the view kept on it
            event.setNewScreen(new BenchCraftingScreen(crafting.getMenu(), Minecraft.getInstance().player.getInventory(), crafting.getTitle()));
        } else if (working() && event.getNewScreen() != null && !(event.getNewScreen() instanceof BenchCraftingScreen)) {
            leave();                                           // another screen (the inventory): away from the work
        }
    }

    /** At a station the mouse wheel goes through the book's rows (not the hotbar). */
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!working() || Minecraft.getInstance().screen != null || event.getScrollDeltaY() == 0) {
            return;
        }
        StationBook.scroll(event.getScrollDeltaY() > 0 ? -1 : 1);
        event.setCanceled(true);
    }

    /**
     * The row marked in the book is picked by a click of the wheel (at any station), or a left click at the bench (at an
     * anvil the left click is the hammer's): the wheel only moves the mark, so a long list is gone through safely.
     */
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!working() || Minecraft.getInstance().screen != null || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        boolean wheel = event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        if (!wheel && (anvil || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT)) {
            return;
        }
        StationBook.activate();
        event.setCanceled(true);
    }
}
