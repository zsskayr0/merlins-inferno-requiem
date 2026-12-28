package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import org.junit.jupiter.api.Test;

/** Wyverns sent over made-up land on their own legs, with a body that walls stop. */
class WyvernWayTest {
    /** How much of a block is firm from its bottom up: 0 for none, 1 for all of it. */
    interface Blocks { double top(int x, int y, int z); }
    static final double HALF = WIDTH * 1.2155 / 2, TALL = HEIGHT * 1.2155;

    static boolean fits(Blocks b, double x, double y, double z) {
        for (int bx = floor(x - HALF + .02); bx <= floor(x + HALF - .02); bx++) for (int bz = floor(z - HALF + .02); bz <= floor(z + HALF - .02); bz++)
            for (int by = floor(y + .02); by <= floor(y + TALL - .02); by++) if (by + b.top(bx, by, bz) > y + .02) {
                if (b.top(bx, by, bz) > 0) return false;
            }
        return true;
    }
    /** The highest that bears it from there down. */
    static double floorOf(Blocks b, double x, double z, double from, double drop) {
        double highest = Double.NaN;
        for (int bx = floor(x - HALF + .02); bx <= floor(x + HALF - .02); bx++) for (int bz = floor(z - HALF + .02); bz <= floor(z + HALF - .02); bz++)
            for (int y = floor(from); y >= from - drop - 3; y--) {
                double top = b.top(bx, y, bz);
                if (top <= 0 || y + top > from) continue;
                if (!(y + top <= highest)) highest = y + top;
                break;
            }
        return highest;
    }
    static int floor(double v) { return (int) Math.floor(v); }
    record Ground(Blocks blocks) implements WyvernWay.Land {
        @Override public double stands(double x, double z, double from) {
            double y = floorOf(blocks, x, z, from + STEP + .02, 4);
            return Double.isNaN(y) || y < from - 4 || !fits(blocks, x, y, z) ? Double.NaN : y;
        }
        @Override public double wide() { return HALF * 2; }
        @Override public double toll(int x, int z, double y) { return 1; }
        @Override public boolean known(int x, int z) { return true; }
    }
    static final class Walker {
        final Blocks blocks;
        final WyvernWay way;
        double x, y, z, yaw, pace, walked, nanos;
        int ticks, hits;
        Walker(Blocks blocks, double x, double y, double z) {
            this.blocks = blocks;
            way = new WyvernWay(new Ground(blocks));
            this.x = x;
            this.y = y;
            this.z = z;
        }
        /** As {@link WyvernOnFoot} walks. */
        void step(double to, double speed) {
            boolean run = speed > WALK * 1.6;
            pace += (speed - pace) * (speed > pace ? run ? .2 : .3 : run ? .12 : .25);
            yaw = Vec.wrap(yaw + Vec.clamp(Vec.wrap(to - yaw) * 4, -2.3, 2.3) * .05 * (run ? .8 : 1));
            double dx = -Math.sin(yaw) * pace * .05, dz = -Math.cos(yaw) * pace * .05, bx = x, bz = z;
            boolean hit = !moves(dx, 0) | !moves(0, dz);
            double went = Math.hypot(x - bx, z - bz);
            if (hit) {
                hits++;
                pace = Math.min(pace, went * 20 + 1);
            }
            walked += went;
            ticks++;
        }
        private boolean moves(double dx, double dz) {
            double up = floorOf(blocks, x + dx, z + dz, y + STEP, 40);
            if (Double.isNaN(up)) return false;
            if (!fits(blocks, x + dx, Math.max(up, y), z + dz)) return false;
            x += dx;
            z += dz;
            y = up;
            return true;
        }
        /** Whether it gets there; {@code straight}: as it was before, with no way looked for. */
        boolean goes(double toX, double toZ, double near, double speed, int most, boolean straight) {
            while (ticks < most) {
                if (Math.hypot(toX - x, toZ - z) < near) return true;
                long t = System.nanoTime();
                var aim = straight ? new WyvernWay.Aim(Math.atan2(x - toX, z - toZ), 99) : way.to(x, y, z, yaw, toX, toZ, ticks);
                nanos = Math.max(nanos, System.nanoTime() - t);
                step(aim.yaw(), Math.min(speed, aim.most()));
            }
            return false;
        }
        @Override public String toString() { return "at " + x + ", " + y + ", " + z + " after " + ticks + ", " + walked + " m, " + hits + " hits"; }
    }
    private static Walker sent(Blocks blocks, double toX, double toZ, double speed, int most) {
        var w = new Walker(blocks, .5, 0, .5);
        assertTrue(w.goes(toX, toZ, 2.5, speed, most, false), w.toString());
        return w;
    }
    private interface Wall { boolean at(int x, int z); }
    private static Blocks walls(Wall wall, int high) { return (x, y, z) -> y < 0 || y < high && wall.at(x, z) ? 1 : 0; }

    @Test void goesStraightOverOpenLand() {
        var w = sent(walls((x, z) -> false, 0), 30, 12, RUN, 200);
        assertFalse(w.way.round());
        assertTrue(w.walked < 38, w.toString());
    }
    @Test void goesRoundAWall() {
        Blocks b = walls((x, z) -> x == 12 && Math.abs(z) < 12, 6);
        assertFalse(new Walker(b, .5, 0, .5).goes(25, 0, 2.5, RUN, 600, true), "it is no wall");
        for (double speed : new double[]{WALK, RUN}) assertTrue(sent(b, 25, 0, speed, 600).hits < 20);
    }
    @Test void isOnItsWayOnlyWhileItWantsTo() {
        var w = new Walker(walls((x, z) -> x == 12 && Math.abs(z) < 12, 6), .5, 0, .5);
        w.goes(25, 0, 2.5, WALK, 40, false);
        assertTrue(w.way.rounds(40));
        assertFalse(w.way.rounds(80));
    }
    @Test void getsOutOfAYard() { sent(walls((x, z) -> x == 8 && Math.abs(z) <= 8 || Math.abs(z) == 8 && x > -10 && x <= 8, 6), 25, 0, RUN, 700); }
    @Test void goesThroughAGapOfThree() { sent(walls((x, z) -> x == 12 && (z < 6 || z > 8), 6), 25, 0, RUN, 500); }
    @Test void goesUpAStepAndNotOverAWallOfTwo() {
        assertFalse(sent(walls((x, z) -> x == 12, 1), 25, 0, RUN, 300).way.round());
        sent(walls((x, z) -> x == 12 && z < 9, 2), 25, 0, RUN, 400);
    }
    @Test void windsThroughAWood() {
        Blocks b = walls((x, z) -> x > 5 && x < 60 && Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 37) == 0, 7);
        var w = sent(b, 70, 20, RUN, 1200);
        assertTrue(w.hits < w.ticks / 5, w.toString());
    }
    @Test void goesUnderNoCeilingTooLowForIt() {
        // a roof over the straight way with two blocks under it, open on one side
        sent((x, y, z) -> y < 0 || y == 2 && x > 6 && x < 14 && z < 7 && z > -30 ? 1 : 0, 25, 0, RUN, 500);
    }
    @Test void standsWhereItCanComeNoNearer() {
        // the place is in a tower with a door for people
        Blocks b = walls((x, z) -> Math.max(Math.abs(x - 20), Math.abs(z)) == 3 && !(z == 3 && x == 20), 6);
        var w = new Walker(b, .5, 0, .5);
        assertFalse(w.goes(20.5, .5, 2.5, RUN, 600, false));
        assertTrue(Math.hypot(w.x - 20.5, w.z - .5) < 7, w.toString());
        assertTrue(w.pace < 1, "it still pushes: " + w.pace);
    }
    @Test void aPlaceThatMovesIsFollowed() {
        Blocks b = walls((x, z) -> x == 12 && Math.abs(z) < 10, 6);
        var w = new Walker(b, .5, 0, .5);
        double px = 20;
        for (int i = 0; i < 600; i++) {
            double pz = 14 * Math.sin(i * .01);
            var aim = w.way.to(w.x, w.y, w.z, w.yaw, px, pz, i);
            w.step(aim.yaw(), Math.hypot(w.x - px, w.z - pz) < 5 ? 0 : Math.min(RUN * .6, aim.most()));
        }
        assertTrue(Math.hypot(w.x - px, w.z - 14 * Math.sin(6)) < 9, w.toString());
    }
}
