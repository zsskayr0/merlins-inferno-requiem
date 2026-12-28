package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.client.MountLetter.State;
import java.util.List;
import org.junit.jupiter.api.Test;

class MountLetterTest {
    private static void run(State s, float ms) { for (float t = 0; t < ms; t += 10) s.update(10, 1); }

    @Test void itStaysForAsLongAsItTakesToRead() {
        var s = new State();
        s.hear(List.of("a", "b"));
        assertTrue(s.update(10, 1), "it comes once");
        assertFalse(s.update(10, 1));
        run(s, 8000);
        assertEquals(1, s.out);
        run(s, 1000);
        assertTrue(s.idle());
    }
    @Test void nothingMissedBringsNoLetter() {
        var s = new State();
        s.hear(List.of());
        assertTrue(s.idle());
    }
    @Test void theNewestAreShownWhenThereIsNoRoomForAll() {
        int[] rows = {2, 2, 1};
        assertEquals(0, MountLetter.first(rows, 59));
        assertEquals(1, MountLetter.first(rows, 58));
        assertEquals(2, MountLetter.first(rows, 1), "one at least");
    }
}
