package dev.zsskayr.merlins_inferno.entity.courser;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CourserStopTest {
    private static int heard(CourserStop stop, double pace, boolean stops, boolean grounded, int ticks) {
        int n = 0;
        for (int i = 0; i < ticks; i++) if (stop.tick(Math.max(0, pace - i * .04), .43, stops, grounded)) n++;
        return n;
    }
    @Test void aRunThatEndsIsHeardOnce() { assertEquals(1, heard(new CourserStop(), .65, true, true, 60)); }
    @Test void aWalkThatEndsIsNot() { assertEquals(0, heard(new CourserStop(), .2, true, true, 60)); }
    @Test void norIsOneInTheAirOrStillRunning() {
        assertEquals(0, heard(new CourserStop(), .65, true, false, 60));
        assertEquals(0, heard(new CourserStop(), .65, false, true, 60));
    }
    @Test void letGoAndTakenUpAgainAtOnceItIsSilentAndDoesNotRattle() {
        var stop = new CourserStop();
        assertEquals(0, heard(stop, .65, true, true, 2) + heard(stop, .65, false, true, 1));
        int n = 0;
        for (int i = 0; i < 10; i++) n += heard(stop, .65, true, true, 4) + heard(stop, .65, false, true, 1);
        assertTrue(n <= 2, "" + n);
    }
}
