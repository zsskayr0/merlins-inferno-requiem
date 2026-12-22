package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import java.util.Map;

/**
 * Which clip Mikha'el's body plays when no move owns it, and how fast: the locomotion half of his animation, kept as
 * plain numbers so it can be held to the clip table without a client. Speeds are blocks a second, taken from the
 * entity's own motion in the body's frame (forward, to the right, up).
 */
public final class MikhaelClips {
    private MikhaelClips() {
    }

    /** The prefix every clip of his file carries. */
    public static final String PREFIX = "animation.mikhael.";

    /** A clip, and the blocks a second one cycle of it is authored for (0 when its pace is not tied to the ground). */
    public record Gait(String clip, double reference) {
        /** How much faster or slower than authored a cycle must play for the feet not to slide. */
        public double tempo(double speed) {
            return reference <= 0 ? 1 : Math.clamp(speed / reference, .6, 1.6);
        }
    }

    /** Ticks into a clip at which it assumes the ground; until the body has landed the pose before it is held. */
    public static final Map<String, Integer> GROUND_TICK = Map.of("stagger", 7, "landing", 3, "landing_heavy", 6, "death", 27);

    /** Below this he is standing (blocks a second). */
    public static final double STILL = .35;
    /** Degrees a tick of body turning that count as turning on the spot. */
    public static final double TURNING = 1.5;

    public static Gait locomotion(boolean air, boolean fighting, double forward, double right, double up, double turn) {
        double flat = Math.hypot(forward, right);
        if (air) return flying(fighting, forward, right, up, flat);
        if (flat < STILL) {
            if (Math.abs(turn) >= TURNING) return new Gait(turn < 0 ? "turn_left" : "turn_right", 0);
            return new Gait(fighting ? "combat_idle" : "ground_idle", 0);
        }
        if (Math.abs(right) > Math.abs(forward) * 1.2) return new Gait(right < 0 ? "strafe_left" : "strafe_right", 3);
        if (forward < 0) return new Gait("walk_backward", 2.6);
        if (flat > 5.7) return new Gait("sprint", 6.3);
        if (flat > 4.6) return new Gait("run", 5.2);
        return new Gait("walk", 4);
    }

    private static Gait flying(boolean fighting, double forward, double right, double up, double flat) {
        if (flat < STILL * 2) {
            if (up > 1) return new Gait("hover_ascend", 0);
            if (up < -1) return new Gait("hover_descend", 0);
            return new Gait(fighting ? "combat_idle_air" : "hover_idle", 0);
        }
        if (Math.abs(right) > Math.abs(forward) * 1.2) return new Gait(right < 0 ? "flight_strafe_left" : "flight_strafe_right", 0);
        if (forward < 0) return new Gait("flight_backward", 0);
        return new Gait("fly_forward", 7);
    }
}
