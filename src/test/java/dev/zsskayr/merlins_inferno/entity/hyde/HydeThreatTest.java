package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HydeThreatTest {
    /** Growls for so many ticks at a player who goes from one distance to another, in blocks. */
    private static HydeThreat growl(int ticks, double from, double to) {
        var threat = new HydeThreat();
        threat.begin();
        for (int t = 1; t <= ticks; t++) threat.watch(from + (to - from) * t / ticks, true, false);
        return threat;
    }

    @Test void itNeverChargesBeforeTheGrowlIsOver() {
        assertFalse(growl(HydeThreat.GROWLS - 1, 12, 3).charges());
        var struck = new HydeThreat();
        struck.begin();
        for (int t = 1; t < HydeThreat.GROWLS; t++) {
            struck.watch(5, true, true);
            assertFalse(struck.charges(), "tick " + t);
        }
        struck.watch(5, true, true);
        assertTrue(struck.charges());
    }

    @Test void itLetsAloneWhoeverKeepsOffOrBacksAway() {
        assertFalse(growl(60, 10, 10).charges(), "stood still well away");
        assertFalse(growl(60, 8, 14).charges(), "backed away");
    }

    @Test void itChargesWhoeverComesOnStaysCloseOrStrikes() {
        assertTrue(growl(60, 13, 7.5).charges(), "came on");
        assertTrue(growl(60, 5, 5).charges(), "stayed close");
        var threat = growl(60, 12, 12);
        assertFalse(threat.charges());
        threat.watch(12, false, true);
        assertTrue(threat.charges(), "shot it from afar");
    }

    @Test void whatTheyDoBeforeTheyCanHaveHeardItDoesNotCount() {
        var threat = new HydeThreat();
        threat.begin();
        for (int t = 1; t < HydeThreat.HEEDS; t++) threat.watch(13 - t * .2, true, false);
        for (int t = 0; t < 60; t++) threat.watch(9.4, true, false);
        assertFalse(threat.charges(), "walked in unaware, then stopped");
    }

    @Test void aNewEncounterStartsWithANewWarning() {
        var threat = growl(60, 5, 5);
        threat.begin();
        assertFalse(threat.growled());
        assertFalse(threat.charges());
    }
}
