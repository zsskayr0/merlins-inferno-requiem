package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WyvernTacticsTest {
    private static boolean mighty(double health, double armor, double damage, double wide, double tall) {
        return WyvernTactics.mighty(WyvernTactics.might(health, armor, damage, wide, tall, 17));
    }
    @Test void itTellsTheStrongFromTheWeak() {
        assertFalse(mighty(20, 2, 3, .6, 1.95), "zombie");
        assertFalse(mighty(16, 0, 2, 1.4, .9), "spider");
        assertFalse(mighty(40, 0, 7, .6, 2.9), "enderman");
        assertFalse(mighty(20, 20, 1, .6, 1.8), "armoured player");
        assertTrue(mighty(130, 12, 18, 1.35, 1.55), "Hyde");
        assertTrue(mighty(100, 0, 15, 1.4, 2.7), "iron golem");
        assertTrue(mighty(100, 0, 12, 1.95, 2.2), "ravager");
        assertTrue(mighty(500, 0, 30, .9, 2.9), "warden");
    }
    /** Off it goes, comes up to its prey and round it, out of its reach, with its mouth turned to it all the while; and round one that runs too. */
    @Test void itGoesRoundWithItsFaceToThem() {
        for (var kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) for (int side : new int[]{1, -1}) for (double runs : new double[]{0, 5}) {
            var sim = new FlightSim(kind, new Random(5)::nextDouble);
            sim.guided = true;
            sim.recovery = WyvernTuning.GLIDE_REST;
            sim.wind = new FlightAir(0, 0, 0);
            sim.leap(Vec.of(0, 68, 45), 0, 6, 12);
            double[] prey = {0, 65, 0};
            double near = 1e9, far = 0, low = 1e9, off = 0, round = 0, was = 0;
            for (int tick = 0; tick < 700; tick++) {
                prey[0] += runs * .05 * Math.cos(tick * .02);
                prey[2] += runs * .05 * Math.sin(tick * .02);
                var in = WyvernTactics.round(sim, prey, 70, side);
                for (int i = 0; i < 3; i++) sim.step(in, .05 / 3);
                double[] to = Vec.mad(prey, sim.p, -1);
                double line = Math.atan2(-to[0], -to[2]);
                if (tick > 200) {
                    near = Math.min(near, Vec.len(to));
                    far = Math.max(far, Vec.len(to));
                    low = Math.min(low, -to[1]);
                    off = Math.max(off, Math.abs(Vec.wrap(Vec.yawOf(sim.axes()[2]) - line)));
                    round += Vec.wrap(line - was);
                }
                was = line;
            }
            String what = String.format(Locale.ROOT, "prey at %.0f m/s, side %d: %.1f to %.1f m away, at least %.1f m over it, off its face by %.0f deg, round it %.1f times in 25 s", runs, side, near, far, low, Math.toDegrees(off), Math.abs(round) / Vec.TAU);
            System.out.println(what);
            assertTrue(near > 11 && far < 30 && low > 4 && off < 1.1 && Math.abs(round) > 4, what);
        }
    }
}
