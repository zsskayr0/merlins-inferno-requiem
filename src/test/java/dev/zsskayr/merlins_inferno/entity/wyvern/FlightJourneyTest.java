package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightEscort;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney.Land;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney.Stage;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;

/** It gets there by itself, whatever stands in between, and never touches it. The place is always straight ahead, at -Z. */
class FlightJourneyTest {
    /** How far the land is there to be seen: a view distance of twelve chunks. */
    private static final double LOADED = 190;
    private double loaded = LOADED;
    private enum Height {
        LOW(FlightJourney.LOWEST), MIDDLE(FlightJourney.USUAL), HIGH(90), CLOUDS(140), OVER(FlightJourney.HIGHEST);
        final double blocks;
        Height(double blocks) { this.blocks = blocks; }
    }

    private final class Trip {
        final FlightSim sim;
        final FlightHands hands = new FlightHands();
        final FlightJourney journey;
        final Land seen;
        final DoubleBinaryOperator real;
        final List<double[]> track = new ArrayList<>();
        double time, way, highest = -1e9, closest = 1e9, breath = 1, turned;
        boolean down, hurried;

        Trip(double goal, Height height, boolean landing, DoubleBinaryOperator top) { this(0, -goal, height, landing, top); }
        Trip(double x, double z, Height height, boolean landing, DoubleBinaryOperator top) { this(FlightSpecies.SOLSTICE, x, z, height, landing, top); }
        Trip(FlightSpecies kind, double x, double z, Height height, boolean landing, DoubleBinaryOperator top) {
            sim = new FlightSim(kind, new Random(5)::nextDouble);
            real = top;
            sim.guided = true;
            sim.recovery = WyvernTuning.GLIDE_REST;
            sim.wind = new FlightAir(0, 0, 0);
            double start = top.applyAsDouble(0, 0);
            sim.leap(Vec.of(0, (Double.isInfinite(start) ? 64 : start) + 30, 0), 0, 25, 0);
            seen = new Land() {
                @Override public double top(double x, double z) {
                    return Math.hypot(x - sim.p[0], z - sim.p[2]) > loaded ? Double.NaN : top.applyAsDouble(x, z);
                }
                @Override public boolean bears(double x, double z) { return top.applyAsDouble(x, z) > 62.5; }
            };
            journey = new FlightJourney(x, z, height.blocks, landing, seen);
        }
        void stand() {
            double x = sim.p[0], z = sim.p[2];
            sim.leap(Vec.of(x, seen.top(x, z) + 2, z), Vec.yawOf(sim.axes()[2]), 2, 8);
            down = false;
            rising = time + .9;
        }
        double rising = -1;
        Trip fly(double seconds, Stage until) {
            for (double end = time + seconds; time < end && !down && journey.stage() != until; time += .05) step();
            return this;
        }
        void step2() {
            step();
            time += .05;
        }
        void step() {
            double was = Vec.yawOf(sim.axes()[2]);
            for (int i = 0; i < 3; i++) {
                double h = .05 / 3, top = seen.top(sim.p[0], sim.p[2]), low = Double.isInfinite(top) ? 96 : sim.p[1] - top;
                double[] before = sim.p;
                sim.awake = 1;
                sim.most = journey.most();
                var reins = journey.steer(sim, hurried && sim.stamina > sim.capacity * .15, h);
                FlightInput in = hands.ask(reins.keys(), reins.yaw(), reins.pitch(), sim, low, h);
                if (time < rising) in = new FlightInput(in.yaw(), Math.max(in.pitch(), .45), in.go(), false, in.sprint(), false, in.side(), Math.max(in.lift(), .8));
                sim.step(in, h);
                way += Math.hypot(sim.p[0] - before[0], sim.p[2] - before[2]);
                top = seen.top(sim.p[0], sim.p[2]);
                if (journey.stage() != Stage.LAND) for (double s : new double[]{-7, 0, 7}) {
                    double[] r = sim.axes()[0];
                    double under = seen.top(sim.p[0] + r[0] * s, sim.p[2] + r[2] * s);
                    closest = Math.min(closest, sim.p[1] + r[1] * s - under);
                }
                highest = Math.max(highest, sim.p[1]);
                down = hands.landing() && sim.p[1] - top < 2.5 && sim.speed < 9;
            }
            breath = Math.min(breath, sim.stamina / sim.capacity);
            turned += Math.abs(Vec.wrap(Vec.yawOf(sim.axes()[2]) - was));
            double top = seen.top(sim.p[0], sim.p[2]);
            track.add(Vec.of(sim.p[0], sim.p[1], sim.p[2]));
        }
        String told() {
            return String.format(java.util.Locale.ROOT, "%.0f s, way %.0f, left %.0f, top %.0f, closest %.1f, breath %.2f, turned %.1f, %s", time, way, journey.left(sim), highest, closest, breath, turned, journey.stage());
        }
    }

    /** Two at the side of the one that is on its way, as WyvernBehaviour has them fly. */
    private final class Band {
        final Trip trip;
        final FlightSim[] sims = new FlightSim[2];
        final FlightEscort[] escorts = {new FlightEscort(), new FlightEscort()};
        final List<Double> apart = new ArrayList<>();
        double fastest, sharpest, nearest = 1e9, breath = 1;

        Band(Trip trip, FlightSpecies one, FlightSpecies other) {
            this.trip = trip;
            for (int i = 0; i < 2; i++) {
                sims[i] = new FlightSim(i == 0 ? one : other, new Random(7 + i)::nextDouble);
                sims[i].guided = true;
                sims[i].recovery = WyvernTuning.GLIDE_REST;
                sims[i].wind = new FlightAir(0, 0, 0);
                sims[i].leap(Vec.mad(trip.sim.p, Vec.of(i == 0 ? 17 : -17, 1, 0), 1), 0, 25, 0);
            }
        }
        Band fly(double seconds, boolean together, Stage until) {
            for (double end = trip.time + seconds; trip.time < end && !trip.down && trip.journey.stage() != until; trip.time += .05) {
                double yaw = Vec.yawOf(trip.sim.v), far = 0;
                for (FlightSim s : sims) far = Math.max(far, Vec.len(Vec.mad(s.p, trip.sim.p, -1)));
                if (together) trip.journey.with(Math.min(sims[0].k.cruise(), sims[1].k.cruise()), Math.min(sims[0].k.driven(1), sims[1].k.driven(1)), far, sims[0].k.bulk() != null ? sims[0].k : sims[1].k.bulk() != null ? sims[1].k : null);
                trip.step();
                for (int i = 0; i < 2; i++) {
                    var in = escorts[i].steer(sims[i], trip.sim.p, trip.sim.v, 0, List.of(escorts), 0, 17, .1, (x, z) -> Math.max(0, trip.real.applyAsDouble(x, z)) + 2, false, .05);
                    if (escorts[i].throwsItself() && sims[i].bolt()) escorts[i].thrown();
                    for (int j = 0; j < 3; j++) {
                        double before = sims[i].stamina;
                        sims[i].step(in, .05 / 3);
                        escorts[i].hold(sims[i], before, .05 / 3);
                    }
                    breath = Math.min(breath, sims[i].stamina / sims[i].capacity);
                    double away = Vec.len(Vec.mad(sims[i].p, trip.sim.p, -1));
                    nearest = Math.min(nearest, away);
                    assertTrue(Double.isFinite(away), "lost at " + trip.time);
                    apart.add(away);
                }
                fastest = Math.max(fastest, trip.sim.speed);
                sharpest = Math.max(sharpest, Math.abs(Vec.wrap(Vec.yawOf(trip.sim.v) - yaw)) / .05);
            }
            return this;
        }
        double share(double of) { return apart.stream().sorted().skip((long) ((apart.size() - 1) * of)).findFirst().orElse(0.0); }
        String told() {
            return String.format(java.util.Locale.ROOT, "%s | apart: half the time under %.0f m, nearly always under %.0f m, at most %.0f m, at least %.1f m; up to %.0f m/s, %.2f a second, breath %.2f",
                    trip.told(), share(.5), share(.95), share(1), nearest, fastest, sharpest, breath);
        }
    }

    /** Low hills with woods on them. */
    private static double hills(double x, double z) {
        double h = 70 + 7 * Math.sin(x * .021 + 1) * Math.cos(z * .017) + 4 * Math.sin(x * .05 + z * .043);
        return Math.floor(h) + (Math.floorMod((long) Math.floor(x / 6) * 734287 + (long) Math.floor(z / 6) * 912271, 5) == 0 ? 8 : 0);
    }
    private static double peak(double x, double z, double cx, double cz, double tall, double wide) {
        return tall * Math.max(0, 1 - Math.hypot(x - cx, z - cz) / wide);
    }
    static final java.util.Map<String, DoubleBinaryOperator> LANDS = new java.util.LinkedHashMap<>();
    static {
        LANDS.put("plain", (x, z) -> 64);
        LANDS.put("hills", FlightJourneyTest::hills);
        LANDS.put("peak", (x, z) -> hills(x, z) + peak(x, z, 5, -600, 170, 75));
        LANDS.put("two peaks", (x, z) -> hills(x, z) + peak(x, z, -30, -450, 160, 70) + peak(x, z, 50, -800, 170, 80));
        LANDS.put("range", (x, z) -> hills(x, z) + 110 * Math.max(0, 1 - Math.abs(z + 650 + 30 * Math.sin(x * .01)) / 110));
        LANDS.put("cliff", (x, z) -> z < -500 && z > -800 ? 190 + 3 * Math.sin(x * .1) : hills(x, z));
        LANDS.put("dead end", (x, z) -> Math.abs(x) > 60 && z < -300 && z > -760 || z < -700 && z > -760 ? 180 : hills(x, z));
        LANDS.put("crater", (x, z) -> { double r = Math.hypot(x, z + 500); return r > 170 && r < 230 ? 170 : hills(x, z); });
        LANDS.put("ravines", (x, z) -> Math.floorMod((long) Math.floor(60 - z), 120) < 14 ? 20 : 72);
        LANDS.put("coast", (x, z) -> z > -500 ? 110 : 63 + peak(x, z, 0, -900, 60, 90));
        LANDS.put("islands", (x, z) -> { double i = Math.cos(x * .02) * Math.cos(z * .013); return i > .3 ? 90 + 40 * i : Double.NEGATIVE_INFINITY; });
    }

    @Test
    void itGetsThere() throws Exception {
        String out = System.getenv("WYVERN_JOURNEYS");
        List<String> told = new ArrayList<>(), wrong = new ArrayList<>();
        for (var land : LANDS.entrySet()) for (Height height : Height.values()) {
            Trip trip = new Trip(1300, height, false, land.getValue()).fly(170, Stage.CIRCLE);
            String said = land.getKey() + " " + height + ": " + trip.told();
            told.add(said);
            if (trip.journey.stage() != Stage.CIRCLE || trip.closest < 3) wrong.add(said);
            trip.fly(12, null);
            if (out != null) {
                StringBuilder s = new StringBuilder("x,y,z\n");
                for (double[] p : trip.track) s.append(String.format(java.util.Locale.ROOT, "%.1f,%.1f,%.1f%n", p[0], p[1], p[2]));
                Files.createDirectories(Path.of(out));
                Files.writeString(Path.of(out, land.getKey().replace(' ', '_') + "_" + height + ".csv"), s);
            }
        }
        if (out != null) Files.write(Path.of(out, "told.txt"), told);
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** What the ribbon says it will take is what it takes, over any land and for each of them, from the start on. */
    @Test
    void itTellsHowLongItTakes() {
        List<String> told = new ArrayList<>();
        double worst = 0, all = 0, before = 0;
        int n = 0;
        for (var kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) for (String land : new String[]{"hills", "range", "cliff"}) for (double far : new double[]{1300, 6000}) for (boolean hurried : new boolean[]{false, true}) for (boolean late : new boolean[]{false, true}) {
            Trip trip = new Trip(kind, 0, -far, Height.MIDDLE, false, LANDS.get(land));
            trip.hurried = hurried;
            var clock = new TripClock(1);
            double should = Math.min(hurried ? kind.sprint() : kind.cruise() * .95, FlightJourney.most(Height.MIDDLE.blocks, LOADED) * .95);
            List<double[]> said = new ArrayList<>();
            double pace = 50;
            while (trip.time < 900 && trip.journey.stage() == Stage.WAY) {
                loaded = late && trip.time % 25 < 12 ? 110 : LOADED; // the land comes by fits and starts
                trip.step2();
                double left = trip.journey.left(trip.sim), rest = Math.max(0, left - FlightJourney.RING);
                clock.tick(left, rest, 0, should, should, .05);
                pace += (Math.hypot(trip.sim.v[0], trip.sim.v[2]) - pace) * (1 - Math.exp(-.05 / 12));
                said.add(new double[]{trip.time, clock.left(), rest / Math.clamp(pace, 15, 100)});
            }
            loaded = LOADED;
            double off = 0, old = 0;
            for (double[] s : said) {
                off += Math.abs(s[1] - (trip.time - s[0])) / said.size() / trip.time;
                old += Math.abs(s[2] - (trip.time - s[0])) / said.size() / trip.time;
            }
            told.add(String.format(java.util.Locale.ROOT, "%.0f %s %.0f m%s: took %.0f s (%.0f m/s), said %.0f s at first; off by %.0f %% of it, before %.0f %%", kind.cruise(), land, far, (hurried ? " hurried" : "") + (late ? " late land" : ""), trip.time, far / trip.time, said.getFirst()[1], off * 100, old * 100));
            worst = Math.max(worst, off);
            all += off;
            before += old;
            n++;
        }
        told.add(String.format(java.util.Locale.ROOT, "all: %.1f %%, before %.1f %%, worst %.1f %%", all / n * 100, before / n * 100, worst * 100));
        System.out.println(String.join("\n", told));
        assertTrue(all / n < .06 && all < before && worst < .2, told.getLast());
    }

    /** With others at its side it goes at what the slowest of them can keep up, round bends that all of them can follow, and still touches nothing. */
    @Test
    void itTakesTheOthersAlong() {
        List<String> told = new ArrayList<>(), wrong = new ArrayList<>();
        for (var land : LANDS.entrySet()) for (Height height : new Height[]{Height.LOW, Height.MIDDLE, Height.CLOUDS}) for (boolean hurried : new boolean[]{false, true}) {
            Trip trip = new Trip(FlightSpecies.TEMPEST, 0, -1300, height, false, land.getValue());
            trip.hurried = hurried;
            Band band = new Band(trip, FlightSpecies.BOREAL, FlightSpecies.SOLSTICE).fly(200, true, Stage.CIRCLE);
            told.add(land.getKey() + " " + height + (hurried ? " hurried: " : ": ") + band.told());
            if (trip.journey.stage() != Stage.CIRCLE || trip.closest < 2 || band.share(.95) > (hurried ? 80 : 45) || band.nearest < 3.5) wrong.add(told.getLast());
        }
        System.out.println(String.join("\n", told));
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** They go at what all of them can: Tempests among themselves are there much sooner than with a Boreal, which they give the time it takes to gather way. */
    @Test
    void theirPaceIsThatOfTheSlowest() {
        List<String> told = new ArrayList<>();
        double[][] at = new double[4][];
        for (int i = 0; i < 4; i++) {
            Trip trip = new Trip(FlightSpecies.TEMPEST, 0, -9000, Height.OVER, false, LANDS.get("plain"));
            trip.sim.p[1] = 500;
            trip.hurried = i > 1;
            Band band = new Band(trip, FlightSpecies.TEMPEST, i % 2 == 0 ? FlightSpecies.TEMPEST : FlightSpecies.BOREAL);
            at[i] = new double[8];
            for (int j = 0; j < 8; j++) {
                band.fly(10, true, Stage.CIRCLE);
                at[i][j] = trip.sim.speed;
            }
            told.add((i % 2 == 0 ? "three Tempests" : "two Tempests and a Boreal") + (i > 1 ? " driven on" : "") + ", m/s every 10 s: " + java.util.Arrays.stream(at[i]).mapToObj(v -> String.format(java.util.Locale.ROOT, "%.0f", v)).toList() + " | " + band.told());
            System.out.println(told.getLast());
            assertTrue(band.share(.95) < 45, told.getLast());
        }
        assertTrue(at[0][7] > 55 && at[1][7] > 40 && at[1][7] < 46 && at[1][0] < 38, told.toString());
        assertTrue(at[2][7] > 84 && at[3][2] < 78 && at[3][7] > 76, told.toString());
    }
    /** It comes round to a place behind it in one wide bend, circles there wide enough for all, and lands when asked to. */
    @Test
    void itsBendsAreForAllOfThem() {
        List<String> told = new ArrayList<>();
        for (double[] at : new double[][]{{0, 900}, {700, 0}, {-600, 400}}) {
            Trip trip = new Trip(FlightSpecies.TEMPEST, at[0], at[1], Height.MIDDLE, false, LANDS.get("plain"));
            Band band = new Band(trip, FlightSpecies.BOREAL, FlightSpecies.SOLSTICE).fly(120, true, Stage.CIRCLE);
            told.add(at[0] + " " + at[1] + ": " + band.told());
            assertEquals(Stage.CIRCLE, trip.journey.stage(), told.getLast());
            assertTrue(band.share(.95) < 35 && band.sharpest < .5, told.getLast());
            band.apart.clear();
            band.fly(60, true, null);
            told.add("round it: " + band.told());
            assertTrue(band.share(.95) < 35 && band.nearest > 8 && trip.journey.left(trip.sim) < 95, told.getLast());
            trip.journey.landing(true);
            band.fly(90, true, null);
            assertTrue(trip.down && trip.journey.left(trip.sim) < 36, "lands: " + trip.told());
        }
        System.out.println(String.join("\n", told));
    }
    /** One that has fallen behind is waited for, and nobody waits once they are together. */
    @Test
    void itWaitsForWhoFellBehind() {
        double[] after = new double[2];
        for (int i = 0; i < 2; i++) {
            Trip trip = new Trip(FlightSpecies.TEMPEST, 0, -6000, Height.HIGH, false, LANDS.get("plain"));
            Band band = new Band(trip, FlightSpecies.BOREAL, FlightSpecies.BOREAL).fly(15, true, null);
            band.sims[0].p = Vec.mad(band.sims[0].p, Vec.of(0, 0, 150), 1);
            band.escorts[0].end();
            double from = trip.time;
            while (trip.time < from + 60 && Vec.len(Vec.mad(band.sims[0].p, trip.sim.p, -1)) > 25) band.fly(.05, i == 1, null);
            after[i] = trip.time - from;
        }
        System.out.printf(java.util.Locale.ROOT, "150 m behind: there in %.1f s waited for, %.1f s if not%n", after[1], after[0]);
        assertTrue(after[1] < 20 && after[1] < after[0], after[1] + " " + after[0]);
    }

    /** Driven on it is there sooner, and still touches nothing: low down it keeps to a pace it can come over a cliff at. */
    @Test
    void itCanBeHurried() {
        List<String> wrong = new ArrayList<>();
        double plain = 0, fast = 0;
        for (var land : LANDS.entrySet()) for (double height : new double[]{20, 45, 85, 90, 140, 450}) {
            Trip trip = new Trip(1300, Height.LOW, false, land.getValue());
            trip.journey.height(height);
            trip.hurried = true;
            trip.fly(120, Stage.CIRCLE);
            if (trip.journey.stage() != Stage.CIRCLE || trip.closest < 2) wrong.add(land.getKey() + " " + height + ": " + trip.told());
            if (land.getKey().equals("plain")) { if (height == 20) plain = trip.time; else if (height == 90) fast = trip.time; }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        assertTrue(fast < plain - 1, fast + " " + plain);
    }

    /** With the land known only a hundred blocks ahead, as on a low view distance, it still touches nothing. */
    @Test
    void itManagesWithAShortSight() {
        loaded = 110;
        List<String> wrong = new ArrayList<>();
        for (var land : LANDS.entrySet()) {
            Trip trip = new Trip(1300, Height.LOW, false, land.getValue()).fly(200, Stage.CIRCLE);
            if (trip.journey.stage() != Stage.CIRCLE || trip.closest < 2) wrong.add(land.getKey() + ": " + trip.told());
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** Whatever way it faces when it sets out, and wherever the place is: beside it, behind it, on a mountain. */
    @Test
    void itSetsOutAnyWay() {
        List<String> wrong = new ArrayList<>();
        double[][] places = {{400, 0}, {-300, 300}, {0, 500}, {5, -600}, {60, 10}};
        for (double[] at : places) {
            Trip trip = new Trip(at[0], at[1], Height.MIDDLE, false, LANDS.get("peak")).fly(90, Stage.CIRCLE);
            if (trip.journey.stage() != Stage.CIRCLE || trip.closest < 3) wrong.add(at[0] + " " + at[1] + ": " + trip.told());
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** Five thousand blocks in one go, with breath left at the end. */
    @Test
    void itLastsALongWay() {
        Trip trip = new Trip(5000, Height.MIDDLE, false, LANDS.get("two peaks")).fly(260, Stage.CIRCLE);
        assertEquals(Stage.CIRCLE, trip.journey.stage(), trip.told());
        assertTrue(trip.breath > .4 && trip.closest > 3 && trip.time < 200, trip.told());
    }
    /** From standing still on the ground, the leap as WyvernPilot makes it. */
    @Test
    void itSetsOutFromTheGround() {
        List<String> wrong = new ArrayList<>();
        for (double[] at : new double[][]{{0, -700}, {500, 200}, {0, 600}}) {
            Trip trip = new Trip(at[0], at[1], Height.MIDDLE, false, LANDS.get("plain"));
            trip.stand();
            trip.fly(90, Stage.CIRCLE);
            if (trip.journey.stage() != Stage.CIRCLE || trip.down) wrong.add(at[0] + " " + at[1] + ": " + trip.told());
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** Nearly out of breath it comes down on the way, not at the place, and goes on from there once rested. */
    @Test
    void itRestsOnTheWay() {
        for (String land : new String[]{"plain", "coast"}) {
            Trip trip = new Trip(1500, Height.MIDDLE, false, LANDS.get(land)).fly(5, null);
            trip.sim.stamina = trip.sim.capacity * .09;
            trip.sim.recovery = 0;
            trip.fly(60, Stage.CIRCLE);
            assertTrue(trip.down && trip.journey.resting() && trip.journey.left(trip.sim) > 300, land + " " + trip.told());
            assertTrue(trip.sim.stamina > 0, land + " " + trip.told());
            trip.journey.again();
            trip.stand();
            trip.sim.stamina = trip.sim.capacity;
            trip.fly(120, Stage.CIRCLE);
            assertEquals(Stage.CIRCLE, trip.journey.stage(), land + " " + trip.told());
            assertFalse(trip.down);
        }
    }
    /** Sent off from the ground up to the clouds, it gets to them, keeps to them, and has the breath for it. */
    @Test
    void itGoesUpToTheClouds() {
        List<String> told = new ArrayList<>(), wrong = new ArrayList<>();
        for (Height height : new Height[]{Height.CLOUDS, Height.OVER}) for (String land : new String[]{"plain", "hills"}) {
            Trip trip = new Trip(4000, height, false, LANDS.get(land));
            trip.stand();
            trip.fly(300, Stage.CIRCLE);
            double mean = trip.track.stream().skip(trip.track.size() / 2).mapToDouble(p -> p[1]).average().orElse(0), up = trip.track.stream().takeWhile(p -> p[1] < 60 + height.blocks).count() / 20.0;
            String said = land + " " + height + ": " + trip.told() + String.format(java.util.Locale.ROOT, ", mean %.0f, up in %.0f s", mean, up);
            told.add(said);
            if (trip.journey.stage() != Stage.CIRCLE || trip.breath < .3 || Math.abs(mean - 70 - height.blocks) > 14) wrong.add(said);
        }
        System.out.println(String.join("\n", told));
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** However far, and however dear its flight, it minds its breath: it gets it back in the air and never has to come down for it. */
    @Test
    void itGetsItsBreathBackOnTheWay() {
        List<String> told = new ArrayList<>(), wrong = new ArrayList<>();
        for (Height height : new Height[]{Height.MIDDLE, Height.OVER}) for (String land : new String[]{"plain", "two peaks", "islands"}) for (double thrift : new double[]{1, 3}) {
            Trip trip = new Trip(9000, height, false, LANDS.get(land));
            trip.sim.thrift = thrift;
            trip.sim.stamina = trip.sim.capacity * .4;
            trip.fly(900, Stage.CIRCLE);
            told.add(land + " " + height + " x" + thrift + ": " + trip.told() + String.format(java.util.Locale.ROOT, ", at the end %.2f", trip.sim.stamina / trip.sim.capacity));
            if (trip.down || trip.journey.stage() != Stage.CIRCLE || trip.breath < .2 || trip.closest < 2) wrong.add(told.getLast());
        }
        System.out.println(String.join("\n", told));
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** From up there it still comes down to rest and to land, and does not take for ever over it. */
    @Test
    void itComesDownFromTheClouds() {
        List<String> told = new ArrayList<>(), wrong = new ArrayList<>();
        for (Height height : new Height[]{Height.HIGH, Height.CLOUDS, Height.OVER}) for (double goal : new double[]{500, 1500}) {
            Trip trip = new Trip(goal, height, true, LANDS.get("plain"));
            trip.stand();
            trip.fly(200, null);
            told.add("lands " + height + " " + goal + ": " + trip.told());
            if (!trip.down || trip.journey.left(trip.sim) > 36 || trip.time > goal / 20 + 45) wrong.add(told.getLast());
        }
        for (Height height : new Height[]{Height.CLOUDS, Height.OVER}) {
            Trip trip = new Trip(6000, height, false, LANDS.get("plain")).fly(40, null);
            trip.sim.stamina = trip.sim.capacity * .09;
            trip.sim.recovery = 0;
            double from = trip.time;
            trip.fly(120, Stage.CIRCLE);
            told.add("rests " + height + ": " + trip.told());
            if (!trip.down || !trip.journey.resting() || trip.sim.stamina <= 0 || trip.time - from > 45 + height.blocks / 6) wrong.add(told.getLast());
        }
        System.out.println(String.join("\n", told));
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
    /** There, it goes round the place at its height until it is wanted. */
    @Test
    void itWaitsInTheAir() {
        for (String land : new String[]{"plain", "hills", "coast"}) {
            Trip trip = new Trip(900, Height.MIDDLE, false, LANDS.get(land)).fly(120, Stage.CIRCLE);
            trip.fly(8, null);
            for (int i = 0; i < 20 * 120; i++) {
                trip.step();
                double left = trip.journey.left(trip.sim);
                assertTrue(left > 12 && left < 75, land + " strays to " + left);
                assertTrue(trip.closest > 5, land + " " + trip.told());
            }
            assertTrue(trip.breath > .5, land + " " + trip.told());
        }
    }
    /** A wood of great trees, with the place in a clearing of it so wide, on a slope of so many blocks a hundred. */
    private static DoubleBinaryOperator clearing(double tall, double wide, double slope) {
        return (x, z) -> {
            double ground = Math.floor(90 + (x + z + 700) * slope / 100), out = Math.hypot(x, z + 700) - wide;
            return out < 0 ? ground : ground + tall - 6 + Math.floorMod((long) Math.floor(x / 5) * 734287 + (long) Math.floor(z / 5) * 912271, 13);
        };
    }
    /** Great trees all about the place do not keep it in the air, nor does a slope, nor a clearing hardly wider than its wings, nor those who come along. */
    @Test
    void itComesDownAmongGreatTrees() {
        List<String> told = new ArrayList<>(), wrong = new ArrayList<>();
        for (FlightSpecies kind : new FlightSpecies[]{FlightSpecies.BOREAL, FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST}) for (boolean band : new boolean[]{false, true})
            for (double[] wood : new double[][]{{20, 25, 0}, {35, 25, 0}, {50, 25, 0}, {70, 30, 0}, {45, 11, 0}, {40, 25, 12}, {40, 25, 30}}) {
                var land = clearing(wood[0], wood[1], wood[2]);
                Trip trip = new Trip(kind, 0, -700, Height.MIDDLE, true, land);
                if (band) trip.journey.with(kind.cruise(), kind.driven(1), 20, null);
                while (trip.time < 60 && trip.journey.left(trip.sim) > 100) trip.step2();
                double from = trip.time, lowest = 1e9;
                while (trip.time < from + 60 && !trip.down) {
                    trip.step2();
                    // what its wings come through on the way down
                    double left = trip.journey.left(trip.sim);
                    if (left > wood[1]) lowest = Math.min(lowest, trip.sim.p[1] - land.applyAsDouble(trip.sim.p[0], trip.sim.p[2]));
                }
                told.add(String.format(java.util.Locale.ROOT, "%s%s, trees of %.0f m, clearing of %.0f m, slope %.0f: %s after %.1f s, over the trees by %.1f m, %s", kind == FlightSpecies.BOREAL ? "boreal" : kind == FlightSpecies.SOLSTICE ? "solstice" : "tempest",
                        band ? " with others" : "", wood[0], wood[1], wood[2], trip.down ? "down" : "STILL UP", trip.time - from, lowest, trip.told()));
                if (!trip.down || trip.time - from > (wood[0] > 60 ? 24 : 18) || lowest < 1 || trip.journey.left(trip.sim) > 30) wrong.add(told.getLast());
            }
        System.out.println(String.join("\n", told));
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** Asked to, it comes down on open ground near the place; with none, or hurt, it stays up. */
    @Test
    void itLandsWhereThereIsRoom() {
        List<String> wrong = new ArrayList<>();
        DoubleBinaryOperator glade = (x, z) -> Math.hypot(x - 14, z + 700) < 13 ? 71 : hills(x, z) + 6, sea = (x, z) -> 62;
        for (var land : java.util.Map.of("plain", LANDS.get("plain"), "glade", glade).entrySet()) {
            Trip trip = new Trip(700, Height.MIDDLE, true, land.getValue()).fly(100, null);
            if (!trip.down || trip.journey.left(trip.sim) > 36) wrong.add(land.getKey() + ": " + trip.told() + " at " + java.util.Arrays.toString(trip.sim.p));
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        assertFalse(new Trip(700, Height.MIDDLE, true, sea).fly(80, null).down);
        Trip hurt = new Trip(700, Height.LOW, true, LANDS.get("plain"));
        hurt.journey.wounded(true);
        hurt.fly(80, null);
        assertFalse(hurt.down);
        assertTrue(hurt.sim.p[1] > 64 + 75, hurt.told());
    }
}
