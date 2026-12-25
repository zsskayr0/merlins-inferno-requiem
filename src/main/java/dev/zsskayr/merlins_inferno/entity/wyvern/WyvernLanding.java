package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;

/** Where a wyvern comes down: on level ground with room for all four corners of it, and never into the hole that happens to be under it. */
final class WyvernLanding {
    interface Ground {
        double top(double x, double z);
        /** It can be stood on, and is not water. */
        boolean bears(double x, double z);
    }
    record Spot(double x, double y, double z) {}
    /** How far from the place it is bound for it looks, in blocks, how uneven a ground it puts up with if there is better and if there is not, and how much higher or lower. */
    private static final double SEEKS = 17, LEVEL = 1.1, ROUGH = 2.1, HIGHER = 7;
    /** Its feet and the root of its tail, from its middle. */
    private static final double ROOM = 2.8;
    /** So near over a spot it goes straight down on it; until then it comes along so high over it, and hanging no faster than this. */
    static final double OVER = 2.5, HIGH = 5, CREEPS = 13;
    /** Blocks a second it loses in one on its spread wings, and how gently it sets down, in shares of its slowest lift. */
    private static final double BRAKES = 15, SOFT = .5;
    /** Walls this near on all sides shut it in, blocks. */
    static final double BOXED = 9;
    /** How much rather it comes down level with whoever it comes to than a block higher or lower, in blocks of way. */
    private static final double KEEPS_LEVEL = 4;
    private WyvernLanding() {}

    /** Straight up on its wings, out of a hole there is no flying out of. */
    static FlightInput climb(FlightSim sim, double yaw) {
        sim.flare = 1;
        return new FlightInput(yaw, 0, false, true, false, false, 0, 1.7);
    }

    /** The nearest good spot to {@code from} about {@code to}, whose ground is at {@code level}, and no nearer to that than {@code least}; null with none. */
    static Spot find(Ground ground, double[] from, double[] to, double level, double least, double size) {
        var all = new ArrayList<double[]>();
        double near = Math.hypot(from[0] - to[0], from[2] - to[2]);
        if (near >= least && near <= SEEKS) all.add(new double[]{from[0], from[2]});
        for (double r = least; r <= SEEKS; r += 2.5) for (int i = 0, n = r < 1 ? 1 : 16; i < n; i++) all.add(new double[]{to[0] + Math.cos(i * TAU / n) * r, to[2] + Math.sin(i * TAU / n) * r});
        var tops = new HashMap<double[], Double>();
        for (double[] at : all) tops.put(at, ground.top(at[0], at[1]));
        all.sort(Comparator.comparingDouble(at -> Math.hypot(at[0] - from[0], at[1] - from[2]) + .5 * Math.hypot(at[0] - to[0], at[1] - to[2]) + KEEPS_LEVEL * Math.max(0, Math.abs(tops.get(at) - level) - 1)));
        Spot rough = null;
        for (double[] at : all) {
            double top = tops.get(at), low = top, high = top;
            if (Math.abs(top - level) > HIGHER) continue;
            for (int i = 0; i < 8 && high - low <= ROUGH; i++) {
                double a = i * TAU / 8, r = ROOM * size, there = ground.top(at[0] + Math.cos(a) * r, at[1] + Math.sin(a) * r);
                low = Math.min(low, there);
                high = Math.max(high, there);
            }
            if (high - low > ROUGH || high - low > LEVEL && rough != null || !ground.bears(at[0], at[1])) continue;
            var spot = new Spot(at[0], top, at[1]);
            if (high - low <= LEVEL) return spot;
            rough = spot;
        }
        return rough;
    }

    /**
     * The whole way down to a spot, from as far as it was seen: straight at it on its wings, braking so as to stop over it, and
     * sinking all the while. {@code stands}: how high its middle is when it stands.
     */
    static FlightInput over(FlightSim sim, Spot spot, double stands, double yaw) {
        double dx = spot.x - sim.p[0], dz = spot.z - sim.p[2], far = Math.hypot(dx, dz), low = sim.p[1] - spot.y - stands, level = Math.hypot(sim.v[0], sim.v[2]);
        double line = Math.atan2(-dx, -dz), sinks = -clamp(SOFT + (low + sim.v[1] * .3) / 6, SOFT, 2.6);
        sim.flare = sim.hover < .5 && far >= OVER ? 0 : 1;
        if (far < OVER) return new FlightInput(yaw, 0, false, true, false, false, 0, sinks);
        if (sim.hover < .5) {
            double stops = level * level / (2 * BRAKES) + level * .2;
            if (far > stops + 3 && level > 9) return new FlightInput(line, clamp(Math.atan2(HIGH - low, Math.max(far - stops, 4)), -.95, .5), true, false, false, false, 0, 0);
            sim.flare = 1; // its wings thrown open against the air
            return new FlightInput(line, 0, false, true, false, false, 0, clamp((HIGH - low) / 4, -2.6, 1));
        }
        // on its wings in one place now: it goes any way at once, whichever way it looks
        boolean on = level < Math.min(CREEPS, 1.5 + far * 1.1);
        return new FlightInput(line, 0, on, !on, on, false, 0, clamp((Math.min(HIGH, far * .5) - low) / 3, -2.6, 1.5));
    }
}
