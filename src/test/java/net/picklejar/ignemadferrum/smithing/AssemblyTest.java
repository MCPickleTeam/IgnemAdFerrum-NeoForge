package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AssemblyTest {
    @Test
    void oldSwordKeepsItsParts() {
        Assembly sword = Assembly.fromLegacy(
                Map.of("head", "short_sword_iron", "handle", "short_handle", "guard", "guard_iron", "binding", "rivets_iron", "wrap", "leather"),
                null, Map.of("head", 61, "handle", 40, "guard", 12, "binding", 33), Set.of("guard"), 55, key -> "iaf:" + key);
        assertEquals(new Assembly(Map.of(
                "head", new Assembly.Part("iaf:short_sword_iron", 61, false),
                "handle", new Assembly.Part("iaf:short_handle", 40, false),
                "guard", new Assembly.Part("iaf:guard_iron", 12, true),
                "binding", new Assembly.Part("iaf:rivets_iron", 33, false),
                "wrap", new Assembly.Part("iaf:leather", -1, false))), sword);
        JsonElement saved = Assembly.CODEC.encodeStart(JsonOps.INSTANCE, sword).getOrThrow();
        assertEquals(sword, Assembly.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void oldestPickStickAndTwine() {
        Assembly pick = Assembly.fromLegacy(Map.of("handle", "stick", "wrap", "twine"), "pick_iron", null, Set.of(), 70, key -> key);
        assertEquals(new Assembly(Map.of(
                "head", new Assembly.Part("pick_iron", 70, false),
                "handle", new Assembly.Part("handle", -1, false),
                "binding", new Assembly.Part("lashing", -1, false))), pick);
    }
}
