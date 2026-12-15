package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydeDenApronTest {
    @Test
    void theSkirtFallsToTheGroundAtItsEdge() {
        int r = HydeDenApron.radius(58);
        assertEquals(9, r, "a big den reaches nine blocks out");
        assertEquals(5, HydeDenApron.radius(20), "a small one five");
        double last = Double.MAX_VALUE;
        for (int d = 1; d <= r; d++) {
            double rise = HydeDenApron.rise(12, d, r, false);
            assertTrue(rise <= last, "never rises away from the rock");
            last = rise;
        }
        assertTrue(HydeDenApron.rise(12, r, r, false) < 1, "and meets the ground at the edge");
        assertEquals(0, HydeDenApron.rise(12, r + 1, r, false));
    }

    @Test
    void theSkirtIsConcaveAndCapped() {
        int r = 9;
        double near = HydeDenApron.rise(6, 1, r, false), mid = HydeDenApron.rise(6, 5, r, false);
        assertTrue(mid < near / 2, "steep at the foot of the rock, flat further out");
        assertEquals(HydeDenApron.MAX_RISE, HydeDenApron.rise(40, 1, r, false), "a wall gets a talus, not a ramp to its top");
        assertEquals(HydeDenApron.MAX_RISE / 2.0, HydeDenApron.rise(40, 1, r, true), "softer on the open side");
        assertEquals(0, HydeDenApron.rise(0, 1, r, false), "no rock above the ground, no skirt");
    }

    @Test
    void noiseStaysInRangeAndIsSmooth() {
        for (int x = -50; x < 50; x++) for (int z = -50; z < 50; z++) {
            double n = HydeDenApron.noise(x, z, 99, 5);
            assertTrue(n >= -1 && n <= 1);
            assertTrue(Math.abs(n - HydeDenApron.noise(x + 1, z, 99, 5)) < .6, "neighbours stay close");
        }
    }
}
