package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Several wyverns on their feet with one owner: each keeps a place of its own, one to each side of them and the next ones behind
 * those, between them, and none runs into another, nor into the one that is ridden. Everything here is flat: x and z.
 */
final class WyvernHerd {
    /** Somebody in the way: where, how fast, in blocks a second, and how much room they take around them. */
    record Body(double x, double z, double vx, double vz, double room) {}
    /** Which way to go, the game's flight yaw, and how fast; 0 to stand. */
    record Way(double yaw, double speed) {}

    /** How far back the first is, for each block of room the one they go with takes, and each further one; and what is left between two bodies side by side. */
    private static final double BACK = 2.35, FURTHER = 9, BETWEEN = 2.5;
    /** How much faster than the ridden one it may run to come up with it. */
    static final double CATCHES_UP = 1.25;
    /** Within so many blocks of its place it has come, and that far off it sets out again while they stand. */
    private static final double THERE = 1.8, OFF = 7;
    /** Seconds ahead it looks, in steps of so many, and what coming into another is worth, against blocks a second off the way it wants. */
    private static final double SEES = 1.6, STEP = .1, KEEPS = 250;
    /** The ways it weighs: aside of the one it wants, and shares of the speed. */
    private static final double[] ASIDE = {0, .3, -.3, .65, -.65, 1.1, -1.1, 1.7, -1.7, 2.5, -2.5}, SHARES = {1, .7, .4, .15, 0};
    /** They have to go this fast for their way to be the herd's, blocks a second. */
    private static final double GOES = 1.5;

    /** 1 their right, -1 their left, 0 none yet; and how many rows are before its own. */
    private int side, lane;
    /** How much further back than the others it likes to walk, blocks. */
    private double trails;
    /** Which way the herd goes, and how fast that comes round, radians a second. */
    private double heading = Double.NaN, round, vx, vz, lastX = Double.NaN, lastZ;
    private boolean runs, moves;
    /** While they stand: how near its place it has come, for how long it has come no nearer, and what share of the way out there it can stand at, 0 for nowhere. */
    private double nearest = Double.MAX_VALUE, reach = 1, placeX, placeZ;
    private int tries, stood;
    private static final int GIVES_UP = 30;
    /** What it took last, for it not to waver between two as good. */
    private double took = Double.NaN;

    void trails(double blocks) { trails = blocks; }
    /** Where its own place was a moment ago. */
    double placeX() { return placeX; }
    double placeZ() { return placeZ; }
    /** It goes round something, and so may well be further from its place for now. */
    void detours() { tries = 0; }
    int side() { return side; }
    int lane() { return lane; }
    void end() {
        side = lane = 0;
        heading = lastX = took = Double.NaN;
        vx = vz = round = 0;
        runs = moves = false;
        settled(false);
    }

    private void settled(boolean still) {
        if (still) return;
        nearest = Double.MAX_VALUE;
        reach = 1;
        tries = stood = 0;
    }

    /** The nearest place that is free, on the side it is on if there is one there. */
    private void sit(double across, List<WyvernHerd> others) {
        for (int l = 0; ; l++) {
            int near = side != 0 ? side : across < 0 ? -1 : 1;
            for (int s : new int[]{near, -near}) {
                if (s == side && l == lane) return;
                if (taken(others, s, l)) continue;
                side = s;
                lane = l;
                return;
            }
        }
    }
    private boolean taken(List<WyvernHerd> others, int s, int l) {
        for (WyvernHerd other : others) if (other != this && other.side == s && other.lane == l) return true;
        return false;
    }

    /**
     * Once a tick. {@code lead}: the one it goes with, whose own speed is found out here; {@code facing}: where they look: that is where
     * they go until they have gone somewhere, and steps back do not turn the herd round; {@code others}: those that have a place with them too; {@code about}: all who may be in the way;
     * {@code most}: as fast as it runs; {@code loose}: near enough to them, for one who stands still, to stay wherever it is; {@code
     * stands}: whether there is ground for it at a place, asked for now and then while they stand.
     */
    Way go(double x, double z, double yaw, double pace, double room, Body lead, double facing, List<WyvernHerd> others, List<Body> about, double most, double loose, BiPredicate<Double, Double> stands) {
        if (!Double.isNaN(lastX) && Math.hypot(lead.x - lastX, lead.z - lastZ) < 4) {
            vx += ((lead.x - lastX) * 20 - vx) * .25;
            vz += ((lead.z - lastZ) * 20 - vz) * .25;
        } else vx = vz = 0;
        lastX = lead.x;
        lastZ = lead.z;
        double speed = Math.hypot(vx, vz);
        if (Double.isNaN(heading)) heading = facing;
        // turning on the spot they do not send it round them
        double turned = speed > GOES ? Vec.wrap(Math.atan2(-vx, -vz) - heading) * .2 : 0;
        if (speed < WALK * 1.6 && Math.abs(Vec.wrap(Math.atan2(-vx, -vz) - facing)) > 2) turned = 0; // steps back
        heading = Vec.wrap(heading + turned);
        round += (Vec.clamp(turned * 20, -2, 2) - round) * .5;
        double ax = -Math.sin(heading), az = -Math.cos(heading), rx = -az, rz = ax;
        sit((x - lead.x) * rx + (z - lead.z) * rz, others);
        double out = side * (lane % 2 == 0 ? lead.room + room + BETWEEN : room + BETWEEN / 2), back = BACK * lead.room + lane * FURTHER;
        // only with nobody before or behind it to keep clear of
        if (!taken(others, side, lane + 1) && !taken(others, side, lane - 1)) back = Math.max(back * .6, back + trails);
        boolean still = speed < GOES;
        if (still && stood == 0) moves = false; // they have just stopped: so does it, unless it is a good way off
        settled(still);
        if (still && stood++ % 20 == 0) {
            reach = 0;
            for (double share : new double[]{1, .75}) if (reach == 0 && stands.test(lead.x + (rx * out - ax * back) * share, lead.z + (rz * out - az * back) * share)) reach = share;
        }
        out *= reach;
        back *= reach;
        double dx = lead.x + rx * out - ax * back - x, dz = lead.z + rz * out - az * back - z, far = Math.hypot(dx, dz);
        double from = Math.hypot(lead.x - x, lead.z - z);
        placeX = x + dx;
        placeZ = z + dz;
        moves = moves ? !still || far > THERE : tries <= GIVES_UP && far > OFF && from > loose;
        if (still && moves) { // something is in its way, or there is no ground for it: here will do
            if (far < nearest - .2) {
                nearest = far;
                tries = 0;
            } else tries++;
            if (reach == 0 || tries > GIVES_UP) moves = false;
        }
        double wx = 0, wz = 0;
        if (moves) {
            double pull = Math.min(far, 14) * (still ? .9 : 1.1) / Math.max(far, 1e-6);
            // in a turn the inner ones go slower than they do and the outer ones faster
            wx = (still ? 0 : vx + round * (ax * out + rx * back)) + dx * pull;
            wz = (still ? 0 : vz + round * (az * out + rz * back)) + dz * pull;
        }
        List<Body> all = new java.util.ArrayList<>(about);
        all.add(new Body(lead.x, lead.z, still ? 0 : vx, still ? 0 : vz, lead.room));
        if (!moves) {
            double[] apart = apart(x, z, room, all);
            wx = apart[0];
            wz = apart[1];
        }
        double want = Math.min(Math.hypot(wx, wz), most);
        if (want < .9) {
            took = Double.NaN;
            return new Way(yaw, 0);
        }
        return choose(x, z, yaw, pace, room, Math.atan2(-wx, -wz), want, all, still ? 0 : round);
    }

    /** Straight up to them, but not through anybody else. */
    Way come(double x, double z, double yaw, double pace, double room, Body to, List<Body> about, double speed) {
        return choose(x, z, yaw, pace, room, Math.atan2(x - to.x, z - to.z), speed, about, 0);
    }

    /** The way nearest to the one it wants on which it meets nobody, as far as it can see: it can only go where it faces, and comes round no faster than it does. */
    private Way choose(double x, double z, double yaw, double pace, double room, double to, double want, List<Body> about, double round) {
        double least = Double.MAX_VALUE, best = to, fast = want;
        for (double aside : ASIDE) for (double share : SHARES) {
            double way = Vec.wrap(to + aside), speed = gait(want * share * Math.max(.3, Math.cos(Math.min(Math.abs(Vec.wrap(way - yaw)), Math.PI / 2))));
            double dx = Math.sin(way) * want * share - Math.sin(to) * want, dz = Math.cos(way) * want * share - Math.cos(to) * want;
            double cost = Math.hypot(dx, dz) + (Double.isNaN(took) ? 0 : Math.abs(Vec.wrap(way - took)) * .6);
            if (cost >= least) continue;
            cost += KEEPS * meets(x, z, yaw, pace, room, way, speed, about, round);
            if (cost >= least) continue;
            least = cost;
            best = way;
            fast = speed;
        }
        took = best;
        runs = fast > WALK * 1.6;
        return new Way(best, fast);
    }
    /** It walks or it runs, and does not go back and forth between the two. */
    private double gait(double speed) {
        boolean run = speed > (runs ? WALK * 1.6 : WALK * 2);
        return run ? Math.max(speed, WALK * 1.7) : Math.min(speed, WALK * 1.5);
    }
    /** How deep it comes into the others on that way, 0 to 1 and the sooner the more; from inside of one, any way out is good. */
    private static double meets(double x, double z, double yaw, double pace, double room, double way, double speed, List<Body> about, double round) {
        double[] ox = new double[about.size()], oz = new double[about.size()];
        for (int i = 0; i < about.size(); i++) {
            Body o = about.get(i);
            ox[i] = o.x;
            oz[i] = o.z;
        }
        double worst = 0, sum = 0;
        boolean run = speed > WALK * 1.6;
        for (double t = STEP; t <= SEES; t += STEP) {
            pace += (speed - pace) * (run ? .3 : .45);
            yaw += Vec.clamp(Vec.wrap(way - yaw) * 4, -2.3, 2.3) * STEP * (run ? .8 : 1);
            x -= Math.sin(yaw) * pace * STEP;
            z -= Math.cos(yaw) * pace * STEP;
            double turned = round * (t - STEP / 2), cos = Math.cos(turned), sin = Math.sin(turned), deep = 0;
            for (int i = 0; i < ox.length; i++) {
                Body o = about.get(i);
                // they are taken to go on as they do, and to come round with the herd
                ox[i] += (o.vx * cos + o.vz * sin) * STEP;
                oz[i] += (o.vz * cos - o.vx * sin) * STEP;
                double need = room + o.room, gap = Math.hypot(x - ox[i], z - oz[i]);
                if (gap < need) deep = Math.max(deep, 1 - gap / need);
            }
            worst = Math.max(worst, deep * (1 - .6 * t / SEES));
            sum += deep * STEP / SEES;
        }
        return worst + sum;
    }

    /** Out of those it stands in. */
    private static double[] apart(double x, double z, double room, List<Body> about) {
        double ox = 0, oz = 0;
        for (Body o : about) {
            double need = room + o.room, px = x - o.x, pz = z - o.z, near = Math.hypot(px, pz);
            if (near >= need - .3) continue;
            double hard = near < .1 ? 0 : (need - near) * 2 / near;
            ox += near < .1 ? 3 : px * hard;
            oz += pz * hard;
        }
        return new double[]{ox, oz};
    }
}
