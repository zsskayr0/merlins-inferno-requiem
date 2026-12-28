package dev.zsskayr.merlins_inferno.client.scene;

import static dev.zsskayr.merlins_inferno.client.scene.Skeleton.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.clamp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.lerp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.mad;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.mix;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.scale;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.smooth;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.wrap;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Land;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * One body in a scene: how it is posed for a moment of a {@link Take}. Its feet find the ground of the scene, its tail lies over what is
 * under it and its neck brings its head to things, no joint further than it goes. Everything is in the model's units and its own space, nose to -Z,
 * unless it says otherwise; a moment's place and heading put that into the scene.
 */
final class Actor {
    final Body of;
    final Skeleton model;
    private final Body.Build build;
    /** Blocks to one of its units, and how long it is in blocks. */
    final double k, length;
    final int head;
    private final int jaw, body;
    private final int[] neck, tail, holds = new int[4], line;
    private final int[][][] limbs = new int[4][][];
    /** The joints that are bent to reach, to look and to lie over the ground: the neck, the head and the tail. */
    final int[] bends;
    private final double[] tip, chin, brow, cheek;
    /** Corners of its head and jaw that are under its eyes; and of all that hangs on its head, each after its bone. */
    private final double[][] under, low;
    /** Where it has its feet and hands when it stands. */
    final double[][] stands = new double[4][];
    /** How far each joint of the tail has something hanging under it, and how far the end of it spreads aside and back. */
    private final double[] hangs;
    private double fanX, fanZ;

    /** {@code modelled}: how long it is as it was modelled, in blocks. */
    Actor(Body of, double size, double modelled) {
        this.of = of;
        model = of.model;
        build = of.build;
        k = size / 16;
        length = modelled * size;
        head = model.bone("head");
        jaw = model.bone("jaw");
        body = model.bone("body");
        neck = Arrays.stream(build.neck()).mapToInt(model::bone).toArray();
        int joints = 1;
        while (model.jointed("tail_" + (joints + 1))) joints++;
        tail = new int[joints];
        for (int i = 0; i < joints; i++) tail[i] = model.bone(i == 0 ? build.tail() : "tail_" + (i + 1));
        for (int i = 0; i < 4; i++) {
            holds[i] = model.bone(build.holds()[i]);
            limbs[i] = Arrays.stream(build.limbs()[i]).map(pair -> new int[]{model.bone(pair[0]), model.bone(pair[1])}).toArray(int[][]::new);
        }
        bends = IntStream.concat(IntStream.concat(IntStream.of(neck), IntStream.of(head)), IntStream.of(tail)).toArray();

        Set<Integer> on = new HashSet<>();
        for (int b = head; b >= 0; b = model.parent[b]) on.add(b);
        boolean[] onHead = new boolean[model.names.length];
        for (int b = head; b < onHead.length; b++) if (b == head || model.parent[b] >= 0 && onHead[model.parent[b]]) {
            onHead[b] = true;
            on.add(b);
        }
        line = on.stream().mapToInt(i -> i).sorted().toArray();

        double[] p = model.pivot[head];
        double z = 1e9, y = 0, lowest = 1e9, wide = 0;
        List<double[]> beneath = new ArrayList<>(), all = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int q = 0; q < of.owner.length; q++) {
            int b = of.owner[q];
            if (!onHead[b]) continue;
            for (int i = q * 12; i < q * 12 + 12; i += 3) {
                double[] v = {of.points[i], of.points[i + 1], of.points[i + 2]};
                if (b == head || b == jaw) {
                    if (v[1] < p[1]) beneath.add(v);
                    if (!of.grows[q]) {
                        if (v[2] < z) {
                            z = v[2];
                            y = v[1];
                        }
                        lowest = Math.min(lowest, v[1]);
                        wide = Math.max(wide, Math.abs(v[0]));
                    }
                }
                if (i % 6 == 0 && v[1] < p[1] + 2 && seen.add((b * 512L + Math.round(v[0] / 2) + 256) * 1_000_000 + (Math.round(v[1] / 2) + 500) * 1000 + Math.round(v[2] / 2) + 500)) all.add(new double[]{b, v[0], v[1], v[2]});
            }
        }
        double middle = lerp(p[2], z, .55);
        tip = new double[]{0, y, z};
        chin = new double[]{0, lowest, middle};
        brow = new double[]{0, p[1] + (p[1] - lowest) * .9, lerp(p[2], z, .3)};
        cheek = new double[]{wide * .9, (p[1] + lowest) / 2, middle};
        headWide = wide;
        under = beneath.toArray(double[][]::new);
        low = all.toArray(double[][]::new);

        hangs = new double[joints + 1];
        int end = tail[joints - 1];
        for (int q = 0; q < of.owner.length; q++) {
            int b = of.owner[q], at = b;
            while (at > end) at = model.parent[at];
            boolean fan = at == end || model.names[b].startsWith("fin");
            for (int i = q * 12; i < q * 12 + 12; i += 3) {
                for (int t = 0; t < joints; t++) if (b == tail[t]) hangs[t] = Math.max(hangs[t], model.pivot[b][1] - of.points[i + 1]);
                if (!fan) continue;
                fanX = Math.max(fanX, Math.abs(of.points[i]));
                fanZ = Math.max(fanZ, of.points[i + 2] - model.pivot[end][2]);
            }
        }
        double[][] m = model.bones(of.fit(of.move("idle", 0, false)));
        for (int i = 0; i < 4; i++) stands[i] = joint(m, holds[i]);
    }
    /** Half as wide as its head is. */
    final double headWide;
    /** How far apart the middles of two slices may be and still touch. */
    private double broad(Actor other) { return Math.max(1.6, Math.max((of.broad() - 1.6) * k * 16 + 1.6, (other.of.broad() - 1.6) * other.k * 16 + 1.6)); }

    private double[] joint(double[][] m, int bone) { return at(m[bone], model.pivot[bone][0], model.pivot[bone][1], model.pivot[bone][2]); }
    private static double[] plus(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }

    // ---- between its own space and the scene's

    double[] toScene(Take.Moment s, double[] p) {
        double[] q = turned(s.heading(), p[0] * k, p[1] * k, p[2] * k);
        return new double[]{q[0] + s.x(), q[1] + s.y(), q[2] + s.z()};
    }
    double[] toOwn(Take.Moment s, double[] p) { return scale(turned(-s.heading(), p[0] - s.x(), p[1] - s.y(), p[2] - s.z()), 1 / k); }
    static double[] turned(double heading, double x, double y, double z) {
        double c = Math.cos(heading), s = Math.sin(heading);
        return new double[]{c * x + s * z, y, c * z - s * x};
    }
    /** How high the ground is under a point of it. */
    private double ground(Take.Moment s, Land land, double[] p) {
        if (land.lava) return -1e4;
        if (land.flat()) return 0;
        double[] w = toScene(s, p);
        double thing = land.thing(w[0], w[2]);
        return (land.at(w[0], w[2]) + (thing <= 1 ? thing : 0) - s.y()) / k;
    }
    /** The same, and a rolling one as far as it goes over it fast. */
    private double passed(Take.Moment s, Land land, double[] p) {
        if (land.flat()) return 0;
        double q = s.n[Take.QUICK], firm = q < .99 ? ground(s, land, p) : 0;
        if (q <= .01) return firm;
        double[] w = toScene(s, p);
        return lerp(firm, (land.soft(w[0], w[2]) - s.y()) / k, q);
    }

    // ---- its body

    /** Its joints for a moment, and how the tail hung before it was laid over the ground. */
    record Stance(double[][] L, double[][] free) {}

    /** Its moves one over another, then how it leans with its feet where they were, each on the ground under it. {@code wear}: puts a face on it. */
    Stance stance(Take.Moment s, Land land, Consumer<double[][]> wear) {
        double[][] L = null;
        double last = 1;
        for (Take.Laid<String> m : s.moves) {
            double[][] now = of.move(m.what(), m.time(), s.flip);
            L = L == null ? now : blend(L, now, smooth(m.share()));
            last = m.share();
        }
        if (wear != null) {
            L = L.clone();
            wear.accept(L);
        }
        L = of.fit(L);
        if (land.lava) floats(L = L.clone(), s);
        else if (s.moves.size() > 1) sinks(L = L.clone(), smooth(clamp(Math.min(last, 1 - last) * 4, 0, 1)));
        else L = L.clone();
        if (!land.lava) leans(L, s, land);
        double wag = s.n[Take.WAG], up = s.n[Take.TAIL_UP];
        if (Math.abs(wag) + Math.abs(up) > 1e-4) for (int t = 0; t < tail.length; t++) {
            double[] l = L[tail[t]], by = mul(about(UP, wag * (t + 1) / tail.length * 2 / tail.length), about(RIGHT, -up / tail.length));
            L[tail[t]] = local(mul(l, by), l[9], l[10], l[11]);
        }
        return new Stance(L, L.clone());
    }
    private static final double[] UP = {0, 1, 0}, RIGHT = {1, 0, 0}, OUT = {0, 0, 1};
    /** With nothing under it all of it is tipped, about the middle of its body. */
    private void floats(double[][] L, Take.Moment s) {
        double[] turn = mul(about(RIGHT, s.n[Take.PIT]), about(OUT, s.n[Take.ROL])), c = model.pivot[body], e = minus(c, apply(turn, c)), l = L[0];
        L[0] = local(mul(turn, l), l[9] + e[0], l[10] + e[1], l[11] + e[2]);
    }
    /** A foot of a gait half gone over to another never sinks. */
    private void sinks(double[][] L, double share) {
        if (share <= 0) return;
        double[][] m = model.bones(L);
        double d = 0;
        for (int i = 0; i < 4; i++) d = Math.max(d, stands[i][1] - joint(m, holds[i])[1] - (i < 2 ? .4 : 1.2));
        if (d > 0) L[body] = local(L[body], L[body][9], L[body][10] + d * share, L[body][11]);
    }
    private void leans(double[][] L, Take.Moment s, Land land) {
        double[] n = s.n;
        double up = n[Take.REAR];
        boolean any = !land.flat() || up > 1e-4;
        for (int i = Take.PIT; i < Take.WAG && !any; i++) any = Math.abs(n[i]) > 1e-5;
        if (!any) return;
        double[][] m = model.bones(L), was = new double[4][], lies = new double[4][];
        for (int i = 0; i < 4; i++) {
            was[i] = joint(m, holds[i]);
            lies[i] = model.turned(L, holds[i]);
        }
        double[] turn = mul(about(UP, n[Take.BODY + 4]), mul(about(RIGHT, n[Take.BODY + 3] + n[Take.PIT]), about(OUT, n[Take.BODY + 5] + n[Take.ROL])));
        double[] b = L[body];
        L[body] = local(mul(turn, b), b[9] + n[Take.BODY] / k, b[10] + n[Take.BODY + 1] / k, b[11] + n[Take.BODY + 2] / k);
        // up on its hind legs, about its hips, and its forepaws come along
        double[][] freed = new double[2][], hangs = new double[2][];
        double free = up > 1e-4 && build.rears() != null ? Math.min(1, up * 1.6) : 0;
        if (free > 0) {
            int hips = model.bone(build.rears());
            double[] p = model.joint(L, hips), l = L[body];
            L[body] = local(mul(about(RIGHT, up * REARS), l), l[9], l[10], l[11]);
            double[] e = minus(p, model.joint(L, hips));
            L[body] = local(L[body], l[9] + e[0], l[10] + e[1] + up * 1.5, l[11] + e[2]);
            for (int i = 0; i < 2; i++) {
                freed[i] = model.joint(L, holds[i + 2]);
                hangs[i] = model.turned(L, holds[i + 2]);
            }
        }
        double quick = n[Take.QUICK];
        for (int i = 0; i < 4; i++) {
            int f = Take.FEET + i * 4;
            double[] goal = plus(was[i], scale(turned(-s.heading(), n[f], n[f + 1], n[f + 2]), 1 / k));
            if (!land.flat()) {
                double[] w = toScene(s, goal);
                // a foot in the air goes over what the one on the ground stands on
                double lifted = Math.max(n[f + 3], n[Take.GOES] * smooth(clamp((was[i][1] - stands[i][1]) * k / lerp(.35, .7, quick), 0, 1)));
                goal[1] += lerp((land.tread(w[0], w[2], s.heading()) - s.y()) / k, lifted > .01 ? (land.soft(w[0], w[2]) - s.y()) / k : 0, lifted);
            }
            if (i > 1 && free > 0) {
                goal = mix(goal, freed[i - 2], free);
                lies[i] = slerp(lies[i], hangs[i - 2], free);
            }
            for (int c = 0; c < build.passes()[i]; c++) for (int[] pair : limbs[i]) model.reach(L, pair[0], pair[1], holds[i], goal);
            double[] l = L[holds[i]];
            L[holds[i]] = local(mul(transpose(model.turned(L, model.parent[holds[i]])), lies[i]), l[9], l[10], l[11]);
        }
    }
    /** How far it leans back when it is up on its hind legs. */
    private static final double REARS = 1;
    /** Its forepaws go to what they are to hold, each to a place on the other one. */
    void grips(double[][] L, Take.Moment s, Other[] all) {
        double share = smooth(s.n[Take.GRIP]);
        if (share < .001 || s.holds.isEmpty()) return;
        Take.Hold hold = s.holds.getLast().what();
        if (hold.left().bone().equals("tail")) return;
        for (int i = 2; i < 4; i++) for (int[] pair : limbs[i])
            model.reach(L, pair[0], pair[1], holds[i], mix(model.joint(L, holds[i]), toOwn(s, place(i == 2 ? hold.right() : hold.left(), all)), share));
    }
    boolean held(Take.Moment s) { return !s.holds.isEmpty() && s.holds.getLast().what().left().bone().equals("tail"); }
    /** The end of its tail goes to where the other one has it, over the ground all the way. */
    void drags(double[][] L, Take.Moment s, Other[] all, Land land) {
        double share = smooth(s.n[Take.GRIP]);
        if (share < .001) return;
        double[][] was = L.clone();
        double[] goal = toOwn(s, place(s.holds.getLast().what().right(), all));
        goal[1] = Math.max(goal[1], ground(s, land, goal) + hangs[tail.length - 1] * 1.05 + .3);
        carries(L, goal, 1);
        for (int turn = 0; turn < 3 && !land.flat(); turn++) {
            // what is under the ground comes up, bent upward before it and down again after it
            double[] by = new double[tail.length];
            double most = 0;
            for (int t = 1; t < tail.length; t++) {
                double[] q = model.joint(L, tail[t]);
                by[t] = Math.max(0, ground(s, land, q) + hangs[t] * 1.05 + .3 - q[1]);
                most = Math.max(most, by[t]);
            }
            if (most < .1) break;
            for (int t = 0; t < tail.length - 1; t++) {
                double[] a = model.joint(L, tail[t]), w = minus(model.joint(L, tail[t + 1]), a);
                double up = by[t + 1] - by[t];
                if (Math.abs(up) > .05) model.swing(L, tail[t], about(unit(new double[]{w[2], 0, -w[0]}), -clamp(up / Math.max(1, Math.sqrt(dot(w, w))), -.35, .35)));
            }
            carries(L, goal, 1);
        }
        if (share < 1) for (int b : tail) L[b] = local(slerp(was[b], L[b], share), was[b][9], was[b][10], was[b][11]);
    }
    /** Brings the end of its tail to a point, each joint as little as will do. */
    private void carries(double[][] L, double[] goal, double share) {
        double[][] was = L.clone();
        int count = tail.length - 1;
        for (int turn = 0; turn < 14; turn++) {
            double[] p = model.joint(L, tail[count]), e = minus(goal, p), A = {60, 0, 0, 0, 60, 0, 0, 0, 60};
            double far = Math.sqrt(dot(e, e));
            if (far < .05) break;
            if (far > 8) e = scale(e, 8 / far);
            double[][] arms = new double[count][];
            for (int i = 0; i < count; i++) {
                double[] r = arms[i] = minus(p, model.joint(L, tail[i]));
                double d = dot(r, r);
                for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) A[a * 3 + b] += (a == b ? d : 0) - r[a] * r[b];
            }
            double[] x = {A[0], A[3], A[6]}, y = {A[1], A[4], A[7]}, z = {A[2], A[5], A[8]};
            double all = dot(x, cross(y, z));
            double[] v = {dot(e, cross(y, z)) / all, dot(x, cross(e, z)) / all, dot(x, cross(y, e)) / all};
            for (int i = 0; i < count; i++) {
                double[] w = cross(arms[i], v);
                w = new double[]{w[0] * .4, w[1], w[2] * .4}; // aside sooner than up and down
                double l = Math.sqrt(dot(w, w));
                if (l > 1e-6) model.swing(L, tail[i], about(scale(w, 1 / l), Math.min(.2, l)));
            }
        }
        if (share < 1) for (int b : tail) L[b] = local(slerp(was[b], L[b], share), was[b][9], was[b][10], was[b][11]);
    }
    /** Swings its tail aside by so much in all, most of it near the root. */
    void sways(double[][] L, double by) {
        if (Math.abs(by) < 1e-4) return;
        int over = Math.max(2, tail.length * 2 / 3);
        for (int t = 0; t < over; t++) model.swing(L, tail[t], about(UP, by * 2 * (over - t) / (over * (over + 1.0))));
    }
    /** Lays its tail over what is under it, fins and all. */
    void trails(double[][] L, Take.Moment s, Land land) {
        if (land.lava) return;
        for (int t = 0; t < tail.length; t++) {
            int e = tail[t];
            boolean end = t == tail.length - 1;
            double[] p = model.joint(L, e), q = end ? plus(p, apply(model.turned(L, e), new double[]{0, 0, 3})) : model.joint(L, tail[t + 1]);
            double floor = Math.max(passed(s, land, q), passed(s, land, mix(p, q, .5)));
            if (t > tail.length - 4 && !land.flat()) for (double x : new double[]{-1, -.5, .5, 1}) for (double z : new double[]{0, .6})
                floor = Math.max(floor, passed(s, land, plus(q, new double[]{x * fanX, 0, z * fanZ})));
            floor += Math.max(hangs[t], hangs[t + 1]) * 1.05 + .3;
            if (q[1] >= floor) continue;
            double[] w = minus(q, p), side = unit(new double[]{w[2], 0, -w[0]});
            model.swing(L, e, about(side, -clamp((floor - q[1]) / Math.max(1, Math.sqrt(dot(w, w))), 0, .8)));
        }
    }

    // ---- its neck

    /** Only the bones its head hangs on and those of its head: all that a neck needs to know. */
    private double[][] line(double[][] L) {
        double[][] m = new double[L.length][];
        for (int i : line) {
            double[] own = model.own(L, i);
            m[i] = model.parent[i] < 0 ? own : compose(m[model.parent[i]], own);
        }
        return m;
    }
    private void within(double[][] L, double[][] base) {
        for (int i = 0; i <= neck.length; i++) {
            int b = bends[i];
            double[] A = base[b], B = L[b], D = mul(transpose(A), B);
            double bent = Math.acos(clamp((D[0] + D[4] + D[8] - 1) / 2, -1, 1)), most = b == head ? build.nape() : build.bend();
            if (bent > most) L[b] = local(slerp(A, B, most / bent), B[9], B[10], B[11]);
        }
    }
    /** Turns its neck so that its head comes to a point, each joint as little as will do. */
    private void neckTo(double[][] L, double[] goal, int turns, double[][] base) {
        for (int turn = 0; turn < turns; turn++) {
            double[][] m = line(L);
            double[] p = joint(m, head), e = minus(goal, p);
            double far = Math.sqrt(dot(e, e));
            if (far < .05) return;
            if (far > 9) e = scale(e, 9 / far);
            // the smallest turns of all of them at once that move the head by that: three equations, solved outright
            double[][] arms = new double[neck.length][];
            double[] A = {40, 0, 0, 0, 40, 0, 0, 0, 40};
            for (int i = 0; i < neck.length; i++) {
                double[] r = arms[i] = minus(p, joint(m, neck[i]));
                double d = dot(r, r);
                for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) A[a * 3 + b] += (a == b ? d : 0) - r[a] * r[b];
            }
            double[] x = {A[0], A[3], A[6]}, y = {A[1], A[4], A[7]}, z = {A[2], A[5], A[8]};
            double all = dot(x, cross(y, z));
            double[] v = {dot(e, cross(y, z)) / all, dot(x, cross(e, z)) / all, dot(x, cross(y, e)) / all};
            for (int i = 0; i < neck.length; i++) {
                double[] w = cross(arms[i], v);
                double l = Math.sqrt(dot(w, w));
                if (l > 1e-6) model.swing(L, neck[i], about(scale(w, 1 / l), Math.min(.35, l)));
            }
            if (base != null) within(L, base);
        }
    }
    private void faces(double[][] L, double[] turn) {
        L[head] = local(mul(transpose(model.turned(L, model.parent[head])), turn), L[head][9], L[head][10], L[head][11]);
    }
    private static double[] facing(double[] way) {
        double[] z = scale(unit(way), -1), x = unit(cross(UP, z)), y = cross(z, x);
        return new double[]{x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]};
    }
    /** Lays its head to where it is wanted: a part of it to a point, facing some way. */
    private void headTo(double[][] L, double[] part, double[] p, double[] way, double roll, double share, double nod, double[][] base, Take.Moment s, Land land) {
        if (share < .001) return;
        double[][] was = L.clone();
        double[] turn = mul(facing(way), mul(about(RIGHT, nod), about(OUT, roll))), pivot = model.pivot[head], goal = minus(p, apply(turn, minus(part, pivot)));
        // a jaw never goes into the ground
        double lowest = 9;
        for (double[] v : under) lowest = Math.min(lowest, goal[1] + turn[3] * v[0] + turn[4] * (v[1] - pivot[1]) + turn[5] * (v[2] - pivot[2]));
        lowest -= ground(s, land, goal);
        if (lowest < .4) goal[1] += .4 - lowest;
        for (int c = 0; ; c++) {
            neckTo(L, goal, 10, base);
            faces(L, turn);
            within(L, base);
            if (c > 0) break;
            double[] g = minus(p, apply(model.turned(L, head), minus(part, pivot)));
            goal = new double[]{g[0], Math.max(goal[1] - .5, g[1]), g[2]};
        }
        if (share < 1) for (int i = 0; i <= neck.length; i++) L[bends[i]] = local(slerp(was[bends[i]], L[bends[i]], share), was[bends[i]][9], was[bends[i]][10], was[bends[i]][11]);
    }
    /** Looks at a point: the neck goes part of the way and the head the rest, and neither further than it can. */
    private void looks(double[][] L, double[] p, double share) {
        if (share < .001) return;
        double[] f = apply(model.turned(L, head), new double[]{0, 0, -1}), d = unit(minus(p, joint(line(L), head)));
        double yaw = wrap(Math.atan2(-d[0], -d[2]) - Math.atan2(-f[0], -f[2])), pitch = Math.asin(clamp(d[1], -1, 1)) - Math.asin(clamp(f[1], -1, 1)), far = Math.abs(yaw);
        yaw = Math.signum(yaw) * build.yaw().applyAsDouble(far) * share;
        pitch = clamp(pitch, build.low(), .8) * share;
        for (int i = 0; i <= neck.length; i++) if (build.looks()[i] > 0) {
            double[] r = apply(model.turned(L, head), RIGHT);
            model.swing(L, bends[i], mul(about(UP, yaw * build.looks()[i]), about(unit(new double[]{r[0], 0, r[2]}), pitch * build.looks()[i])));
        }
    }
    /** Moves its head over by so much, as it is turned. */
    private void aside(double[][] L, double[] by, double[][] base) {
        double[] turn = model.turned(L, head);
        neckTo(L, plus(joint(line(L), head), by), 8, base);
        faces(L, turn);
        within(L, base);
    }
    /** Lifts the head, as it is turned, until nothing of it is under the ground. */
    void afloat(double[][] L, Take.Moment s, Land land) {
        if (land.lava) return;
        for (int turn = 0; turn < 2; turn++) {
            double[][] m = line(L);
            double lowest = 9;
            for (double[] v : low) {
                double[] p = at(m[(int) v[0]], v[1], v[2], v[3]);
                lowest = Math.min(lowest, p[1] - ground(s, land, p));
            }
            if (lowest > .3) return;
            double[] way = model.turned(L, head), p = joint(m, head);
            neckTo(L, new double[]{p[0], p[1] + .35 - lowest, p[2]}, 6, null);
            faces(L, way);
        }
    }
    double[] snout(double[][] placed) { return at(placed[head], tip[0], tip[1], tip[2]); }
    /** Where a part of its head is with all of it placed so. */
    double[] part(double[][] placed, Aim.Part part, int side) {
        double[] p = part(new Take.Bit(part, side));
        return at(placed[head], p[0], p[1], p[2]);
    }
    private double[] part(Take.Bit bit) {
        return switch (bit.part()) {
            case TIP -> tip;
            case CHIN -> chin;
            case BROW -> brow;
            case CHEEK -> new double[]{cheek[0] * bit.side(), cheek[1], cheek[2]};
        };
    }
    private double[] part(List<Take.Laid<Take.Bit>> bits) {
        double[] out = null;
        for (Take.Laid<Take.Bit> b : bits) out = out == null ? part(b.what()) : mix(out, part(b.what()), smooth(b.share()));
        return out;
    }
    /** All that its head does in a moment, over a stance. {@code push}: so far aside, in the scene, to be out of the other's way. */
    double[][] heads(Stance stands, Take.Moment s, Land land, double[] push, Other[] all) {
        double[][] base = stands.L, L = base.clone();
        double[] n = s.n;
        double share = n[Take.HEAD], nod = n[Take.NOD];
        if (n[Take.LOOK] > .001) looks(L, toOwn(s, place(s.looks, all)), n[Take.LOOK] * (1 - share));
        if (share > .001) headTo(L, part(s.bits), toOwn(s, place(s.heads, all)), turned(-s.heading(), n[Take.DIR], n[Take.DIR + 1], n[Take.DIR + 2]), n[Take.ROLL], share, nod, base, s, land);
        if (push != null && Math.sqrt(dot(push, push)) > .001) aside(L, scale(turned(-s.heading(), push[0], push[1], push[2]), 1 / k), base);
        if (nod != 0 && share < 1) model.swing(L, head, about(apply(model.turned(L, head), RIGHT), nod * (1 - share)));
        if (n[Take.TILT] != 0) L[head] = local(mul(L[head], about(OUT, n[Take.TILT])), L[head][9], L[head][10], L[head][11]);
        gapes(L, s);
        return L;
    }
    void gapes(double[][] L, Take.Moment s) {
        double open = s.n[Take.GAPE];
        if (open != 0) L[jaw] = local(mul(L[jaw], about(RIGHT, -open)), L[jaw][9], L[jaw][10], L[jaw][11]);
    }

    // ---- the other one

    /** One of the two as it is posed just now, for the other to see. */
    record Other(Actor who, Take.Moment s, double[][] placed) {}
    private static double[] place(Aim aim, Other[] all) {
        if (aim.point()) return aim.off();
        Other o = all[aim.of()];
        Actor a = o.who;
        double[] p;
        if (aim.bone().equals("before")) { // so far from between its feet, and along with it as it leans
            double[] n = o.s.n, q = apply(about(UP, n[Take.BODY + 4]), scale(aim.off(), 1 / a.k));
            p = new double[]{q[0] + n[Take.BODY] / a.k, q[1] + Math.max(0, n[Take.BODY + 1]) / a.k, q[2] + n[Take.BODY + 2] / a.k};
        } else if (aim.bone().isEmpty()) {
            double[] v = a.part(new Take.Bit(aim.part(), aim.side()));
            p = at(o.placed[a.head], v[0], v[1], v[2]);
        } else {
            int b = a.model.jointed(aim.bone()) ? a.model.bone(aim.bone()) : a.head;
            double[] v = plus(a.model.pivot[b], scale(aim.off(), 1 / a.k));
            p = at(o.placed[b], v[0], v[1], v[2]);
        }
        return plus(a.toScene(o.s, p), aim.up());
    }
    private static double[] place(List<Take.Laid<Aim>> aims, Other[] all) {
        double[] out = null;
        for (Take.Laid<Aim> a : aims) out = out == null ? place(a.what(), all) : mix(out, place(a.what(), all), smooth(a.share()));
        return out;
    }

    // ---- the room it takes

    /** A slice of a bone: its middle and half its size, along the bone's own axes. */
    private record Slice(double[] mid, double[] half) {}
    /** One bone's share of the body, with a ball round it and points all over its skin. */
    record Solid(int bone, String name, boolean tail, boolean stays, boolean moves, boolean gives, boolean free, int along, double[] low, double[] high, double[] mid, double round, Slice[] slices, double[][] skin) {
        /** How far under its skin a point of the bone's own space is. */
        double deep(double[] p) {
            double most = 0;
            for (Slice s : slices) {
                double in = 1e9;
                for (int i = 0; i < 3 && in > 0; i++) {
                    double left = s.half[i] - Math.abs(p[i] - s.mid[i]);
                    in = left < 0 ? 0 : Math.min(in, i == along ? Math.min(p[i] - low[i], high[i] - p[i]) : left);
                }
                most = Math.max(most, in);
            }
            return most;
        }
    }
    private Solid[] solid;
    Solid[] solid() {
        if (solid != null) return solid;
        List<List<double[]>> skins = new ArrayList<>();
        for (int i = 0; i < model.names.length; i++) skins.add(null);
        for (int q = 0; q < of.owner.length; q++) {
            int b = of.owner[q];
            if (of.soft[q]) continue;
            int i = q * 12;
            double[] p = {of.points[i], of.points[i + 1], of.points[i + 2]}, e = minus(new double[]{of.points[i + 3], of.points[i + 4], of.points[i + 5]}, p),
                    f = minus(new double[]{of.points[i + 9], of.points[i + 10], of.points[i + 11]}, p);
            int x = Math.max(1, (int) Math.ceil(Math.sqrt(dot(e, e)) / 1.2)), y = Math.max(1, (int) Math.ceil(Math.sqrt(dot(f, f)) / 1.2));
            if (skins.get(b) == null) skins.set(b, new ArrayList<>());
            for (int u = 0; u <= x; u++) for (int v = 0; v <= y; v++) skins.get(b).add(mad(mad(p, e, u / (double) x), f, v / (double) y));
        }
        List<Solid> out = new ArrayList<>();
        for (int b = 0; b < skins.size(); b++) if (skins.get(b) != null) out.add(solid(b, skins.get(b)));
        return solid = out.toArray(Solid[]::new);
    }
    private Solid solid(int bone, List<double[]> points) {
        double[] lo = {1e9, 1e9, 1e9}, hi = {-1e9, -1e9, -1e9};
        for (double[] p : points) for (int i = 0; i < 3; i++) {
            lo[i] = Math.min(lo[i], p[i]);
            hi[i] = Math.max(hi[i], p[i]);
        }
        int along = 0;
        for (int i = 1; i < 3; i++) if (hi[i] - lo[i] > hi[along] - lo[along]) along = i;
        int n = Math.max(1, (int) Math.round((hi[along] - lo[along]) / 2));
        double[][] low = new double[n][], high = new double[n][];
        List<double[]> skin = new ArrayList<>();
        Set<List<Long>> seen = new HashSet<>();
        for (double[] p : points) {
            int c = Math.min(n - 1, (int) ((p[along] - lo[along]) / (hi[along] - lo[along] + 1e-6) * n));
            if (low[c] == null) {
                low[c] = p.clone();
                high[c] = p.clone();
            }
            for (int i = 0; i < 3; i++) {
                low[c][i] = Math.min(low[c][i], p[i]);
                high[c][i] = Math.max(high[c][i], p[i]);
            }
            if (seen.add(List.of(Math.round(p[0]), Math.round(p[1]), Math.round(p[2])))) skin.add(p);
        }
        List<Slice> slices = new ArrayList<>();
        for (int c = 0; c < n; c++) if (low[c] != null) {
            double[] half = scale(minus(high[c], low[c]), .5);
            double thin = Math.min(half[(along + 1) % 3], half[(along + 2) % 3]);
            half[along] = Math.max(half[along], .8 * thin);
            slices.add(new Slice(mix(low[c], high[c], .5), half));
        }
        double[] all = minus(hi, lo);
        String name = model.names[bone];
        return new Solid(bone, name, name.startsWith("tail"), name.matches(build.stays()), name.matches(build.moves()), name.matches(build.gives()), name.matches(build.free()), along, lo, hi, mix(lo, hi, .5), Math.sqrt(dot(all, all)) / 2, slices.toArray(Slice[]::new), skin.toArray(double[][]::new));
    }

    /** A slice where it is in the scene. */
    private record Cut(double[] at, double[] half, double[] turn, double heading, double k) {
        /** How far it goes from its middle that way. */
        double reach(double[] way) {
            double[] g = turned(-heading, way[0], way[1], way[2]);
            double most = 1e9;
            for (int i = 0; i < 3; i++) most = Math.min(most, half[i] / Math.max(1e-3, Math.abs(turn[i] * g[0] + turn[4 + i] * g[1] + turn[8 + i] * g[2])));
            return most * k;
        }
    }
    private static final class There {
        final Other of;
        final Solid solid;
        final double[] at;
        final double round;
        private Cut[] cuts;
        There(Other of, Solid solid) {
            this.of = of;
            this.solid = solid;
            at = of.who.toScene(of.s, at(of.placed[solid.bone], solid.mid[0], solid.mid[1], solid.mid[2]));
            round = solid.round * of.who.k;
        }
        Cut[] cuts() {
            if (cuts != null) return cuts;
            cuts = new Cut[solid.slices.length];
            double[] m = of.placed[solid.bone];
            for (int i = 0; i < cuts.length; i++) {
                Slice s = solid.slices[i];
                cuts[i] = new Cut(of.who.toScene(of.s, at(m, s.mid[0], s.mid[1], s.mid[2])), s.half, m, of.s.heading(), of.who.k);
            }
            return cuts;
        }
    }
    /** How far each tail has to swing aside, in radians, to be out of the other one and of what stands there. */
    static double[] sweeps(Other[] all, Land land) {
        List<List<There>> there = new ArrayList<>();
        for (Other o : all) {
            List<There> own = new ArrayList<>();
            for (Solid s : o.who.solid()) if (!s.free) own.add(new There(o, s));
            there.add(own);
        }
        double broad = all[0].who.broad(all[1].who);
        double[] out = new double[2];
        for (int i = 0; i < 2; i++) {
            Other o = all[i];
            double[] root = o.who.toScene(o.s, o.who.joint(o.placed, o.who.tail[0]));
            for (There x : there.get(i)) if (x.solid.tail) {
                if (!land.flat()) for (Cut p : x.cuts()) {
                    double r = .5 * p.k * Math.max(p.half[0], p.half[1]) + .05, cx = Math.floor(p.at[0]), cz = Math.floor(p.at[2]);
                    for (int j = -1; j <= 1; j++) for (int e = -1; e <= 1; e++) {
                        double bx = cx + e, bz = cz + j;
                        if (land.thing(bx + .5, bz + .5) <= 1 || land.top(bx + .5, bz + .5) < p.at[1] - r) continue;
                        double dx = p.at[0] - bx - .5, dz = p.at[2] - bz - .5, over = r + .5 - Math.max(Math.abs(dx), Math.abs(dz));
                        if (over > 0) out[i] = more(out[i], swing(root, p.at, dx, dz, over));
                    }
                }
                for (There y : there.get(1 - i)) {
                    double[] far = minus(x.at, y.at);
                    if (Math.sqrt(dot(far, far)) > x.round + y.round) continue;
                    double part = y.solid.tail ? .55 : 1;
                    for (Cut p : x.cuts()) for (Cut q : y.cuts()) {
                        double[] v = minus(p.at, q.at);
                        double l = Math.sqrt(dot(v, v));
                        if (l > broad + .9 || l < 1e-4) continue;
                        double over = p.reach(scale(v, 1 / l)) + q.reach(scale(v, 1 / l)) - l;
                        if (over > .02) out[i] = more(out[i], swing(root, p.at, v[0], v[2], over * part));
                    }
                }
            }
        }
        return out;
    }
    private static double more(double a, double b) { return Math.abs(b) > Math.abs(a) ? b : a; }
    /** The turn about its root that moves a place on a tail by {@code far}, to whichever side ({@code x}, {@code z}) is on. */
    private static double swing(double[] root, double[] at, double x, double z, double far) {
        double rx = at[0] - root[0], rz = at[2] - root[2];
        return Math.copySign(Math.min(.5, far / Math.max(1.2, Math.hypot(rx, rz))), x * rz - z * rx);
    }
    /** What pushes each head away from the other's body and from what stands there, in blocks, and into {@code deep} how far it is in it. */
    static double[][] shoves(Other[] all, Land land, boolean close, double[] deep) {
        List<List<There>> there = new ArrayList<>();
        for (Other o : all) {
            List<There> own = new ArrayList<>();
            for (Solid s : o.who.solid()) if (!s.stays) own.add(new There(o, s));
            there.add(own);
        }
        double broad = all[0].who.broad(all[1].who);
        double[][] out = {new double[3], new double[3]};
        deep[0] = deep[1] = 0;
        if (!land.flat()) for (int i = 0; i < 2; i++) for (There x : there.get(i)) if (x.solid.moves) for (Cut p : x.cuts()) {
            double r = .62 * p.k * Math.max(p.half[0], Math.max(p.half[1], p.half[2])) + .12;
            for (int j = -1; j <= 1; j++) for (int e = -1; e <= 1; e++) {
                double cx = Math.floor(p.at[0]) + e, cz = Math.floor(p.at[2]) + j;
                if (land.thing(cx + .5, cz + .5) == 0 || land.top(cx + .5, cz + .5) < p.at[1] - r) continue;
                double gx = p.at[0] - clamp(p.at[0], cx, cx + 1), gz = p.at[2] - clamp(p.at[2], cz, cz + 1), l = Math.hypot(gx, gz);
                boolean inside = l < 1e-3;
                double dx = inside ? p.at[0] - cx - .5 : gx, dz = inside ? p.at[2] - cz - .5 : gz, m = Math.max(1e-6, Math.hypot(dx, dz)), over = inside ? r + .5 - Math.min(.5, m) : r - l;
                if (over <= deep[i]) continue;
                deep[i] = over;
                out[i] = new double[]{dx / m * over, 0, dz / m * over};
            }
        }
        if (close) for (int i = 0; i < 2; i++) for (There x : there.get(i)) if (x.solid.moves) for (There y : there.get(1 - i)) {
            double[] far = minus(x.at, y.at);
            if (Math.sqrt(dot(far, far)) > x.round + y.round) continue;
            double part = y.solid.gives ? .55 : 1;
            for (Cut p : x.cuts()) for (Cut q : y.cuts()) {
                double[] v = minus(p.at, q.at);
                double l = Math.sqrt(dot(v, v));
                if (l > broad || l < 1e-4) continue;
                double[] d = scale(v, 1 / l);
                double over = p.reach(d) + q.reach(d) - l;
                if (over <= deep[i]) continue;
                deep[i] = over;
                out[i] = scale(d, over * part);
            }
        }
        return out;
    }
}
