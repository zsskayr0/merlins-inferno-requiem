package dev.zsskayr.merlins_inferno.hyde;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise.Gait;
import org.junit.jupiter.api.Test;

class HydeCruiseTest {
    @Test void easesToATrotAndGoesBackToPace() {
        var cruise = new HydeCruise(Gait.SPRINT);
        assertEquals(Gait.SPRINT, cruise.tick(150, false));
        assertEquals(Gait.SPRINT, cruise.tick(41, false));
        assertEquals(Gait.TROT, cruise.tick(40, false));
        assertEquals(Gait.TROT, cruise.tick(99, false));
        assertEquals(Gait.SPRINT, cruise.tick(100, false));
    }

    @Test void stopsOnlyWhenCriticalThenMovesAgain() {
        var cruise = new HydeCruise(Gait.CHARGE);
        assertNull(cruise.tick(10, false));
        assertNull(cruise.tick(30, true));
        assertNull(cruise.tick(39, false));
        assertEquals(Gait.TROT, cruise.tick(40, false));
        assertEquals(Gait.CHARGE, cruise.tick(130, false));
    }

    @Test void slowPacesNeedNoEasing() {
        assertEquals(Gait.WALK, new HydeCruise(Gait.WALK).tick(20, false));
        assertEquals(Gait.TROT, new HydeCruise(Gait.TROT).tick(20, false));
    }
}
