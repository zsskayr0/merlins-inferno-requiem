package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Wherever there is room to look from, the Box in the world fills the same place in the window. */
class PandoraLensTest {
    private static final double BELOW = 143, UNIT = 8.2 * 32;

    @Test void theRimAndTheLidComeToTheirPlaces() {
        for (double away : new double[]{.4, 1, 2.2, 3.6}) for (double above : new double[]{20, 32, 46, 62, 76}) {
            PandoraLens lens = PandoraLens.fit(away, above, BELOW, UNIT);
            double pitch = Math.toRadians(lens.pitch()), up = Math.toRadians(above);
            // the camera, seen from the rim, turned into its own look
            double depth = away * Math.cos(up - pitch), under = away * Math.sin(up - pitch);
            assertEquals(BELOW, lens.focal() * under / depth, .01, away + " " + above);
            assertEquals(UNIT, lens.unit(2 * PandoraLens.HALF_DEEP), .01, away + " " + above);
            assertTrue(lens.unit(0) > lens.unit(PandoraLens.HALF_DEEP) && lens.unit(PandoraLens.HALF_DEEP) > UNIT);
        }
    }
}
