package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BeastEditorRowsTest {
    /** In capitals: it changed. */
    private static List<String> fit(String... all) { return BeastEditorScreen.fit(List.of(all), 3, s -> s.equals(s.toUpperCase())); }

    @Test void aChangeFurtherDownIsBroughtIn() {
        assertEquals(List.of("a", "b", "c"), fit("a", "b", "c", "d"));
        assertEquals(List.of("a", "b", "D"), fit("a", "b", "c", "D"));
        assertEquals(List.of("a", "C", "E"), fit("a", "b", "C", "d", "E"));
        assertEquals(List.of("A", "B", "C"), fit("A", "B", "C", "D"));
        assertEquals(List.of("a"), fit("a"));
    }
}
