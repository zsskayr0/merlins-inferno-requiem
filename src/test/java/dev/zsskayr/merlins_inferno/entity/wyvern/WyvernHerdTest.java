package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernHerd.Body;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernHerd.Way;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.function.DoubleFunction;
import org.junit.jupiter.api.Test;

/** Wyverns on their feet with one that is ridden. They turn and gather way as WyvernOnFoot has them do. */
class WyvernHerdTest {
    private static final double ROOM = 3.4;
    private static final class Walker {
        final WyvernHerd herd = new WyvernHerd();
        double x, z, yaw, pace, vx, vz;
        int gaits;
        boolean ran;
        Walker(double x, double z, double yaw) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }
        void walk(double to, double speed) {
            boolean run = speed > WyvernTuning.WALK * 1.6;
            if (run != ran) gaits++;
            ran = run;
            pace += (speed - pace) * (speed > pace ? run ? .2 : .3 : run ? .12 : .25);
            if (speed != 0) yaw = Vec.wrap(yaw + Vec.clamp(Vec.wrap(to - yaw) * 4, -2.3, 2.3) * .05 * (run ? .8 : 1));
            vx = -Math.sin(yaw) * pace;
            vz = -Math.cos(yaw) * pace;
            x += vx * .05;
            z += vz * .05;
        }
        Body body() { return new Body(x, z, vx, vz, ROOM); }
        double from(Walker o) { return Math.hypot(x - o.x, z - o.z); }
    }
    private static final class Herd {
        final Walker lead = new Walker(0, 0, 0);
        final List<Walker> all = new ArrayList<>();
        double touch, lost, time;
        double loose, wall = Double.MAX_VALUE;
        BiPredicate<Double, Double> stands = (x, z) -> true;
        Herd(double[]... from) { for (double[] p : from) all.add(new Walker(p[0], p[1], 0)); }
        /** {@code lead}: which way it is ridden, and how fast. */
        void go(double seconds, DoubleFunction<Way> ridden) {
            touch = 1e9;
            lost = 0;
            for (int i = 0; i < seconds * 20; i++, time += .05) {
                Way w = ridden.apply(i * .05);
                lead.walk(w.yaw(), w.speed());
                for (Walker one : all) {
                    var others = all.stream().filter(o -> o != one).map(Walker::body).toList();
                    Way way = one.herd.go(one.x, one.z, one.yaw, one.pace, ROOM, lead.body(), lead.yaw, all.stream().map(o -> o.herd).toList(), others, WyvernTuning.RUN * WyvernHerd.CATCHES_UP, loose, stands);
                    double was = one.x;
                    one.walk(way.yaw(), way.speed());
                    if (one.x > wall) one.x = Math.min(was, wall);
                }
                for (int a = 0; a < all.size(); a++) {
                    touch = Math.min(touch, all.get(a).from(lead));
                    lost = Math.max(lost, all.get(a).from(lead));
                    for (int b = 0; b < a; b++) touch = Math.min(touch, all.get(a).from(all.get(b)));
                }
            }
        }
        String told(String what) {
            String told = String.format(Locale.ROOT, "%s: never nearer than %.1f m to one another, at most %.1f m from the ridden one", what, touch, lost);
            System.out.println(told);
            return told;
        }
        void sides() {
            var places = all.stream().map(o -> o.herd.side() * (o.herd.lane() + 1)).toList();
            assertEquals(all.size(), places.stream().distinct().count(), "a place each: " + places);
        }
    }
    private static DoubleFunction<Way> on(double speed) { return t -> new Way(0, speed); }

    /** As it was: both of them on one spot behind the one that is ridden. */
    @Test void outOfOneSpotTheyGoToASideEach() {
        var h = new Herd(Vec2(1, 14), Vec2(-.5, 16));
        h.go(6, on(WyvernTuning.RUN));
        h.go(20, on(WyvernTuning.RUN));
        String told = h.told("at a run");
        h.sides();
        assertTrue(h.touch > 6 && h.lost < 20, told);
        assertTrue((h.all.get(0).x - h.lead.x) * (h.all.get(1).x - h.lead.x) < 0, told);
    }
    /** Rides of all kinds, an hour of them together: with turns and halts they hardly ever come near one another. */
    @Test void ridesOfAllKinds() {
        for (boolean wild : new boolean[]{false, true}) {
            double touch = 1e9, bad = 0, left = 0, n = 0;
            for (int seed = 0; seed < 30; seed++) {
                var random = new java.util.Random(seed);
                var h = seed % 2 == 0 ? new Herd(Vec2(10, 6), Vec2(-14, 9)) : new Herd(Vec2(10, 6), Vec2(-14, 9), Vec2(18, 12));
                double to = 0;
                for (int leg = 0; leg < 20; leg++, n++) {
                    to = wild ? random.nextDouble() * Vec.TAU : to + random.nextGaussian() * .6;
                    double speed = wild || random.nextInt(6) > 0 ? WyvernTuning.RUN : random.nextBoolean() ? 0 : WyvernTuning.WALK, way = to;
                    h.go(1 + random.nextInt(4), t -> new Way(way, speed));
                    touch = Math.min(touch, h.touch);
                    if (h.touch < 3.5) bad++;
                    if (h.lost > 34) left++; // it takes wing after them
                }
            }
            System.out.printf(Locale.ROOT, "%s rides: never nearer than %.1f m, %.0f of %.0f legs under 3.5 m, %.0f left behind%n", wild ? "wild" : "common", touch, bad, n, left);
            assertTrue(wild ? bad / n < .02 : bad / n < .005, "nearest " + touch + ", " + bad);
            assertTrue(left / n < (wild ? .1 : .02), "left behind " + left);
        }
    }
    @Test void itTurnsBackThroughThem() {
        var h = new Herd(Vec2(9, 8), Vec2(-9, 8));
        h.go(8, on(WyvernTuning.RUN));
        h.go(12, t -> new Way(Math.PI, WyvernTuning.RUN));
        String told = h.told("back the way it came");
        assertTrue(h.touch > 3.4, told);
        h.go(5, t -> new Way(Math.PI, WyvernTuning.RUN));
        assertTrue(h.lost < 22, h.told("after it"));
    }
    @Test void stepsBackDoNotTurnTheHerdRound() {
        var h = new Herd(Vec2(10, 8), Vec2(-10, 8));
        h.go(5, on(0));
        h.go(6, on(-WyvernTuning.BACK));
        String told = h.told("steps back");
        assertTrue(h.lead.z > 10 && h.touch > 5, told);
        for (Walker one : h.all) assertTrue(one.z > h.lead.z + 2, "it stays behind them");
    }
    /** A wall where its place is, a cliff there: it does not go on trying. */
    @Test void whereItCannotStandItStays() {
        var walled = new Herd(Vec2(2, 20));
        walled.wall = 5;
        walled.go(12, on(0));
        assertEquals(0, walled.all.get(0).pace, .05);
        var cliff = new Herd(Vec2(2, 20));
        cliff.stands = (x, z) -> false;
        cliff.go(5, on(0));
        assertEquals(20, cliff.all.get(0).z, 1);
        cliff.go(6, on(WyvernTuning.RUN));
        assertTrue(cliff.all.get(0).from(cliff.lead) < 25, "but it goes on with them");
    }
    @Test void itZigzags() {
        var h = new Herd(Vec2(9, 3), Vec2(-9, 3));
        h.go(30, t -> new Way(Math.sin(t * .9), WyvernTuning.RUN));
        String told = h.told("to and fro");
        assertTrue(h.touch > 5 && h.lost < 24, told);
    }
    @Test void itStopsAndTheyStandWithRoomBetweenThem() {
        var h = new Herd(Vec2(9, 3), Vec2(-9, 3), Vec2(-18, 10));
        h.go(10, on(WyvernTuning.RUN));
        h.go(8, on(0));
        String told = h.told("it stops");
        assertTrue(h.touch > 4.5, told);
        for (Walker one : h.all) assertEquals(0, one.yaw, 1.2, "it does not turn its back on them");
        h.all.forEach(o -> o.gaits = 0);
        h.go(20, on(0));
        for (Walker one : h.all) assertTrue(one.pace < .05 && one.gaits == 0, "it fidgets: " + one.pace);
    }
    @Test void atAWalkTheyKeepOneGait() {
        var h = new Herd(Vec2(9, 3), Vec2(-9, 3));
        h.go(10, on(WyvernTuning.WALK));
        h.all.forEach(o -> o.gaits = 0);
        h.go(30, on(WyvernTuning.WALK));
        assertTrue(h.touch > 6, h.told("at a walk"));
        for (Walker one : h.all) assertTrue(one.gaits < 3, "it changes its gait " + one.gaits + " times");
    }
    /** Beside one who stands on their own feet they stay as they are, but not in each other. */
    @Test void nearEnoughTheyStay() {
        var h = new Herd(Vec2(3, 6), Vec2(-5, 5));
        h.loose = 9;
        h.go(10, on(0));
        assertEquals(3, h.all.get(0).x, 1.5);
        var both = new Herd(Vec2(3, 6), Vec2(3.5, 6.5));
        both.loose = 9;
        both.go(10, on(0));
        assertTrue(both.all.get(0).from(both.all.get(1)) > 5.5, "still in each other: " + both.all.get(0).from(both.all.get(1)));
    }
    private static double[] Vec2(double x, double z) { return new double[]{x, z}; }
}
