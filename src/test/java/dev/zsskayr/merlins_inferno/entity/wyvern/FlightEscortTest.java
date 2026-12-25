package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleFunction;
import org.junit.jupiter.api.Test;

/** A wyvern at the side of somebody who flies as the mod's wings, the halo and a rider do. */
class FlightEscortTest {
    private static final double WIDE = 10, LATE = .1;

    private static final class Company {
        final FlightSim sim;
        final FlightEscort escort = new FlightEscort();
        FlightEscort.Ground ground = (x, z) -> 0;
        double[] at = {0, 150, 0}, v = {0, 0, 0};
        double time, side, along, up, nearest = 1e9, furthest, low = 1e9, jerk;
        int thrown;
        boolean jitters, gradual;

        Company(double x, double y, double z, double speed) { this(FlightSpecies.SOLSTICE, x, y, z, speed); }
        Company(FlightSpecies kind, double x, double y, double z, double speed) {
            sim = new FlightSim(kind, new Random(5)::nextDouble);
            sim.guided = true;
            sim.recovery = WyvernTuning.GLIDE_REST;
            sim.wind = new FlightAir(0, 0, 0);
            sim.leap(Vec.of(x, y, z), 0, speed, speed > 10 ? 0 : 10);
        }
        /** For so long, their speed a function of the time. Counted from {@code from} on. */
        Company fly(double seconds, double from, DoubleFunction<double[]> speed) {
            nearest = 1e9;
            furthest = side = along = up = jerk = 0;
            int n = 0;
            double begun = time;
            double[] was = sim.v;
            for (int tick = 0; time < begun + seconds; tick++, time += .05) {
                double[] meant = speed.apply(time - begun);
                v = time == 0 ? meant : Vec.mad(v, Vec.mad(meant, v, -1), gradual ? .06 : 1);
                at = Vec.mad(at, v, .05);
                double[] told = at, going = v;
                if (jitters && tick % 2 == 0) { // every other word of them comes late
                    told = Vec.mad(at, v, -.05);
                }
                var in = escort.steer(sim, told, going, 0, List.of(), 0, WIDE, LATE, ground, false, .05);
                if (escort.throwsItself() && sim.bolt()) {
                    escort.thrown();
                    thrown++;
                }
                for (int i = 0; i < 3; i++) {
                    double before = sim.stamina;
                    sim.step(in, .05 / 3);
                    escort.hold(sim, before, .05 / 3);
                }
                low = Math.min(low, sim.p[1] - ground.top(sim.p[0], sim.p[2]));
                if (time - begun < from) {
                    was = sim.v;
                    continue;
                }
                double fast = Math.hypot(v[0], v[2]); // where they will be when the tick is over, and is seen
                double[] f = fast > 4 ? Vec.of(v[0] / fast, 0, v[2] / fast) : Vec.of(0, 0, -1), off = Vec.mad(Vec.mad(sim.p, at, -1), v, -LATE - .05);
                double a = off[0] * f[0] + off[2] * f[2] + FlightEscort.REAR, s = off[0] * -f[2] + off[2] * f[0];
                along += Math.abs(a);
                side += Math.abs(s);
                up += Math.abs(off[1]);
                nearest = Math.min(nearest, Vec.len(off));
                furthest = Math.max(furthest, Vec.len(off));
                jerk = Math.max(jerk, Vec.len(Vec.mad(sim.v, was, -1)) / .05);
                was = sim.v;
                n++;
            }
            side /= n;
            along /= n;
            up /= n;
            return this;
        }
        void beside(String what, double most) {
            System.out.printf(Locale.ROOT, "%-34s to the side %4.1f m, off their quarter by %4.1f m, over or under %4.1f m, %4.1f to %5.1f m away, thrown %d, breath %.2f%n",
                    what, side, along, up, nearest, furthest, thrown, sim.stamina / sim.capacity);
            assertTrue(side > WIDE - 3 && side < WIDE + 3, what + " side " + side);
            assertTrue(along < most, what + " along " + along);
            assertTrue(up < 4, what + " up " + up);
            assertTrue(nearest > 4, what + " touches them " + nearest);
        }
    }
    /** Several of them with one owner. */
    private static final class Flock {
        final List<Company> all = new ArrayList<>();
        double[] at = {0, 150, 0};
        double nearest, touch, wide = WIDE, facing;
        /** The one that is to fly in the middle, or none. */
        Company middle, above;
        Flock(double[]... from) { for (double[] p : from) all.add(new Company(p[0], p[1], p[2], 30)); }
        /** Nearest any comes to the owner, and to another of them. */
        void fly(double seconds, double from, DoubleFunction<double[]> speed) {
            nearest = touch = 1e9;
            for (int tick = 0; tick < seconds * 20; tick++) {
                double[] v = speed.apply(tick * .05);
                at = Vec.mad(at, v, .05);
                for (Company c : all) {
                    var in = c.escort.steer(c.sim, at, v, facing, all.stream().map(o -> o.escort).toList(), c == middle ? -1 : c == above ? 1 : 0, wide, LATE, c.ground, false, .05);
                    for (int i = 0; i < 3; i++) {
                        double before = c.sim.stamina;
                        c.sim.step(in, .05 / 3);
                        c.escort.hold(c.sim, before, .05 / 3);
                    }
                }
                if (tick * .05 < from) continue;
                for (int i = 0; i < all.size(); i++) {
                    nearest = Math.min(nearest, Vec.len(Vec.mad(all.get(i).sim.p, at, -1)));
                    for (int j = 0; j < i; j++) touch = Math.min(touch, Vec.len(Vec.mad(all.get(i).sim.p, all.get(j).sim.p, -1)));
                }
            }
        }
        double right(int i) { return all.get(i).sim.p[0] - at[0]; }
        void told(String what) {
            var s = new StringBuilder();
            for (int i = 0; i < all.size(); i++) s.append(String.format(Locale.ROOT, " %+.1f", right(i)));
            System.out.printf(Locale.ROOT, "%s: to their right by%s m; never nearer than %.1f m to them, %.1f m to each other%n", what, s, nearest, touch);
        }
    }
    @Test void twoOfThemTakeASideEach() {
        for (double speed : new double[]{0, 11, 34, 49}) {
            var f = new Flock(Vec.of(26, 150, 30), Vec.of(34, 146, 48));
            f.fly(25, 0, ahead(speed));
            f.told("both from the right, " + speed + " m/s");
            assertTrue(f.nearest > 5, "through them: " + f.nearest);
            f.fly(10, 0, ahead(speed));
            assertEquals(WIDE, Math.abs(f.right(0)), 3);
            assertEquals(WIDE, Math.abs(f.right(1)), 3);
            assertTrue(f.right(0) * f.right(1) < 0, "both on one side");
            assertTrue(f.touch > 15, "too near each other: " + f.touch);
        }
    }
    /** Beside one that hangs in the air and backs off, slips aside or is turned about, they keep their places. */
    @Test void theyKeepTheirPlacesAboutOneThatHangs() {
        double[][] drifts = {{0, 0, 6}, {7, 0, 0}, {-7, 0, 0}, {0, 0, 0}};
        for (double[] drift : drifts) for (double turned : new double[]{0, .9}) {
            var f = new Flock(Vec.of(-26, 150, 20), Vec.of(26, 150, 20));
            for (Company c : f.all) c.escort.mounted(true);
            f.fly(12, 0, ahead(0));
            double[] was = {f.right(0), f.right(1)};
            f.facing = turned;
            for (int second = 0; second < 6; second++) {
                f.fly(1, 0, t -> drift);
                String when = "drifts by " + drift[0] + ", " + drift[2] + ", turned by " + turned + ", second " + second;
                for (int i = 0; i < 2; i++) {
                    if (turned == 0) assertEquals(was[i], f.right(i), 3.5, when);
                    Company c = f.all.get(i);
                    assertEquals(0, Vec.len(Vec.mad(c.escort.place(), c.sim.p, -1)), 6, when);
                    if (second > 1) assertEquals(0, Vec.wrap(Vec.yawOf(c.sim.axes()[2]) - turned), .35, when);
                }
            }
        }
    }
    /** Only one that is let go for fun is ahead of them, and it comes back. */
    @Test void nobodyFliesAheadUnlessLetGo() {
        var f = new Flock(Vec.of(26, 150, 30), Vec.of(-34, 146, 48));
        f.wide = 17;
        double shown = 49 * (LATE + .05); // how far on they are by the time it is seen
        f.fly(25, 20, ahead(49));
        for (Company c : f.all) assertEquals(-FlightEscort.REAR, f.at[2] - c.sim.p[2] - shown, 2);
        f.all.get(0).escort.play(22);
        f.fly(8, 0, ahead(49));
        double off = f.at[2] - f.all.get(0).sim.p[2] - shown, other = f.at[2] - f.all.get(1).sim.p[2] - shown;
        System.out.printf(Locale.ROOT, "let go: %.1f m ahead, the other %.1f m%n", off, other);
        assertTrue(off > 10 && off < 20 && other < -4, off + " " + other);
        f.all.get(0).escort.play(0);
        f.fly(10, 0, ahead(49));
        for (Company c : f.all) assertEquals(-FlightEscort.REAR, f.at[2] - c.sim.p[2] - shown, 2);
    }
    /** They look round and fly back: still one to each side. */
    @Test void twoOfThemKeepASideEachThroughTurns() {
        var f = new Flock(Vec.of(26, 150, 30), Vec.of(-34, 146, 48));
        f.fly(15, 5, ahead(49));
        f.fly(20, 0, t -> Vec.scale(Vec.heading(Math.min(.8 * t, Math.PI), 0), 49));
        f.told("back the way they came");
        assertTrue(f.touch > 6 && f.nearest > 4, f.touch + " " + f.nearest);
        f.fly(10, 4, t -> Vec.of(0, 0, 49));
        assertTrue(f.right(0) * f.right(1) < 0 && Math.abs(f.right(0)) < WIDE + 3 && Math.abs(f.right(1)) < WIDE + 3, f.right(0) + " " + f.right(1));
    }
    @Test void moreOfThemFlyInRowsAndCloseUp() {
        var f = new Flock(Vec.of(26, 150, 30), Vec.of(40, 146, 48), Vec.of(20, 160, 60), Vec.of(-30, 150, 70));
        f.fly(30, 24, ahead(49));
        f.told("four");
        assertTrue(f.touch > 13, "" + f.touch);
        assertEquals(2, f.all.stream().filter(c -> c.escort.side() > 0).count());
        var first = f.all.stream().filter(c -> c.escort.lane() == 0).findFirst().orElseThrow();
        f.all.remove(first);
        first.escort.end();
        f.fly(20, 15, ahead(49));
        f.told("one left, three close up");
        assertEquals(2, f.all.stream().filter(c -> c.escort.lane() == 0).count());
        assertTrue(f.touch > 13, "" + f.touch);
    }
    private static Flock three() {
        var f = new Flock(Vec.of(26, 150, 30), Vec.of(40, 146, 48), Vec.of(-20, 160, 60));
        f.wide = 17;
        f.middle = f.all.get(0);
        return f;
    }
    private static void inPlace(Flock f, String what) {
        f.told(what);
        for (Company c : f.all) {
            double x = c.sim.p[0] - f.at[0], y = c.sim.p[1] - f.at[1];
            if (c == f.middle) assertTrue(Math.abs(x) < 3 && y < -5 && y > -11, what + ": the middle one at " + x + ", " + y);
            else assertTrue(Math.abs(Math.abs(x) - 17) < 3 && Math.abs(y) < 4, what + ": one of the side at " + x + ", " + y);
        }
        var sides = f.all.stream().filter(c -> c != f.middle).toList();
        assertTrue(sides.get(0).escort.side() * sides.get(1).escort.side() < 0, what + ": both on one side");
    }
    /** With them on a wyvern: one to each side and level, the third under, the fourth over, and all others behind, in rows. */
    @Test void theirPlacesGoByHowManyTheyAre() {
        var ways = dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality.values();
        for (int many = 1; many <= 8; many++) for (double speed : new double[]{0, 16, 45}) {
            var random = new Random(many);
            var from = new double[many][];
            for (int i = 0; i < many; i++) from[i] = Vec.of((i % 2 == 0 ? 1 : -1) * (24 + 11 * i), 150 + 4 * (i % 3), 24 + 12 * i);
            var f = new Flock(from);
            f.wide = 17;
            for (Company c : f.all) {
                var post = WyvernPost.of(WyvernSpecies.values()[random.nextInt(4)], ways[random.nextInt(5)]);
                c.escort.post(post.out(), post.back());
                c.escort.mounted(true);
            }
            if (many > 2) f.middle = f.all.get(many - 1);
            if (many > 3) f.above = f.all.get(0);
            f.fly(34, 28, ahead(speed));
            String what = many + " at " + speed + " m/s";
            f.told(what);
            places(f, what);
            assertTrue(f.nearest > 9 && (many < 2 || f.touch > 12), what + ": " + f.nearest + " " + f.touch);
            if (many > 3 && speed > 0) { // the two of the middle trade places, and nobody goes through them
                Company was = f.above;
                f.above = f.middle;
                f.middle = was;
                for (Company c : f.all) c.sim.stamina = c.sim.capacity;
                f.fly(20, 0, ahead(speed));
                f.told(what + ", traded");
                places(f, what + ", traded");
                assertTrue(f.nearest > 5 && f.touch > 5, what + ", traded: " + f.nearest + " " + f.touch);
            }
            if (speed < 40) continue;
            f.fly(14, 0, t -> Vec.scale(Vec.heading(Math.min(.25 * t, Math.PI), 0), 45));
            f.told(what + ", turning");
            assertTrue(f.nearest > 5 && (many < 2 || f.touch > 5), what + ", turning: " + f.nearest + " " + f.touch);
        }
    }
    private static void places(Flock f, String what) {
        int right = 0, left = 0;
        for (Company c : f.all) {
            double x = c.sim.p[0] - f.at[0], y = c.sim.p[1] - f.at[1], behind = c.sim.p[2] - f.at[2];
            String where = what + ": " + x + ", " + y + ", " + behind;
            if (c == f.middle || c == f.above) {
                assertEquals(c == f.middle ? -13 : 13, y, 3, where);
                assertTrue(Math.abs(x) < 3, where);
            } else {
                assertEquals(1, y, 3, where); // nobody else is over or under
                if (behind > 18) assertTrue(Math.abs(x) < 14, where);
                else if (x > 9) right++;
                else if (x < -9) left++;
                else fail(where);
            }
        }
        assertEquals(1, right, what);
        assertEquals(f.all.size() > 1 ? 1 : 0, left, what);
    }
    /** One under them and one to each side, at any pace, and still so once another has become the one in the middle. */
    @Test void threeOfThemFlyWithOneInTheMiddle() {
        for (double speed : new double[]{0, 11, 34, 49}) {
            var f = three();
            f.fly(30, 22, ahead(speed));
            inPlace(f, "three, " + speed + " m/s");
            assertTrue(f.nearest > 5 && f.touch > 13, f.nearest + " " + f.touch);
            for (int next : new int[]{1, 2, 0}) {
                f.middle = f.all.get(next);
                for (Company c : f.all) c.sim.stamina = c.sim.capacity;
                f.fly(20, 0, ahead(speed));
                inPlace(f, "another in the middle, " + speed + " m/s");
                assertTrue(f.nearest > 5, "through them: " + f.nearest);
                assertTrue(f.touch > 7, "through each other: " + f.touch);
            }
        }
    }
    /** Beside one that is ridden, a quick one and a slow one: as far from it as each other, whatever it does that both can. */
    @Test void bothSidesKeepTheSameDistance() {
        for (var way : List.<DoubleFunction<double[]>>of(ahead(49), t -> Vec.of(0, 0, -45 - 10 * Math.sin(t * .5)), t -> Vec.scale(Vec.heading(.25 * t, 0), 45),
                t -> Vec.of(0, 12 * Math.sin(t * .6), -55))) {
            var f = new Flock();
            f.wide = 17;
            f.all.add(new Company(FlightSpecies.SOLSTICE, 26, 150, 30, 30));
            f.all.add(new Company(FlightSpecies.BOREAL, -40, 146, 60, 30));
            f.fly(25, 0, way);
            double most = 0, mean = 0;
            for (int i = 0; i < 400; i++) {
                double from = i * .05;
                f.fly(.05, 0, t -> way.apply(25 + from));
                double a = Vec.len(Vec.mad(f.all.get(0).sim.p, f.at, -1)), b = Vec.len(Vec.mad(f.all.get(1).sim.p, f.at, -1));
                most = Math.max(most, Math.abs(a - b));
                mean += (a + b) / 800;
            }
            System.out.printf(Locale.ROOT, "a side each: %.1f m away, never more than %.1f m apart in it%n", mean, most);
            assertTrue(most < 4, "" + most);
            assertTrue(mean > 14 && mean < 28, "" + mean);
        }
    }
    /** Each kind and personality in a place of its own, and yet all as far from the one they are with, and clear of one another. */
    @Test void eachKindHasAPlaceOfItsOwn() {
        var kinds = WyvernSpecies.values();
        var ways = dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality.values();
        for (double wide : new double[]{8, 17}) {
            double whole = Math.hypot(wide, FlightEscort.REAR);
            for (var kind : kinds) for (var way : ways) {
                WyvernPost post = WyvernPost.of(kind, way);
                assertEquals(1, Math.hypot(post.out(), post.back()), 1e-6);
                assertTrue(post.back() >= .25 - 1e-9 && post.out() > .4, kind + " " + way + " " + post);
                var f = new Flock(Vec.of(26, 150, 30), Vec.of(-30, 150, 34));
                f.wide = wide;
                var other = WyvernPost.of(kinds[(kind.ordinal() + 1) % 4], ways[(way.ordinal() + 2) % 5]);
                f.all.get(0).escort.post(post.out(), post.back());
                f.all.get(1).escort.post(other.out(), other.back());
                f.fly(22, 0, ahead(45));
                double nearest = 1e9; // as they see it
                for (int i = 0; i < 120; i++) {
                    f.fly(.05, 0, ahead(45));
                    for (Company c : f.all) nearest = Math.min(nearest, Vec.len(Vec.mad(Vec.mad(c.sim.p, f.at, -1), Vec.of(0, 0, -45), -LATE - .05)));
                }
                double[] off = Vec.mad(Vec.mad(f.all.get(0).sim.p, f.at, -1), Vec.of(0, 0, -45), -LATE - .05), its = Vec.mad(Vec.mad(f.all.get(1).sim.p, f.at, -1), Vec.of(0, 0, -45), -LATE - .05);
                if (wide == 8 || way.ordinal() == 1) System.out.printf(Locale.ROOT, "%s %s, %.0f m: %.1f m to the side, %.1f m behind, %+.1f m up; %.1f m away, the other %.1f m; never nearer than %.1f m%n",
                        kind, way, wide, Math.abs(off[0]), off[2], off[1], Vec.len(off), Vec.len(its), nearest);
                assertEquals(whole, Vec.len(off), 2.5, kind + " " + way);
                assertEquals(Vec.len(off), Vec.len(its), 3, kind + " " + way);
                // however high each likes it, the line through the two does not lean
                assertEquals(0, off[1] - 1, 2, kind + " " + way);
                assertEquals(off[1], its[1], 2.5, kind + " " + way);
                assertTrue(nearest > whole * .75 && f.touch > whole, nearest + " " + f.touch);
            }
        }
    }
    /** Four in two rows, in any order of coming, never foul one another, in a turn neither. */
    @Test void rowsOfAllKindsKeepClear() {
        var ways = dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality.values();
        double worst = 1e9;
        for (int seed = 0; seed < 12; seed++) {
            var random = new Random(seed);
            var f = new Flock(Vec.of(26, 150, 30), Vec.of(44, 146, 54), Vec.of(-22, 160, 60), Vec.of(-44, 150, 80));
            f.wide = 17;
            for (Company c : f.all) {
                var post = WyvernPost.of(WyvernSpecies.values()[random.nextInt(4)], ways[random.nextInt(5)]);
                c.escort.post(post.out(), post.back());
            }
            f.fly(34, 28, ahead(45));
            assertTrue(f.touch > 11 && f.nearest > 12, "seed " + seed + ": " + f.touch + " " + f.nearest);
            f.fly(14, 0, t -> Vec.scale(Vec.heading(Math.min(.25 * t, Math.PI), 0), 45));
            worst = Math.min(worst, f.touch);
            assertTrue(f.touch > 6 && f.nearest > 5, "turning, seed " + seed + ": " + f.touch + " " + f.nearest);
        }
        System.out.printf(Locale.ROOT, "rows of all kinds: %.1f m apart at the least, in a turn%n", worst);
    }
    /** What likes it below them does not go into the land for that. */
    @Test void aLowOneKeepsOffTheGround() {
        var f = new Flock(Vec.of(26, 150, 30));
        f.wide = 17;
        var post = WyvernPost.of(WyvernSpecies.BOREAL, dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality.CALM);
        Company c = f.all.get(0);
        c.escort.post(post.out(), post.back());
        c.escort.mounted(true);
        f.middle = c;
        c.ground = (x, z) -> z < -1200 ? 144 : 60;
        f.fly(18, 14, ahead(45));
        assertTrue(c.sim.p[1] < f.at[1] - 9);
        f.fly(16, 4, ahead(45));
        System.out.printf(Locale.ROOT, "over low ground: %.1f m over it, %.1f m from them%n", c.sim.p[1] - 144, f.nearest);
        assertTrue(c.sim.p[1] > 146.5 && f.nearest > 8, c.sim.p[1] + " " + f.nearest);
    }
    @Test void threeOfThemKeepTheirPlacesThroughATurn() {
        var f = three();
        f.fly(25, 20, ahead(45));
        f.fly(20, 0, t -> Vec.scale(Vec.heading(Math.min(.3 * t, Math.PI), 0), 45));
        f.told("three through a turn");
        assertTrue(f.nearest > 4 && f.touch > 8, f.nearest + " " + f.touch);
    }
    /** With the ground close under them there is no room there: it flies behind them, and not into them. */
    @Test void theMiddleOneFallsBackOverLowGround() {
        var f = three();
        for (Company c : f.all) c.ground = (x, z) -> z < -1400 ? 144 : 60;
        f.fly(24, 18, ahead(45));
        inPlace(f, "high over the ground");
        f.fly(20, 0, ahead(45));
        double back = f.middle.sim.p[2] - f.at[2] + 45 * (LATE + .05);
        f.told("low over the ground");
        System.out.printf(Locale.ROOT, "the middle one %.1f m behind them%n", back);
        assertTrue(back > 8 && back < 22, "" + back);
        assertTrue(f.nearest > 4, "into them: " + f.nearest);
    }
    /** Down to two of them, they are to the sides again. */
    @Test void theMiddleOneTakesASideWhenOneLeaves() {
        var f = three();
        f.fly(25, 20, ahead(45));
        f.all.remove(2).escort.end();
        f.middle = null;
        f.wide = WIDE;
        f.fly(20, 0, ahead(45));
        f.told("one of three left");
        assertTrue(f.nearest > 4, "" + f.nearest);
        assertEquals(WIDE, Math.abs(f.right(0)), 3);
        assertEquals(WIDE, Math.abs(f.right(1)), 3);
        assertTrue(f.right(0) * f.right(1) < 0);
    }
    private static DoubleFunction<double[]> ahead(double speed) { return t -> Vec.of(0, 0, -speed); }

    @Test void itFliesAtTheirSide() {
        new Company(30, 130, 40, 25).fly(30, 15, ahead(49)).beside("Seraph, gliding 49 m/s", 2);
        new Company(-30, 130, 40, 25).fly(30, 15, ahead(34)).beside("Tattered, gliding 34 m/s", 2);
        new Company(30, 130, 40, 25).fly(30, 15, ahead(20)).beside("20 m/s", 2);
        new Company(30, 130, 40, 25).fly(30, 15, ahead(11)).beside("halo, 11 m/s", 2);
        new Company(30, 130, 40, 25).fly(30, 15, ahead(0)).beside("hanging still", 2);
        new Company(30, 130, 40, 25).fly(60, 45, ahead(71)).beside("Seraph, boosting 71 m/s", 4);
    }
    /** Up and away from the ground with them, and after them for as long as it takes. */
    @Test void itComesUpFromTheGround() {
        for (double speed : new double[]{34, 49, 71}) {
            var c = new Company(8, 2, 10, 4);
            c.at = Vec.of(0, 12, 0);
            double t = 0;
            for (; t < 90; t += .5) {
                c.fly(.5, 0, s -> Vec.of(0, c.at[1] < 90 ? 8 : 0, -speed));
                if (c.furthest < WIDE + 5) break;
            }
            System.out.printf(Locale.ROOT, "from the ground after %.0f m/s: beside them in %.1f s, thrown %d%n", speed, t, c.thrown);
            assertTrue(t < (speed > 60 ? 45 : 20), speed + ": " + t);
        }
    }
    @Test void itThrowsItselfAfterThem() {
        var c = new Company(20, 150, 170, 50);
        double t = 0;
        for (; t < 60; t += .5) if (c.fly(.5, 0, ahead(60)).furthest < WIDE + 5) break;
        System.out.printf(Locale.ROOT, "170 m behind 60 m/s: beside them in %.1f s, thrown %d%n", t, c.thrown);
        assertTrue(c.thrown > 0 && t < 20, t + " s, thrown " + c.thrown);
        double past = 0;
        for (int i = 0; i < 200; i++) past = Math.max(past, -(c.fly(.05, 0, ahead(60)).sim.p[2] - c.at[2]));
        assertTrue(past < 25, "it shoots past them by " + past);
    }
    /** Cruising they are together, at what the slower of them can. Driven on each goes as fast as its own kind and no faster: the slow one is left behind, and is there again once they cruise. */
    @Test void itGoesAsTheyGo() {
        FlightSpecies[] kinds = {FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT};
        for (FlightSpecies ridden : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT, null}) for (FlightSpecies kind : kinds) {
            FlightSim theirs = ridden == null ? null : new Company(ridden, 0, 300, 0, 30).sim;
            var c = new Company(kind, 20, 300, 0, 30);
            double[] at = {0, 300, 0}, v = {0, 0, -28};
            double least = 1e9, most = 0, top = 0, thrown = -1, fastest = 0, calm = 0, lost = 0;
            boolean slower = theirs != null && kind.sprint() < ridden.sprint();
            for (int tick = 0; tick < 2000; tick++) {
                double t = tick * .05;
                boolean spur;
                if (theirs != null) {
                    theirs.stamina = theirs.capacity;
                    theirs.most = t > 12 && t < 32 ? Double.MAX_VALUE : kind.cruise();
                    if (tick == 400) theirs.bolt();
                    for (int i = 0; i < 3; i++) theirs.step(new FlightInput(0, 0, true, false, t > 12 && t < 32, false, 0, 0), .05 / 3);
                    at = theirs.p;
                    v = theirs.v;
                    spur = theirs.bolting();
                } else { // on wings of their own, which throw them on for a second and a half
                    spur = tick >= 400 && tick < 430;
                    v = Vec.of(0, 0, v[2] + (spur ? .5 * (-38 - v[2]) : .04 * (-28 - v[2])));
                    at = Vec.mad(at, v, .05);
                }
                top = Math.max(top, Vec.len(v));
                c.escort.spur(spur);
                var in = c.escort.steer(c.sim, at, v, 0, List.of(), 0, 17, LATE, (x, z) -> 0, false, .05);
                if (c.escort.throwsItself() && c.sim.bolt(c.escort.spurred())) {
                    c.escort.thrown();
                    thrown = t;
                }
                for (int i = 0; i < 3; i++) {
                    double before = c.sim.stamina;
                    c.sim.step(in, .05 / 3);
                    c.escort.hold(c.sim, before, .05 / 3);
                }
                fastest = Math.max(fastest, c.sim.speed);
                if (t < 10) continue;
                double away = Vec.len(Vec.mad(c.sim.p, at, -1));
                least = Math.min(least, away);
                most = Math.max(most, away);
                if (t < 12) calm = Math.max(calm, away);
                if (t > 80) lost = Math.max(lost, away);
            }
            String told = String.format(Locale.ROOT, "%s and one of %.0f m/s, up to %.0f m/s: %.1f to %.1f m away, %.1f before and %.1f after, itself up to %.0f m/s, thrown at %.2f s, breath %.2f", ridden == null ? "wings" : "one of " + ridden.sprint() + " m/s", kind.sprint(), top, least, most, calm, lost, fastest, thrown, c.sim.stamina / c.sim.capacity);
            System.out.println(told);
            assertTrue(least > 10 && calm < 26 && lost < 26 && c.sim.stamina > .15 * c.sim.capacity, told);
            assertTrue(fastest < (kind.bolts() ? kind.bolt() : kind.driven(1)) + 1, told);
            if (slower) assertTrue(most > 60, told); else assertTrue(most < 36, told);
            boolean both = kind.bolts() && (ridden == null || ridden.bolts());
            if (both) assertTrue(thrown >= 20, told); else if (!kind.bolts()) assertEquals(-1, thrown, told);
        }
    }
    @Test void itKeepsToThemThroughTheirTurnsAndDives() {
        for (double rate : new double[]{.25, -.5}) {
            var c = new Company(30, 140, 20, 30).fly(15, 5, ahead(45));
            c.fly(20, 6, t -> Vec.scale(Vec.heading(rate * t, 0), 45));
            System.out.printf(Locale.ROOT, "turning %.2f a second: %.1f to %.1f m away%n", rate, c.nearest, c.furthest);
            assertTrue(c.nearest > 4 && c.furthest < 24, rate + ": " + c.nearest + " " + c.furthest);
        }
        var c = new Company(30, 500, 20, 40);
        c.at = Vec.of(0, 500, 0);
        c.fly(12, 5, ahead(49));
        c.gradual = true; // as wings gather way
        c.fly(16, 0, t -> t < 5 ? Vec.of(0, -45, -55) : t < 8 ? Vec.of(0, 20, -60) : Vec.of(0, 0, -50));
        System.out.printf(Locale.ROOT, "down and up again: %.1f to %.1f m away%n", c.nearest, c.furthest);
        assertTrue(c.nearest > 3 && c.furthest < 40, c.nearest + " " + c.furthest);
        c.fly(10, 4, ahead(49)).beside("after the dive", 3);
    }
    /** Halo: a moment still, a moment off. */
    @Test void itStopsAndGoesWithThem() {
        var c = new Company(20, 140, 20, 20);
        c.fly(60, 8, t -> Vec.of(0, 0, -11 * Math.round(.5 + .5 * Math.sin(t * .8))));
        System.out.printf(Locale.ROOT, "stop and go: %.1f to %.1f m away%n", c.nearest, c.furthest);
        assertTrue(c.nearest > 4 && c.furthest < 20, c.nearest + " " + c.furthest);
    }
    /** What a server hears of a player comes unevenly; the wyvern must not show it. */
    @Test void theirWordComesByFitsAndStarts() {
        var c = new Company(30, 140, 20, 30);
        c.jitters = true;
        c.fly(30, 12, ahead(49));
        System.out.printf(Locale.ROOT, "uneven word of them: pushed about by %.1f m/s²%n", c.jerk);
        assertTrue(c.jerk < 16, "" + c.jerk);
        c.beside("uneven word of them", 4);
    }
    /** It does not give out at their side, however far they go. */
    @Test void itLastsAsLongAsTheyDo() {
        var c = new Company(20, 140, 20, 30).fly(1800, 20, ahead(49));
        c.beside("half an hour at 49 m/s", 3);
        assertTrue(c.sim.stamina > 0);
    }
    /** They skim the ground; it goes over what stands on its own side. */
    @Test void itGoesOverTheLand() {
        var c = new Company(20, 60, 20, 30);
        c.ground = (x, z) -> x > 3 ? 30 + 24 * Math.max(0, Math.sin(z * .02)) : 10;
        c.at = Vec.of(0, 34, 0);
        c.fly(60, 5, ahead(45));
        System.out.printf(Locale.ROOT, "over hills: never nearer than %.1f m to them%n", c.low);
        assertTrue(c.low > 2, "" + c.low);
    }

    /** A roll for the joy of it takes nobody out of their place, nor near anybody. */
    @Test void itRollsWithoutLeavingItsPlace() {
        Flock f = new Flock(Vec.of(9, 150, 12), Vec.of(-9, 150, 12));
        f.fly(22, 14, ahead(32));
        double apart = f.touch, away = f.nearest;
        for (Company c : f.all) assertTrue(c.sim.perform(dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure.ROLL_SNAP, 1));
        f.fly(6, 0, ahead(32));
        System.out.printf(Locale.ROOT, "rolling in their places: %.1f m from their owner at the least (%.1f before), %.1f m from each other (%.1f before)%n", f.nearest, away, f.touch, apart);
        for (Company c : f.all) {
            assertNull(c.sim.figure());
            assertTrue(c.sim.axes()[1][1] > .8, "it ends upright");
        }
        assertTrue(f.nearest > away - 2.5 && f.touch > apart - 4);
    }
}
