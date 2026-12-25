package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WyvernEscapeTest {
    private static final double UP = 1.3, STEP = 1 / 60.0;

    @Test void onlyWhenBadlyHurt() {
        assertTrue(WyvernEscape.low(6, 20));
        assertFalse(WyvernEscape.low(7, 20));
        assertTrue(WyvernEscape.low(12, 40));
    }
    @Test void itGoesFromWhatHuntsThemAndWhereThereIsRoom() {
        double north = Vec.yawOf(Vec.of(0, 0, -1));
        double[] f = Vec.heading(WyvernEscape.away(List.of(new double[]{0, -3}), north, way -> 1), 0);
        assertTrue(f[2] > .8, "from the one before it");
        f = Vec.heading(WyvernEscape.away(List.of(new double[]{0, -3}), north, way -> Vec.heading(way, 0)[2] > .3 ? .1 : 1), 0);
        assertTrue(f[2] < .4 && f[2] > -.6, "along the wall behind it, and not into it: " + f[2]);
        assertEquals(north, WyvernEscape.away(List.of(), north, way -> 1), 1e-9);
    }
    /** It comes for somebody who stands on the ground, passes over their head, and carries them off. */
    @Test void itFetchesThemOffTheGroundAndCarriesThemOff() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (double far : new double[]{0, 15, 45}) {
            var sim = new FlightSim(kind.flight, new Random(5)::nextDouble);
            sim.guided = true;
            sim.wind = new FlightAir(0, 0, 0);
            if (far > 0) sim.leap(Vec.of(far, UP, 0), Math.PI / 2, 6, 12);
            else sim.leap(Vec.of(0, UP, 0), Math.PI / 2, 4, 9);
            boolean got = far == 0;
            double came = 0;
            double[] at = {0, UP + FlightCatch.LOW + .6, 0};
            while (!got && came < 10) {
                got = FlightCatch.chase(sim, at, new double[3], UP, 0, STEP);
                came += STEP;
            }
            assertTrue(got && came < 5, kind + " from " + far + ": " + came);
            if (far > 0) {
                assertTrue(sim.p[1] - UP < 7, "it has them from right over them: " + sim.p[1]);
                FlightCatch.lift(sim, WyvernEscape.PACE);
            }
            double[] from = sim.p.clone();
            double t = 0, low = 99, yaw = Vec.wrap(Vec.yawOf(sim.axes()[2]) + 2); // most of the way round
            while (Math.hypot(sim.p[0] - from[0], sim.p[2] - from[2]) < WyvernEscape.AWAY && t < 8) {
                sim.most = WyvernEscape.PACE;
                sim.step(WyvernEscape.course(yaw, WyvernEscape.UP - sim.p[1], false), STEP);
                low = Math.min(low, sim.p[1]);
                t += STEP;
            }
            System.out.printf("%s from %2.0f m: there in %.1f s, away in %.1f s, %.1f m up, %.0f m/s%n", kind, far, came, t, sim.p[1], sim.speed);
            assertTrue(t < 5, kind + " takes " + t);
            assertTrue(sim.p[1] > 6 && sim.p[1] < 22, kind + " is " + sim.p[1] + " up");
            assertTrue(low > UP, "never into the ground");
            assertTrue(sim.speed < WyvernEscape.PACE + 6, kind + " goes " + sim.speed);
        }
    }
}
