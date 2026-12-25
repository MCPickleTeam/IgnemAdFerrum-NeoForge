package net.picklejar.ignemadferrum.common.map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MapCopiesTest {
    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final String DESCRIPTOR = "iaf/maps/terral_map.json";
    private static final String PICTURE = "iaf/maps/terralbiomepackmap.png";

    @Test
    void theMapScreenReadsTheSameDescriptorAsTheWorld() throws IOException {
        assertEquals(read("data"), read("assets"));
    }

    @Test
    void theMapScreenShowsTheSamePictureAsTheWorld() throws IOException {
        assertEquals(-1, Files.mismatch(RESOURCES.resolve("data").resolve(PICTURE), RESOURCES.resolve("assets").resolve(PICTURE)));
    }

    private static JsonElement read(String side) throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(side).resolve(DESCRIPTOR)));
    }
}
