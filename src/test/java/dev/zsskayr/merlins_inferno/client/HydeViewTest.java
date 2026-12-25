package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HydeViewTest {
    @Test void theViewOpensAtOnceForAChargeAndLittleByLittleForASprint() {
        assertEquals(HydeView.CHARGE, HydeView.opens(RUN, CHARGE));
        assertEquals(HydeView.CHARGE, HydeView.opens(SPRINT, CHARGE));
        assertEquals(0, HydeView.pushes(.005), "its first push");
        assertTrue(HydeView.pushes(.015) > 0 && HydeView.pushes(.015) < HydeView.pushes(.025));
        assertEquals(HydeView.SPRINT, HydeView.pushes(.2));
        assertTrue(HydeView.SPRINT < HydeView.CHARGE / 2);
    }
    @Test void aSteadyPaceLeavesItAlone() {
        assertEquals(0, HydeView.opens(CHARGE, CHARGE));
        assertEquals(0, HydeView.opens(CHARGE, SPRINT), "coming out of a charge");
        assertEquals(0, HydeView.pushes(0));
        assertEquals(0, HydeView.pushes(-.05), "slowing down");
        assertEquals(0, BoostEffects.envelope(0));
    }
    @Test void onlyAHeavyLandingIsFelt() {
        assertEquals(0, HydeView.felt(HydeStride.hard(2, 9)));
        assertTrue(HydeView.felt(HydeStride.hard(8, 22)) > .5);
        assertTrue(HydeView.felt(1) <= 1 && HydeView.felt(1) > HydeView.felt(.5));
    }
}
