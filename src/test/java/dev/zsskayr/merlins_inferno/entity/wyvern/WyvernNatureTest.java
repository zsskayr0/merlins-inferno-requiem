package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightCatch;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** What its nature has it do: leave a fight, hunt, ask for a throw and play tag. The numbers, and the flying of it over flat ground. */
class WyvernNatureTest {
    private static FlightSim sim(WyvernSpecies kind, long seed) {
        Random random = new Random(seed);
        FlightSim sim = new FlightSim(kind.flight, random::nextDouble);
        sim.guided = true;
        sim.wind = new FlightAir(0, 0, 0);
        sim.ground = (x, z) -> 0;
        return sim;
    }
    private static void step(FlightSim sim, FlightInput input) {
        for (int i = 0; i < 3; i++) sim.step(input, .05 / 3);
        sim.events.clear();
    }

    // ---- leaving a fight

    @Test void whoLeavesAndWhen() {
        double[][] table = {{40, .2, 40}, {32, .28, 60}, {0, .4, 100}};
        for (double[] row : table) {
            assertEquals(row[1], WyvernRetreat.below(row[0], 50), 1e-9);
            assertEquals(row[2], WyvernRetreat.far(row[0]), 1e-9);
        }
        assertEquals(0, WyvernRetreat.below(41, 50), "one that likes company fights on");
        assertEquals(0, WyvernRetreat.below(10, 85), "and so does one that is all fury");
        assertTrue(WyvernRetreat.below(10, 84) > .3);
        assertEquals(.24, WyvernRetreat.below(36, 0), 1e-9);
        for (double c = 0; c < 40; c++) assertTrue(WyvernRetreat.below(c, 0) > WyvernRetreat.below(c + 1, 0) && WyvernRetreat.far(c) > WyvernRetreat.far(c + 1));
    }

    // ---- hunting

    /** From on high, down on an animal that runs: it gets it, and does not strike the ground. */
    @Test void itComesDownOnItsPrey() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            double size = kind.size(true), up = WyvernTuning.CORE_UP * size, lowest = 1e9, longest = 0;
            for (int run = 0; run < 24; run++) {
                Random random = new Random(run);
                FlightSim sim = sim(kind, run);
                double way = random.nextDouble() * TAU, far = 18 + random.nextDouble() * 30, runs = random.nextDouble() * 4, on = random.nextDouble() * TAU;
                double[] prey = scale(heading(way, 0), far);
                sim.leap(of(0, run % 3 == 0 ? up : 12 + random.nextDouble() * 25, 0), way + random.nextDouble() * 2 - 1, 10, 8);
                int bitten = 0, got = -1;
                for (int t = 0; t < 900 && got < 0; t++) {
                    prey = mad(prey, heading(on += (random.nextDouble() - .5) * .2, 0), runs * .05);
                    if (bitten > 0) bitten--;
                    if (!WyvernHunt.climbs(bitten) && WyvernHunt.stoops(sim, prey)) {
                        for (int i = 0; i < 3; i++) if (WyvernHunt.stoop(sim, prey, scale(heading(on, 0), runs), up, up, kind, size, .05 / 3) && bitten == 0) bitten = 46;
                        sim.events.clear();
                    } else {
                        sim.most = WyvernHunt.FASTEST;
                        step(sim, WyvernHunt.over(sim, prey, WyvernHunt.climbs(bitten), false));
                    }
                    lowest = Math.min(lowest, sim.p[1] - up);
                    if (bitten == 38) {
                        double[][] axes = sim.axes();
                        double[] jaws = mad(mad(sim.p, axes[1], (kind.neckUp(true) - .05) * size), axes[2], (kind.neckAhead() + kind.reach() + .1) * size);
                        double dx = jaws[0] - prey[0], dz = jaws[2] - prey[2], dy = Math.max(0, jaws[1] - prey[1] - 1.3);
                        if (Math.sqrt(dx * dx + dy * dy + dz * dz) < 4 * Math.min(size, 1.6) + .4) got = t;
                    }
                }
                assertTrue(got >= 0, kind + " never got it, run " + run);
                longest = Math.max(longest, got / 20.0);
            }
            System.out.printf(Locale.ROOT, "%s gets its prey within %.1f s, its feet %.1f m over the ground at the lowest%n", kind, longest, lowest);
            assertTrue(lowest > -.6, kind + " into the ground: " + lowest);
            assertTrue(longest < 25, kind + " " + longest);
        }
    }

    // ---- a throw

    @Test void howItAsksForAThrow() {
        double[][] table = {{25, 30, 1, 8}, {50, 20, 1, 12}, {78, 12, 3, 20}, {100, 6, 5, 28}};
        for (double[] row : table) {
            assertEquals(row[1], WyvernFetch.every(row[0]), 1e-9);
            assertEquals(row[2], WyvernFetch.throwsOf(row[0]));
            assertEquals(row[3], WyvernFetch.reach(row[0]), 1e-9);
        }
    }
    /** Whatever is thrown comes down where it was meant to, and it has it before that. */
    @Test void itTakesItOutOfTheAir() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (double far : new double[]{8, 12, 20, 28}) for (double[] thing : new double[][]{{.04, .98, 1}, {.05, .99, 0}, {.03, .99, 0}}) {
            double size = kind.size(true), up = WyvernTuning.CORE_UP * size;
            boolean first = thing[2] > 0;
            int airs = WyvernFetch.airs(far);
            double[] v = WyvernFetch.bow(far, 1.2, thing[0], thing[1], airs, first);
            double[] at = {0, 1.6, 0}, going = {0, v[1], -v[0]};
            // it sits before them and looks at them
            FlightSim sim = sim(kind, 3);
            sim.leap(of(0, up, -(4 + 2.2 * size)), Math.PI, 5, 11);
            int caught = -1;
            double high = 0, top = 0;
            for (int t = 0; t < airs + 20 && at[1] > 0; t++) {
                if (first) going[1] -= thing[0];
                at = mad(at, going, 1);
                going = scale(going, thing[1]);
                if (!first) going[1] -= thing[0];
                top = Math.max(top, at[1]);
                sim.most = 24;
                if (going[1] > 0) step(sim, WyvernFetch.under(sim, of(at[0], at[1] + 2, at[2] + going[2] * 14)));
                else for (int i = 0; i < 3 && caught < 0; i++)
                    if (FlightCatch.chase(sim, WyvernFetch.core(mad(at, going, i / 3.0), sim.axes(), kind, size), scale(going, 20), up, FlightCatch.PATIENCE, .05 / 3)) {
                        caught = t;
                        high = at[1];
                    }
            }
            assertTrue(Math.abs(-at[2] - far) < 2.5, "it lands at " + -at[2] + " and not at " + far);
            assertTrue(caught > 0 && high > 1.5, kind + " missed the one of " + far + " m");
            if (first) System.out.printf(Locale.ROOT, "%s, %.0f m: caught after %.1f s of %.1f, %.1f m up (it rose to %.1f)%n", kind, far, caught / 20.0, airs / 20.0, high, top);
        }
    }

    // ---- tag

    @Test void howItPlaysTag() {
        double[][] table = {{65, 25, 15, 15}, {78, 19, 20, 22}, {100, 10, 30, 35}};
        for (double[] row : table) {
            assertEquals(row[1], WyvernTag.every(row[0]), 1e-9);
            assertEquals(row[2], WyvernTag.lasts(row[0]), 1e-9);
            assertEquals(row[3], WyvernTag.lead(row[0]), 1e-9);
        }
        for (double fast = 8; fast < 120; fast += 4) for (double gap = 0; gap < 80; gap += 5) assertTrue(WyvernTag.slips(fast, gap, 22, 0) < fast && WyvernTag.slips(fast, gap, 22, 1) < fast - 3, "never faster than they come");
    }
    /** Whoever goes after it at any speed catches it in the time there is, and then it catches them, flying straight on. */
    @Test void eitherCatchesTheOther() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (double play : new double[]{65, 78, 100}) for (double fast : new double[]{11, 20, 35, 55}) {
            double lead = WyvernTag.lead(play);
            FlightSim sim = sim(kind, 5);
            double[] at = {0, 90, 0};
            double yaw = 0;
            sim.leap(of(8, 88, 4), 0, fast, 0);
            double line = wrap(0 - .95);
            // off to the side, and there it waits, going along
            for (int t = 0; t < 120; t++) {
                double[] going = scale(heading(yaw, 0), fast);
                at = mad(at, going, .05);
                step(sim, WyvernTag.to(sim, WyvernTag.aside(at, line, lead), going, 0, false));
                sim.stamina = sim.capacity;
            }
            double gap = len(mad(sim.p, at, -1));
            assertTrue(gap < Math.max(lead, 17) * 1.8 && gap > 8, kind + " waits " + gap + " m off at " + fast + " m/s and not " + lead);
            assertFalse(WyvernTag.follows(at, scale(heading(yaw, 0), fast), sim.p), "straight on is not after it");
            // they turn to it, as fast as anybody turns, and go after it
            int caught = -1, seen = 0;
            double pitch = 0;
            for (int t = 0; t < WyvernTag.lasts(play) * 20 && caught < 0; t++) {
                double[] to = unit(mad(sim.p, at, -1));
                yaw += clamp(wrap(yawOf(to) - yaw), -.09, .09);
                pitch += clamp(Math.asin(to[1]) - pitch, -.06, .06);
                double[] going = scale(heading(yaw, pitch), fast);
                if (WyvernTag.follows(at, going, sim.p)) seen++;
                at = mad(at, going, .05);
                step(sim, WyvernTag.flees(sim, at, going, lead, t * .05, t * .05 / WyvernTag.lasts(play), 1, 0, false));
                sim.stamina = sim.capacity;
                if (len(mad(sim.p, at, -1)) < 6.5) caught = t;
            }
            assertTrue(caught > 0, kind + " is not caught at " + fast + " m/s, play " + play + ": " + len(mad(sim.p, at, -1)) + " m");
            assertTrue(seen > 16 || caught <= 16, "nobody saw them come");
            // and now it is its turn
            int back = -1;
            for (int t = 0; t < (WyvernTag.lasts(play) + WyvernTag.START) * 20 && back < 0; t++) {
                double[] going = scale(heading(yaw, 0), fast);
                at = mad(at, going, .05);
                step(sim, WyvernTag.chases(sim, at, going, t * .05, 0, false));
                sim.stamina = sim.capacity;
                if (t * .05 > WyvernTag.START && len(mad(sim.p, at, -1)) < 6.5) back = t;
            }
            System.out.printf(Locale.ROOT, "%s, play %.0f, %.0f m/s: waits %.0f m off, caught in %.1f s, catches them in %.1f s%n", kind, play, fast, gap, caught / 20.0, back / 20.0);
            assertTrue(back >= 0, kind + " never gets them at " + fast + " m/s");
            assertTrue(sim.p[1] > 20, "it went down to " + sim.p[1]);
        }
    }
}
