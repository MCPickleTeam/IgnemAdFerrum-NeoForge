package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class AssemblyGuessTest {
    @Test
    void standardHandlesComeFromItsOwnCombos() {
        List<String> implied = List.of("iaf:combo/long_sword/normal", "iaf:combo/long_sword/short", "iaf:combo/spear/long", "iaf:part/guard");
        assertEquals(List.of("normal", "short"), AssemblyGuess.lengths("long_sword", implied));
        assertEquals(List.of(), AssemblyGuess.lengths("pick", implied));
    }
}
