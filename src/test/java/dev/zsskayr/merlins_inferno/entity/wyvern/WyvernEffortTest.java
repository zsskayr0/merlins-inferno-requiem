package dev.zsskayr.merlins_inferno.entity.wyvern;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WyvernEffortTest {
    @Test void fireRunsFromFullToTheBreathItGoesOutAt() {
        var e = new WyvernEffort();
        e.lit(80);
        assertEquals(1, e.fire(80, 12));
        assertEquals(.5, e.fire(46, 12), .001);
        assertEquals(0, e.fire(12, 12));
        // Lit again on what is left, it is full again.
        e.lit(40);
        assertEquals(1, e.fire(40, 12));
        assertEquals(0, new WyvernEffort().fire(5, 12));
    }

    @Test void chargeOnFootIsOneRunOverBothClips() {
        var e = new WyvernEffort();
        e.began("charge_start", "run", 100);
        assertEquals(1, e.charge("charge_start", 100));
        e.began("charge", "charge_start", 109);
        assertEquals(1 - 9F / WyvernEffort.CHARGE_TICKS, e.charge("charge", 109), .001);
        assertEquals(0, e.charge("charge", 100 + WyvernEffort.CHARGE_TICKS), .001);
        assertEquals(-1, e.charge("charge_hit", 120));
        assertEquals(-1, e.charge("idle", 120));
    }

    @Test void strikeOutOfADiveEndsByItself() {
        assertEquals(1, WyvernEffort.strike("strike_front", 0));
        assertEquals(.5, WyvernEffort.strike("strike_left", 11), .001);
        assertEquals(-1, WyvernEffort.strike("strike_left", 23));
        assertEquals(-1, WyvernEffort.strike("fire_steady", 3));
    }
}
