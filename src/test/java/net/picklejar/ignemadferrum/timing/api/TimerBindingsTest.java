package net.picklejar.ignemadferrum.timing.api;

import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for TimerBindings public API.
 * Tests that the API methods are accessible and TimerClass has programmatic tags.
 * Note: Tag-based tests require Minecraft runtime (registries), so they test
 * the API structure rather than actual tag resolution.
 */
class TimerBindingsTest {

    @Test
    void timerClass_ids_areCorrect() {
        assertEquals(Identifier.fromNamespaceAndPath("iaf", "container"), TimerClass.CONTAINER.getId());
        assertEquals(Identifier.fromNamespaceAndPath("iaf", "workstation"), TimerClass.WORKSTATION.getId());
        assertEquals(Identifier.fromNamespaceAndPath("iaf", "mount"), TimerClass.MOUNT.getId());
        assertEquals(Identifier.fromNamespaceAndPath("iaf", "hang"), TimerClass.HANG.getId());
        assertEquals(Identifier.fromNamespaceAndPath("iaf", "place_block"), TimerClass.PLACE_BLOCK.getId());
    }

    @Test
    void timerResolver_instance_isNotNull() {
        TimerResolver resolver = TimerResolver.instance();
        assertNotNull(resolver);
    }

    @Test
    void timerResolver_defaultMultipliers() {
        TimerResolver resolver = TimerResolver.instance();
        assertEquals(1.0, resolver.getGlobalMultiplier());
        assertTrue(resolver.getClassMultipliers().isEmpty(), "No class multipliers set by default");
    }

    @Test
    void timerResolver_setClassMultiplier() {
        TimerResolver resolver = TimerResolver.instance();
        resolver.setClassMultiplier("container", 0.5);
        Double mult = resolver.getClassMultipliers().get("container");
        assertEquals(0.5, mult);
    }

    @Test
    void timerResolver_setGlobalMultiplier() {
        TimerResolver resolver = TimerResolver.instance();
        resolver.setGlobalMultiplier(2.0);
        assertEquals(2.0, resolver.getGlobalMultiplier());
    }

    @Test
    void timerClass_getById_returnsCorrectClass() {
        assertEquals(TimerClass.CONTAINER, TimerClass.getById(Identifier.fromNamespaceAndPath("iaf", "container")));
        assertEquals(TimerClass.WORKSTATION, TimerClass.getById(Identifier.fromNamespaceAndPath("iaf", "workstation")));
        assertEquals(TimerClass.MOUNT, TimerClass.getById(Identifier.fromNamespaceAndPath("iaf", "mount")));
        assertNull(TimerClass.getById(Identifier.fromNamespaceAndPath("unknown", "unknown")));
    }
}
