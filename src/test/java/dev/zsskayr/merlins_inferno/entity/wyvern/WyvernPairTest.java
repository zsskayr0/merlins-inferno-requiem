package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** A couple in the air, with the real wings: the one goes round as it likes, and the other keeps beside it. */
class WyvernPairTest {
    /** They do not touch, and are seen to be together. */
    @Test void theOtherKeepsBesideIt() {
        List<String> wrong = new ArrayList<>();
        for (FlightSpecies kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.VERDANT, FlightSpecies.BOREAL}) for (int side = -1; side <= 1; side += 2) {
            FlightSim lead = sim(kind, 1), sim = sim(kind, 2);
            lead.leap(Vec.of(0, 40, 0), 0, 14, 0);
            sim.leap(Vec.of(25 * side, 34, 20), 0, 14, 0);
            double least = 1e9, late = 0, most = 0;
            for (int t = 0; t < 20 * 60; t++) {
                double r = 60, turns = 24 / r, a = t / 20.0 * turns; // at the pace of one that goes round for the joy of it
                double[] at = Vec.of(Math.sin(a) * r, 40, Math.cos(a) * r), next = Vec.of(Math.sin(a + turns) * r, 40, Math.cos(a + turns) * r);
                step(lead, WyvernWings.keeps(lead, at, next, 24, (x, z) -> 0));
                double[] place = WyvernPair.place(sim.p, lead.p, lead.v, 14);
                step(sim, WyvernWings.keeps(sim, place, Vec.mad(place, lead.v, 1), Math.max(12, Math.hypot(lead.v[0], lead.v[2])), (x, z) -> 0));
                double off = Vec.len(Vec.mad(sim.p, lead.p, -1));
                if (t < 20 * 15) continue;
                least = Math.min(least, off);
                most = Math.max(most, off);
                late += off / (20 * 45);
            }
            System.out.printf("%s %d: %.1f to %.1f m apart, %.1f on the whole%n", kind.cruise() + " m/s", side, least, most, late);
            if (least < 7 || most > 45 || late > 28) wrong.add(kind.cruise() + " " + side + ": " + least + " to " + most + ", " + late);
        }
        assertEquals(List.of(), wrong);
    }
    private static FlightSim sim(FlightSpecies kind, long seed) {
        var sim = new FlightSim(kind, new Random(seed)::nextDouble);
        sim.guided = true;
        sim.wind = new FlightAir(0, 0, 0);
        return sim;
    }
    private static void step(FlightSim sim, FlightInput in) { for (int i = 0; i < 3; i++) sim.step(in, .05 / 3); }
}
