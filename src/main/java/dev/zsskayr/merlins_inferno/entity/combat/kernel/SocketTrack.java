package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import net.minecraft.world.phys.Vec3;

/**
 * Where a limb's end is during a move, in body-local blocks (right, up, forward), keyed by the move's tick. The server
 * sweeps its contact volumes along this; the drawn limb follows the same clip, so the blow lands where it is seen.
 * Between keys the point moves in a straight line; before the first and after the last it holds.
 */
public final class SocketTrack {
    private final double[] ticks;
    private final Vec3[] points;

    private SocketTrack(double[] ticks, Vec3[] points) {
        this.ticks = ticks;
        this.points = points;
    }

    /** Keys as {@code tick, right, up, forward} quadruples, in rising tick order. */
    public static SocketTrack of(double... keys) {
        if (keys.length == 0 || keys.length % 4 != 0) throw new IllegalArgumentException("keys come in fours");
        int n = keys.length / 4;
        double[] ticks = new double[n];
        Vec3[] points = new Vec3[n];
        for (int i = 0; i < n; i++) {
            ticks[i] = keys[i * 4];
            points[i] = new Vec3(keys[i * 4 + 1], keys[i * 4 + 2], keys[i * 4 + 3]);
            if (i > 0 && ticks[i] <= ticks[i - 1]) throw new IllegalArgumentException("ticks must rise");
        }
        return new SocketTrack(ticks, points);
    }

    public Vec3 at(double tick) {
        if (tick <= ticks[0]) return points[0];
        int last = ticks.length - 1;
        if (tick >= ticks[last]) return points[last];
        int i = 1;
        while (ticks[i] < tick) i++;
        double t = (tick - ticks[i - 1]) / (ticks[i] - ticks[i - 1]);
        return points[i - 1].lerp(points[i], t);
    }

    /** The same motion on the other side of the body. */
    public SocketTrack mirrored() {
        Vec3[] flipped = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) flipped[i] = new Vec3(-points[i].x, points[i].y, points[i].z);
        return new SocketTrack(ticks.clone(), flipped);
    }

    /** The farthest the socket gets from the body's axis, for search boxes. */
    public double reach() {
        double reach = 0;
        for (Vec3 p : points) reach = Math.max(reach, Math.hypot(p.x, p.z));
        return reach;
    }
}
