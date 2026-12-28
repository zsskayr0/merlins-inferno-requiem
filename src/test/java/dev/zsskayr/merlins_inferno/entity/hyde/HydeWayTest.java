package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import org.junit.jupiter.api.Test;

/** Hydes that follow, travel and cruise over made-up land, with a body that walls stop and holes swallow. */
class HydeWayTest {
    private static final double HALF = 1.35 / 2, TALL = 1.55;
    /** Whether a block is firm. */
    interface Blocks { boolean at(int x, int y, int z); }
    private static int floor(double v) { return (int) Math.floor(v); }
    static boolean fits(Blocks b, double x, double y, double z, double half, double tall) {
        for (int bx = floor(x - half); bx <= floor(x + half); bx++) for (int bz = floor(z - half); bz <= floor(z + half); bz++)
            for (int by = floor(y + .001); by <= floor(y + tall); by++) if (b.at(bx, by, bz)) return false;
        return true;
    }
    static double under(Blocks b, double x, double z, double from, double half) {
        for (int y = floor(from + .001) - 1; y > from - 60; y--)
            for (int bx = floor(x - half); bx <= floor(x + half); bx++) for (int bz = floor(z - half); bz <= floor(z + half); bz++)
                if (b.at(bx, y, bz)) return y + 1;
        return Double.NaN;
    }
    /** As {@link HydeGround} reads it. */
    record Ground(Blocks blocks) implements HydeRoute.Land {
        @Override public double stand(int x, int z, double from) {
            for (double up = Math.floor(from + 1.05); ; up--) {
                double y = under(blocks, x, z, up, HALF - .02);
                return Double.isNaN(y) || y > from + 1.05 || !fits(blocks, x, y, z, HALF - .02, TALL) ? Double.NaN : y;
            }
        }
        @Override public double ledge(int x, int z, int dx, int dz, double from) {
            for (int up = 1; up <= 24; up++) {
                if (!fits(blocks, x - dx, from + up - 1, z - dz, HALF - .02, TALL + 1)) return Double.NaN;
                if (fits(blocks, x, from + up, z, HALF - .02, TALL) && under(blocks, x, z, from + up, HALF - .02) == from + up && up > 1) return from + up;
                if (fits(blocks, x, from + up - .1, z, HALF - .02, .3)) return Double.NaN;
            }
            return Double.NaN;
        }
        @Override public double toll(int x, int z, double y) { return fits(blocks, x, y + 1.1, z, 1.15, .4) ? 1 : 1.5; }
        @Override public boolean known(int x, int z) { return true; }
        @Override public double fall(double drop) { return Math.clamp(drop - 1, 0, 8); }
        @Override public int leaps() { return 4; }
    }
    /** What both kinds of legs have in common: a body among blocks. */
    static class Body {
        final Blocks blocks;
        double x = .5, y, z = .5, vx, vy, vz, walked;
        float yaw = -90;
        int ticks, hits, fell, climbed;
        double turned;
        private float faced = -90;
        boolean grounded = true;
        Body(Blocks blocks) { this.blocks = blocks; }
        void moves() {
            double bx = x, bz = z, by = y;
            boolean hit = false;
            if (vy > 0) { if (fits(blocks, x, y + vy, z, HALF, TALL)) y += vy; else vy = 0; }
            int parts = Math.max(1, (int) Math.ceil(Math.hypot(vx, vz) / .4));
            double dx = vx / parts, dz = vz / parts;
            for (int i = 0; i < parts; i++) {
                if (!shifts(dx, 0)) { hit |= dx != 0; vx = dx = 0; }
                if (!shifts(0, dz)) { hit |= dz != 0; vz = dz = 0; }
            }
            if (vy <= 0) {
                double low = under(blocks, x, z, y, HALF);
                grounded = !Double.isNaN(low) && low >= y + vy - .001;
                y = grounded ? low : y + vy;
                if (grounded) vy = 0;
            } else grounded = false;
            if (hit) hits++;
            if (by >= 0 && y < -.9) fell++;
            walked += Math.hypot(x - bx, z - bz);
            turned += Math.abs(HydeLocomotion.wrap(yaw - faced));
            faced = yaw;
            ticks++;
        }
        private boolean shifts(double dx, double dz) {
            if (fits(blocks, x + dx, y, z + dz, HALF, TALL)) { x += dx; z += dz; return true; }
            double up = floor(y + 1.001);
            if (vy <= 0 && fits(blocks, x + dx, up, z + dz, HALF, TALL)) { x += dx; z += dz; y = up; return true; }
            return false;
        }
        double speed() { return Math.hypot(vx, vz); }
        @Override public String toString() { return "at %.1f, %.1f, %.1f after %d ticks, %.0f m, %d hits, fell in %d times, climbed %d, turned %.0f degrees".formatted(x, y, z, ticks, walked, hits, fell, climbed, turned); }
    }
    /** On its own legs, as {@code HydeBehaviour#goes} has it go. */
    static final class Follower extends Body {
        final HydeWay way;
        Follower(Blocks blocks) {
            super(blocks);
            way = new HydeWay(new Ground(blocks), false);
        }
        void step(double toX, double toZ, double pace) {
            var aim = way.to(x, y, z, yaw, speed(), toX, toZ, 2, grounded, ticks);
            go(aim.x(), aim.z(), Math.min(pace, aim.most()), aim.climbs() ? way.next().y() : Double.NaN, aim.leaps());
        }
        void go(double toX, double toZ, double pace, double top, boolean leaps) {
            double dx = toX - x, dz = toZ - z, far = Math.hypot(dx, dz);
            // up a wall that it touches
            if (!Double.isNaN(top) && far > .01 && y < top && !fits(blocks, x + dx / far * .3, y + .05, z + dz / far * .3, HALF, TALL)) {
                y = Math.min(top, y + .75);
                vx = dx / far * .25;
                vz = dz / far * .25;
                climbed++;
                ticks++;
                return;
            }
            double push = grounded ? pace * .454 / .546 : .02;
            vx = far < .01 ? vx : vx + dx / far * push;
            vz = far < .01 ? vz : vz + dz / far * push;
            if (leaps && grounded) vy = .42;
            else if (grounded) vy = -.08;
            boolean was = grounded;
            double kx = vx, kz = vz;
            moves();
            vx = (vx == 0 && kx != 0 ? 0 : vx) * (was ? .546 : .91);
            vz = (vz == 0 && kz != 0 ? 0 : vz) * (was ? .546 : .91);
            vy = (vy - .08) * .98;
            yaw = HydeJourney.yaw(dx, dz);
        }
        boolean goes(double toX, double toZ, double pace, int most) {
            while (ticks < most) {
                if (Math.hypot(toX - x, toZ - z) < 3 && y > -.5) return true;
                step(toX, toZ, pace);
            }
            return false;
        }
        /** As it was: straight at them for as long as its eyes see them. */
        boolean ran(double toX, double toZ, double pace, int most) {
            while (ticks < most) {
                if (Math.hypot(toX - x, toZ - z) < 3 && y > -.5) return true;
                go(toX, toZ, pace, Double.NaN, false);
            }
            return false;
        }
    }
    private static Blocks land(java.util.function.BiPredicate<Integer, Integer> wall, java.util.function.BiPredicate<Integer, Integer> hole, int high, int deep) {
        return (x, y, z) -> y < 0 ? y < -deep || !hole.test(x, z) : y < high && wall.test(x, z);
    }
    private static final java.util.function.BiPredicate<Integer, Integer> NONE = (x, z) -> false,
            WOOD = (x, z) -> x > 6 && x < 150 && Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 29) == 0;
    private static final double[] PACES = {HydeLocomotion.RUN_SPEED, HydeLocomotion.SPRINT_SPEED, HydeLocomotion.LOW_SPEED};

    private static Follower sent(Blocks blocks, double toX, double toZ, double pace, int most) {
        var f = new Follower(blocks);
        assertTrue(f.goes(toX, toZ, pace, most), "at a pace of " + pace + ": " + f);
        return f;
    }

    @Test void runsStraightOverOpenLand() {
        for (double pace : PACES) {
            var f = sent(land(NONE, NONE, 0, 0), 80, 20, pace, 200);
            assertTrue(f.walked < 85 && !f.way.round(), f.toString());
        }
    }
    @Test void aTrunkItsEyesSeePastIsGoneRound() {
        Blocks trunk = land((x, z) -> x == 20 && z == 1, NONE, 6, 0);
        for (double pace : PACES) {
            assertFalse(new Follower(trunk).ran(40, .5, pace, 200), "it is not in the way");
            var f = sent(trunk, 40, .5, pace, 200);
            assertTrue(f.hits == 0, f.toString());
        }
    }
    @Test void aHoleIsGoneRound() {
        Blocks hole = land(NONE, (x, z) -> x >= 20 && x < 28 && Math.abs(z) < 5, 0, 3);
        for (double pace : PACES) {
            var f = sent(hole, 50, .5, pace, 400);
            assertEquals(0, f.fell, pace + ": " + f);
        }
    }
    @Test void aLongDitchIsBoundedOver() {
        for (int wide = 2; wide <= 4; wide++) for (double pace : PACES) {
            int w = wide;
            var f = sent(land(NONE, (x, z) -> x >= 20 && x < 20 + w, 0, 3), 50, .5, pace, 400);
            assertEquals(0, f.fell, wide + " wide at " + pace + ": " + f);
        }
    }
    @Test void outOfADitchTooWideItClimbs() {
        for (double pace : PACES) assertTrue(sent(land(NONE, (x, z) -> x >= 20 && x < 60, 0, 4), 90, .5, pace, 600).climbed > 0);
    }
    @Test void windsThroughAWood() {
        for (double pace : PACES) {
            var f = sent(land(WOOD, NONE, 7, 0), 170, 40, pace, 1500);
            System.out.println("trip by itself at " + pace + ": " + f);
            assertTrue(f.hits < f.ticks / 12.0, pace + ": " + f);
        }
    }
    @Test void getsOutOfAYardAndThroughAGapOfTwo() {
        sent(land((x, z) -> x == 14 && Math.abs(z) <= 14 || Math.abs(z) == 14 && x > -8 && x <= 14, NONE, 40, 0), 60, 0, 1.8, 900);
        sent(land((x, z) -> x == 25 && z != 9 && z != 10, NONE, 40, 0), 60, 0, 1.8, 700);
    }
    @Test void oneWhoWalksOnThroughAWoodIsKeptUpWith() {
        var f = new Follower(land((x, z) -> WOOD.test(x, z) && Math.abs(z - 8 * Math.sin(x * .05)) > 1.5, NONE, 7, 0));
        double x = 6, late = 0;
        for (int i = 0; i < 600; i++) {
            x += .22;
            double z = 8 * Math.sin(x * .05), off = Math.hypot(f.x - x, f.z - z);
            late = Math.max(late, off);
            if (off > 3) f.step(x, z, off >= 8 ? HydeLocomotion.RUN_SPEED : HydeLocomotion.WALK_SPEED);
            else f.go(f.x, f.z, 0, Double.NaN, false);
        }
        assertTrue(late < 16, late + " m behind: " + f);
    }
    /** Hills with steps of one, and here and there of two, down as well as up; nothing on them. */
    private static final Blocks HILLS = (x, y, z) -> y < Math.floor(6 * Math.sin(x * .09) + 5 * Math.sin(z * .07 + 1) - 4.2) - (Math.floorMod(x * 31 + z * 17, 211) == 0 ? 1 : 0);
    private static final Blocks DOWNHILL = (x, y, z) -> y < -2 * Math.max(0, Math.floorDiv(x, 9));

    @Test void nothingIsNotGoneRound() {
        for (double pace : PACES) {
            var down = new Follower(DOWNHILL);
            while (down.x < 90 && down.ticks < 400) down.step(100, .5, pace);
            assertTrue(down.x >= 90 && down.turned < 10, "downhill at " + pace + ": " + down);
            var hills = new Follower(HILLS);
            hills.y = under(HILLS, .5, .5, 20, HALF);
            while (hills.x < 90 && hills.ticks < 600) hills.step(100, .5, pace);
            System.out.println("trip by itself over hills at " + pace + ": " + hills);
            assertTrue(hills.x >= 90 && hills.turned < 60, "hills at " + pace + ": " + hills);
        }
        for (double pace : new double[]{HydeLocomotion.RUN_SPEED, HydeLocomotion.SPRINT_SPEED}) {
            var m = cruised(DOWNHILL, pace, 90);
            assertTrue(m.x >= 90 && m.turned < 10, "cruise at " + pace + ": " + m);
        }
    }
    @Test void anOwnerWithTheirBackToAWallIsWalkedUpTo() {
        for (double pace : PACES) {
            var f = new Follower(land((x, z) -> x == 40, NONE, 8, 0));
            for (int i = 0; i < 200 && Math.hypot(39.7 - f.x, .5 - f.z) > 3; i++) f.step(39.7, .5, pace);
            assertTrue(Math.hypot(39.7 - f.x, .5 - f.z) <= 3 && f.turned < 10, pace + ": " + f);
        }
    }
    @Test void aTreeIsGoneRoundWithoutATurnTooMany() {
        Blocks tree = land((x, z) -> x == 40 && z == 0, NONE, 8, 0);
        for (double pace : PACES) {
            var f = sent(tree, 80, .5, pace, 400);
            assertTrue(f.turned < 90, pace + ": " + f);
        }
        for (double pace : new double[]{HydeLocomotion.RUN_SPEED, HydeLocomotion.SPRINT_SPEED}) {
            var m = cruised(tree, pace, 80);
            assertTrue(m.x >= 80 && m.hits == 0 && m.turned < 60 && m.skids == 0, m.skids + " skids, cruise at " + pace + ": " + m);
        }
        var trip = travelled(tree, 120, 0, 1, 2000);
        assertTrue(trip.hits == 0 && trip.turned < 40, "trip: " + trip);
    }
    @Test void whereThereIsNoWayItSaysSo() {
        var f = new Follower(land((x, z) -> Math.max(Math.abs(x), Math.abs(z)) == 5, NONE, 60, 0));
        boolean lost = false;
        for (int i = 0; i < 300; i++) {
            lost |= f.way.to(f.x, f.y, f.z, f.yaw, f.speed(), 40, 0, 2, true, f.ticks).lost();
            f.step(40, 0, .75);
        }
        assertTrue(lost, f.toString());
    }

    /** Under a rider: what is asked of it is worked out from where it was some ticks before. */
    static final class Mount extends Body {
        private final ArrayDeque<double[]> seen = new ArrayDeque<>();
        private final int late;
        private boolean held;
        int skids;
        private int bound;
        Mount(Blocks blocks, int late) {
            super(blocks);
            this.late = late;
        }
        double[] seen() {
            seen.add(new double[]{x, y, z, yaw, speed(), grounded ? 1 : 0});
            return seen.size() > late + 1 ? seen.poll() : seen.peek();
        }
        void step(float to, double pace, double[] from, boolean leap) { step(to, pace, from, leap, false); }
        int burned;
        /** How high it climbs. */
        double rim;
        double fastest;
        void step(float to, double pace, double[] from, boolean leap, boolean lit) {
            var s = HydeJourney.Stride.of(pace, from[4], HydeLocomotion.SPRINT_SPEED, lit ? HydeLocomotion.LOW_SPEED : 0);
            if (lit) burned++;
            if (s.brake() && speed() > .3) skids++;
            if (bound > 0) bound--;
            boolean press = leap && bound == 0 && from[5] == 1, launch = held && grounded;
            if (press) bound = 15;
            held = press;
            var jump = launch ? HydeLocomotion.Jump.SHORT : HydeLocomotion.Jump.NONE;
            if (launch) arc = jump;
            else if (grounded) arc = HydeLocomotion.Jump.NONE;
            var next = HydeLocomotion.step(new HydeLocomotion.Motion(vx, vy, vz, yaw, HydeMovementState.RUN, false, 0),
                    new HydeLocomotion.Intent(s.forward(), 0, to, s.sprint(), false, s.brake(), launch, false, s.run()), grounded, 1, 1, arc, HydeLocomotion.SPRINT_SPEED);
            if (lit && s.sprint() && !s.brake()) next = HydeLocomotion.alight(next, HydeLocomotion.charge(new HydeLocomotion.Motion(vx, vy, vz, yaw, HydeMovementState.RUN, false, 0),
                    to, HydeLocomotion.SPRINT_SPEED, 1, false, HydeLocomotion.Handling.NEUTRAL, true, s.forward()), grounded && !launch, arc != HydeLocomotion.Jump.NONE);
            vx = next.x();
            vy = next.y();
            vz = next.z();
            yaw = next.yaw();
            // up a wall it runs into
            double ax = -Math.sin(Math.toRadians(yaw)), az = Math.cos(Math.toRadians(yaw));
            if (y < rim && !fits(blocks, x + ax * .3, y + 1.1, z + az * .3, HALF, TALL) && fits(blocks, x, y + .4, z, HALF, TALL)) {
                y = Math.min(rim, y + .4);
                climbed++;
                ticks++;
                return;
            }
            moves();
            fastest = Math.max(fastest, speed());
        }
        private HydeLocomotion.Jump arc = HydeLocomotion.Jump.NONE;
    }
    private static Mount travelled(Blocks blocks, double toX, double toZ, int late, int most) { return travelled(blocks, toX, toZ, late, most, 0); }
    private static Mount travelled(Blocks blocks, double toX, double toZ, int late, int most, double burns) {
        var m = new Mount(blocks, late);
        var trip = new HydeJourney(new Ground(blocks), toX, toZ);
        while (m.ticks < most && trip.stage() != HydeJourney.Stage.THERE && trip.stage() != HydeJourney.Stage.LOST) {
            double[] s = m.seen();
            var reins = trip.steer(new HydeJourney.Body(s[0], s[1], s[2], (float) s[3], s[4], s[5] == 1, false, false, 0, 1, false, HydeLocomotion.SPRINT_SPEED, burns, false), true);
            m.step(reins.yaw(), reins.pace(), s, reins.leap(), reins.lit());
        }
        assertEquals(HydeJourney.Stage.THERE, trip.stage(), late + " ticks late: " + m);
        return m;
    }
    @Test void aTripHitsLittleWhenItKnowsWhereItIs() {
        Blocks wood = land(WOOD, NONE, 7, 0);
        var drawn = travelled(wood, 170, 40, 5, 4000);
        var now = travelled(wood, 170, 40, 1, 4000);
        System.out.println("trip by what is drawn: " + drawn + "\ntrip by where it is: " + now + ", skids " + now.skids);
        assertTrue(now.hits < now.ticks / 12, now.toString());
    }
    @Test void aTripWaitsForLandThatHasNotCome() {
        var m = new Mount(land(NONE, NONE, 0, 0), 1);
        var ground = new Ground(m.blocks);
        // it comes for a while, then for a minute not at all, and then again
        var slow = new HydeRoute.Land() {
            @Override public double stand(int x, int z, double from) { return ground.stand(x, z, from); }
            @Override public double ledge(int x, int z, int dx, int dz, double from) { return ground.ledge(x, z, dx, dz, from); }
            @Override public double toll(int x, int z, double y) { return 1; }
            @Override public boolean known(int x, int z) { return x < (m.ticks < 1400 ? 96 : 96 + (m.ticks - 1400) / 2); }
        };
        var trip = new HydeJourney(slow, 300, 0);
        while (m.ticks < 4000 && trip.stage() != HydeJourney.Stage.THERE && trip.stage() != HydeJourney.Stage.LOST) {
            double[] s = m.seen();
            var reins = trip.steer(new HydeJourney.Body(s[0], s[1], s[2], (float) s[3], s[4], true, false, false, 0, 1, false, HydeLocomotion.SPRINT_SPEED), true);
            m.step(reins.yaw(), reins.pace(), s, reins.leap());
            assertTrue(slow.known((int) m.x, 0), "it ran out of the world: " + m);
        }
        assertEquals(HydeJourney.Stage.THERE, trip.stage(), m.toString());
    }
    @Test void downAStepItStillTurnsAndOffACliffItDoesNot() {
        for (double falls : new double[]{-.1, -1}) {
            var next = HydeLocomotion.step(new HydeLocomotion.Motion(0, falls, 1.8, 0, HydeMovementState.RUN, false, 0),
                    new HydeLocomotion.Intent(1, 0, 90, true, false, false, false, false, false), false, 1, 1, HydeLocomotion.Jump.NONE, HydeLocomotion.SPRINT_SPEED);
            assertEquals(falls > -.5, next.x() < -.05, "falling at " + falls + ": " + next);
            assertEquals(1.8, Math.hypot(next.x(), next.z()), .1);
        }
    }
    @Test void intoABendItDoesNotSkid() {
        assertFalse(HydeJourney.Stride.of(1, HydeLocomotion.SPRINT_SPEED, HydeLocomotion.SPRINT_SPEED).brake());
        assertTrue(HydeJourney.Stride.of(.15, HydeLocomotion.SPRINT_SPEED, HydeLocomotion.SPRINT_SPEED).brake());
    }
    @Test void aTripMindsHoles() {
        assertEquals(0, travelled(land(NONE, (x, z) -> x >= 40 && x < 50 && Math.abs(z) < 6, 0, 3), 120, 0, 1, 2000).fell);
        for (int wide = 2; wide <= 4; wide++) {
            int w = wide;
            var m = travelled(land(NONE, (x, z) -> x >= 40 && x < 40 + w, 0, 3), 120, 0, 1, 2000);
            assertEquals(0, m.fell, wide + " wide: " + m);
        }
    }
    /** As {@code HydeControls} holds a cruise due east. */
    private static Mount cruised(Blocks blocks, double pace, double far) { return cruised(blocks, pace, far, false); }
    private static Mount cruised(Blocks blocks, double pace, double far, boolean lit) {
        var m = new Mount(blocks, 1);
        var way = new HydeWay(new Ground(blocks), true);
        way.burns(lit);
        while (m.ticks < 1200 && m.x < far) {
            double[] s = m.seen();
            var aim = way.holds(s[0], s[1], s[2], (float) s[3], s[4], -90, s[5] == 1, m.ticks);
            m.step(aim == null ? -90 : aim.yaw(), aim == null ? pace : Math.min(pace, aim.most()), s, aim != null && aim.leaps(), lit);
        }
        return m;
    }
    @Test void overOpenLandItCatchesFireByItself() {
        var ran = travelled(land(NONE, NONE, 0, 0), 600, 40, 1, 2000);
        var burned = travelled(land(NONE, NONE, 0, 0), 600, 40, 1, 2000, HydeLocomotion.LOW_SPEED);
        assertEquals(0, ran.burned);
        assertTrue(burned.fastest > HydeLocomotion.LOW_SPEED * .97 && burned.ticks < ran.ticks * .85, ran + " / " + burned);
        assertTrue(burned.turned < 40 && burned.skids <= 1, burned + ", skids " + burned.skids);
        assertEquals(0, travelled(land(NONE, NONE, 0, 0), 60, 0, 1, 2000, HydeLocomotion.LOW_SPEED).burned, "not for a few steps");
    }
    @Test void alightItStillMindsTreesAndHoles() {
        for (int at : new int[]{120, 137, 155}) {
            var tree = travelled(land((x, z) -> x == at && Math.abs(z) < 3, NONE, 8, 0), 320, 0, 1, 2000, HydeLocomotion.LOW_SPEED);
            assertTrue(tree.hits == 0 && tree.burned > 50 && tree.turned < 60, tree.toString());
            var hole = travelled(land(NONE, (x, z) -> x >= at && x < at + 10 && Math.abs(z) < 6, 0, 3), 320, 0, 1, 2000, HydeLocomotion.LOW_SPEED);
            assertEquals(0, hole.fell, hole.toString());
            var cruise = cruised(land((x, z) -> x == at && Math.abs(z) < 3, NONE, 8, 0), HydeLocomotion.LOW_SPEED, 260, true);
            assertTrue(cruise.x >= 260 && cruise.hits == 0 && cruise.turned < 60, cruise.toString());
        }
    }
    @Test void aCruiseGoesRoundWhatIsInItsWay() {
        for (double pace : new double[]{HydeLocomotion.WALK_SPEED, HydeLocomotion.RUN_SPEED, HydeLocomotion.SPRINT_SPEED}) {
            var tree = cruised(land((x, z) -> x == 50 && Math.abs(z) < 2, NONE, 8, 0), pace, 90);
            assertTrue(tree.x >= 90 && tree.hits == 0 && Math.abs(HydeLocomotion.wrap(tree.yaw + 90)) < 15, pace + ": " + tree);
            var hole = cruised(land(NONE, (x, z) -> x >= 50 && x < 58 && Math.abs(z) < 5, 0, 3), pace, 100);
            assertTrue(hole.x >= 100 && hole.fell == 0, pace + ": " + hole);
        }
        for (double pace : new double[]{HydeLocomotion.RUN_SPEED, HydeLocomotion.SPRINT_SPEED}) {
            var ditch = cruised(land(NONE, (x, z) -> x >= 50 && x < 53, 0, 3), pace, 90);
            assertTrue(ditch.x >= 90 && ditch.fell == 0, pace + ": " + ditch);
            var wood = cruised(land(WOOD, NONE, 7, 0), pace, 160);
            System.out.println("trip by cruise at " + pace + ": " + wood + ", skids " + wood.skids);
            assertTrue(wood.x >= 160 && wood.hits < wood.ticks / 12, pace + ": " + wood);
        }
    }
}
