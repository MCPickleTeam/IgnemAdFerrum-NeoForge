package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.network.ConfirmStartS2C;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import net.picklejar.ignemadferrum.timing.model.TimerResolver.TimerResolution;

/**
 * Single pipeline for all timed interactions.
 * Resolves the timer binding, cancels the event, starts the timer state,
 * and synchronizes the client.
 */
public class InteractionPipeline {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionPipeline.class);

    private static final InteractionPipeline INSTANCE = new InteractionPipeline();

    /**
     * Get the singleton pipeline instance.
     */
    public static InteractionPipeline instance() {
        return INSTANCE;
    }

    /**
     * Handle a timed interaction event.
     * @param context the interaction context
     * @return true if a timer was started (including instant, 0-tick timers), false if vanilla behavior should proceed
     * 
     * Duration semantics:
     * - resolution == null: no binding found → vanilla behavior (not intercepted)
     * - ticks == -1: explicit exemption → vanilla behavior (not intercepted)
     * - ticks >= 0: timer starts (0 = instant completion through the pipeline, events fire, hooks execute)
     */
    public boolean handle(InteractionContext context) {
        // Check if module is enabled
        if (!ModConfigs.getTiming().isEnabled()) {
            return false;
        }

        // Skip creative/spectator
        if (ModConfigs.getTiming().isSkipInCreative() &&
            (context.player().getAbilities().instabuild || context.player().isSpectator())) {
            return false;
        }

        // Resolve timer binding
        TimerResolver resolver = TimerResolver.instance();
        TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            // No timer binding — vanilla behavior
            LOGGER.info("[Pipeline] {} — no timer binding, vanilla behavior",
                    describeContext(context));
            return false;
        }

        int duration = resolution.ticks();
        if (duration < 0) {
            // -1 = explicit exemption — vanilla behavior
            LOGGER.info("[Pipeline] {} — exempt (duration=-1), vanilla behavior",
                    describeContext(context));
            return false;
        }

        // duration >= 0: start the timer (0 = instant, but full pipeline logic executes)
        InteractionTimer.handleStart(context, duration, resolution.timerClass());

        LOGGER.info("[Pipeline] {} — timer started for {} ticks (class={}, multiplier={})",
                describeContext(context), duration, resolution.timerClass().getId(), resolution.multiplier());

        return true;
    }

    /**
     * Describe the interaction context for logging.
     */
    private static String describeContext(InteractionContext ctx) {
        return ctx.kind() +
                (ctx.hasBlockTarget() ? " @ " + ctx.targetPos() : "") +
                (ctx.hasEntityTarget() ? " entity=" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(ctx.targetEntity().getType()) : "") +
                (ctx.stack().isEmpty() ? "" : " item=" + ctx.stack().getItem().getDescriptionId());
    }
}
