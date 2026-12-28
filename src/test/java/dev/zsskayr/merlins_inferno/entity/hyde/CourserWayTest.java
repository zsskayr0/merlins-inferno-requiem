package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion;
import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Drive;
import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Gait;
import dev.zsskayr.merlins_inferno.entity.courser.CourserTuning;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import java.util.ArrayDeque;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;

/** Coursers that find their way over made-up land, on the legs they have in the game: they bound over a ditch, go round what is wider, and never fall. */
class CourserWayTest {
    private static final boolean TRACE = Boolean.getBoolean("trace");
    private static final double HALF = CourserTuning.WIDTH / 2, TALL = CourserTuning.HEIGHT;
    static final CourserTuning HIM = CourserTuning.BASE, HER = new CourserTuning(StatSheet.NONE, 1, true, 1, 0);

    /** As {@link HydeGround} reads it for one that a fall can hurt. */
    record Ground(HydeWayTest.Blocks blocks, HydeLegs legs) implements HydeRoute.Land {
        @Override public double stand(int x, int z, double from) {
            double y = HydeWayTest.under(blocks, x, z, Math.floor(from + 1.05), HALF - .02);
            return Double.isNaN(y) || y > from + 1.05 || y < from - legs.drop() || !HydeWayTest.fits(blocks, x, y, z, HALF - .02, TALL) ? Double.NaN : y;
        }
        @Override public double ledge(int x, int z, int dx, int dz, double from) { return Double.NaN; }
        @Override public boolean hole(int x, int z, double y) { return Double.isNaN(stand(x, z, y)) && HydeWayTest.fits(blocks, x, y, z, HALF - .02, TALL); }
        @Override public boolean clears(int x, int z, double y) { return HydeWayTest.fits(blocks, x, y, z, HALF - .02, TALL + 1.3); }
        @Override public double toll(int x, int z, double y) {
            double cost = 1;
            if (!HydeWayTest.fits(blocks, x, y + 1.1, z, 1.15, .4)) cost += 1.2;
            else if (!HydeWayTest.fits(blocks, x, y + 1.1, z, 2.15, .4)) cost += .6;
            return hole(x + 2, z, y) || hole(x - 2, z, y) || hole(x, z + 2, y) || hole(x, z - 2, y) ? cost + 1.2 : cost;
        }
        @Override public boolean known(int x, int z) { return true; }
        @Override public double fall(double drop) { return Math.clamp(drop - 1, 0, 8); }
        @Override public int leaps() { return legs.leaps(); }
    }
    static final class Runner extends HydeWayTest.Body {
        final CourserTuning own;
        final CourserLocomotion legs = new CourserLocomotion();
        final ArrayDeque<Object[]> asked = new ArrayDeque<>();
        final int late;
        int bounds, rest;
        double deepest, top;
        Runner(HydeWayTest.Blocks blocks, CourserTuning own, int late) {
            super(blocks);
            this.own = own;
            this.late = late;
            legs.reset(-90);
        }
        /** As CourserEntity goes about it, so many ticks after it was asked for. */
        void step(float heading, double most, boolean leaps) {
            if (rest > 0) rest--;
            boolean over = leaps && grounded && rest == 0;
            if (over) rest = late > 0 ? 15 : 0;
            asked.add(new Object[]{heading, most, over});
            if (asked.size() <= late) return;
            var now = asked.poll();
            heading = (float) now[0];
            most = (double) now[1];
            boolean stands = most < .02 || legs.pace() > most + .1, up = (boolean) now[2] && grounded;
            if (up) {
                legs.leaps(HydeLocomotion.Jump.of(CourserTuning.BOUND, own.leap()));
                legs.push(Math.max(legs.pace(), own.run()));
                bounds++;
            }
            boolean was = grounded;
            legs.step(stands && !up ? new Drive(Gait.STAND, false, heading, true, 0) : new Drive(Gait.SPRINT, false, heading, false, most), own, grounded, false, 1, false);
            if (grounded && !legs.leaping()) {
                vy = -.08;
                legs.rise(0);
            } else {
                if (!grounded || legs.rise() < 0) legs.falls();
                vy = legs.rise();
            }
            yaw = legs.yaw();
            double ax = -Math.sin(Math.toRadians(yaw)), az = Math.cos(Math.toRadians(yaw)), bx = x, bz = z;
            vx = ax * legs.pace();
            vz = az * legs.pace();
            double rises = vy;
            moves();
            legs.moved((x - bx) * ax + (z - bz) * az);
            if (grounded) {
                if (!was) deepest = Math.max(deepest, top - y);
                top = y;
            } else top = Math.max(top, y);
            if (grounded && rises <= 0) legs.landed();
        }
        @Override public String toString() { return super.toString() + ", " + bounds + " bounds, fell %.1f m".formatted(deepest); }
    }
    /** On its own legs. */
    static Runner follows(HydeWayTest.Blocks blocks, CourserTuning own, double toX, double toZ, double pace, int most) {
        var m = new Runner(blocks, own, 0);
        var land = new Ground(blocks, own.legs(.8, false));
        var way = new HydeWay(land, true);
        while (m.ticks < most && m.asked.size() < 99 && Math.hypot(toX - m.x, toZ - m.z) > 4) {
            var aim = way.to(m.x, m.y, m.z, m.yaw, m.speed(), toX, toZ, 2, m.grounded, m.ticks);
            m.step(aim.yaw(), Math.min(pace, aim.most()), aim.leaps());
            if (m.y < -90) break;
        }
        return m;
    }
    /** Under a rider, on its way by itself: what is asked comes two ticks late. */
    static Runner travels(HydeWayTest.Blocks blocks, CourserTuning own, double toX, double toZ, int most) {
        var m = new Runner(blocks, own, 2);
        var trip = new HydeJourney(new Ground(blocks, own.legs(2.2, false)), toX, toZ);
        for (int i = 0; i < most && trip.stage() != HydeJourney.Stage.THERE && trip.stage() != HydeJourney.Stage.LOST && m.y > -90; i++) {
            double over = m.grounded ? 0 : Math.max(0, m.y - HydeWayTest.under(blocks, m.x, m.z, m.y, HALF));
            var v = trip.steer(new HydeJourney.Body(m.x, m.y, m.z, m.yaw, m.speed(), m.grounded, false, false, over, 1, false, own.sprint()), false);
            if (TRACE) System.out.printf("T %d x%.1f y%.1f z%.1f yaw%.0f v%.2f to%.0f pace%.2f %s%n", i, m.x, m.y, m.z, m.yaw, m.speed(), v.yaw(), v.pace(), trip.way().stream().limit(3).toList());
            m.step(v.yaw(), v.leap() ? own.run() : v.pace(), v.leap());
        }
        return m;
    }
    /** The cruise: it holds its rider's course. */
    static Runner cruises(HydeWayTest.Blocks blocks, CourserTuning own, double pace, double far, int most) {
        var m = new Runner(blocks, own, 2);
        var land = new Ground(blocks, own.legs(2.2, false));
        var way = new HydeWay(land, true);
        for (int i = 0; i < most && m.x < far && m.y > -90; i++) {
            var aim = way.holds(m.x, m.y, m.z, m.yaw, m.speed(), -90, m.grounded, i);
            double may = aim != null ? aim.most() : m.grounded ? HydeJourney.minds(land, m.x, m.y, m.z, m.yaw, m.speed()) : pace;
            if (TRACE) System.out.printf("T %d x%.1f y%.1f z%.1f yaw%.0f v%.2f %s to%.0f may%.2f %s %s%n", i, m.x, m.y, m.z, m.yaw, m.speed(), m.grounded ? "" : "AIR", aim == null ? -90 : aim.yaw(), Math.min(9, may), aim == null ? "-" : aim.leaps() ? "LEAP" : "R", way.next());
            m.step(aim == null ? -90 : aim.yaw(), Math.min(pace, may), aim != null && aim.leaps());
        }
        return m;
    }
    private static HydeWayTest.Blocks land(BiPredicate<Integer, Integer> wall, BiPredicate<Integer, Integer> hole, int deep) { return (x, y, z) -> y < 0 ? y < -deep || !hole.test(x, z) : y < 7 && wall.test(x, z); }
    private static final BiPredicate<Integer, Integer> NONE = (x, z) -> false, WOOD = (x, z) -> x > 6 && x < 150 && Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 29) == 0;

    @Test void itsBoundIsAsWideAsItsRunMakesIt() {
        assertEquals(4, HIM.legs(1, false).leaps());
        assertEquals(4, HER.legs(1, false).leaps());
        assertEquals(0, HIM.legs(1, true).leaps(), "out of breath it bounds over nothing");
        assertTrue(new CourserTuning(StatSheet.NONE, .5, false, 1, 0).legs(1, false).leaps() < 4);
    }
    @Test void deepDitchesAreBoundedOver() {
        for (var own : new CourserTuning[]{HIM, HER}) for (int wide = 2; wide <= own.legs(1, false).leaps(); wide++) for (int deep : new int[]{2, 5, 12, 60}) {
            int w = wide;
            var ditch = land(NONE, (x, z) -> x >= 30 && x < 30 + w, deep);
            String as = (own == HIM ? "him " : "her ") + wide + " wide " + deep + " deep: ";
            for (double pace : new double[]{own.trot(), own.run(), own.sprint()}) {
                var f = follows(ditch, own, 70, .5, pace, 900);
                assertTrue(f.x > 60 && f.fell == 0, as + pace + ": " + f);
                var c = cruises(ditch, own, pace, 70, 900);
                assertTrue(c.x > 60 && c.fell == 0, "cruise " + as + pace + ": " + c);
            }
            var t = travels(ditch, own, 90, .5, 900);
            assertTrue(t.x > 80 && t.fell == 0, "trip " + as + t);
        }
    }
    @Test void widerOnesAreGoneRound() {
        for (var own : new CourserTuning[]{HIM, HER}) for (int wide : new int[]{5, 8}) for (int deep : new int[]{8, 60}) {
            var pit = land(NONE, (x, z) -> x >= 30 && x < 30 + wide && z > -14 && z < 30, deep);
            var f = follows(pit, own, 70, .5, own.sprint(), 1200);
            assertTrue(f.x > 60 && f.fell == 0, "alone: " + f);
            var t = travels(pit, own, 90, .5, 1200);
            assertTrue(t.x > 80 && t.fell == 0, "trip: " + t);
            var c = cruises(pit, own, own.sprint(), 70, 1200);
            assertTrue(c.x > 60 && c.fell == 0, "cruise: " + c);
        }
    }
    @Test void beforeAnAbyssWithNoWayRoundItStands() {
        for (var own : new CourserTuning[]{HIM, HER}) for (double pace : new double[]{own.trot(), own.run(), own.sprint()}) {
            var abyss = land(NONE, (x, z) -> x >= 60, 60);
            for (var m : new Runner[]{follows(abyss, own, 120, .5, pace, 600), travels(abyss, own, 200, .5, 600), cruises(abyss, own, pace, 120, 600)}) assertTrue(m.y > -.5 && m.x > 40, pace + ": " + m);
        }
    }
    @Test void downAMountainItOnlyTakesWhatDoesNotHurt() {
        // steps of three all along, and one cliff of twelve with a way down beside it
        HydeWayTest.Blocks steps = (x, y, z) -> y < -3 * Math.clamp(Math.floorDiv(x - 10, 14), 0, 6);
        HydeWayTest.Blocks cliff = (x, y, z) -> y < (z > 16 ? -Math.clamp((x - 30) / 2, 0, 12) : x < 40 ? 0 : -12);
        for (var blocks : new HydeWayTest.Blocks[]{steps, cliff}) for (var m : new Runner[]{follows(blocks, HIM, 110, .5, HIM.sprint(), 1500), travels(blocks, HIM, 110, .5, 1500)}) {
            assertTrue(m.x > 100, m.toString());
            assertTrue(m.deepest <= CourserTuning.SAFE_FALL, m.toString());
        }
    }
    /** Many woods, for one alone misleads: a trunk in so many blocks, scattered by chance. */
    @Test void windsThroughWoods() {
        for (int each : new int[]{29, 60}) for (int how = 0; how < 5; how++) {
            double hits = 0, walked = 0, ticks = 0;
            int lost = 0;
            var own = how == 4 ? HER : HIM;
            for (int seed = 0; seed < 24; seed++) {
                int s = seed;
                BiPredicate<Integer, Integer> wood = (x, z) -> Math.hypot(x, z) > 5 && Math.floorMod(hash(x, z, s), each) == 0;
                var trunks = land(wood, NONE, 0);
                var m = how == 0 ? follows(trunks, own, 240, 30, own.run(), 3000) : how == 1 ? follows(trunks, own, 240, 30, own.sprint(), 3000)
                        : how == 2 ? cruises(trunks, own, own.run(), 240, 3000) : how == 3 ? cruises(trunks, own, own.sprint(), 240, 3000) : travels(trunks, own, 240, 30, 3000);
                if (m.x < 225) lost++;
                hits += m.hits;
                walked += m.walked;
                ticks += m.ticks;
            }
            String as = "Courser, a trunk in %d, %s: %.1f hits a km, %.1f m/s, %d lost".formatted(each, new String[]{"alone at a run", "alone at a sprint", "cruise at a run", "cruise at a sprint", "trip"}[how], hits / walked * 1000, walked / ticks * 20, lost);
            System.out.println(as);
            assertTrue(lost == 0, as);
        }
    }
    private static int hash(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }
}
