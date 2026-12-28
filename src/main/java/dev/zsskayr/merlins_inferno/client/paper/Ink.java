package dev.zsskayr.merlins_inferno.client.paper;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * A pen for shapes finer than a unit of the sheet, their edges softened. It draws where the pose stood when it was taken
 * up, and must be put down (nothing else drawn meanwhile) before anything of another kind is.
 */
public final class Ink {
    private final Matrix4f at;
    private final VertexConsumer to;
    private final float opacity;

    public Ink(GuiGraphics g, float opacity) {
        this.opacity = opacity;
        at = new Matrix4f(g.pose().last().pose());
        to = g.bufferSource().getBuffer(RenderType.gui());
    }

    private void point(float x, float y, int color) { to.addVertex(at, x, y, 0).setColor(color & 0xffffff | Math.round((color >>> 24) * opacity) << 24); }

    /** Counted against the clock, as the game's own rectangles are; the other way round it is not seen. */
    public void quad(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
        point(x0, y0, c0);
        point(x1, y1, c1);
        point(x2, y2, c2);
        point(x3, y3, c3);
    }

    /** An upright box, finer than the sheet's unit if need be. */
    public void box(float x, float y, float w, float h, int color) { if (w > 0 && h > 0) quad(x, y, color, x, y + h, color, x + w, y + h, color, x + w, y, color); }

    /** A line half as wide as {@code r} says on each side, and {@code soft} more in which it fades. */
    public void strip(float x0, float y0, float x1, float y1, float r, float soft, int color) {
        float dx = x1 - x0, dy = y1 - y0, long_ = (float) Math.sqrt(dx * dx + dy * dy);
        if (long_ < 1e-4F) return;
        float nx = -dy / long_, ny = dx / long_, o = r + soft;
        int none = color & 0xffffff;
        quad(x0 - nx * r, y0 - ny * r, color, x0 + nx * r, y0 + ny * r, color, x1 + nx * r, y1 + ny * r, color, x1 - nx * r, y1 - ny * r, color);
        if (soft <= 0) return;
        quad(x0 - nx * o, y0 - ny * o, none, x0 - nx * r, y0 - ny * r, color, x1 - nx * r, y1 - ny * r, color, x1 - nx * o, y1 - ny * o, none);
        quad(x0 + nx * r, y0 + ny * r, color, x0 + nx * o, y0 + ny * o, none, x1 + nx * o, y1 + ny * o, none, x1 + nx * r, y1 + ny * r, color);
    }

    public void disc(float x, float y, float r, int color) {
        band(x, y, 1, 1, r, color, 0, color, 24, 1);
        band(x, y, 1, 1, r + .3F, color & 0xffffff, r, color, 24, 1);
    }

    /** A share of a ring as thick as {@code w}, from its top on with the clock, {@code r} at its outer edge. */
    public void ring(float x, float y, float r, float w, float share, int color) {
        if (share <= 0) return;
        int none = color & 0xffffff, parts = Math.max(24, Math.round(r));
        band(x, y, 1, 1, r + .2F, none, r, color, parts, share);
        band(x, y, 1, 1, r, color, r - w, color, parts, share);
        band(x, y, 1, 1, r - w, color, r - w - .2F, none, parts, share);
    }

    /** A piece of a ring from one angle on to another, in degrees with the clock from the right, {@code r} at its outer edge. */
    public void bow(float x, float y, float r, float w, float from, float to, int color) {
        if (to <= from) return;
        int none = color & 0xffffff, parts = Math.max(1, (int) Math.ceil((to - from) / 4));
        float[] edge = {r + .15F, r, r - w, r - w - .15F};
        int[] is = {none, color, color, none};
        for (int i = 0; i < parts; i++) {
            double a = Math.toRadians(from + (to - from) * i / parts), b = Math.toRadians(from + (to - from) * (i + 1) / parts);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
            for (int k = 0; k < 3; k++) quad(x + edge[k] * ca, y + edge[k] * sa, is[k], x + edge[k + 1] * ca, y + edge[k + 1] * sa, is[k + 1],
                    x + edge[k + 1] * cb, y + edge[k + 1] * sb, is[k + 1], x + edge[k] * cb, y + edge[k] * sb, is[k]);
        }
    }

    /** A soft light, gone at {@code rx, ry} from its middle. */
    public void glow(float x, float y, float rx, float ry, int color) {
        float[] far = {0, .3F, .55F, .8F, 1}, strong = {1, .78F, .38F, .1F, 0};
        for (int i = 1; i < far.length; i++) band(x, y, rx, ry, far[i], part(color, strong[i]), far[i - 1], part(color, strong[i - 1]), 32, 1);
    }
    private static int part(int color, float share) { return color & 0xffffff | Math.round((color >>> 24) * share) << 24; }

    private void band(float x, float y, float rx, float ry, float outer, int out, float inner, int in, int parts, float share) {
        int n = Math.max(1, (int) Math.ceil(parts * share));
        for (int i = 0; i < n; i++) {
            double a = share * i / n * 2 * Math.PI - Math.PI / 2, b = share * (i + 1) / n * 2 * Math.PI - Math.PI / 2;
            float ca = (float) Math.cos(a) * rx, sa = (float) Math.sin(a) * ry, cb = (float) Math.cos(b) * rx, sb = (float) Math.sin(b) * ry;
            quad(x + outer * ca, y + outer * sa, out, x + inner * ca, y + inner * sa, in, x + inner * cb, y + inner * sb, in, x + outer * cb, y + outer * sb, out);
        }
    }
}
