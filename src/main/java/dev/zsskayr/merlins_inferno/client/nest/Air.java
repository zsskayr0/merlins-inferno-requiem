package dev.zsskayr.merlins_inferno.client.nest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Small flat pictures out of one sheet, gathered before they are drawn: those lit by the world, and those that are mere light. */
final class Air {
    enum Picture { SQUARE, EMBER, LEAF, LEAF2, PETAL, FLAKE, GLINT, CURTAIN, GLOW }
    /** To a corner: its place, where on the sheet, and its colour. */
    static final int SIZE = 8;
    float[] all = new float[SIZE * 4 * 256];
    int length;
    /** What is to the right of whoever looks, and what is over them. */
    double[] x = {1, 0, 0}, y = {0, 1, 0};

    void clear() { length = 0; }
    int faces() { return length / SIZE / 4; }

    /** {@code c} times {@code a}: light is dimmed by its colour. */
    void corner(double px, double py, double pz, double u, double v, double[] c, double a) {
        if (all.length < length + SIZE) all = Arrays.copyOf(all, all.length * 2);
        all[length++] = (float) px;
        all[length++] = (float) py;
        all[length++] = (float) pz;
        all[length++] = (float) u;
        all[length++] = (float) v;
        for (int i = 0; i < 3; i++) all[length++] = (float) Math.clamp(c[i] * a, 0, 1);
    }
    private void card(double px, double py, double pz, double ax, double ay, double az, double bx, double by, double bz, Picture what, double[] c, double a) {
        boolean glow = what == Picture.GLOW;
        double u = glow ? .5 : what.ordinal() / 16.0, w = glow ? .5 : 1 / 16.0, h = glow ? 1 : .125, in = w * .01;
        corner(px - ax + bx, py - ay + by, pz - az + bz, u + in, 0, c, a);
        corner(px - ax - bx, py - ay - by, pz - az - bz, u + in, h, c, a);
        corner(px + ax - bx, py + ay - by, pz + az - bz, u + w - in, h, c, a);
        corner(px + ax + bx, py + ay + by, pz + az + bz, u + w - in, 0, c, a);
    }
    /** Turned to whoever looks. */
    void dot(double px, double py, double pz, double size, Picture what, double[] colour, double a) { dot(px, py, pz, size, what, colour, a, 0); }
    void dot(double px, double py, double pz, double size, Picture what, double[] colour, double a, double roll) {
        if (size <= 0 || a <= .004) return;
        double c = Math.cos(roll) * size / 2, s = Math.sin(roll) * size / 2;
        card(px, py, pz, x[0] * c + y[0] * s, x[1] * c + y[1] * s, x[2] * c + y[2] * s, y[0] * c - x[0] * s, y[1] * c - x[1] * s, y[2] * c - x[2] * s, what, colour, a);
    }
    /** Tumbling, as a leaf does. */
    void flat(double px, double py, double pz, double size, Picture what, double[] colour, double yaw, double tip) {
        if (size <= 0) return;
        double c = Math.cos(yaw) * size / 2, s = Math.sin(yaw) * size / 2;
        card(px, py, pz, c, Math.sin(tip * 1.3) * size * .2, s, -s * Math.cos(tip), Math.sin(tip) * size / 2, c * Math.cos(tip), what, colour, 1);
    }
    /** A side of a block that glows. */
    void side(double[] a, double[] b, double[] c, double[] d, double[] colour, double k) {
        double u = .5 / 16, v = .06;
        corner(a[0], a[1], a[2], u, v, colour, k);
        corner(b[0], b[1], b[2], u, v, colour, k);
        corner(c[0], c[1], c[2], u, v, colour, k);
        corner(d[0], d[1], d[2], u, v, colour, k);
    }

    void draw(VertexConsumer to, PoseStack.Pose at, int light) {
        for (int i = 0; i < length; i += SIZE) to.addVertex(at, all[i], all[i + 1], all[i + 2]).setColor(all[i + 5], all[i + 6], all[i + 7], 1).setUv(all[i + 3], all[i + 4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
    }
}
