package dev.zsskayr.merlins_inferno.client.combat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Solid shapes of plain light, for a render type that takes only a position and a colour and shows one side of a face.
 * Every face is turned outwards from the middle of its shape, so a shape may be described without minding its winding.
 */
public final class LightPainter {
    public static final float[] GOLD = {1f, .84f, .45f}, WHITE = {1f, .98f, .9f};

    private final Matrix4f pose;
    private final VertexConsumer out;

    public LightPainter(Matrix4f pose, VertexConsumer out) {
        this.pose = pose;
        this.out = out;
    }

    private void vertex(Vector3f p, float[] c, float alpha) {
        this.out.addVertex(this.pose, p.x, p.y, p.z).setColor(c[0], c[1], c[2], Math.clamp(alpha, 0, 1));
    }

    /** A face seen from outside the shape whose middle is {@code centre}; {@code c} and {@code d} may be the same point. */
    public void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f centre, float[] colour, float alphaAB, float alphaCD) {
        Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
        Vector3f middle = new Vector3f(a).add(b).add(c).add(d).mul(.25f).sub(centre);
        if (normal.dot(middle) >= 0) {
            vertex(a, colour, alphaAB);
            vertex(b, colour, alphaAB);
            vertex(c, colour, alphaCD);
            vertex(d, colour, alphaCD);
        } else {
            vertex(b, colour, alphaAB);
            vertex(a, colour, alphaAB);
            vertex(d, colour, alphaCD);
            vertex(c, colour, alphaCD);
        }
    }

    /**
     * A four-sided spindle between {@code tail} and {@code tip} on the axis through {@code at} along {@code axis}, at its
     * widest ({@code half}) a share {@code waist} of the way along. {@code side} and {@code up} are the two directions
     * across it.
     */
    public void spindle(Vector3f at, Vector3f axis, Vector3f side, Vector3f up, float tail, float tip, float waist, float half, float[] colour, float alpha) {
        Vector3f back = new Vector3f(axis).mul(tail).add(at), front = new Vector3f(axis).mul(tip).add(at);
        Vector3f middle = new Vector3f(axis).mul(tail + (tip - tail) * waist).add(at);
        Vector3f[] ring = {
                new Vector3f(side).mul(half).add(middle), new Vector3f(up).mul(half).add(middle),
                new Vector3f(side).mul(-half).add(middle), new Vector3f(up).mul(-half).add(middle)};
        for (int i = 0; i < 4; i++) {
            Vector3f a = ring[i], b = ring[(i + 1) % 4];
            face(a, b, front, front, middle, colour, alpha, alpha);
            face(a, b, back, back, middle, colour, alpha, alpha);
        }
    }

    /** A shaft from {@code from} to {@code to}, {@code radius} thick; its ends are left open. */
    public void shaft(Vector3f from, Vector3f to, float radius, int sides, float[] colour, float alphaFrom, float alphaTo) {
        Vector3f axis = new Vector3f(to).sub(from);
        if (axis.lengthSquared() < 1e-6f) return;
        axis.normalize();
        Vector3f side = Math.abs(axis.y) > .95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        side = new Vector3f(axis).cross(side).normalize();
        Vector3f up = new Vector3f(axis).cross(side).normalize();
        Vector3f middle = new Vector3f(from).add(to).mul(.5f);
        Vector3f previous = null;
        for (int i = 0; i <= sides; i++) {
            double angle = Math.PI * 2 * i / sides;
            Vector3f rim = new Vector3f(side).mul((float) Math.cos(angle) * radius).add(new Vector3f(up).mul((float) Math.sin(angle) * radius));
            if (previous != null) {
                face(new Vector3f(from).add(previous), new Vector3f(from).add(rim), new Vector3f(to).add(rim), new Vector3f(to).add(previous),
                        middle, colour, alphaFrom, alphaTo);
            }
            previous = rim;
        }
    }

    /** A ball of light, as a spindle as wide as it is long, turned by {@code spin} degrees about the vertical. */
    public void star(Vector3f at, float radius, float spin, float[] colour, float alpha) {
        float r = (float) Math.toRadians(spin);
        Vector3f side = new Vector3f((float) Math.cos(r), 0, (float) Math.sin(r)), across = new Vector3f(-side.z, 0, side.x);
        spindle(at, new Vector3f(0, 1, 0), side, across, -radius, radius, .5f, radius, colour, alpha);
    }
}
