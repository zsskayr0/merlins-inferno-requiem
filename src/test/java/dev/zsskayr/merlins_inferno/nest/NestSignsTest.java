package dev.zsskayr.merlins_inferno.nest;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NestSignsTest {
    private long now = 1000;
    private void tick(NestSigns s, Map<Integer, Long> coming, double far, boolean whole) { s.tick(coming, 0, List.of(), -1, far, true, whole, now++); }

    @Test void oneSetsOutLandsAndIsForgotten() {
        NestSigns s = new NestSigns(5);
        tick(s, Map.of(), .2, false);
        long since = now;
        for (int i = 0; i < NestSigns.ARRIVES; i++) tick(s, Map.of(7, since), .21, false);
        assertEquals(1, s.coming().size());
        assertEquals(1, s.coming().getFirst().way(1), .04);
        assertEquals(-1, s.coming().getFirst().stood(0));
        tick(s, Map.of(), .21, false);
        assertTrue(s.coming().getFirst().stood(0) >= 0);
        for (int i = 0; i <= NestSigns.LATELY; i++) tick(s, Map.of(), .21, false);
        assertTrue(s.coming().isEmpty());
    }
    @Test void oneAlreadyUnderWayIsSeenWhereItIs() {
        NestSigns s = new NestSigns(5);
        tick(s, Map.of(3, now - 15), .2, false);
        assertEquals(.5, s.coming().getFirst().way(0), .05);
    }
    @Test void onlyWhoSawItFinishedSeesTheLastMoment() {
        NestSigns late = new NestSigns(1), there = new NestSigns(1);
        for (int i = 0; i < 40; i++) {
            tick(late, Map.of(), 1, true);
            tick(there, Map.of(), 1, i >= 20);
        }
        assertEquals(-1, late.ended(0));
        assertEquals(.95, there.ended(0), .06);
        for (int i = 0; i < 300; i++) tick(there, Map.of(), 1, true);
        assertEquals(-1, there.ended(0));
        assertEquals(.38, there.air(0), .001);
    }
}
