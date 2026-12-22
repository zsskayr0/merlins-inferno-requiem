package dev.zsskayr.merlins_inferno.client.combat.clip;

/**
 * What is done to a pose once a clip has been sampled into it: fading from the pose before, laying a small reaction on
 * top, turning a head towards what it looks at. Poses are the flat arrays of {@link Skeleton}.
 */
public final class Poses {
    private Poses() {
    }

    /** The shortest way round from one angle to another, in degrees. */
    private static float turn(float from, float to) {
        float d = (to - from) % 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }

    /** {@code out} becomes {@code from} at 0 and {@code to} at 1; angles go the short way round. */
    public static void blend(float[] from, float[] to, float weight, float[] out) {
        if (weight >= 1) {
            System.arraycopy(to, 0, out, 0, to.length);
            return;
        }
        for (int i = 0; i < out.length; i++) {
            boolean angle = i % Skeleton.CHANNELS < 3;
            out[i] = from[i] + (angle ? turn(from[i], to[i]) : to[i] - from[i]) * weight;
        }
    }

    /** 0 to 1 with no jolt at either end. */
    public static float ease(float t) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        return t * t * (3 - 2 * t);
    }

    /** Lays {@code clip} at {@code tick} on top of {@code pose}: what it keys is added, not written. */
    public static void add(ClipSet.Clip clip, float tick, float weight, float[] pose, float[] scratch) {
        java.util.Arrays.fill(scratch, 0);
        clip.sample(tick, scratch);
        for (int i = 0; i < pose.length; i++) pose[i] += scratch[i] * weight;
    }

    /**
     * Turns {@code bone} by so many degrees over whatever the clip left it at: {@code yaw} to its right, {@code pitch}
     * downwards, the way an entity's own head angles run.
     */
    public static void look(float[] pose, int bone, float yaw, float pitch) {
        if (bone < 0) return;
        pose[bone * Skeleton.CHANNELS] += pitch;
        pose[bone * Skeleton.CHANNELS + 1] += yaw;
    }
}
