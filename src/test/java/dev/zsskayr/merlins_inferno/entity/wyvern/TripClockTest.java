package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class TripClockTest {
    /** Goes so far at the pace it has at each second; the most that what was said was off after {@code from} seconds, in seconds, and the most it moved in a tick. */
    private static double[] go(double far, double usual, double from, DoubleUnaryOperator pace) {
        var clock = new TripClock(1);
        var said = new java.util.ArrayList<Double>();
        double left = far, t = 0, jump = 0;
        clock.tick(left, left, 0, usual, usual, .05);
        for (; left > 0; t += .05) {
            left -= pace.applyAsDouble(t) * .05;
            double was = clock.left();
            clock.tick(left, Math.max(0, left), 0, usual, usual, .05);
            said.add(clock.left());
            jump = Math.max(jump, Math.abs(clock.left() - was));
        }
        double off = 0;
        for (int i = (int) (from * 20); i < said.size(); i++) off = Math.max(off, Math.abs(said.get(i) - (t - i * .05)));
        return new double[]{off, jump};
    }
    @Test void atAnEvenPaceItIsRightFromTheStart() { assertTrue(go(5000, 50, 0, t -> 50)[0] < 1.5); }
    @Test void aWrongGuessIsMadeGood() { assertTrue(go(6000, 50, 120, t -> 25)[0] < 25); }
    /** A Hyde that sprints for 40 s and runs for 27: what it says does not leap with each. */
    @Test void sprintsAndRestsAreTakenTogether() {
        var said = go(6000, 27, 0, t -> t % 67 < 40 ? 36 : 15);
        assertTrue(said[0] < 40, "" + said[0]);
        assertTrue(said[1] < .6, "" + said[1]);
    }
    /** Hurried on, it is told by that pace for as long as the breath for it lasts. */
    @Test void hurriedItIsThereSooner() {
        var clock = new TripClock(1);
        double left = 3000;
        for (int i = 0; i < 500; i++) clock.tick(left -= 3, left, 0, 60, 60, .05);
        assertEquals(left / 60, clock.left(), 2);
    }
    @Test void hurriedOnlyForAsLongAsItsBreathLasts() {
        assertEquals(60, TripClock.hurried(60, 40, 100, 5000));
        assertEquals(10_000 / 200.0, TripClock.hurried(60, 40, 100, 10_000), .01);
        assertEquals(40, TripClock.hurried(40, 40, 0, 900));
    }
    @Test void aLeapIsNoPace() {
        var clock = new TripClock(1);
        clock.tick(9000, 9000, 0, 50, 50, .05);
        clock.tick(1000, 1000, 0, 50, 50, .05);
        assertEquals(20, clock.left(), .5);
        assertEquals(50, clock.nears(), .5);
    }
    @Test void itsDescentIsCountedDown() {
        var clock = new TripClock(1);
        clock.tick(100, 0, 14, 50, 50, .05);
        for (int i = 0; i < 100; i++) clock.lands(14, .05);
        assertEquals(9, clock.left(), .1);
        for (int i = 0; i < 400; i++) clock.lands(14, .05);
        assertEquals(1, clock.left());
    }
    @Test void ledElsewhereAndThenThereItIsRightSoon() {
        var clock = new TripClock(1);
        double left = 5000;
        for (int i = 0; i < 6000; i++) { clock.tick(left += 1, left, 0, 50, 50, .05); clock.led(50); }
        assertTrue(clock.nears() < 0);
        for (int i = 0; i < 800; i++) { clock.tick(left -= 2.5, left, 0, 50, 50, .05); clock.led(50); }
        assertEquals(left / 50, clock.left(), left / 50 * .1);
    }
}
