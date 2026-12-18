package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AssemblyTest {
    @Test
    void swordSavesAndLoads() {
        Assembly sword = new Assembly(Map.of(
                "head", new Assembly.Part("iaf:short_sword_iron", 61),
                "handle", new Assembly.Part("iaf:short_handle", 40),
                "guard", new Assembly.Part("iaf:guard_iron", 12),
                "binding", new Assembly.Part("iaf:rivets_iron", 33),
                "wrap", new Assembly.Part("iaf:leather", -1)));
        JsonElement saved = Assembly.CODEC.encodeStart(JsonOps.INSTANCE, sword).getOrThrow();
        assertEquals(sword, Assembly.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }
}
