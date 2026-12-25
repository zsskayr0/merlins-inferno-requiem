package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PlungeTest {
    private static int heard(Plunge plunge, int ticks, double falling, double speed) {
        int times = 0;
        for (int i = 0; i < ticks; i++) if (plunge.tick(1, falling, speed)) times++;
        return times;
    }
    @Test void aDescentIsNotADive() {
        var plunge = new Plunge();
        assertEquals(0, heard(plunge, 200, 20, 25), "steep but slow");
        assertEquals(0, heard(plunge, 200, 55, 95), "fast but shallow");
        assertEquals(0, heard(plunge, Plunge.SURE - 1, 60, 70), "a dip");
    }
    @Test void aDiveIsHeardOnceAndTheNextOnlyAfterARest() {
        var plunge = new Plunge();
        assertEquals(1, heard(plunge, 200, 60, 70));
        heard(plunge, Plunge.REST / 2, 0, 70);
        assertEquals(0, heard(plunge, 100, 60, 70));
        heard(plunge, Plunge.REST, 0, 70);
        assertEquals(1, heard(plunge, 100, 60, 70));
    }
    @Test void everyWyvernCanDiveThatFast() {
        for (var species : WyvernSpecies.values()) assertTrue(species.flight.dive() > Plunge.SINKING * 1.3, species.toString());
    }
}
