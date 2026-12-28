package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ForgeOpeningTest {
    private static final ForgeOpening SHUT = new ForgeOpening(0, 0, 0, 0, 0, 0, 0), OPEN = new ForgeOpening(1, 1, 1, 1, 1, 1, 1);

    @Test void itGoesFromNothingToAllAndBack() {
        assertEquals(SHUT, ForgeOpening.at(0));
        assertEquals(OPEN, ForgeOpening.at(ForgeOpening.RISEN));
        assertEquals(OPEN, ForgeOpening.closing(0, 1));
        ForgeOpening gone = ForgeOpening.closing(ForgeOpening.CLOSING, 1);
        assertEquals(0, gone.sheet() + gone.bag() + gone.forge() + gone.ribbons() + gone.dusk());
    }

    @Test void onlyTheHeatIsStillOnItsWayOnceItCanBeUsed() {
        ForgeOpening usable = ForgeOpening.at(ForgeOpening.LENGTH);
        assertTrue(usable.rise() > 0 && usable.rise() < 1);
        assertEquals(OPEN, new ForgeOpening(usable.sheet(), usable.bag(), usable.forge(), usable.ribbons(), 1, usable.boxes(), usable.dusk()));
        assertEquals(usable.rise(), ForgeOpening.closing(0, usable.rise()).rise());
    }

    @Test void theFireClimbsOnlyOnceTheSheetIsNearlyThere() {
        for (float t = 0; t < ForgeOpening.RISEN; t += .01F) if (ForgeOpening.at(t).rise() > 0) assertTrue(ForgeOpening.at(t).sheet() > .9F);
    }
}
