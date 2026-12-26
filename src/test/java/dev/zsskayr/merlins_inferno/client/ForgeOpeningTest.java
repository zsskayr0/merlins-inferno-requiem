package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ForgeOpeningTest {
    private static final ForgeOpening SHUT = new ForgeOpening(0, 0, 0, 0, 0, 0, 0), OPEN = new ForgeOpening(1, 1, 1, 1, 1, 1, 1);

    @Test void itGoesFromNothingToAllAndBack() {
        assertEquals(SHUT, ForgeOpening.at(0));
        assertEquals(OPEN, ForgeOpening.at(ForgeOpening.LENGTH));
        assertEquals(OPEN, ForgeOpening.closing(0));
        ForgeOpening gone = ForgeOpening.closing(ForgeOpening.CLOSING);
        assertEquals(0, gone.sheet() + gone.bag() + gone.forge() + gone.ribbons() + gone.dusk());
    }

    @Test void theFireClimbsOnlyOnceTheSheetIsNearlyThere() {
        for (float t = 0; t < ForgeOpening.LENGTH; t += .01F) if (ForgeOpening.at(t).rise() > 0) assertTrue(ForgeOpening.at(t).sheet() > .9F);
    }
}
