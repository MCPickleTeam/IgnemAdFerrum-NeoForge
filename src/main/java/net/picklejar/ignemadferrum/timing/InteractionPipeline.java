package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerResolver.TimerResolution;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InteractionPipeline {
    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionPipeline.class);

    private static final InteractionPipeline INSTANCE = new InteractionPipeline();

    public static InteractionPipeline instance() {
        return INSTANCE;
    }

    public boolean handle(InteractionContext context) {
        if (!ModConfigs.getTiming().isEnabled()) {
            return false;
        }

        if (ModConfigs.getTiming().isSkipInCreative() &&
            (context.player().getAbilities().instabuild || context.player().isSpectator())) {
            return false;
        }

        TimerResolver resolver = TimerResolver.instance();
        TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            LOGGER.debug("[Pipeline] {} — no timer binding, vanilla behavior",
                    describeContext(context));
            return false;
        }

        int duration = resolution.ticks();
        if (duration < 0) {
            LOGGER.debug("[Pipeline] {} — exempt (duration=-1), vanilla behavior",
                    describeContext(context));
            return false;
        }

        InteractionTimer.handleStart(context, duration, resolution.timerClass());

        LOGGER.debug("[Pipeline] {} — timer started for {} ticks (class={}, multiplier={})",
                describeContext(context), duration, resolution.timerClass().getId(), resolution.multiplier());

        return true;
    }

    private static String describeContext(InteractionContext ctx) {
        return ctx.kind() +
                (ctx.hasBlockTarget() ? " @ " + ctx.targetPos() : "") +
                (ctx.hasEntityTarget() ? " entity=" + BuiltInRegistries.ENTITY_TYPE.getKey(ctx.targetEntity().getType()) : "") +
                (ctx.stack().isEmpty() ? "" : " item=" + ctx.stack().getItem().getDescriptionId());
    }
}
