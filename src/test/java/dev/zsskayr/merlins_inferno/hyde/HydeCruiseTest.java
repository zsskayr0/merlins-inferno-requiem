package dev.zsskayr.merlins_inferno.hyde;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise.Gait;
import org.junit.jupiter.api.Test;

class HydeCruiseTest {
    @Test void easesToARunAndGoesBackToPace() {
        var cruise = new HydeCruise(Gait.SPRINT);
        assertEquals(Gait.SPRINT, cruise.tick(1, false));
        assertEquals(Gait.SPRINT, cruise.tick(.36, false));
        assertEquals(Gait.RUN, cruise.tick(.35, false));
        assertEquals(Gait.RUN, cruise.tick(.74, false));
        assertEquals(Gait.SPRINT, cruise.tick(.75, false));
    }

    @Test void stopsOnlyWhenSpentThenMovesAgain() {
        var cruise = new HydeCruise(Gait.CHARGE);
        assertNull(cruise.tick(.05, false));
        assertNull(cruise.tick(.3, true));
        assertNull(new HydeCruise(Gait.CHARGE).tick(.01, false));
        assertEquals(Gait.TROT, cruise.tick(.2, false));
        assertEquals(Gait.RUN, cruise.tick(.3, false));
        assertEquals(Gait.CHARGE, cruise.tick(.8, false));
    }

    @Test void slowPacesNeedNoEasing() {
        assertEquals(Gait.WALK, new HydeCruise(Gait.WALK).tick(.1, false));
        assertEquals(Gait.TROT, new HydeCruise(Gait.TROT).tick(.1, false));
        assertEquals(Gait.RUN, new HydeCruise(Gait.RUN).tick(.2, false));
    }
    @Test void burningLowItEasesOffForBreathAndCatchesFireAgain() {
        var cruise = new HydeCruise(Gait.TROT);
        cruise.lit(true);
        assertEquals(Gait.SPRINT, cruise.tick(.9, false));
        assertTrue(cruise.burns());
        assertEquals(Gait.RUN, cruise.tick(.34, false));
        assertFalse(cruise.burns());
        assertEquals(Gait.SPRINT, cruise.tick(.76, false));
        assertTrue(cruise.burns());
        cruise.lit(false);
        assertEquals(Gait.TROT, cruise.tick(.9, false));
        assertFalse(cruise.burns());
    }
}
