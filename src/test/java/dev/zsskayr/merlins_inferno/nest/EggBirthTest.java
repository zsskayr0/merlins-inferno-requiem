package dev.zsskayr.merlins_inferno.nest;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import org.junit.jupiter.api.Test;

class EggBirthTest {
    private static final double PACE = .56;

    @Test void eachPartOfItComesAfterTheLast() {
        for (WyvernSpecies s : WyvernSpecies.values()) {
            double on = EggBirth.onward(EggBirth.near(s), PACE);
            double[] at = {0, EggBirth.opens(s), EggBirth.looks(s), EggBirth.calls(s), EggBirth.walks(s), EggBirth.rests(s, on), EggBirth.LONG, EggBirth.GONE};
            for (int i = 1; i < at.length; i++) assertTrue(at[i] > at[i - 1], s + " " + i);
            assertTrue(EggBirth.open(s) > EggBirth.opens(s));
        }
    }
    @Test void itClimbsOutWithoutSlidingOrJumping() {
        for (WyvernSpecies s : WyvernSpecies.values()) {
            double on = EggBirth.onward(EggBirth.near(s), PACE), far = 0, high = EggBirth.BED;
            for (double b = 0; b < EggBirth.LONG; b += .05) {
                double f = EggBirth.far(s, b, on, PACE), h = EggBirth.high(s, b, on, EggBirth.BED, -.5);
                assertTrue(f >= far - 1e-9 && f - far < .1, s + " at " + b);
                assertTrue(Math.abs(h - high) < .2, s + " at " + b);
                if (b < EggBirth.walks(s)) assertEquals(0, f);
                far = f;
                high = h;
            }
            assertEquals(EggBirth.near(s), far, .08);
            assertEquals(-.5, high, 1e-9);
        }
    }
    @Test void walledInItStaysInItsBed() {
        for (WyvernSpecies s : WyvernSpecies.values()) for (double b = 0; b < EggBirth.LONG; b += .5) {
            assertEquals(0, EggBirth.far(s, b, -1, PACE));
            assertEquals(EggBirth.BED, EggBirth.high(s, b, -1, EggBirth.BED, 0));
            assertEquals(0, EggBirth.leaping(s, b, -1));
        }
    }
    @Test void whatIsToldLateIsNotSeenAsAJump() {
        EggSigns signs = new EggSigns(WyvernSpecies.SOLSTICE, 5);
        signs.right = true;
        signs.tick();
        signs.day = 3;
        signs.near = true;
        signs.front = 3;
        double day = signs.day(1), front = signs.front(1);
        for (int i = 0; i < 100; i++) {
            signs.tick();
            assertTrue(signs.day(1) - day <= .0501 && Math.abs(signs.front(1) - front) < .4);
            day = signs.day(1);
            front = signs.front(1);
        }
        assertEquals(3, day, 1e-6);
        signs.born(0);
        for (int i = 0; i < 40; i++) signs.tick();
        signs.born(37); // a little off: it goes on as it was
        assertEquals(2, signs.birth(0), 1e-6);
        signs.born(80);
        assertEquals(4, signs.birth(0), 1e-6);
    }
}
