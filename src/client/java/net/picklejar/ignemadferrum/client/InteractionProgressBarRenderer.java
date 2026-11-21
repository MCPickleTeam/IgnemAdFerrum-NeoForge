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
    
    // Cancel flash effect — separate from normal ring, appears only on premature cancel
    private static long cancelFlashStart = 0;
    private static final int CANCEL_FLASH_DURATION = 15; // ticks to fade out

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        // Only client side
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        // Skip if module disabled
        boolean enabled = InteractionProgressRenderer.isEnabled();
        if (!enabled) {
            LOGGER.info("[Client] RightClickBlock: {} — SKIPPED (module disabled)",
                    BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
            return;
        }

        // Skip creative/spectator
        boolean skipCreative = InteractionProgressRenderer.isSkipInCreative();
        if (skipCreative && (player.getAbilities().instabuild || player.isSpectator())) {
            LOGGER.info("[Client] RightClickBlock: {} — SKIPPED (creative/spectator)",
                    BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
            return;
        }

        // Check if config synced from server
        int timedBlockCount = InteractionProgressRenderer.getBlockDurations().size();
        if (timedBlockCount == 0) {
            LOGGER.info("[Client] RightClickBlock: {} — SKIPPED (no rules synced from server)",
                    BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
            return;
        }

        BlockPos pos = event.getPos();
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(
                event.getLevel().getBlockState(pos).getBlock());
        String blockIdStr = blockId.toString();

        // Check if block is timed
        boolean isTimed = InteractionProgressRenderer.isTimedBlock(blockIdStr);
        int duration = InteractionProgressRenderer.getBlockDuration(blockIdStr);

        if (!isTimed || duration <= 0) {
            LOGGER.info("[Client] RightClickBlock: {} — SKIPPED (not timed, duration={})", blockIdStr, duration);
            return;
        }

        // Cancel ALL RightClickBlock events for timed blocks (including repeats from holding)
        // Cancel client-side interaction to prevent swing animation and predicted action
        // Use PASS so the client doesn't play arm swing animation
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);

        if (clientActive) {
            LOGGER.info("[Client] RightClickBlock: {} — CANCELED repeat (already interacting)", blockIdStr);
            return;
        }

        // Start client-side tracking (actual start confirmed by ConfirmStartS2C)
        clientActive = true;
        clientTargetPos = pos;
        clientStartTick = 0; // will be set by ConfirmStartS2C
        clientDuration = duration;

        LOGGER.info("[Client] RightClickBlock: {} — CANCELED at {} (waiting for ConfirmStartS2C, duration={} ticks)",
                blockIdStr, pos, duration);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        // Only client side
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        // Skip if module disabled
        boolean enabled = InteractionProgressRenderer.isEnabled();
        if (!enabled) {
            LOGGER.info("[Client] EntityInteractSpecific: {} — SKIPPED (module disabled)",
                    BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()));
            return;
        }

        // Skip creative/spectator
        boolean skipCreative = InteractionProgressRenderer.isSkipInCreative();
        if (skipCreative && (player.getAbilities().instabuild || player.isSpectator())) {
            LOGGER.info("[Client] EntityInteractSpecific: {} — SKIPPED (creative/spectator)",
                    BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()));
            return;
        }

        // Check if config synced from server
        int timedEntityCount = InteractionProgressRenderer.getEntityDurations().size();
        if (timedEntityCount == 0) {
            LOGGER.info("[Client] EntityInteractSpecific: {} — SKIPPED (no entity rules synced from server)",
                    BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()));
            return;
        }

        Entity target = event.getTarget();
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        String entityIdStr = entityId.toString();

        // Check if entity is timed
        boolean isTimed = InteractionProgressRenderer.isTimedEntity(entityIdStr);
        int duration = InteractionProgressRenderer.getEntityDuration(entityIdStr);

        if (!isTimed || duration <= 0) {
            LOGGER.info("[Client] EntityInteractSpecific: {} — SKIPPED (not timed, duration={})", entityIdStr, duration);
            return;
        }

        // Cancel client-side interaction to prevent swing animation and predicted action
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);

        if (clientActive) {
            LOGGER.info("[Client] EntityInteractSpecific: {} — CANCELED repeat (already interacting)", entityIdStr);
            return;
        }

        // Start client-side tracking (actual start confirmed by ConfirmStartS2C)
        clientActive = true;
        clientTargetPos = null; // entity interaction, not block
        clientStartTick = 0; // will be set by ConfirmStartS2C
        clientDuration = duration;

        LOGGER.info("[Client] EntityInteractSpecific: {} — CANCELED (waiting for ConfirmStartS2C, duration={} ticks)",
                entityIdStr, duration);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        if (!clientActive) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            cancelClient("player_null");
            return;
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

        // Check if use key is still held (if holdToUse) — respects key remapping
        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelClient("released_button");
                return;
            }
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

    @SubscribeEvent
    public static void onClientLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        cancelClient("logout");
    }

    /**
     * Called when ConfirmStartS2C is received from server.
     * Sets the actual start tick for client-side progress calculation.
     */
    public static void onConfirmStart(int durationTicks) {
        clientDuration = durationTicks;
        long tick = Minecraft.getInstance().level.getGameTime();
        clientStartTick = tick;
        InteractionProgressRenderer.setClientStartTick(tick);
        LOGGER.info("[Client] ConfirmStartS2C: startTick={}, duration={} ticks", clientStartTick, durationTicks);
    }

    /**
     * Called when ConfirmCompleteS2C is received from server.
     * Cleans up client state without triggering red flash.
     */
    public static void onConfirmComplete() {
        LOGGER.info("[Client] ConfirmCompleteS2C: interaction completed successfully");
        clientActive = false;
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

    private static void cancelClient(String reason) {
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
            drawRing(gui, centerX, centerY, 32, 14, 3, progress, 0xFFFFFFFF, 0x999999, 255);
        }

        // If cancel flash is active, draw a separate wider red ring on top
        if (isCancelFlash) {
            // Wider ring: radius 14, thickness 5 (1 pixel wider on each side = 2 pixels wider total)
            int alpha = (int) (255 * cancelFlashAlpha);
            drawRing(gui, centerX, centerY, 36, 14, 5, 1.0f, 0xFF3333, 0x333333, alpha);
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
