package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBreath;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** How fast the Solstice Wyvern goes in each way of riding it, in blocks a second. */
class FlightSpeedTest {
    private static final double H = 1 / 60.0;
    private final FlightHands hands = new FlightHands();
    private final FlightBreath breath = new FlightBreath();
    private double way, time, low = 1;

    private static FlightSim aloft(double high, double speed) {
        FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.guided = true;
        sim.recovery = WyvernTuning.GLIDE_REST;
        sim.wind = new FlightAir(0, 0, 0);
        sim.leap(Vec.of(0, high, 0), 0, speed, 0);
        return sim;
    }
    private void step(FlightSim sim, boolean ahead, boolean drive, boolean dive) {
        double[] was = sim.p;
        sim.awake = 1;
        sim.step(hands.ask(new FlightHands.Keys(ahead, false, drive, dive, false, 0, false), 0, 0, sim, sim.p[1], H), H);
        way += Math.hypot(sim.p[0] - was[0], sim.p[2] - was[2]);
        time += H;
        low = Math.min(low, sim.stamina / sim.capacity);
    }
    private static void told(String what, Object... of) { System.out.printf(Locale.ROOT, what + "%n", of); }

    /** Left to its cruise it goes on for as long as it is wanted, resting on the way, and never loses its height. */
    @Test void theCruiseLastsForEver() {
        FlightSim sim = aloft(300, 40);
        while (time < 3600) step(sim, !breath.eases(sim.stamina / sim.capacity), false, false);
        told("cruise, an hour: %.1f, least breath %.2f, height %+.1f", way / time, low, sim.p[1] - 300);
        assertEquals(50, way / time, 3);
        assertTrue(low > .25);
        assertEquals(300, sim.p[1], 12);
    }
    /** With a friend near it is a little faster, and slower under a heavy grief, by just that much. */
    @Test void theCompanyItHasTellsOnItsPace() {
        double[] pace = new double[3], spirit = {1, 1.03, .9};
        for (int i = 0; i < 3; i++) {
            FlightSim sim = aloft(300, 73 * spirit[i]);
            sim.spirit = spirit[i];
            way = time = 0;
            while (time < 60) step(sim, true, true, false);
            pace[i] = way / time;
            assertFalse(sim.supersonic);
        }
        told("driven: %.1f, with a friend %.1f, in grief %.1f", pace[0], pace[1], pace[2]);
        assertEquals(1.03, pace[1] / pace[0], .01);
        assertEquals(.9, pace[2] / pace[0], .02);
    }
    /** What is told of the cost of flying is what it costs, and the Solstice, with 20 minutes of cruise in it, is the one that pays most to go fast. */
    @Test void itPaysForItsFlightWhatIsTold() {
        double most = 0;
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean fast : new boolean[]{false, true}) {
            FlightSim sim = new FlightSim(kind.flight, new Random(5)::nextDouble);
            sim.guided = true;
            sim.wind = new FlightAir(0, 0, 0);
            sim.leap(Vec.of(0, 3000, 0), 0, 40, 0);
            double spent = 0;
            for (time = 0; time < 360; ) {
                sim.stamina = sim.capacity * .9;
                step(sim, true, fast, false);
                if (time > 60) spent += sim.capacity * .9 - sim.stamina;
            }
            double cost = spent / 300, told = fast ? kind.flight.thirst().racing() : kind.flight.thirst().cruising();
            told("%s %s: %.2f a second, %.1f min", kind, fast ? "fast" : "cruise", cost, sim.capacity / cost / 60);
            assertEquals(told, cost, told * .08, kind + " " + fast);
            if (kind == WyvernSpecies.SOLSTICE) most = cost;
            if (kind == WyvernSpecies.SOLSTICE && !fast) assertEquals(20, sim.capacity / cost / 60, 1);
            if (kind != WyvernSpecies.SOLSTICE && fast) assertTrue(cost < most, kind + " " + cost + " " + most);
        }
    }
    @Test void drivenItGoesHalfAsFastAgain() {
        FlightSim sim = aloft(300, 40);
        while (sim.stamina > sim.capacity * .1 && time < 900) step(sim, true, true, false);
        told("driven: %.1f for %.0f s", way / time, time);
        assertEquals(73, way / time, 3);
        assertTrue(time > 110 && time < 190, "" + time);
        assertFalse(sim.supersonic, "by its wings alone it stays under the barrier");
    }
    @Test void itDivesPastTheBarrier() {
        for (double drop : new double[]{100, 200}) {
            FlightSim sim = aloft(600, 50);
            time = 0;
            while (time < 3) step(sim, true, false, false);
            double from = sim.p[1];
            while (sim.p[1] > from - drop) step(sim, true, false, true);
            told("dive of %.0f: %.1f", drop, sim.speed);
            assertTrue(sim.speed > (drop == 100 ? 77 : 88) && sim.speed < 96, drop + ": " + sim.speed);
        }
    }
    @Test void itsFireThrowsItFurthest() {
        FlightSim sim = aloft(600, 40);
        while (time < 15) step(sim, true, true, false);
        assertTrue(sim.bolt());
        double peak = 0;
        for (double end = time + 8; time < end; ) {
            step(sim, true, true, false);
            peak = Math.max(peak, sim.speed);
        }
        told("bolt: %.1f", peak);
        assertTrue(peak > 93 && peak < 110, "" + peak);
    }
    /** Let go of high up and told to stay, it comes down over that place and does not leave the land that is alive around its owner. */
    @Test void toldToStayItComesDownWhereItWasLeft() {
        for (FlightSpecies kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) for (double high : new double[]{80, 200, 300}) {
            double[] far = new double[2];
            for (int rings = 0; rings < 2; rings++) {
                FlightSim sim = new FlightSim(kind, new Random(5)::nextDouble);
                sim.recovery = WyvernTuning.GLIDE_REST;
                sim.wind = new FlightAir(0, 0, 0);
                sim.leap(Vec.of(0, high, 0), 0, 50, 0);
                double t = 0;
                for (; sim.p[1] > 1.5 && t < 240; t += .05) {
                    var input = WyvernBehaviour.down(sim, Vec.yawOf(sim.axes()[2]), sim.p[1], rings == 1 ? net.minecraft.world.phys.Vec3.ZERO : null);
                    for (int i = 0; i < 3; i++) sim.step(input, H);
                    far[rings] = Math.max(far[rings], Math.hypot(sim.p[0], sim.p[2]));
                }
                told("%s left at %.0f, %s: %.0f away, down in %.0f s", kind == FlightSpecies.TEMPEST ? "tempest" : kind == FlightSpecies.BOREAL ? "boreal" : kind == FlightSpecies.VERDANT ? "verdant" : "solstice", high, rings == 1 ? "in rings" : "straight", far[rings], t);
                if (rings == 1) assertTrue(t < 120, "never down: " + t);
            }
            assertTrue(far[1] < 192, high + ": " + far[1]);
        }
    }
    /** Every individual keeps the barrier for its dives and its fire. */
    @Test void noneBreaksTheBarrierByItsWings() {
        for (double gift : new double[]{.8, 1, 1.2, 1.4}) {
            FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE.of(gift, 1, 1), new Random(3)::nextDouble);
            sim.guided = true;
            sim.leap(Vec.of(0, 300, 0), 0, 50, 0);
            for (double t = 0; t < 60; t += H) step(sim, true, true, false);
            assertFalse(sim.supersonic, gift + ": " + sim.speed);
        }
    }
}
