package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.wyvern.WyvernPace;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands.Keys;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WyvernPaceTest {
    private static FlightSim flown(boolean ahead, boolean drive, FlightHands hands) {
        FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(7)::nextDouble);
        sim.p = new double[]{0, 400, 0};
        sim.v = new double[]{0, 0, -30};
        sim.speed = 30;
        sim.hover = 0;
        fly(sim, hands, ahead, drive, 6);
        return sim;
    }
    private static void fly(FlightSim sim, FlightHands hands, boolean ahead, boolean drive, double seconds) {
        for (int i = 0; i < seconds * 60; i++) sim.step(hands.ask(new Keys(ahead, false, drive, false, false, 0, false), 0, 0, sim, 400, 1 / 60.0), 1 / 60.0);
    }

    /** A menu open for fifteen seconds changes neither its speed nor its height. */
    @Test
    void aMenuKeepsItsSpeed() {
        for (boolean drive : new boolean[]{false, true}) {
            FlightHands hands = new FlightHands();
            FlightSim sim = flown(true, drive, hands);
            double was = sim.speed, high = sim.p[1];
            WyvernPace pace = new WyvernPace();
            pace.ridden(true, drive, false, was);
            for (int i = 0; i < 300; i++) {
                pace.left(sim.stamina / sim.capacity);
                fly(sim, hands, pace.ahead(), pace.fast(), .05);
                assertEquals(was, sim.speed, 5, "after " + i / 20.0 + " seconds");
                assertEquals(high, sim.p[1], 6);
            }
        }
    }
    /** What it was doing by itself counts as much as what was asked of it; a brake or a stand stays one. */
    @Test
    void itTakesUpThePaceItHad() {
        WyvernPace pace = new WyvernPace();
        pace.ridden(false, false, false, 72);
        assertTrue(pace.ahead() && pace.fast());
        pace.ridden(false, false, false, 49);
        assertTrue(pace.ahead() && !pace.fast());
        pace.ridden(false, false, false, 22);
        assertFalse(pace.ahead(), "a glide stays a glide");
        pace.ridden(true, true, true, 72);
        assertFalse(pace.ahead() || pace.fast());
        pace.ridden(false, false, false, 0);
        assertFalse(pace.ahead());
    }
    /** The fast pace does not leave it winded behind an open menu. */
    @Test
    void itSparesItsBreath() {
        WyvernPace pace = new WyvernPace();
        pace.ridden(true, true, false, 72);
        pace.left(.2);
        pace.left(.9);
        assertTrue(pace.ahead() && !pace.fast());
    }
}
