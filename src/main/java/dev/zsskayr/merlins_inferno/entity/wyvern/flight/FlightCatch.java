package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

/**
 * A wyvern after somebody in the air: it throws itself at where they are, going their way as well as its own, so that it
 * comes in under them however they fall, and pulls out of it with them on its back. The body turns as in any flight; only
 * its way is held to the mark. Somebody who flies it takes going their own way: it comes round onto their course first, and
 * goes on with them as fast as they were.
 */
public final class FlightCatch {
    /** How near its back has to come, how fast it closes in, and how hard it throws itself about, in blocks and seconds. */
    public static final double REACH = 2.6;
    private static final double SLOWEST = 13, FASTEST = 78, MOST = 108, THRUST = 135;
    /** What it can stop falling with, coming out over the ground, and the way ahead it always comes out with. */
    private static final double BRAKE = 130, PULL = 6.5, AHEAD = 20;
    /** How far over the ground it stays while it is after somebody. */
    public static final double LOW = 3.5;
    /** Who goes ahead as fast as this is flying; how near it comes round to their course, how well it has to be on it, and how it waits under them until it is. */
    private static final double FLIES = 12, ROUND = 60, UNDER = 4.5;
    private static final double ALIGNED = Math.cos(Math.toRadians(5));
    /** Seconds it keeps their speed by itself, how hard, and the most of it: short of the barrier. */
    public static final double KEEPS = 3;
    private static final double KEEPING = 40, SHORT = .97;
    private FlightCatch() {}
    /** Going ahead on wings of their own, and not only falling. */
    public static boolean flies(double[] going) { return Math.hypot(going[0], going[2]) > FLIES; }

    /** Seconds it waits under somebody who will not hold a course, before it takes them as they come. */
    public static final double PATIENCE = 1;
    /** Under them already, or as good as. */
    public static boolean under(FlightSim sim, double[] at) { return len(mad(at, sim.p, -1)) < UNDER * 2; }
    /**
     * A moment of it. {@code at}, {@code going}: the one it is after, and their speed; {@code floor}: the ground under it;
     * {@code waited}: the seconds it has been under them. True once they are on its back.
     */
    public static boolean chase(FlightSim sim, double[] at, double[] going, double floor, double waited, double dt) { return chase(sim, at, going, floor, waited, FASTEST, dt); }
    /** Seconds until it is within a block of what it closes in on, {@code far} from there now. */
    public static double takes(double far) { return Math.log((SLOWEST + Math.max(far, 1) * 1.6) / (SLOWEST + 1.6)) / 1.6; }
    /** The same, closing in no faster than {@code fastest}. */
    public static boolean chase(FlightSim sim, double[] at, double[] going, double floor, double waited, double fastest, double dt) {
        double[] from = sim.p, was = sim.v, off = mad(at, from, -1);
        double far = len(off), closing = clamp(SLOWEST + far * 1.6, SLOWEST, fastest);
        boolean along = flies(going), ready = true;
        if (along && waited < PATIENCE) {
            double[] nose = sim.axes()[2], way = unit(of(going[0], 0, going[2]));
            ready = nose[0] * way[0] + nose[2] * way[2] > ALIGNED * Math.max(.2, Math.hypot(nose[0], nose[2]));
            if (!ready) {
                off = mad(off, of(0, 1, 0), -UNDER);
                far = len(off);
            }
            closing = Math.min(closing, (ready ? 5 : 0) + far * 2.2);
        }
        double[] want = mad(going, unit(off), far < 1e-6 ? 0 : closing);
        double fast = len(want);
        if (fast > MOST) want = scale(want, MOST / fast);
        // never so fast down that it could not stop
        want[1] = Math.max(want[1], -Math.sqrt(2 * BRAKE * Math.max(0, from[1] - floor - LOW)));
        double[] push = mad(want, was, -1);
        double hard = len(push), most = THRUST * dt * (want[1] > was[1] && was[1] < 0 ? BRAKE / THRUST : 1);
        double[] v = hard <= most ? want : mad(was, push, most / hard);
        double level = Math.hypot(v[0], v[2]);
        double yaw = along && far < ROUND ? yawOf(going) : level > 3 ? yawOf(v) : Math.hypot(off[0], off[2]) > .5 ? yawOf(off) : yawOf(sim.axes()[2]), pitch = clamp(Math.atan2(v[1], Math.max(level, 6)), -1.3, 1.2);
        sim.awake = 1;
        sim.step(new FlightInput(yaw, pitch, true, false, pitch > -.3, pitch < -.5, 0, clamp(v[1] / 8, -1, 1)), dt);
        sim.v = v;
        sim.p = mad(from, v, dt);
        // as near as they came to one another on the way, not only at the end of it
        double[] by = mad(v, going, -1);
        double t = clamp(dot(off, by) / Math.max(dot(by, by), 1e-6), 0, dt);
        return ready && len(mad(off, by, -t)) < REACH;
    }

    /**
     * Somebody who was flying is on its back, with the room to go on: it goes their way at their speed. False when they were only
     * falling, or too steeply and too low for that, and it has to come out of it first.
     */
    public static boolean goOn(FlightSim sim, double[] going, double floor) {
        double high = sim.p[1] - floor, fast = Math.min(len(going), sim.k.barrier() * SHORT), sink = Math.sqrt(2 * PULL * Math.max(0, high - LOW));
        if (!flies(going) || high < 5 + Math.max(0, -going[1]) * 1.2) return false;
        double[] way = unit(of(going[0], 0, going[2]));
        double up = clamp(going[1], -Math.min(sink, fast * .9), fast * .7), level = Math.sqrt(fast * fast - up * up);
        sim.v = of(way[0] * level, up, way[2] * level);
        sim.speed = fast;
        return true;
    }
    /** After each step of the first moments: it does not fall behind the speed it took them at, unless something stopped it. */
    public static void keep(FlightSim sim, double fast, double dt) {
        double now = len(sim.v);
        if (now < fast * .8 || now >= fast) return;
        double held = Math.min(fast, now + KEEPING * dt);
        sim.p = mad(sim.p, sim.v, (held / now - 1) * dt);
        sim.v = scale(sim.v, held / now);
        sim.speed = held;
    }
    /** Somebody is on its back: it comes out of the fall as low as it can and flies on the way it was going. */
    public static void pullOut(FlightSim sim, double floor) {
        double level = Math.hypot(sim.v[0], sim.v[2]), sink = Math.sqrt(2 * PULL * Math.max(0, sim.p[1] - floor - LOW));
        double[] f = level > 3 ? scale(of(sim.v[0], 0, sim.v[2]), 1 / level) : heading(yawOf(sim.axes()[2]), 0);
        double ahead = clamp(level, AHEAD, 45);
        sim.v = of(f[0] * ahead, clamp(sim.v[1], -sink, 12), f[2] * ahead);
        sim.w = of(Math.max(sim.w[0], clamp(-Math.asin(clamp(sim.axes()[2][1], -1, 1)) * 2.6, 0, 3)), 0, 0); // its nose is already on its way up
        sim.speed = len(sim.v);
    }
    /** It has taken somebody up off the ground: up and on from there, no faster than {@code most}. */
    public static void lift(FlightSim sim, double most) {
        double level = Math.hypot(sim.v[0], sim.v[2]);
        double[] f = level > 3 ? scale(of(sim.v[0], 0, sim.v[2]), 1 / level) : heading(yawOf(sim.axes()[2]), 0);
        double ahead = Math.min(level, most * .7);
        sim.v = of(f[0] * ahead, clamp(sim.v[1], 5, 10), f[2] * ahead);
        sim.speed = len(sim.v);
    }
    /** Until their machine has the reins it simply goes on. */
    public static FlightInput onward(double[] going) {
        return new FlightInput(yawOf(going), clamp(Math.asin(clamp(going[1] / Math.max(len(going), 1e-6), -1, 1)), -.6, .4), true, false, false, false, 0, 0);
    }
    /** What it does by itself until its rider has the reins: its nose up first, and only then its wings to it, or they would drive it into the ground. */
    public static FlightInput rise(FlightSim sim) {
        boolean up = sim.axes()[2][1] > -.1;
        return new FlightInput(yawOf(sim.v), .45, up, false, up, false, 0, 1);
    }
}
