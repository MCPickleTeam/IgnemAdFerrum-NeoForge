package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GreatSwordTest {
    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of("src", "main", "resources", "data", "epos").resolve(path))).getAsJsonObject();
    }

    @Test
    void itsOwnKnowledgeTeachesToSetItOnAStick() throws IOException {
        HeadKinds.Kind kind = HeadKinds.parse("great_sword", json("smithing/kinds/great_sword.json"));
        assertEquals("normal", kind.handle());
        assertTrue(kind.blade());
        assertTrue(json("knowledge/faction/dareolant/great_sword.json").get("implies").toString().contains(kind.knowledge()));
        assertTrue(json("knowledge/standard/great_sword.json").get("implies").toString().contains(ModularTools.combo("great_sword", kind.handle())));
    }
}
