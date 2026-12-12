package net.picklejar.ignemadferrum.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.picklejar.ignemadferrum.network.CancelInteractionC2S;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionContextFactory;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-side interaction timing: RightClickBlock handler, ClientTick validation,
 * and circular progress ring renderer around the crosshair.
 * Registered on NeoForge.EVENT_BUS from IgnemAdFerrumClient.
 */
public class InteractionProgressBarRenderer {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionProgressBarRenderer.class);

    // client side stuff
    private static boolean clientActive = false;
    private static BlockPos clientTargetPos = null;
    private static long clientStartTick = 0;
    private static int clientDuration = 0;
    
    // mounts go separate, client can't catch the click for those (EntityMountEvent comes after)
    private static boolean clientMountActive = false;
    
    // red flash when you let go too early
    private static long cancelFlashStart = 0;
    private static final int CANCEL_FLASH_DURATION = 15;  // ticks

    // no ConfirmStartS2C in 20 ticks = forget it
    private static final int CONFIRM_TIMEOUT_TICKS = 20;
    private static long clientWaitStartTick = 0;

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (!InteractionProgressRenderer.isEnabled()) {
            return;
        }

        if (InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return;
        }

        // timer running already: eat every right click. mc spams them when held and each one swings the arm before the event even fires
        if (clientActive) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }

        // same factory as server
        InteractionContext context = InteractionContextFactory.forBlockClick(
                player, event.getHand(), event.getItemStack(),
                event.getPos(), event.getHitVec());

        if (context == null) {
            return;
        }

        TimerResolver resolver = TimerResolver.instance();
        TimerResolver.TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            // no binding, vanilla
            LOGGER.debug("[Client] RightClickBlock: {} — no timer binding, vanilla",
                    BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
            return;
        }

        // ticks >= 0 means there's a binding (0 instant)
        BlockPos pos = event.getPos();
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(
                event.getLevel().getBlockState(pos).getBlock());

        // cancel and wait for server
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS);

        // duration comes with ConfirmStartS2C
        clientActive = true;
        clientTargetPos = pos;
        clientStartTick = 0;
        clientDuration = 0;
        clientWaitStartTick = mc.level.getGameTime();

        LOGGER.debug("[Client] RightClickBlock: {} — intercepted (binding ticks={}), waiting for ConfirmStartS2C",
                blockId, resolution.ticks());
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (!InteractionProgressRenderer.isEnabled()) {
            return;
        }

        if (InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return;
        }

        // same as blocks, eat repeated clicks
        if (clientActive || clientMountActive) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }

        InteractionContext context = InteractionContextFactory.forEntityClick(
                player, event.getHand(), event.getItemStack(),
                event.getTarget());

        // mounts aren't in the resolver, MountMountHandler does them
        TimerResolver resolver = TimerResolver.instance();
        TimerResolver.TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            // no binding. for mounts server sends ConfirmStartS2C itself
            LOGGER.debug("[Client] EntityInteractSpecific: {} — no timer binding, vanilla",
                    BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()));
            return;
        }

        Entity target = event.getTarget();
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS);

        clientActive = true;
        clientTargetPos = null;  // entity, not block
        clientStartTick = 0;
        clientDuration = 0;
        clientWaitStartTick = mc.level.getGameTime();

        LOGGER.debug("[Client] EntityInteractSpecific: {} — intercepted (binding ticks={}), waiting for ConfirmStartS2C",
                entityId, resolution.ticks());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        // mounts don't check target
        if (clientMountActive) {
            handleMountTick();
            return;
        }
        if (!clientActive) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            cancelClient("player_null");
            return;
        }

        // server never answered, reset
        if (clientStartTick == 0 && clientDuration == 0) {
            long currentTick = mc.level.getGameTime();
            if (currentTick - clientWaitStartTick >= CONFIRM_TIMEOUT_TICKS) {
                LOGGER.warn("[Client] ConfirmStartS2C timeout after {} ticks — resetting state (target: {})",
                        CONFIRM_TIMEOUT_TICKS, clientTargetPos);
                cancelClient("confirm_timeout");
                return;
            }
        }

        // key still held? (holdToUse, respects remap). before isActive() so it works while waiting
        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelClient("released_button");
                return;
            }
        }

        // server said done, no red flash
        if (!InteractionProgressRenderer.isActive()) {
            LOGGER.debug("[Client] Interaction completed (server confirmed), cleaning up without flash");
            clientActive = false;
            clientTargetPos = null;
            clientDuration = 0;
            clientStartTick = 0;
            return;
        }

        // still looking at the same thing?
        HitResult hitResult = mc.hitResult;
        if (clientTargetPos != null) {
            if (hitResult == null || hitResult.getType() != HitResult.Type.BLOCK) {
                cancelClient("changed_target");
                return;
            }
            if (hitResult instanceof BlockHitResult blockHit) {
                if (!blockHit.getBlockPos().equals(clientTargetPos)) {
                    cancelClient("moved_away");
                    return;
                }
            }
        } else {
            if (hitResult == null || hitResult.getType() != HitResult.Type.ENTITY) {
                cancelClient("changed_target");
                return;
            }
        }

        // confirm came but no start tick yet
        if (clientStartTick == 0 && InteractionProgressRenderer.isActive()) {
            clientStartTick = mc.level.getGameTime();
            InteractionProgressRenderer.setClientStartTick(clientStartTick);
            LOGGER.debug("[Client] ConfirmStartS2C delayed: startTick={}, duration={} ticks", clientStartTick, clientDuration);
        }

        if (clientStartTick > 0) {
            long currentTick = mc.level.getGameTime();
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            long elapsed = currentTick - clientStartTick;
            float progress = Math.min(1.0f, ((float) elapsed + partialTick) / clientDuration);
            InteractionProgressRenderer.setProgress(progress);
        }
    }

    // mount timer tick. no target check (horse walks around) but holdToUse and timeout still apply
    private static void handleMountTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            cancelMount("player_null");
            return;
        }

        if (clientStartTick == 0 && clientDuration == 0) {
            long currentTick = mc.level.getGameTime();
            if (currentTick - clientWaitStartTick >= CONFIRM_TIMEOUT_TICKS) {
                LOGGER.warn("[Client] Mount ConfirmStartS2C timeout after {} ticks — resetting state",
                        CONFIRM_TIMEOUT_TICKS);
                cancelMount("confirm_timeout");
                return;
            }
        }

        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelMount("released_button");
                return;
            }
        }

        if (!InteractionProgressRenderer.isActive()) {
            LOGGER.debug("[Client] Mount interaction completed (server confirmed)");
            clientMountActive = false;
            clientDuration = 0;
            clientStartTick = 0;
            return;
        }

        if (clientStartTick == 0 && InteractionProgressRenderer.isActive()) {
            clientStartTick = mc.level.getGameTime();
            InteractionProgressRenderer.setClientStartTick(clientStartTick);
        }

        if (clientStartTick > 0) {
            long currentTick = mc.level.getGameTime();
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            long elapsed = currentTick - clientStartTick;
            float progress = Math.min(1.0f, ((float) elapsed + partialTick) / clientDuration);
            InteractionProgressRenderer.setProgress(progress);
        }
    }

    private static void cancelMount(String reason) {
        if (!clientMountActive) return;
        LOGGER.debug("[Client] Mount timer cancelled (reason: {})", reason);
        clientMountActive = false;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmCancel();
        cancelFlashStart = Minecraft.getInstance().level.getGameTime();
        Minecraft.getInstance().getConnection().send(new CancelInteractionC2S());
    }

    @SubscribeEvent
    public static void onClientLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        cancelClient("logout");
        cancelMount("logout");
    }

    // server confirmed start. for mounts client never caught the click,
    // so clientActive is false here and we flip clientMountActive instead
    public static void onConfirmStart(int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        long tick = mc.level.getGameTime();

        if (!clientActive) {
            clientMountActive = true;
            clientDuration = durationTicks;
            clientStartTick = tick;
            clientWaitStartTick = tick;
            InteractionProgressRenderer.confirmStart(durationTicks, tick);
            LOGGER.debug("[Client] ConfirmStartS2C: mount timer, duration={} ticks", durationTicks);
            return;
        }

        clientDuration = durationTicks;
        clientStartTick = tick;
        InteractionProgressRenderer.confirmStart(durationTicks, tick);
        LOGGER.debug("[Client] ConfirmStartS2C: startTick={}, duration={} ticks", clientStartTick, durationTicks);
    }

    // server says done, clean up quietly
    public static void onConfirmComplete() {
        LOGGER.debug("[Client] ConfirmCompleteS2C: interaction completed successfully");
        clientActive = false;
        clientMountActive = false;
        clientTargetPos = null;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmComplete();
        // swing on success
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    // someone else finished something, swing their arm for us
    public static void onSwingArm(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            var entity = mc.level.getEntity(entityId);
            if (entity instanceof LivingEntity living) {
                living.swing(InteractionHand.MAIN_HAND);
            }
        }
    }

    public static void cancelClient(String reason) {
        if (!clientActive) return;
        LOGGER.debug("[Client] Cancelled: {} (reason: {})", clientTargetPos, reason);
        clientActive = false;
        clientTargetPos = null;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmCancel();
        cancelFlashStart = Minecraft.getInstance().level.getGameTime();
        Minecraft.getInstance().getConnection().send(new CancelInteractionC2S());
    }

    public static void renderProgressBar(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int screenWidth = gui.guiWidth();
        int screenHeight = gui.guiHeight();

        // mc crosshair is a bit off center
        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;

        boolean isCancelFlash = cancelFlashStart > 0;
        float cancelFlashAlpha = 1.0f;
        if (isCancelFlash) {
            long elapsed = mc.level.getGameTime() - cancelFlashStart;
            cancelFlashAlpha = Math.max(0.0f, 1.0f - (elapsed / (float) CANCEL_FLASH_DURATION));
            if (cancelFlashAlpha <= 0.0f) {
                cancelFlashStart = 0;
                isCancelFlash = false;
            }
        }

        if (InteractionProgressRenderer.isActive()) {
            float progress = InteractionProgressRenderer.getProgress();
            drawRing(gui, centerX, centerY, 32, 14, 3, progress, 0xFFE8D5B0, 0x3A2A22, 255);  // bone on dark ink
        }

        // red ring on top, a bit wider
        if (isCancelFlash) {
            int alpha = (int) (255 * cancelFlashAlpha);
            drawRing(gui, centerX, centerY, 36, 14, 5, 1.0f, 0xA33A2C, 0x2B1D14, alpha);
        }
    }

    // ring drawn pixel by pixel. progress 0..1, colors without alpha (edges fade it), maxAlpha 0..255
    private static void drawRing(GuiGraphicsExtractor gui, int centerX, int centerY,
                                  int ringSize, int radius, int thickness,
                                  float progress, int fillColor, int dimColor, int maxAlpha) {
        int minX = centerX - ringSize / 2;
        int minY = centerY - ringSize / 2;

        double innerEdge = radius - thickness / 2.0;
        double outerEdge = radius + thickness / 2.0;

        for (int x = 0; x < ringSize; x++) {
            for (int y = 0; y < ringSize; y++) {
                int px = x - ringSize / 2 + 1;
                int py = y - ringSize / 2 + 1;
                double dist = Math.sqrt(px * px + py * py);

                if (dist >= innerEdge && dist <= outerEdge) {
                    double angle = Math.atan2(px, -py);
                    if (angle < 0) angle += 2 * Math.PI;
                    float angleFrac = (float) (angle / (2 * Math.PI));

                    // soft edges, edgeFade 0 at the edge 1 in the middle
                    float edgeFade;
                    if (dist < radius) {
                        edgeFade = (float) (dist - innerEdge) / (thickness / 2.0f);
                    } else {
                        edgeFade = (float) (outerEdge - dist) / (thickness / 2.0f);
                    }
                    // cubic so the edges are nearly gone
                    edgeFade = edgeFade * edgeFade * edgeFade;
                    edgeFade = Math.max(0.0f, Math.min(1.0f, edgeFade));

                    int color;
                    if (angleFrac < progress) {
                        int alpha = (int) (maxAlpha * edgeFade);
                        color = (alpha << 24) | fillColor;
                    } else {
                        int alpha = (int) (maxAlpha * 0.2f * edgeFade);
                        color = (alpha << 24) | dimColor;
                    }

                    gui.fill(minX + x, minY + y, minX + x + 1, minY + y + 1, color);
                }
            }
        }
    }
}
