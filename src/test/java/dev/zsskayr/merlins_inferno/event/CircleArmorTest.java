package dev.zsskayr.merlins_inferno.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CircleArmorTest {
    private static float taken(float damage, float byArmor, float piece, int pieces) {
        return damage - CircleArmorHandler.reduction(damage, byArmor, piece * pieces);
    }

    @Test void aFullSetCutsWhatTheArmorLetThrough() {
        // a blow of 40 of which the game's armor stops 80 %
        assertEquals(7.68F, taken(40, 32, CircleArmorHandler.LUMINITE_CUT, 4), 1e-4F);
        assertEquals(7.52F, taken(40, 32, CircleArmorHandler.EBONY_CUT, 4), 1e-4F);
        assertEquals(7.36F, taken(40, 32, CircleArmorHandler.ELDREN_CUT, 4), 1e-4F);
    }

    @Test void luminiteIsTheLeastAndEldrenTheMost() {
        assertTrue(0 < CircleArmorHandler.LUMINITE_CUT);
        assertTrue(CircleArmorHandler.LUMINITE_CUT < CircleArmorHandler.EBONY_CUT);
        assertTrue(CircleArmorHandler.EBONY_CUT < CircleArmorHandler.ELDREN_CUT);
    }

    @Test void itNeverHealsNorHurts() {
        assertEquals(0, taken(0, 0, CircleArmorHandler.ELDREN_CUT, 4), 0);
        assertEquals(0, taken(5, 5, CircleArmorHandler.ELDREN_CUT, 4), 0);
        assertEquals(40, taken(40, 0, 0, 4), 0);
    }
}
