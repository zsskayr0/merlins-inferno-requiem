package dev.zsskayr.merlins_inferno.network;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class WyvernTripPayloadTest {
    @Test void aStarIsPutOnAndTakenOffAndTheOldestMakesRoom() {
        List<String> all = WyvernTripPayload.starred(WyvernTripPayload.starred(List.of(), "a"), "b");
        assertEquals(List.of("a", "b"), all);
        assertEquals(List.of("b"), WyvernTripPayload.starred(all, "a"));
        for (int i = 0; i < 300; i++) all = WyvernTripPayload.starred(all, "p" + i);
        assertEquals(128, all.size());
        assertEquals("p299", all.getLast());
    }
}
