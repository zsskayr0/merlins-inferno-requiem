package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.network.BondLinePayload.Dot;
import dev.zsskayr.merlins_inferno.network.BondLinePayload.Line;
import java.util.ArrayList;
import java.util.List;

/**
 * The bond through the days as a line of ink that fades downwards, with a dot where it stands now and a broken line at the
 * next stage. All of it is green when it has gained of late and red when it has lost, and by how much is written beside it.
 */
final class BondGraph {
    private static final int PAPER = 0xffecddc0, LEAD = 0xffbaa88c, NEXT = 0xff968064;
    /** From the first day to the last one, on the sheet; the days until the line has all of that width; from its foot to its top. */
    private static final int LEFT = 67, RIGHT = 133, FULL = 16;
    private static final float LOW = 14.5F, HIGH = 2.5F;

    private final Ink pen;
    private BondGraph(ProfileArt a) { pen = new Ink(a.g, a.opacity); }

    /** {@code stage}: the one it is at, counted from 0; {@code line}: null until it has come, or where there is none. */
    static void draw(ProfileArt a, int top, int stage, Line line, int edge) {
        int lately = line == null ? 0 : line.lately(), ink = lately > 0 ? GREEN : lately < 0 ? RED : INK;
        a.g.flush();
        var art = new BondGraph(a);
        art.pen.strip(LEFT - 1.5F, top + LOW, RIGHT + 2, top + LOW, .2F, 0, LEAD);
        float next = y(top, Math.min(5, stage + 1));
        for (float x = LEFT; x < RIGHT + 2; x += 2.8F) art.pen.strip(x, next, Math.min(RIGHT + 2, x + 1.7F), next, .21F, 0, NEXT);
        if (line != null && !line.dots().isEmpty()) art.line(top, line.dots(), ink);
        a.g.flush();
        if (lately != 0) a.right((lately > 0 ? "+" : "") + lately, edge, top + 3, 11, ink, false, 18);
    }
    private static float y(int top, float height) { return top + LOW - (LOW - HIGH) * height / 5; }

    private void line(int top, List<Dot> days, int ink) {
        float span = Math.max(FULL, days.getLast().day()), wide = RIGHT - LEFT;
        List<float[]> points = new ArrayList<>();
        for (Dot p : curve(days, span / wide / 2)) points.add(new float[]{LEFT + p.day() * wide / span, y(top, p.height())});
        float foot = top + LOW, highest = foot - 7;
        for (float[] p : points) highest = Math.min(highest, p[1]);
        for (int i = 1; i < points.size(); i++) {
            float[] p = points.get(i - 1), q = points.get(i);
            pen.quad(p[0], p[1], wash(ink, p[1], foot, highest), p[0], foot, ink & 0xffffff, q[0], foot, ink & 0xffffff, q[0], q[1], wash(ink, q[1], foot, highest));
        }
        for (int i = 1; i < points.size(); i++) pen.strip(points.get(i - 1)[0], points.get(i - 1)[1], points.get(i)[0], points.get(i)[1], .3F, .25F, ink);
        float[] now = points.getLast();
        if (days.getLast().height() >= 4.99F) for (int i = 0; i < 12; i++) {
            double turn = i * Math.PI / 6;
            float c = (float) Math.cos(turn), s = (float) Math.sin(turn);
            pen.strip(now[0] + 3.6F * c, now[1] + 3.6F * s, now[0] + 4.9F * c, now[1] + 4.9F * s, .15F, .15F, ink);
        }
        pen.disc(now[0], now[1], 2.75F, PAPER);
        pen.disc(now[0], now[1], 2, ink);
    }
    private static int wash(int ink, float y, float foot, float highest) {
        return ink & 0xffffff | (int) (170 * Math.pow(Math.clamp((foot - y) / (foot - highest), 0, 1), 1.15)) << 24;
    }

    /** Through every day, and never over or under what it was; {@code step}: days between two of its points. */
    static List<Dot> curve(List<Dot> v, float step) {
        int n = v.size();
        if (n < 2) return v;
        float[] slope = new float[n - 1], m = new float[n];
        for (int i = 0; i < n - 1; i++) slope[i] = (v.get(i + 1).height() - v.get(i).height()) / Math.max(.01F, v.get(i + 1).day() - v.get(i).day());
        m[0] = slope[0];
        m[n - 1] = slope[n - 2];
        for (int i = 1; i < n - 1; i++) m[i] = slope[i - 1] * slope[i] <= 0 ? 0 : 2 * slope[i - 1] * slope[i] / (slope[i - 1] + slope[i]);
        List<Dot> out = new ArrayList<>();
        for (int i = 0; i < n - 1; i++) {
            Dot a = v.get(i), b = v.get(i + 1);
            float wide = Math.max(.01F, b.day() - a.day());
            int parts = Math.clamp((int) Math.ceil(wide / step), 1, 48);
            for (int k = 0; k < parts; k++) {
                float t = k / (float) parts, t2 = t * t, t3 = t2 * t;
                out.add(new Dot(a.day() + wide * t, (2 * t3 - 3 * t2 + 1) * a.height() + (t3 - 2 * t2 + t) * wide * m[i] + (3 * t2 - 2 * t3) * b.height() + (t3 - t2) * wide * m[i + 1]));
            }
        }
        out.add(v.getLast());
        return out;
    }
}
