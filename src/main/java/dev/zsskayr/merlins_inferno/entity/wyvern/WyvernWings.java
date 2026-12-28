package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import java.util.ArrayList;
import java.util.List;

/** How one of a nest flies where it has to be: its round, over to a place, about somebody, and in and out between the walls of its nest. */
final class WyvernWings {
    /** How fast at most it goes over to a place, blocks a second, and from how far off it slows down for it. */
    private static final double CROSSES = 38, SLOWS = 1.1;
    /** Seconds ahead at which it feels for the ground, and the room it keeps over it, in blocks. */
    private static final double[] AHEAD = {.6, 1.2, 2};
    private static final double ROOM = 7;
    /** So far ahead, in blocks, it looks at what stands in its way; what is steeper than that it only gets over from a standstill, or slower than that. */
    private static final double[] ALONG = {2, 5, 10, 16, 24, 34};
    private static final double STEEP = .8, SLOW = 14;

    /** The highest thing that stands there. */
    interface Ground { double top(double x, double z); }

    private WyvernWings() {}

    /** One tick of keeping to a place that moves on at {@code pace}: {@code at} is where that is now, {@code next} where it will be in a second. */
    static FlightInput keeps(FlightSim sim, double[] at, double[] next, double pace, Ground ground) {
        double off = Math.hypot(at[0] - sim.p[0], at[2] - sim.p[2]);
        if (off > 40) return crosses(sim, next, pace, ground);
        double[] way = mad(next, at, -1);
        double l = Math.max(1e-6, Math.hypot(way[0], way[2])), behind = ((at[0] - sim.p[0]) * way[0] + (at[2] - sim.p[2]) * way[2]) / l;
        double fast = clamp(pace + behind * .55, pace * .65, pace + 12);
        // it looks further on than it is, by what it lags behind its nose
        double[] aim = mad(next, way, .15);
        return flies(sim, aim, fast, ground);
    }
    /** One tick of its way over to a place in the open air, there no faster than {@code pace}. */
    static FlightInput crosses(FlightSim sim, double[] to, double pace, Ground ground) {
        double far = Math.hypot(to[0] - sim.p[0], to[2] - sim.p[2]);
        return flies(sim, to, clamp(far * SLOWS, pace, CROSSES), ground);
    }
    private static FlightInput flies(FlightSim sim, double[] to, double fast, Ground ground) {
        sim.flare = 0;
        double dx = to[0] - sim.p[0], dz = to[2] - sim.p[2], far = Math.hypot(dx, dz), level = Math.hypot(sim.v[0], sim.v[2]);
        double yaw = far < .5 ? yawOf(sim.axes()[2]) : Math.atan2(-dx, -dz);
        double pitch = clamp(Math.atan2((to[1] - sim.p[1]) * 1.4, Math.max(far, 14)), -.5, .7);
        for (double t : AHEAD) {
            double low = sim.p[1] + Math.min(0, sim.v[1]) * t - ground.top(sim.p[0] + sim.v[0] * t, sim.p[2] + sim.v[2] * t);
            if (low < ROOM) pitch = Math.max(pitch, .25 + (ROOM - low) * .06);
        }
        double[] nose = heading(yaw, 0);
        for (double d : ALONG) if (d < far + 6) {
            double rises = ground.top(sim.p[0] + nose[0] * d, sim.p[2] + nose[2] * d) + ROOM - sim.p[1];
            if (rises <= 0) continue;
            if (rises > d * STEEP && level < SLOW) return climbs(sim, yaw); // straight up first, there is no flying over that from here
            pitch = Math.max(pitch, Math.atan2(rises, d));
        }
        pitch = Math.min(pitch, 1);
        sim.most = fast;
        boolean brake = level > fast + 7 && pitch < .3;
        // off its wings where it hung, it gathers way first
        return new FlightInput(yaw, pitch, !brake, brake, sim.hover > .3 || pitch > .35, false, 0, sim.hover > .3 ? clamp((to[1] - sim.p[1]) / 6, -1, 1.4) : 0);
    }
    /** One tick of coming to a place in the open air to stop over it. */
    static FlightInput comes(FlightSim sim, double[] to, Ground ground) {
        double dx = to[0] - sim.p[0], dz = to[2] - sim.p[2], far = Math.hypot(dx, dz);
        if (far > HANGS) return crosses(sim, new double[]{to[0], to[1] + 6, to[2]}, SLOW, ground);
        double high = -1e9;
        for (double d = 0; d < far - 2; d += 3) high = Math.max(high, ground.top(sim.p[0] + dx * d / far, sim.p[2] + dz * d / far));
        if (high + 3 > sim.p[1]) return climbs(sim, far < 1 ? yawOf(sim.axes()[2]) : Math.atan2(-dx, -dz));
        // over whatever stands on the way there, and down once that is behind it
        to = of(to[0], Math.max(to[1], high + 5), to[2]);
        return hangs(sim, to, THREADS);
    }
    /** One tick of coming down beside something it cannot throw itself on: over to it, and straight down there. */
    static FlightInput settles(FlightSim sim, double[] to, double coreUp, Ground ground) {
        double off = Math.hypot(to[0] - sim.p[0], to[2] - sim.p[2]);
        if (off < 5) return WyvernLanding.over(sim, new WyvernLanding.Spot(to[0], to[1], to[2]), coreUp, yawOf(sim.axes()[2]));
        return comes(sim, of(to[0], Math.max(to[1], ground.top(to[0], to[2])) + 8, to[2]), ground);
    }
    /** From so far off, blocks, it comes along on its wings in one place. */
    private static final double HANGS = 26;
    /** On its wings in one place, any way at once: straight to there, and slower the nearer it is. */
    private static FlightInput hangs(FlightSim sim, double[] at, double most) {
        double[] to = mad(at, sim.p, -1);
        double far = len(to), level = Math.hypot(to[0], to[2]), fast = Math.min(most, 2 + far * 1.4), wants = far < 1e-6 ? 0 : fast * level / far, goes = Math.hypot(sim.v[0], sim.v[2]);
        sim.flare = 1;
        boolean on = goes < wants;
        return new FlightInput(level > .8 ? Math.atan2(-to[0], -to[2]) : yawOf(sim.axes()[2]), 0, on, !on, on && wants > 5, false, 0, clamp(far < 1e-6 ? 0 : fast * to[1] / far / 6, -1.4, 1.5));
    }
    /** One tick of barring somebody's way: over to that place, and there on its wings with its face to them. */
    static FlightInput bars(FlightSim sim, double[] at, double[] who, Ground ground) {
        double far = Math.hypot(at[0] - sim.p[0], at[2] - sim.p[2]);
        if (far > HANGS) return crosses(sim, at, SLOW, ground);
        FlightInput in = hangs(sim, of(at[0], Math.max(at[1], ground.top(sim.p[0], sim.p[2]) + ROOM), at[2]), THREADS);
        return far > 5 ? in : new FlightInput(Math.atan2(sim.p[0] - who[0], sim.p[2] - who[2]), 0, false, true, false, false, 0, in.lift());
    }
    /** Round somebody: so far from them and so high over them, always the same way about. Returns the place it makes for. */
    static double[] about(FlightSim sim, double[] who, double wide, double over, double pace) {
        double a = Math.atan2(sim.p[2] - who[2], sim.p[0] - who[0]) + pace / wide * .9;
        return of(who[0] + Math.cos(a) * wide, who[1] + over, who[2] + Math.sin(a) * wide);
    }

    /** Straight up; and where something over it stops that, out from under it, one way after another. */
    static FlightInput climbs(FlightSim sim, double yaw) {
        if (sim.hover < .55 || sim.v[1] > 1.4) return WyvernLanding.climb(sim, yaw);
        sim.flare = 1;
        return new FlightInput(Math.floor(sim.t / 2) * 2.4, 0, true, false, false, false, 0, Math.floor(sim.t / 2) % 3 == 2 ? -1 : .5); // and down again, where it is in a corner
    }

    // ---- between the walls of a nest: on its wings in one place, any way at once

    /** How fast it goes there, blocks a second, and how far ahead of itself along the way it aims. */
    private static final double THREADS = 9, CARROT = 4.5;
    /** Its way through a nest, one way or the other. */
    static final class Thread {
        private final List<double[]> way;
        /** Blocks of it that are behind it, and the ticks since it last got any further. */
        private double done = -1;
        int stuck;
        private final double length, near;
        /** It leads to a bed. */
        final boolean in;

        /** Out along it; or in along it, to over {@code bed}, where one is given. */
        Thread(List<double[]> way, double[] bed) {
            this.way = new ArrayList<>(bed == null ? way : way.reversed());
            if (bed != null) this.way.add(of(bed[0], way.getFirst()[1], bed[2]));
            way = this.way;
            in = bed != null;
            near = bed == null ? 5 : 1.8;
            double all = 0;
            for (int i = 1; i < way.size(); i++) all += len(mad(way.get(i), way.get(i - 1), -1));
            length = all;
        }
        double[] at(double done) {
            for (int i = 1; i < way.size(); i++) {
                double[] a = way.get(i - 1), leg = mad(way.get(i), a, -1);
                double l = len(leg);
                if (done <= l) return mad(a, leg, l < 1e-6 ? 0 : Math.max(done, 0) / l);
                done -= l;
            }
            return way.getLast();
        }
        boolean over(FlightSim sim) { return done > length - 2 && len(mad(way.getLast(), sim.p, -1)) < near; }
        /** One tick of it. */
        FlightInput fly(FlightSim sim) {
            if (done < 0) { // it may begin anywhere on it
                double nearest = Double.MAX_VALUE;
                for (double d = 0; d <= length; d += .5) {
                    double off = len(mad(at(d), sim.p, -1));
                    if (off < nearest) {
                        nearest = off;
                        done = d;
                    }
                }
            }
            // on to whatever part of the next few blocks it is nearest to
            double best = done, least = len(mad(at(done), sim.p, -1));
            for (double d = done + .5; d < Math.min(length, done + 8); d += .5) {
                double off = len(mad(at(d), sim.p, -1));
                if (off < least) {
                    least = off;
                    best = d;
                }
            }
            stuck = best > done + .2 ? 0 : stuck + 1;
            done = best;
            return hangs(sim, at(done + CARROT), THREADS);
        }
    }
}
