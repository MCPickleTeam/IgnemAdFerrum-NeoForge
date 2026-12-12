package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerResolver.TimerResolution;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Single pipeline for all timed interactions.
 * Resolves the timer binding, cancels the event, starts the timer state,
 * and synchronizes the client.
 */
public class InteractionPipeline {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionPipeline.class);

    private static final InteractionPipeline INSTANCE = new InteractionPipeline();

    // get the singleton pipeline instance
    public static InteractionPipeline instance() {
        return INSTANCE;
    }

    // handle a timed interaction event.
    // context - the interaction context
    // returns true if a timer was started (including instant, 0-tick timers), false if vanilla behavior should proceed
    // Duration semantics:
    // - resolution == null: no binding found → vanilla behavior (not intercepted)
    // - ticks == -1: explicit exemption → vanilla behavior (not intercepted)
    // - ticks >= 0: timer starts (0 = instant completion through the pipeline, events fire, hooks execute)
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
            // No timer binding - vanilla behavior
            LOGGER.debug("[Pipeline] {} — no timer binding, vanilla behavior",
                    describeContext(context));
            return false;
        }

        int duration = resolution.ticks();
        if (duration < 0) {
            // -1 = explicit exemption - vanilla behavior
            LOGGER.debug("[Pipeline] {} — exempt (duration=-1), vanilla behavior",
                    describeContext(context));
            return false;
        }

        // duration >= 0: start the timer (0 = instant, but full pipeline logic executes)
        InteractionTimer.handleStart(context, duration, resolution.timerClass());

        LOGGER.debug("[Pipeline] {} — timer started for {} ticks (class={}, multiplier={})",
                describeContext(context), duration, resolution.timerClass().getId(), resolution.multiplier());

        return true;
    }

    // describe the interaction context for logging
    private static String describeContext(InteractionContext ctx) {
        return ctx.kind() +
                (ctx.hasBlockTarget() ? " @ " + ctx.targetPos() : "") +
                (ctx.hasEntityTarget() ? " entity=" + BuiltInRegistries.ENTITY_TYPE.getKey(ctx.targetEntity().getType()) : "") +
                (ctx.stack().isEmpty() ? "" : " item=" + ctx.stack().getItem().getDescriptionId());
    }
}
