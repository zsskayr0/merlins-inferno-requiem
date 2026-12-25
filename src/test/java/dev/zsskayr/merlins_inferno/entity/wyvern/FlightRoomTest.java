package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands.Keys;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/** What riding it promises: nothing small stops it, down is the dive, and how it flies does not hang on the frame rate. */
class FlightRoomTest {
    private static final Keys NONE = new Keys(false, false, false, false, false, 0, false), AHEAD = new Keys(true, false, false, false, false, 0, false),
            DOWN = new Keys(false, false, false, true, false, 0, false), DRIVE = new Keys(false, false, true, false, false, 0, false),
            BACK = new Keys(false, true, false, false, false, 0, true);

    private static FlightSim sim(double height, double speed) {
        FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE, () -> .5);
        sim.guided = true;
        sim.wind = new dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir(0, 0, 0);
        sim.leap(Vec.of(0, height, 0), 0, speed, 0);
        return sim;
    }
    private static VoxelShape block(double x0, double y0, double z0, double x1, double y1, double z1) { return Shapes.create(new AABB(x0, y0, z0, x1, y1, z1)); }
    private static Function<AABB, List<VoxelShape>> world(VoxelShape... all) {
        return in -> java.util.Arrays.stream(all).filter(s -> s.bounds().inflate(1).intersects(in)).toList();
    }

    @Test
    void groundOneStepHigherDoesNotStopIt() {
        VoxelShape[] stairs = new VoxelShape[30];
        for (int i = 0; i < stairs.length; i++) stairs[i] = block(-20, -20, -10 * i - 10, 20, i % 3, -10 * i);
        FlightSim sim = sim(2, 30);
        double slowest = 99;
        for (int i = 0; i < 60 * 5; i++) {
            double[] before = sim.p;
            sim.step(new FlightInput(0, -.08, true, false, false, false, 0, 0), 1 / 60.0);
            FlightRoom.slide(sim, before, 1 / 60.0, 1.3, world(stairs));
            slowest = Math.min(slowest, sim.speed);
        }
        assertTrue(slowest > 18, "it was slowed to " + slowest);
        assertTrue(sim.p[2] < -100, "it only got to " + sim.p[2]);
        assertTrue(sim.events.stream().noneMatch(h -> h.event() == FlightSim.Event.SCRAPE), "a step is no crash");
    }
    @Test
    void grazesAWallAndOnlyCrashesHeadOn() {
        FlightSim sim = sim(50, 30);
        sim.v = Vec.of(12, 0, -28);
        VoxelShape side = block(2, 0, -400, 6, 200, 50);
        for (int i = 0; i < 60; i++) {
            double[] before = sim.p;
            sim.step(new FlightInput(-.4, 0, true, false, false, false, 0, 0), 1 / 60.0);
            FlightRoom.slide(sim, before, 1 / 60.0, 1.3, world(side));
        }
        assertTrue(sim.speed > 20, "a graze left it " + sim.speed);
        assertTrue(sim.events.stream().noneMatch(h -> h.event() == FlightSim.Event.SCRAPE));

        FlightSim other = sim(50, 40);
        for (int i = 0; i < 60; i++) {
            double[] before = other.p;
            other.step(new FlightInput(0, 0, true, false, true, false, 0, 0), 1 / 60.0);
            FlightRoom.slide(other, before, 1 / 60.0, 1.3, world(block(-50, -50, -30, 50, 200, -20)));
        }
        assertTrue(other.events.stream().anyMatch(h -> h.event() == FlightSim.Event.SCRAPE));
        assertTrue(other.p[2] > -20, "it went through the wall");
    }
    @Test
    void downAloneIsTheDiveAndEndsOnItsFeet() {
        FlightSim sim = sim(180, 28);
        FlightHands hands = new FlightHands();
        double fastest = 0, deepest = 0, last = 0;
        boolean landed = false;
        for (int i = 0; i < 60 * 25 && !landed; i++) {
            FlightInput in = hands.ask(DOWN, 0, 0, sim, sim.p[1], 1 / 60.0);
            sim.step(in, 1 / 60.0);
            fastest = Math.max(fastest, sim.speed);
            deepest = Math.max(deepest, sim.tuck.x);
            landed = hands.landing() && sim.p[1] < 3.2 && sim.speed < 20;
            last = sim.v[1];
            assertTrue(sim.p[1] > 0, "it dived into the ground at " + sim.speed);
        }
        assertTrue(deepest > .9 && fastest > 40, "no dive: " + deepest + " " + fastest);
        assertTrue(landed && last > -14, "it did not land: " + sim.p[1] + " at " + sim.speed + ", falling " + last);
    }
    @Test
    void spaceNeverDives() {
        FlightSim sim = sim(180, 28);
        FlightHands hands = new FlightHands();
        for (int i = 0; i < 240; i++) assertFalse(hands.ask(DRIVE, 0, -1, sim, 180, 1 / 60.0).dive());
    }
    @Test
    void aLeapIsAFlightAtOnce() {
        for (double run : new double[]{6, 14}) {
            FlightSim sim = sim(1.6, run);
            sim.leap(Vec.of(0, 1.6, 0), 0, run, 8);
            FlightHands hands = new FlightHands();
            for (int i = 0; i < 90; i++) {
                FlightInput in = hands.ask(DRIVE, 0, i < 54 ? .45 : 0, sim, sim.p[1], 1 / 60.0);
                sim.step(new FlightInput(in.yaw(), in.pitch(), true, false, true, false, 0, i < 54 ? .8 : in.lift()), 1 / 60.0);
                assertTrue(sim.p[1] > 1.6, "it sank after the leap, from " + run + ": " + sim.p[1]);
            }
            assertTrue(sim.p[2] < -15 && sim.speed > 13 && sim.p[1] > 4, "after 1.5 s: " + sim.p[1] + " up, " + -sim.p[2] + " ahead, at " + sim.speed);
        }
    }
    @Test
    void frameRateDoesNotChangeTheFlight() {
        double[][] ends = new double[3][];
        int[] rates = {30, 60, 240};
        for (int r = 0; r < rates.length; r++) {
            FlightSim sim = sim(200, 25);
            FlightHands hands = new FlightHands();
            for (int i = 0; i < rates[r] * 4; i++) sim.step(hands.ask(AHEAD, i / (double) rates[r] * .5, -.1, sim, 150, 1.0 / rates[r]), 1.0 / rates[r]);
            ends[r] = sim.p;
        }
        for (int r = 0; r < 2; r++) assertEquals(0, Vec.len(Vec.mad(ends[r], ends[2], -1)), 3.5, "at " + rates[r] + " frames a second");
        FlightSim glide = sim(200, 28);
        for (int i = 0; i < 240; i++) glide.step(new FlightHands().ask(NONE, 0, 0, glide, 200, 1 / 60.0), 1 / 60.0);
        assertTrue(glide.speed > 14 && glide.p[1] > 180, "let go, it glides: " + glide.speed + " at " + glide.p[1]);
    }

    private static void fly(FlightSim sim, FlightHands hands, Keys keys, double yaw, double pitch, double seconds) {
        for (int i = 0; i < seconds * 60; i++) sim.step(hands.ask(keys, yaw, pitch, sim, 400, 1 / 60.0), 1 / 60.0);
    }
    private static double bank(FlightSim sim) { return Math.toDegrees(Math.atan2(-sim.axes()[0][1], sim.axes()[1][1])); }

    /** Led round and round it holds its circle: it neither climbs away nor runs out of way. */
    @Test
    void itCirclesOn() {
        for (Keys keys : new Keys[]{NONE, AHEAD, DRIVE}) {
            FlightSim sim = sim(400, 30);
            FlightHands hands = new FlightHands();
            fly(sim, hands, keys, 0, 0, 3);
            double from = sim.p[1], round = 0;
            for (int i = 0; i < 600; i++) {
                double[] f = sim.axes()[2];
                double nose = Math.atan2(-f[0], -f[2]);
                sim.awake = 1;
                fly(sim, hands, keys, nose + 1.75, 0, 1 / 60.0);
                f = sim.axes()[2];
                round += Vec.wrap(Math.atan2(-f[0], -f[2]) - nose);
                assertTrue(sim.hover < .5, keys + " runs out of way");
            }
            assertTrue(Math.abs(sim.p[1] - from) < (keys == DRIVE ? 40 : 25), keys + " leaves its circle by " + (sim.p[1] - from));
            assertTrue(round > Math.TAU * 2, keys + " only turned " + round);
        }
    }

    /** Looked straight ahead it keeps its height through a turn: near the ground a sinking one ends in it. */
    @Test
    void aTurnKeepsItsHeight() {
        for (Keys keys : new Keys[]{NONE, AHEAD, DRIVE}) for (double turn : new double[]{-90, 90, 170}) {
            FlightSim sim = sim(400, 30);
            FlightHands hands = new FlightHands();
            fly(sim, hands, keys, 0, 0, 3);
            double from = sim.p[1];
            for (int i = 0; i < 240; i++) {
                fly(sim, hands, keys, Math.toRadians(turn) * Math.min(1, i / 30.0), 0, 1 / 60.0);
                assertTrue(sim.p[1] > from - 2.5, keys + " turning " + turn + " sinks " + (from - sim.p[1]));
            }
        }
    }

    /** It goes where its nose points: no skidding through a hard turn, and no storm carries it off sideways. */
    @Test
    void itFliesWhereItPoints() {
        for (Keys keys : new Keys[]{NONE, AHEAD, DRIVE}) for (double turn : new double[]{0, 90}) {
            FlightSim sim = sim(400, 30);
            FlightHands hands = new FlightHands();
            if (turn == 0) sim.wind = dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir.STORM;
            fly(sim, hands, keys, 0, 0, 3);
            for (int i = 0; i < 300; i++) {
                fly(sim, hands, keys, Math.toRadians(turn), 0, 1 / 60.0);
                double[] f = sim.axes()[2];
                double off = Math.toDegrees(Math.abs(Vec.wrap(Math.atan2(-f[0], -f[2]) - Math.atan2(-sim.v[0], -sim.v[2]))));
                assertTrue(off < 16, keys + " turning " + turn + " goes " + off + " degrees aside");
            }
        }
    }

    /** A small turn of the view leans it a little and a large one a lot; neither tips it over. */
    @Test
    void itLeansByTheTurnItMakes() {
        double[] turns = {5, 30, 120}, least = {2, 20, 45}, most = {12, 50, 65};
        for (int n = 0; n < turns.length; n++) for (Keys keys : new Keys[]{AHEAD, DRIVE}) {
            FlightSim sim = sim(400, 30);
            FlightHands hands = new FlightHands();
            fly(sim, hands, keys, 0, 0, 3);
            double lean = 0;
            for (int i = 0; i < 300; i++) {
                fly(sim, hands, keys, -Math.toRadians(turns[n]), 0, 1 / 60.0);
                lean = Math.max(lean, bank(sim));
            }
            assertTrue(lean > least[n] && lean < most[n], "a turn of " + turns[n] + " leans it " + lean);
            assertEquals(0, bank(sim), 3, "it does not come level again");
        }
    }
    @Test
    void letGoItNeverStops() {
        for (double pitch : new double[]{0, .6}) {
            FlightSim sim = sim(400, 30);
            FlightHands hands = new FlightHands();
            fly(sim, hands, AHEAD, 0, 0, 3);
            for (int i = 0; i < 60; i++) {
                fly(sim, hands, NONE, 0, pitch, 1);
                assertTrue(sim.speed > 13 && sim.hover < .5, "looking up " + pitch + " it stops after " + i + " s: " + sim.speed);
            }
        }
    }
    @Test
    void slowItIsHandledAndAheadItGathersWay() {
        FlightSim sim = sim(400, 30);
        FlightHands hands = new FlightHands();
        fly(sim, hands, BACK, 0, 0, 5);
        fly(sim, hands, NONE, 0, 0, 3);
        assertTrue(sim.hover > .9 && sim.speed < 2, "it does not hang still: " + sim.speed);
        double z = sim.p[2], y = sim.p[1];
        fly(sim, hands, BACK, 0, 0, 2);
        assertTrue(sim.p[2] > z + 4 && Math.abs(sim.p[1] - y) < 2, "back: " + (sim.p[2] - z) + ", up " + (sim.p[1] - y));
        fly(sim, hands, NONE, 0, 0, 2);
        fly(sim, hands, AHEAD, 0, 0, .7);
        assertTrue(sim.hover > .5 && sim.speed < 8, "a touch ahead throws it: " + sim.speed);
        fly(sim, hands, NONE, 0, 0, 2);
        assertTrue(sim.speed < 3, "a touch ahead does not end: " + sim.speed);
        fly(sim, hands, AHEAD, 0, 0, 7);
        double cruise = sim.speed;
        assertTrue(cruise > 42 && cruise < 56, "held ahead: " + cruise);
        fly(sim, hands, DRIVE, 0, 0, 7);
        assertTrue(sim.speed > cruise + 8 && !sim.supersonic, "driven: " + sim.speed + " over " + cruise);
    }
    /** Fast enough, the breath takes it through the barrier; slower it does nothing to its flight. */
    @Test
    void theBreathThrowsItThroughTheBarrier() {
        FlightSim sim = sim(400, 30);
        FlightHands hands = new FlightHands();
        fly(sim, hands, AHEAD, 0, 0, 5);
        assertFalse(sim.bolt());
        fly(sim, hands, DRIVE, 0, 0, 6);
        assertFalse(sim.supersonic);
        assertTrue(sim.bolt());
        fly(sim, hands, DRIVE, 0, 0, 1.3);
        assertTrue(sim.supersonic && sim.speed > 58, "a second later: " + sim.speed);
        assertTrue(sim.events.stream().anyMatch(h -> h.event() == FlightSim.Event.BOOM));
        assertFalse(sim.bolt());
        fly(sim, hands, DRIVE, 0, 0, 9);
        assertFalse(sim.supersonic);
    }
}
