package dev.zsskayr.merlins_inferno.entity.cinder;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

import java.util.function.DoubleSupplier;

/**
 * How deep under the lava's surface the Cinder swims. Roaming, it wanders between the depths: long
 * dives out of sight, now and then a stretch along the surface with its spine breaking through.
 * Shallow lava (rivers, pools) keeps it up; prey draws it up as it closes in; a retreat sends it down.
 * The depth eases toward each new choice, so every change reads as a slow dive or a rise.
 */
public final class CinderDepth {
    private double now = CRUISE_DEPTH, velocity, roam = CRUISE_DEPTH;
    private int hold;

    /**
     * @param room   lava below the surface at the goal, in blocks
     * @param prey   horizontal distance to the prey, or NaN with none
     * @return the depth below the surface to swim at this tick
     */
    public double tick(double room, double prey, boolean retreat, DoubleSupplier random) {
        double limit = Math.max(CRUISE_DEPTH, room - DEPTH_FLOOR_CLEARANCE);
        if (--hold <= 0) {
            hold = DEPTH_HOLD_MIN + (int)(random.getAsDouble() * DEPTH_HOLD_EXTRA);
            roam = random.getAsDouble() < DEPTH_SURFACE_CHANCE ? CRUISE_DEPTH
                    : DIVE_MIN + random.getAsDouble() * (DIVE_MAX - DIVE_MIN);
        }
        double goal;
        if (retreat) goal = RETREAT_DEPTH;
        else if (!Double.isNaN(prey)) {
            // Far off it stalks deep; inside the closing range it rises to strike from just below the surface.
            double close = smooth((STALK_FAR - prey) / (STALK_FAR - STALK_NEAR));
            goal = STALK_DEPTH + (CRUISE_DEPTH - STALK_DEPTH) * close;
        } else goal = roam;
        goal = Math.min(goal, limit);
        // Critically damped approach with a capped rate: dives start and end softly.
        double accel = (goal - now) * DEPTH_STIFFNESS - velocity * 2 * Math.sqrt(DEPTH_STIFFNESS);
        velocity = Math.max(-DEPTH_RATE, Math.min(DEPTH_RATE, velocity + accel));
        now += velocity;
        // The floor wins at once: never pressed into the bottom of a shallowing river.
        if (now > limit) { now = limit; velocity = Math.min(velocity, 0); }
        return now;
    }

    public double depth() { return now; }

    /** Starts at the surface again (spawn, leaving land). */
    public void reset() { now = CRUISE_DEPTH; velocity = 0; hold = 0; }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
