package dev.zsskayr.merlins_inferno.client.scene;

import java.util.function.DoubleUnaryOperator;

/** A body that can be in a scene: its joints, its skin, and the moves it knows. */
public abstract class Body {
    public final Skeleton model;
    /** The corners of its faces, four to each, and the bone that each face is of. */
    public final float[] points;
    public final int[] owner;
    /** Whether each face is of something that grows out of it, and whether of something that gives way or lies flat on it: neither takes up room. */
    public final boolean[] grows, soft;
    final Build build;

    protected Body(Skeleton model, float[] points, int[] owner, boolean[] grows, boolean[] soft, Build build) {
        this.model = model;
        this.points = points;
        this.owner = owner;
        this.grows = grows;
        this.soft = soft;
        this.build = build;
    }
    /** How its joints are so many seconds into a move. {@code flip}: as seen in a mirror. The arrays are not to be written to. */
    public abstract double[][] move(String clip, double time, boolean flip);
    /** How far apart the middles of two slices of such bodies may be and still touch, in blocks to one of its size. */
    public double broad() { return 1.6; }
    /** How far its ears hang by themselves, from 0 to 1. */
    public double flop() { return 0; }
    /** Sets a move down on a body of another age. */
    public double[][] fit(double[][] L) { return L; }

    /**
     * How it is put together. {@code holds}: what it stands on, the hind ones first and right before left. {@code limbs}: for each of those the pairs of
     * bones that bend to bring it somewhere, and {@code passes} how often they are gone through. {@code bend} and {@code nape}: the most that a joint of its neck and
     * its head turn from where a move has them; {@code looks}: how much of a look each of them takes; {@code yaw}: how far round it looks at what is so far round;
     * {@code low}: how far down. {@code rears}: the joint about which it gets up on its hind legs, or null. {@code stays}: what never pushes a head away;
     * {@code moves}: what is pushed; {@code gives}: what gives way itself; {@code free}: what a tail need not keep clear of.
     */
    public record Build(String[] neck, String tail, String[] holds, String[][][] limbs, int[] passes, double bend, double nape, double[] looks, DoubleUnaryOperator yaw, double low, String rears,
            String stays, String moves, String gives, String free) {}
}
