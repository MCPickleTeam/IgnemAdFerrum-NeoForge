package net.picklejar.ignemadferrum.settings;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import net.picklejar.ignemadferrum.settings.Features.Feature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class FeaturesTest {
    @AfterEach
    void reset() {
        Features.apply(Map.of());
    }

    @Test
    void combatGivesBackWhatItTurnedOff() {
        Features.apply(Map.of());
        Features.set(Feature.BODY_AIM, false);
        Features.set(Feature.COMBAT, false);
        assertFalse(Features.on(Feature.STAMINA));

        Map<String, Boolean> saved = Features.snapshot();
        Features.apply(saved);
        Features.set(Feature.COMBAT, true);

        assertTrue(Features.on(Feature.STAMINA));
        assertTrue(Features.on(Feature.DIRECTIONAL_COMBAT));
        assertFalse(Features.on(Feature.BODY_AIM));
    }

    @Test
    void nothingLeaksFromTheLastWorld() {
        Features.apply(Map.of("skills", false));
        Features.apply(Map.of("wounds", false));
        assertTrue(Features.on(Feature.SKILLS));
        assertFalse(Features.on(Feature.WOUNDS));
    }
}
