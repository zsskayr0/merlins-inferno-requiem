package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FlightBreathTest {
    private static FlightSim aloft(double share, double speed) {
        var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(3)::nextDouble);
        sim.guided = true;
        sim.wind = new FlightAir(0, 0, 0);
        sim.recovery = WyvernTuning.GLIDE_REST;
        sim.leap(Vec.of(0, 150, 0), 0, speed, 0);
        sim.stamina = sim.capacity * share;
        return sim;
    }
    /** Seconds of flight with these keys, looking level. */
    private static void fly(FlightSim sim, boolean ahead, boolean drive, double seconds) {
        var hands = new FlightHands();
        for (double t = 0; t < seconds; t += 1 / 60.0) {
            sim.awake = 1;
            sim.step(hands.ask(new FlightHands.Keys(ahead, false, drive, false, false, 0, false), 0, 0, sim, 80, 1 / 60.0), 1 / 60.0);
        }
    }

    @Test void onlyASlowGlideGivesBreathBack() {
        var glide = aloft(.4, 25);
        fly(glide, false, false, 40);
        System.out.printf("glide 40 s: %.2f at %.1f b/s, %.0f blocks lower%n", glide.stamina / glide.capacity, glide.speed, 150 - glide.p[1]);
        assertTrue(glide.stamina > glide.capacity * .85, "" + glide.stamina);
        assertTrue(Math.abs(glide.p[1] - 150) < 25, "at " + glide.p[1]);
        var on = aloft(.4, 25);
        fly(on, true, false, 40);
        assertTrue(on.stamina < on.capacity * .4, "" + on.stamina);
        var fast = aloft(.4, 25);
        fly(fast, false, true, 40);
        assertTrue(fast.stamina < on.stamina, fast.stamina + " " + on.stamina);
    }
    /** Out of breath it glides until it has some, and does not try again with every drop of it. */
    @Test void itComesRoundInTheAir() {
        var sim = aloft(0, 25);
        assertTrue(sim.spent());
        fly(sim, true, false, 1);
        assertTrue(sim.spent() && sim.stamina > 0);
        fly(sim, true, false, 7);
        assertFalse(sim.spent());
        assertTrue(sim.p[1] > 80, "at " + sim.p[1]);
    }
    @Test void itWaitsNeitherForTheLastNorForAll() {
        var breath = new FlightBreath();
        assertFalse(breath.eases(.4));
        assertTrue(breath.eases(.34));
        assertTrue(breath.eases(.7));
        assertFalse(breath.eases(.76));
        assertFalse(breath.eases(.4));
    }
}
