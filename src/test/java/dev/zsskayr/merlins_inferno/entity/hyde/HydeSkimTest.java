package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HydeSkimTest {
    private static final double TOP = 62 + 8 / 9.0, AT = TOP + HydeSkim.CLEAR, RUN = 1;

    @Test void atARunTheWaterBearsItAndAsItStopsItGoesUnder() {
        double y = AT;
        for (double pace = 3.1; pace >= HydeSkim.SLOWEST; pace -= .09) assertEquals(AT, y = HydeSkim.bears(y, y - .08, TOP, pace, true, false), 1e-9);
        assertTrue(Double.isNaN(HydeSkim.bears(y, y - .08, TOP, HydeSkim.SLOWEST - .001, true, false)));
        assertTrue(Double.isNaN(HydeSkim.bears(y, y - .08, TOP, 0, true, false)));
    }

    @Test void nothingTakesItForBeingInTheWater() {
        // the game looks from a thousandth over its feet
        assertTrue(AT + .001 > TOP);
    }

    @Test void itGoesOffTheBankOnToTheWaterAndComesDownOnItFromALeap() {
        assertEquals(AT, HydeSkim.bears(63, 62.92, TOP, RUN, true, false), 1e-9);
        assertEquals(AT, HydeSkim.bears(64, 62.5, TOP, RUN, false, false), 1e-9);
        assertTrue(Double.isNaN(HydeSkim.bears(65, 64, TOP, RUN, false, false)), "still in the air");
    }

    @Test void onTheBankItKeepsToTheBankAndInTheShallowsItComesUpFromTheBed() {
        assertTrue(Double.isNaN(HydeSkim.bears(63, 63, TOP, RUN, true, true)));
        assertEquals(AT, HydeSkim.bears(62, 62, TOP, RUN, true, true), 1e-9);
    }

    @Test void itGoesUpAndDownAStreamButNotUpOutOfALake() {
        assertEquals(AT, HydeSkim.bears(AT - 1, AT - 1.08, TOP, RUN, true, false), 1e-9);
        assertEquals(AT, HydeSkim.bears(AT + .5, AT + .42, TOP, RUN, true, false), 1e-9);
        assertTrue(Double.isNaN(HydeSkim.bears(AT - 2, AT - 2, TOP, RUN, true, false)));
    }

    @Test void whereThereIsNoWaterNothingBearsIt() {
        assertTrue(Double.isNaN(HydeSkim.bears(63, 62.9, Double.NaN, RUN, true, false)));
    }
}
