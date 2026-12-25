package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FlightCatchTest {
    private static final double UP = 1.3; // its core over its feet, about

    /** What came of it: seconds until it had them (-1 when the ground did first), how high they were, and the lowest it went after. */
    private record Fall(double seconds, double height, double lowest) {}
    /**
     * Somebody falls from {@code high}, at {@code side} blocks a second, called at once with the wyvern {@code away} and {@code over}
     * the ground, still or already flying. Afterwards nobody touches a key and the view stays straight down past the pull.
     */
    private static Fall fall(double high, double side, double away, double over, double speed) {
        var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.guided = true;
        sim.wind = new FlightAir(0, 0, 0);
        sim.leap(Vec.of(away, over + UP, 0), Math.PI / 2, speed, speed > 10 ? 0 : 12);
        double x = 0, y = high, vy = 0;
        for (int tick = 1; tick < 1200; tick++) {
            vy = (vy - .08) * .98;
            double[] going = {side, vy * 20, 0};
            boolean got = false;
            for (int i = 0; i < 3 && !got; i++) got = FlightCatch.chase(sim, new double[]{x + side * i / 60, y + vy * i / 3 - .4, 0}, going, 0, 0, 1 / 60.0);
            x += side / 20;
            y += vy;
            assertTrue(sim.p[1] > 1, "it struck the ground itself at " + tick / 20.0 + " s");
            if (got) {
                FlightCatch.pullOut(sim, 0);
                double lowest = sim.p[1], from = sim.t;
                for (double t = 0; t < 2.5; t += 1 / 60.0) {
                    sim.step(t < .9 ? FlightCatch.rise(sim) : new FlightInput(Vec.yawOf(sim.v), 0, false, false, false, false, 0, 0), 1 / 60.0);
                    lowest = Math.min(lowest, sim.p[1]);
                }
                return new Fall(tick / 20.0, y, lowest);
            }
            if (y <= 0) return new Fall(-1, 0, 0);
        }
        return new Fall(-1, y, 0);
    }

    @Test void itHasThemBeforeTheGroundDoes() {
        System.out.println("fall from | wyvern away | seconds | caught at | lowest after");
        for (double high : new double[]{12, 20, 30, 50, 80, 120, 200}) for (double away : new double[]{10, 30, 60, 100, 128}) {
            var f = fall(high, 0, away, 0, 2);
            System.out.printf("%5.0f m   | %5.0f m     | %s%n", high, away, f.seconds < 0 ? "the ground first" : "%5.2f s | %5.1f m | %5.1f m".formatted(f.seconds, f.height, f.lowest));
            if (f.seconds > 0) assertTrue(f.lowest > UP, high + " " + away + ": " + f.lowest);
        }
        assertTrue(fall(30, 0, 30, 0, 2).seconds > 0);
        assertTrue(fall(50, 0, 60, 0, 2).seconds > 0);
        assertTrue(fall(120, 0, 128, 0, 2).seconds > 0);
    }
    @Test void itHasThemOnTheirOwnWingsToo() {
        for (double side : new double[]{-35, 0, 20, 35}) {
            var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
            sim.guided = true;
            sim.leap(Vec.of(100, 40, 30), 0, 26, 0);
            double x = 0;
            int tick = 0;
            boolean got = false;
            while (!got && ++tick < 400) {
                for (int i = 0; i < 3 && !got; i++) got = FlightCatch.chase(sim, new double[]{x + side * i / 60, 120, 0}, new double[]{side, 0, 0}, 0, 0, 1 / 60.0);
                x += side / 20;
            }
            System.out.printf("flying at %.0f m/s: %.1f s%n", side, tick / 20.0);
            assertTrue(got && tick < 160, side + ": " + tick);
        }
    }

    /** Somebody flies at {@code fast}, climbing at {@code climb} and turning by {@code turn} degrees a second, {@code high} over the ground; the wyvern comes from {@code from}. */
    private static FlightSim taken(double fast, double climb, double turn, double high, double[] from, double[][] going) {
        var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.guided = true;
        sim.wind = new FlightAir(0, 0, 0);
        sim.leap(from, 0, 30, 0);
        double[] at = {0, high, 0};
        double waited = 0;
        for (int tick = 1; tick < 200; tick++) {
            double way = Math.toRadians(turn) * tick / 20;
            double[] v = going[0] = Vec.of(Math.cos(way) * fast, climb, Math.sin(way) * fast);
            for (int i = 0; i < 3; i++) {
                double[] back = Vec.mad(at, v, i / 60.0);
                if (FlightCatch.under(sim, back)) waited += 1 / 60.0;
                if (FlightCatch.chase(sim, back, v, 0, waited, 1 / 60.0)) return sim;
            }
            at = Vec.mad(at, v, 1 / 20.0);
        }
        return fail(fast + " m/s, turning " + turn + ": never caught");
    }
    private static double off(double[] a, double[] b) { return Math.abs(Math.toDegrees(Vec.wrap(Vec.yawOf(a) - Vec.yawOf(b)))); }

    @Test void itGoesOnTheirWayAtTheirSpeed() {
        double[][] from = {{-60, 180, 20}, {80, 180, 0}, {0, 150, 100}, {0, 230, -60}};
        for (double fast : new double[]{20, 34, 49, 71}) for (double climb : new double[]{-6, 0, 5}) for (double[] start : from) {
            double[][] going = new double[1][];
            var sim = taken(fast, climb, 0, 200, start, going);
            String of = fast + " m/s, climbing " + climb + ", from " + java.util.Arrays.toString(start);
            assertTrue(off(sim.axes()[2], going[0]) < 15, "it does not face their way: " + of);
            assertTrue(FlightCatch.goOn(sim, going[0], 0), of);
            assertEquals(Vec.len(going[0]), Vec.len(sim.v), .01, of);
            double pace = Vec.len(sim.v);
            for (double t = 0; t < FlightCatch.KEEPS; t += 1 / 60.0) {
                sim.awake = 1;
                sim.step(new FlightInput(Vec.yawOf(going[0]), 0, false, false, false, false, 0, 0), 1 / 60.0);
                FlightCatch.keep(sim, pace, 1 / 60.0);
                assertTrue(Vec.len(sim.v) > pace - .5, of + ": " + Vec.len(sim.v) + " after " + t);
                assertTrue(off(sim.v, going[0]) < 5, of + ": off by " + off(sim.v, going[0]) + " after " + t);
            }
        }
    }
    @Test void somebodyWhoKeepsTurningIsTakenAllTheSame() {
        for (double turn : new double[]{20, 40, 60, 90, 140}) for (double fast : new double[]{20, 34, 60}) {
            // so tight a turn at such a speed is more than it can throw itself into, and than any wings hold
            if (Math.toRadians(turn) * fast < 100) taken(fast, 0, turn, 200, new double[]{60, 180, 60}, new double[1][]);
        }
    }
    @Test void outOfAFallItComesUpFirst() {
        var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.leap(Vec.of(0, 60, 0), 0, 30, 0);
        assertFalse(FlightCatch.goOn(sim, Vec.of(3, -30, 0), 0));
        assertFalse(FlightCatch.goOn(sim, Vec.of(20, -60, 0), 0), "too steep, too low");
        assertTrue(FlightCatch.goOn(sim, Vec.of(30, 0, 0), 50), "low, but level");
    }
    @Test void nothingPushesItOnAgainstAWall() {
        var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.leap(Vec.of(0, 60, 0), 0, 10, 0);
        FlightCatch.keep(sim, 50, 1 / 60.0);
        assertEquals(10, Vec.len(sim.v), .01);
    }
}
