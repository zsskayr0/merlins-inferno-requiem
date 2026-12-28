package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeRoute;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.List;

/**
 * How a wyvern gets to a place on its feet: straight there for as long as nothing stands before it, and else round it, on a way worked out
 * by {@link HydeRoute} for a body of its size. It keeps to that way until the place itself is open before it, so that it does not walk back
 * into the same yard. Pure Java, no game state.
 */
final class WyvernWay {
    /** The land as it can walk on it. */
    interface Land extends HydeRoute.Land {
        /** How high it stands there, anywhere and not only at the corners; not a number where it cannot. */
        double stands(double x, double z, double from);
        /** How wide it is. */
        double wide();
        /** Where the places a way is made of are: in a gap of three blocks it goes along the middle of one, in a gap of two between them. */
        default double shift() { return ((int) Math.ceil(wide() - .05) & 1) == 0 ? 0 : .5; }
        @Override default double stand(int x, int z, double from) { return stands(x + shift(), z + shift(), from); }
        @Override default double ledge(int x, int z, int dx, int dz, double from) { return Double.NaN; }
    }
    /** Which way to go, the flight's yaw, and how fast at the most; 0 where it can come no nearer. */
    record Aim(double yaw, double most) {}

    /** How far ahead it looks for what is in its way, in steps of so many blocks; and how near a place it has come to it. */
    private static final double SEES = 12, STEP = .3, THERE = 1.1, CLOSE = .3, TIGHT = 3;
    /** Ticks between two looks, two ways worked out, and two tries where there was none, longer each time. */
    private static final int LOOKS = 4, ANEW = 20, AGAIN = 60, LONGEST = 480;
    /** Ticks it may come no nearer to the next bend in. */
    private static final int HELD = 30;
    /** It has gone somewhere else when it was not asked for this long. */
    private static final int FORGETS = 10;
    /** Blocks the place may move before the way there is worked out anew. */
    private static final double MOVED = 3;
    /** A pace it still turns on the spot at, about. */
    static final double CAREFUL = WALK * 1.5;

    private final Land land;
    private List<HydeRoute.Point> way = List.of();
    private int at, asked = -100, looked = -100, planned = -100, again, held;
    private double goalX, goalZ, nearest, wasX, wasZ;
    /** Ticks it has not come away from a spot in, wanting to; and until when it does not trust what looks open. */
    private int stood, wary;
    /** It has come to the end of the way, or there is none from here. */
    private boolean ended;
    private int tries;

    WyvernWay(Land land) { this.land = land; }

    /** It is on its way round something. */
    boolean round() { return !ended && !way.isEmpty(); }
    /** The same, and it still wants to be there. */
    boolean rounds(int now) { return round() && now >= asked && now - asked <= FORGETS; }
    /** The next bend of the way round; null when it goes straight. */
    HydeRoute.Point next() { return round() ? way.get(at) : null; }
    /** Blocks left of the way round. */
    double left(double x, double z) {
        double far = 0;
        for (int i = at; i < way.size(); i++) {
            far += Math.hypot(way.get(i).x() - x, way.get(i).z() - z);
            x = way.get(i).x();
            z = way.get(i).z();
        }
        return far;
    }
    void end() {
        way = List.of();
        at = held = tries = 0;
        ended = false;
        looked = -100;
        again = stood = wary = 0;
    }

    /** Once a tick while it wants to be there. */
    Aim to(double x, double y, double z, double yaw, double toX, double toZ, int now) {
        if (now - asked > FORGETS || now < asked) end();
        asked = now;
        double far = Math.hypot(toX - x, toZ - z), moved = Math.hypot(toX - goalX, toZ - goalZ);
        if (now - looked >= LOOKS) {
            looked = now;
            // once round something, only the place itself in full view ends that
            if (now >= wary && open(x, y, z, toX, toZ, way.isEmpty() ? SEES : HydeRoute.REACH)) {
                way = List.of();
                ended = false;
                tries = 0;
            } else if ((now >= again || moved > MOVED && now >= planned + ANEW) && (way.isEmpty() || moved > MOVED || ended)) plan(x, y, z, toX, toZ, now);
            else cut(x, y, z);
        }
        if (ended || Math.hypot(x - wasX, z - wasZ) > .6) {
            wasX = x;
            wasZ = z;
            stood = 0;
        } else if (++stood > HELD) { // it only leans against something
            stood = 0;
            wary = now + AGAIN;
            again = now;
            looked = -100;
        }
        if (way.isEmpty() && !ended) return new Aim(yaw(x, z, toX, toZ), Double.MAX_VALUE);
        for (double off; !ended && (off = Math.hypot(way.get(at).x() - x, way.get(at).z() - z)) < THERE; ) {
            if (at + 1 >= way.size()) ended = true;
            // not round a corner before it is clear of it
            else if (off < CLOSE || open(x, y, z, way.get(at + 1).x(), way.get(at + 1).z(), TIGHT)) turns(at + 1);
            else break;
        }
        if (ended) return new Aim(yaw(x, z, toX, toZ), far < THERE * 2 ? CAREFUL : 0);
        HydeRoute.Point to = way.get(at);
        double left = Math.hypot(to.x() - x, to.z() - z);
        if (left < nearest - .25) {
            nearest = left;
            held = 0;
        } else if (++held > HELD) { // something is there that was not seen: from here anew
            way = List.of();
            held = 0;
            again = now;
            looked = -100;
            return new Aim(yaw(x, z, toX, toZ), CAREFUL);
        }
        double aim = yaw(x, z, to.x(), to.z());
        return new Aim(aim, most(yaw, aim, left));
    }
    private static double yaw(double x, double z, double toX, double toZ) { return Math.atan2(x - toX, z - toZ); }
    private void turns(int to) {
        at = to;
        nearest = Double.MAX_VALUE;
        held = 0;
    }
    /** Slow into a bend and out of it, for it to stay on the way. */
    private double most(double yaw, double aim, double left) {
        if (Math.abs(Vec.wrap(aim - yaw)) > .45) return left < 2.5 ? WALK * .35 : CAREFUL;
        if (left > 9) return Double.MAX_VALUE;
        if (at + 1 >= way.size()) return left < 5 ? CAREFUL : Double.MAX_VALUE;
        HydeRoute.Point to = way.get(at), then = way.get(at + 1);
        return Math.abs(Vec.wrap(yaw(to.x(), to.z(), then.x(), then.z()) - aim)) > .4 ? CAREFUL : Double.MAX_VALUE;
    }
    private void plan(double x, double y, double z, double toX, double toZ, int now) {
        goalX = toX;
        goalZ = toZ;
        ended = false;
        planned = now;
        double s = land.shift();
        way = HydeRoute.find(land, x - s, y, z - s, toX - s, toZ - s).stream().map(p -> new HydeRoute.Point(p.x() + s, p.y(), p.z() + s, false)).toList();
        square(x, y, z);
        turns(0);
        // wedged in somewhere it only wriggles
        ended = way.isEmpty() && !Double.isNaN(land.stands(x, z, y));
        boolean arrives = !way.isEmpty() && Math.hypot(way.getLast().x() - toX, way.getLast().z() - toZ) < THERE * 2;
        tries = arrives ? 0 : tries + 1;
        again = now + (arrives ? ANEW : Math.min(LONGEST, AGAIN * tries));
    }
    /** It may lean against a corner it cannot set out from: then first to a place beside it that it can. */
    private void square(double x, double y, double z) {
        if (way.isEmpty() || open(x, y, z, way.getFirst().x(), way.getFirst().z(), TIGHT)) return;
        double s = land.shift(), nearest = 2;
        HydeRoute.Point by = null, first = way.getFirst();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            double px = Math.round(x - s) + s + dx, pz = Math.round(z - s) + s + dz, off = Math.hypot(px - x, pz - z);
            if (off >= nearest || !open(x, y, z, px, pz, TIGHT)) continue;
            double py = land.stands(px, pz, y);
            if (Double.isNaN(py) || !open(px, py, pz, first.x(), first.z(), TIGHT)) continue;
            nearest = off;
            by = new HydeRoute.Point(px, py, pz, false);
        }
        if (by == null) return;
        List<HydeRoute.Point> all = new java.util.ArrayList<>(way);
        all.addFirst(by);
        way = all;
    }
    /** Past a bend, once the one after it is open before it. */
    private void cut(double x, double y, double z) {
        if (ended) return;
        for (int i = Math.min(way.size() - 1, at + 2); i > at; i--) {
            HydeRoute.Point to = way.get(i);
            if (!open(x, y, z, to.x(), to.z(), HydeRoute.REACH)) continue;
            turns(i);
            return;
        }
    }
    /** Whether it can walk straight there, or that far towards it. */
    boolean open(double x, double y, double z, double toX, double toZ, double sees) {
        double dx = toX - x, dz = toZ - z, all = Math.hypot(dx, dz), far = Math.min(all, sees);
        if (all < 1e-6) return true;
        for (double u = STEP; ; u += STEP) {
            double d = Math.min(u, far);
            // where it is itself it fits, whatever it leans against
            y = land.stands(x + dx * d / all, z + dz * d / all, y);
            if (Double.isNaN(y)) return false;
            if (u >= far) return true;
        }
    }
}
