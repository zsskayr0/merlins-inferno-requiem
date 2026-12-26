package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The Box opens in the middle of the screen, and only then the inventory comes out. */
class PandoraOpeningTest {
    private static final PandoraOpening REST = new PandoraOpening(1, 1, PandoraOpening.CLIP, 1, 1, 1, 1, 1);

    @Test void itBeginsShutAndEndsAtRest() {
        for (boolean stands : new boolean[]{true, false}) {
            PandoraOpening first = PandoraOpening.at(stands, 0);
            assertEquals(0, first.rise() + first.clip() + first.light() + first.sheet() + first.ink() + first.aside() + first.dusk());
            assertEquals(REST, PandoraOpening.at(stands, PandoraOpening.length(stands)));
        }
    }

    @Test void closingBeginsAtRestAndEndsWhereItWas() {
        for (boolean stands : new boolean[]{true, false}) {
            assertEquals(REST, PandoraOpening.closing(stands, 0));
            PandoraOpening last = PandoraOpening.closing(stands, PandoraOpening.CLOSING);
            assertEquals(0, last.rise() + last.clip() + last.light() + last.sheet() + last.aside() + last.dusk());
        }
    }

    @Test void everythingWaitsForWhatItComesOutOf() {
        for (boolean stands : new boolean[]{true, false}) for (float t = 0; t < PandoraOpening.length(stands); t += .01F) {
            PandoraOpening now = PandoraOpening.at(stands, t);
            if (now.sheet() > 0) assertTrue(PandoraBoxShape.lid(now.clip()) > 75, "the sheet against the lid at " + t);
            if (now.aside() > 0) assertTrue(now.sheet() == 1 && now.rise() == 1 && now.grow() > .97F, "aside before it is open at " + t);
        }
        for (float t = 0; t < PandoraOpening.CLOSING; t += .01F) {
            PandoraOpening now = PandoraOpening.closing(true, t);
            if (now.clip() < .5F) assertTrue(now.sheet() == 0 && now.aside() == 0, "the lid on the sheet at " + t);
        }
    }
}
