package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ToolSlotsTest {
    private static ToolSlots.Slot slot(String id) throws IOException {
        return ToolSlots.parse(id, JsonParser.parseString(Files.readString(
                Path.of("src", "main", "resources", "data", "epos", "smithing", "slots", id + ".json"))).getAsJsonObject());
    }

    @Test
    void guardAndPommelGoOnAShortGripAndAStick() throws IOException {
        assertEquals(List.of("short", "normal"), slot("guard").handleLengths());
        assertEquals(List.of("short", "normal"), slot("pommel").handleLengths());
        assertEquals(List.of(), slot("wrap").handleLengths());
    }

    @Test
    void oneLengthMayBeWrittenWithoutAList() {
        assertEquals(List.of("short"), ToolSlots.parse("a", JsonParser.parseString("{'handle_length':'short'}").getAsJsonObject()).handleLengths());
    }
}
