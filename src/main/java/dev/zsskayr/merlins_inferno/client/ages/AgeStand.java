package dev.zsskayr.merlins_inferno.client.ages;

import static dev.zsskayr.merlins_inferno.client.ages.Turn.*;

/**
 * An adult's pose set down on the body of another age: its soles where the adult's are for legs of that length, its paws
 * lying as the adult's lie, its belly, its chin and its tail on the ground or off it as the adult's. Every clip there is
 * plays on every age through this, and none slides, floats or sinks.
 */
final class AgeStand {
    private final AgeRig rig;
    private final AgeBody body;
    /** The pose on the body, bone by bone. */
    private final double[][] own;
    // the adult in this pose
    private final double[][] footAt, footTurn;
    private final double[] footLow, tailLow;
    private final double belly, chin;
    /** How far the legs fell short, for the tests. */
    double shortBy;

    /**
     * @param pose for every bone its turn, nine numbers by rows, and the three of its shift, as the clip gives them
     * @param lift 0 with the ground under it, 1 where nothing holds its feet: swimming, leaping, gliding
     */
    static AgeStand of(AgeBody body, double[][] pose, double lift) { return new AgeStand(body, pose, lift); }

    private AgeStand(AgeBody body, double[][] pose, double lift) {
        this.body = body;
        rig = body.rig;
        double[][] m = place(pose, rig.pivot);
        int n = rig.feet.length;
        footAt = new double[n][];
        footTurn = new double[n][];
        footLow = new double[n];
        for (int i = 0; i < n; i++) {
            AgeRig.Foot f = rig.feet[i];
            footAt[i] = at(m[f.end()], rig.pivot[f.end()]);
            footTurn[i] = turnOf(m[f.end()]);
            footLow[i] = lowest(rig.points, m, f.all());
        }
        belly = lowest(rig.points, m, rig.trunk);
        chin = lowest(rig.points, m, rig.head);
        tailLow = new double[rig.tail.length];
        for (int i = 0; i < tailLow.length; i++) tailLow[i] = lowest(rig.points, m, rig.tail[i]);

        own = new double[rig.count][];
        for (int i = 0; i < own.length; i++) {
            double k = i == rig.body || i == rig.root ? body.leg : body.size[i];
            own[i] = pose[i].clone();
            for (int a = 9; a < 12; a++) own[i][a] *= k;
        }
        if (lift < 1) settle(1 - lift);
    }

    /** What the bone was given to be there: as {@code pose}. */
    double[] bone(int i) { return own[i]; }
    double[][] placed() { return place(own, body.pivot); }

    private void settle(double held) {
        double low = lowest(body.points, placed(), rig.trunk), lying = ease((rig.lies - belly) / (rig.lies * .7)) * held;
        if (lying > 0) own[rig.body][10] += (Math.max(belly, 0) * .8 + Math.min(belly, 0) - low) * lying;
        for (int i = 0; i < rig.feet.length; i++) plant(i, held);
        chin(held);
        drag(held);
    }

    private void plant(int i, double held) {
        double w = held * (1 - ease((footLow[i] - rig.free) / rig.free));
        if (w <= 0) return;
        AgeRig.Foot f = rig.feet[i];
        double[] lies = footTurn[i], r = body.pivot[f.end()], r0 = rig.pivot[f.end()], o = new double[12];
        System.arraycopy(lies, 0, o, 0, 3);
        System.arraycopy(lies, 3, o, 4, 3);
        System.arraycopy(lies, 6, o, 8, 3);
        for (int a = 0; a < 3; a++) o[a * 4 + 3] = -(lies[a * 3] * r[0] + lies[a * 3 + 1] * r[1] + lies[a * 3 + 2] * r[2]);
        double sole = under(f.end(), o);
        double[] goal = {r[0] + (footAt[i][0] - r0[0]) * body.leg, footLow[i] * (footLow[i] > 0 ? body.leg : 1) - sole, r[2] + (footAt[i][2] - r0[2]) * body.leg};
        if (w < 1) goal = mix(joint(f.end()), goal, w);
        double[] was = turned(f.end());
        shortBy = Math.max(shortBy, reach(f.up(), f.low(), f.end(), goal));
        turn(f.end(), mul(back(turned(rig.parent[f.end()])), slerp(was, lies, w)));
    }
    /** The lowest of a paw and all that hangs from it, turned as it will lie. */
    private double under(int b, double[] m) {
        double y = lowest(body.points, m, b);
        for (int k : rig.kids[b]) y = Math.min(y, under(k, compose(m, Turn.own(own[k], body.pivot[k]))));
        return y;
    }
    /** Two bones that bend as they do already, until the end of them is there. */
    private double reach(int up, int low, int end, double[] goal) {
        double[] a = joint(up), b = joint(low), c = joint(end), u = sub(a, b), w = sub(c, b), n = cross(u, w), line = sub(goal, a);
        double p = length(u), q = length(w), f = length(n);
        if (f < 1e-6) return 0;
        double want = length(line), far = clamp(want, Math.abs(p - q) * 1.03 + .01, (p + q) * .997);
        swing(low, about(unit(n), Math.acos(clamp((p * p + q * q - far * far) / (2 * p * q), -1, 1)) - Math.atan2(f, dot(u, w))));
        swing(up, Turn.swing(sub(joint(end), a), line));
        return Math.abs(want - far);
    }

    /** A head that lies on the ground lies on it at any size, and none goes through it: the neck gives, and the head stays level. */
    private void chin(double held) {
        double near = rig.near;
        if (chin > near + 6 && lowest(body.points, placed(), rig.head) > 0) return;
        for (int k = 0; k < 4; k++) {
            double low = lowest(body.points, placed(), rig.head), close = ease((near - chin) / near), d = Math.min(chin, 0) + Math.max(0, chin) * body.leg * close - low;
            if (d < 0) d *= close;
            d *= held;
            if (Math.abs(d) < .03) return;
            double[] lies = turned(rig.skull), e = sub(joint(rig.skull), joint(rig.neck[0])), side = unit(new double[]{e[2], 0, -e[0]});
            double angle = clamp(d / Math.max(4, Math.hypot(e[0], e[2])), -.5, .5) / rig.neck.length;
            double[] nod = about(side, -angle);
            for (int b : rig.neck) swing(b, nod);
            turn(rig.skull, mul(back(turned(rig.parent[rig.skull])), lies));
        }
    }

    /** Its tail is carried, or drags, and is never under the ground: all of it from its root first, then what still touches. */
    private void drag(double held) {
        double[][] m = placed();
        double[] first = m[rig.tail[0]], root = at(first, body.pivot[rig.tail[0]]);
        lift(rig.tail[0], rig.tail, 0, sub(joint(rig.tail[rig.tail.length - 1]), root), 1, held);
        for (int i = 0; i < rig.tail.length; i++) {
            int b = rig.tail[i];
            double[] o = placeOne(b), p = body.pivot[b], along = sub(at(o, new double[]{p[0], p[1], p[2] + 1}), at(o, p)), side = side(along);
            double a = lift(b, new int[]{b}, i, along, 12, held);
            if (a != 0 && i + 1 < rig.tail.length) swing(rig.tail[i + 1], about(side, a * .8));
        }
    }
    private static double[] side(double[] e) {
        double h = Math.hypot(e[0], e[2]);
        if (h == 0) h = 1;
        return new double[]{e[2] / h, 0, -e[0] / h};
    }
    private double lift(int b, int[] bones, int from, double[] e, double stiff, double held) {
        double[][] m = placed();
        double[] j = at(m[b], body.pivot[b]);
        double h = Math.hypot(e[0], e[2]);
        if (h == 0) h = 1;
        double[][] ahead = new double[bones.length][], up = new double[bones.length][];
        double[] want = new double[bones.length];
        boolean under = false;
        for (int i = 0; i < bones.length; i++) {
            int[] of = rig.of[bones[i]];
            double[] o = m[bones[i]];
            ahead[i] = new double[of.length];
            up[i] = new double[of.length];
            want[i] = clamp(tailLow[from + i], -.5, 0) - j[1];
            for (int k = 0; k < of.length; k++) {
                double x = body.points[of[k]], y = body.points[of[k] + 1], z = body.points[of[k] + 2];
                ahead[i][k] = ((o[0] * x + o[1] * y + o[2] * z + o[3] - j[0]) * e[0] + (o[8] * x + o[9] * y + o[10] * z + o[11] - j[2]) * e[2]) / h;
                up[i][k] = o[4] * x + o[5] * y + o[6] * z + o[7] - j[1];
                under |= up[i][k] < want[i];
            }
        }
        if (!under) return 0;
        double lo = 0, hi = .6;
        for (int k = 0; k < 24; k++) {
            double p = lo + (hi - lo) * .382, q = lo + (hi - lo) * .618;
            if (cost(p, ahead, up, want, stiff) < cost(q, ahead, up, want, stiff)) hi = q; else lo = p;
        }
        double a = held * (lo + hi) / 2;
        if (a != 0) swing(b, about(side(e), -a));
        return a;
    }
    /** What is left under the ground against how far it has to turn: one answer to that, and it never jumps from one frame to the next. */
    private static double cost(double a, double[][] ahead, double[][] up, double[] want, double stiff) {
        double c = Math.cos(a), n = Math.sin(a), sum = 0;
        for (int i = 0; i < want.length; i++) {
            double y = 1e9;
            for (int k = 0; k < up[i].length; k++) y = Math.min(y, up[i][k] * c + ahead[i][k] * n);
            double d = Math.max(0, want[i] - y);
            sum += d * d;
        }
        return sum + a * a * stiff;
    }

    // ---- bones and where they are

    private double[][] place(double[][] pose, double[][] pivot) {
        double[][] m = new double[rig.count][];
        for (int i = 0; i < m.length; i++) {
            double[] o = Turn.own(pose[i], pivot[i]);
            m[i] = rig.parent[i] < 0 ? o : compose(m[rig.parent[i]], o);
        }
        return m;
    }
    private double[] placeOne(int b) {
        double[] m = Turn.own(own[b], body.pivot[b]);
        for (int p = rig.parent[b]; p >= 0; p = rig.parent[p]) m = compose(Turn.own(own[p], body.pivot[p]), m);
        return m;
    }
    private double[] joint(int b) { return at(placeOne(b), body.pivot[b]); }
    private double[] turned(int b) {
        double[] m = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        for (; b >= 0; b = rig.parent[b]) m = mul(own[b], m);
        return m;
    }
    private void turn(int b, double[] t) { System.arraycopy(t, 0, own[b], 0, 9); }
    /** Turned about its own joint by a turn of the world. */
    private void swing(int b, double[] t) {
        if (t == null) return;
        double[] o = turned(rig.parent[b]);
        turn(b, mul(mul(mul(back(o), t), o), own[b]));
    }

    private double lowest(double[] p, double[][] m, int[] bones) {
        double y = 1e9;
        for (int b : bones) y = Math.min(y, lowest(p, m[b], b));
        return y;
    }
    private double lowest(double[] p, double[][] m, int b) { return lowest(p, m[b], b); }
    private double lowest(double[] p, double[] o, int b) {
        double y = 1e9;
        for (int v : rig.of[b]) y = Math.min(y, o[4] * p[v] + o[5] * p[v + 1] + o[6] * p[v + 2] + o[7]);
        return y;
    }
}
