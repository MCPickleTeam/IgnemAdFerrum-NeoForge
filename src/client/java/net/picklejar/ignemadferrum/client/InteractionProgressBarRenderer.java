package net.picklejar.ignemadferrum.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.picklejar.ignemadferrum.network.CancelInteractionC2S;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionContextFactory;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

/**
 * Client-side interaction timing: RightClickBlock handler, ClientTick validation,
 * and circular progress ring renderer around the crosshair.
 * Registered on NeoForge.EVENT_BUS from IgnemAdFerrumClient.
 */
public class InteractionProgressBarRenderer {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionProgressBarRenderer.class);

    // Client-side state
    private static boolean clientActive = false;
    private static BlockPos clientTargetPos = null;
    private static long clientStartTick = 0;
    private static int clientDuration = 0;
    
    // Mount timer state — separate from block/entity because client doesn't intercept the click
    // for mounts (EntityMountEvent fires after click). Client reacts to ConfirmStartS2C.
    private static boolean clientMountActive = false;
    
    // Cancel flash effect — separate from normal ring, appears only on premature cancel
    private static long cancelFlashStart = 0;
    private static final int CANCEL_FLASH_DURATION = 15; // ticks to fade out

    /** Timeout for waiting ConfirmStartS2C — if not received within 20 ticks, reset state. */
    private static final int CONFIRM_TIMEOUT_TICKS = 20;
    private static long clientWaitStartTick = 0;

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        // Only client side
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        // Skip if module disabled
        if (!InteractionProgressRenderer.isEnabled()) {
            return;
        }

        // Skip creative/spectator
        if (InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return;
        }

        // If a timer is already active, cancel ALL right-click block events to prevent repeated arm swings.
        // Minecraft repeats right-click rapidly when held, and each repeat triggers arm swing animation
        // BEFORE the event fires. By canceling early, we prevent both the interaction and the arm swing.
        if (clientActive) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);
            return;
        }

        // Build context using the shared factory (same logic as server)
        InteractionContext context = InteractionContextFactory.forBlockClick(
                player, event.getHand(), event.getItemStack(),
                event.getPos(), event.getHitVec());

        if (context == null) {
            return;
        }

        // Use TimerResolver (same as server) to check if there's a binding
        TimerResolver resolver = TimerResolver.instance();
        TimerResolver.TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            // No timer binding — vanilla behavior, client does nothing
            LOGGER.debug("[Client] RightClickBlock: {} — no timer binding, vanilla",
                    BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
            return;
        }

        // resolution.ticks >= 0 means timer binding exists (0 = instant, >0 = timed)
        // Only intercept if we have a valid binding
        BlockPos pos = event.getPos();
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(
                event.getLevel().getBlockState(pos).getBlock());

        // Cancel the event and wait for server confirmation
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);

        // Start client-side tracking (actual duration confirmed by ConfirmStartS2C)
        clientActive = true;
        clientTargetPos = pos;
        clientStartTick = 0; // will be set by ConfirmStartS2C
        clientDuration = 0; // will be set by ConfirmStartS2C
        clientWaitStartTick = mc.level.getGameTime();

        LOGGER.info("[Client] RightClickBlock: {} — intercepted (binding ticks={}), waiting for ConfirmStartS2C",
                blockId, resolution.ticks());
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        // Only client side
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        // Skip if module disabled
        if (!InteractionProgressRenderer.isEnabled()) {
            return;
        }

        // Skip creative/spectator
        if (InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return;
        }

        // If a timer is already active, cancel ALL entity clicks to prevent repeated arm swings.
        // Minecraft repeats right-click rapidly when held, and each repeat triggers arm swing animation
        // BEFORE the event fires. By canceling early, we prevent both the interaction and the arm swing.
        if (clientActive || clientMountActive) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);
            return;
        }

        // Build context using the shared factory (same logic as server)
        InteractionContext context = InteractionContextFactory.forEntityClick(
                player, event.getHand(), event.getItemStack(),
                event.getTarget());

        // Use TimerResolver (same as server) to check if there's a binding
        // Note: mounts are NOT in TimerResolver bindings — they're handled by MountMountHandler
        // via EntityMountEvent. So resolution will be null for mounts, and vanilla behavior applies.
        TimerResolver resolver = TimerResolver.instance();
        TimerResolver.TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            // No timer binding — vanilla behavior, client does nothing.
            // For mounts, the server will send ConfirmStartS2C via MountMountHandler.
            LOGGER.debug("[Client] EntityInteractSpecific: {} — no timer binding, vanilla",
                    BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()));
            return;
        }

        Entity target = event.getTarget();
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());

        // Cancel the event and wait for server confirmation
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);

        // Start client-side tracking (actual duration confirmed by ConfirmStartS2C)
        clientActive = true;
        clientTargetPos = null; // entity interaction, not block
        clientStartTick = 0; // will be set by ConfirmStartS2C
        clientDuration = 0; // will be set by ConfirmStartS2C
        clientWaitStartTick = mc.level.getGameTime();

        LOGGER.info("[Client] EntityInteractSpecific: {} — intercepted (binding ticks={}), waiting for ConfirmStartS2C",
                entityId, resolution.ticks());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        // Mount timers are handled separately — they don't need target validation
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

        // Timeout protection: if ConfirmStartS2C not received within CONFIRM_TIMEOUT_TICKS, reset state
        if (clientStartTick == 0 && clientDuration == 0) {
            long currentTick = mc.level.getGameTime();
            if (currentTick - clientWaitStartTick >= CONFIRM_TIMEOUT_TICKS) {
                LOGGER.warn("[Client] ConfirmStartS2C timeout after {} ticks — resetting state (target: {})",
                        CONFIRM_TIMEOUT_TICKS, clientTargetPos);
                cancelClient("confirm_timeout");
                return;
            }
        }

        // Check if use key is still held (if holdToUse) — respects key remapping
        // This check must happen BEFORE isActive() check so it works while waiting for ConfirmStartS2C
        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelClient("released_button");
                return;
            }
        }

        // If server confirmed completion, clean up without red flash
        if (!InteractionProgressRenderer.isActive()) {
            LOGGER.info("[Client] Interaction completed (server confirmed), cleaning up without flash");
            clientActive = false;
            clientTargetPos = null;
            clientDuration = 0;
            clientStartTick = 0;
            return;
        }

        // Check if crosshair still targets the same target (block or entity)
        HitResult hitResult = mc.hitResult;
        if (clientTargetPos != null) {
            // Block interaction — check block target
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
            // Entity interaction — check entity target
            if (hitResult == null || hitResult.getType() != HitResult.Type.ENTITY) {
                cancelClient("changed_target");
                return;
            }
        }

        // If ConfirmStartS2C was received but startTick not set yet, set it now
        if (clientStartTick == 0 && InteractionProgressRenderer.isActive()) {
            clientStartTick = mc.level.getGameTime();
            InteractionProgressRenderer.setClientStartTick(clientStartTick);
            LOGGER.info("[Client] ConfirmStartS2C delayed: startTick={}, duration={} ticks", clientStartTick, clientDuration);
        }

        // Calculate progress client-side (only after startTick is set)
        if (clientStartTick > 0) {
            long currentTick = mc.level.getGameTime();
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            long elapsed = currentTick - clientStartTick;
            float progress = Math.min(1.0f, ((float) elapsed + partialTick) / clientDuration);
            InteractionProgressRenderer.setProgress(progress);
        }
    }

    /**
     * Handle client tick for mount timers.
     * Mount timers don't need target validation (the entity may move),
     * but they still respect holdToUse and timeout.
     */
    private static void handleMountTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            cancelMount("player_null");
            return;
        }

        // Timeout protection
        if (clientStartTick == 0 && clientDuration == 0) {
            long currentTick = mc.level.getGameTime();
            if (currentTick - clientWaitStartTick >= CONFIRM_TIMEOUT_TICKS) {
                LOGGER.warn("[Client] Mount ConfirmStartS2C timeout after {} ticks — resetting state",
                        CONFIRM_TIMEOUT_TICKS);
                cancelMount("confirm_timeout");
                return;
            }
        }

        // Check if use key is still held
        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelMount("released_button");
                return;
            }
        }

        // If server confirmed completion, clean up
        if (!InteractionProgressRenderer.isActive()) {
            LOGGER.info("[Client] Mount interaction completed (server confirmed)");
            clientMountActive = false;
            clientDuration = 0;
            clientStartTick = 0;
            return;
        }

        // Set start tick if not yet set
        if (clientStartTick == 0 && InteractionProgressRenderer.isActive()) {
            clientStartTick = mc.level.getGameTime();
            InteractionProgressRenderer.setClientStartTick(clientStartTick);
        }

        // Calculate progress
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
        LOGGER.info("[Client] Mount timer cancelled (reason: {})", reason);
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

    /**
     * Called when ConfirmStartS2C is received from server.
     * Sets the actual start tick for client-side progress calculation.
     *
     * For mounts (EntityMountEvent), the client does not intercept the click —
     * the server cancels the mount and sends ConfirmStartS2C directly.
     * In that case, clientActive is false, so we activate clientMountActive instead.
     */
    public static void onConfirmStart(int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        long tick = mc.level.getGameTime();

        // If client didn't intercept the click (mounts via EntityMountEvent), use mount state
        if (!clientActive) {
            clientMountActive = true;
            clientDuration = durationTicks;
            clientStartTick = tick;
            clientWaitStartTick = tick;
            InteractionProgressRenderer.confirmStart(durationTicks, tick);
            LOGGER.info("[Client] ConfirmStartS2C: mount timer, duration={} ticks", durationTicks);
            return;
        }

        // Normal block/entity timer — client already intercepted
        clientDuration = durationTicks;
        clientStartTick = tick;
        InteractionProgressRenderer.confirmStart(durationTicks, tick);
        LOGGER.info("[Client] ConfirmStartS2C: startTick={}, duration={} ticks", clientStartTick, durationTicks);
    }

    /**
     * Called when ConfirmCompleteS2C is received from server.
     * Cleans up client state without triggering red flash.
     */
    public static void onConfirmComplete() {
        LOGGER.info("[Client] ConfirmCompleteS2C: interaction completed successfully");
        clientActive = false;
        clientMountActive = false;
        clientTargetPos = null;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmComplete();
        // Play arm swing animation on successful completion (local player)
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
    }

    /**
     * Called when SwingArmS2C is received from server.
     * Plays arm swing animation for another player visible to nearby spectators.
     */
    public static void onSwingArm(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            var entity = mc.level.getEntity(entityId);
            if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                living.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            }
        }
    }

    public static void cancelClient(String reason) {
        if (!clientActive) return;
        LOGGER.info("[Client] Cancelled: {} (reason: {})", clientTargetPos, reason);
        clientActive = false;
        clientTargetPos = null;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmCancel();
        // Trigger red flash effect
        cancelFlashStart = Minecraft.getInstance().level.getGameTime();
        Minecraft.getInstance().getConnection().send(new CancelInteractionC2S());
    }

    public static void renderProgressBar(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int screenWidth = gui.guiWidth();
        int screenHeight = gui.guiHeight();

        // Minecraft crosshair is slightly offset from center — align ring with it
        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;

        // Check if cancel flash is active (independent of interaction active state)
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

        // If interaction is active, draw the normal progress ring
        if (InteractionProgressRenderer.isActive()) {
            float progress = InteractionProgressRenderer.getProgress();
            drawRing(gui, centerX, centerY, 32, 14, 3, progress, 0xFFE8D5B0, 0x3A2A22, 255);   // bone over dark ink
        }

        // If cancel flash is active, draw a separate wider red ring on top
        if (isCancelFlash) {
            // Wider ring: radius 14, thickness 5 (1 pixel wider on each side = 2 pixels wider total)
            int alpha = (int) (255 * cancelFlashAlpha);
            drawRing(gui, centerX, centerY, 36, 14, 5, 1.0f, 0xA33A2C, 0x2B1D14, alpha);   // oxblood
        }
    }

    /**
     * Draw a circular ring pixel by pixel.
     * @param gui graphics extractor
     * @param centerX center X
     * @param centerY center Y
     * @param ringSize total size in pixels (square area)
     * @param radius ring center radius
     * @param thickness ring thickness in pixels
     * @param progress fill progress 0.0-1.0 (1.0 = full ring)
     * @param fillColor color for filled portion (RGB, alpha from edgeFade)
     * @param dimColor color for unfilled portion (RGB, alpha from edgeFade)
     * @param maxAlpha maximum alpha (0-255)
     */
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

                    // Smooth edge blending: fade at inner and outer edges for soft look
                    // edgeFade goes from 0 (at edge) to 1 (at center of ring)
                    float edgeFade;
                    if (dist < radius) {
                        edgeFade = (float) (dist - innerEdge) / (thickness / 2.0f);
                    } else {
                        edgeFade = (float) (outerEdge - dist) / (thickness / 2.0f);
                    }
                    // Cubic curve for very gradual fade: almost transparent at edges
                    edgeFade = edgeFade * edgeFade * edgeFade;
                    edgeFade = Math.max(0.0f, Math.min(1.0f, edgeFade));

                    int color;
                    if (angleFrac < progress) {
                        // Filled portion: bright with alpha fade at edges
                        int alpha = (int) (maxAlpha * edgeFade);
                        color = (alpha << 24) | fillColor;
                    } else {
                        // Unfilled portion: dim with alpha fade at edges
                        int alpha = (int) (maxAlpha * 0.2f * edgeFade);
                        color = (alpha << 24) | dimColor;
                    }

                    gui.fill(minX + x, minY + y, minX + x + 1, minY + y + 1, color);
                }
            }
        }
    }
}
