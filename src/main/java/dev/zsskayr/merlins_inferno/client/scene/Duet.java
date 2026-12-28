package dev.zsskayr.merlins_inferno.client.scene;

import static dev.zsskayr.merlins_inferno.client.scene.Skeleton.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.clamp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.lerp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.mad;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.scale;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.smooth;

import dev.zsskayr.merlins_inferno.client.scene.Actor.Other;
import dev.zsskayr.merlins_inferno.client.scene.Actor.Stance;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import java.util.function.Consumer;

/**
 * Two bodies going through a scene. All of it is gone through once before their necks are shown: wherever a head would go into the other
 * one it gives way, gently and in time, and what is kept of that are the turns of their necks and tails.
 */
public final class Duet {
    /** Moments of a scene that are looked at, for each of its frames. */
    private static final double EACH = .75;
    private static final int[] WEIGHTS = {1, 3, 5, 6, 5, 3, 1};
    private static final double MOST = 1.1, WIDEST = 1.3;

    final Take take;
    final Actor[] who;
    /** By moment, by which of the two, by joint: how far it is turned from where its move has it. */
    private volatile float[][][][] kept;
    private volatile boolean over;
    /** The frame at which its necks were first there to be drawn with: from then on they come in within so many frames. */
    private double came = -1;
    private static final double COMES = 12;

    Duet(Take take, Actor a, Actor b) {
        this.take = take;
        who = new Actor[]{a, b};
    }

    boolean settled() { return kept != null; }
    /** Nobody looks at them any more. */
    void ends() { over = true; }

    // ---- as it is drawn

    /** The joints of one of them so many frames in, before its skins are stretched. {@code wear}: puts its face on. */
    double[][] pose(int which, Take.Moment s, double frame, Consumer<double[][]> wear) {
        Actor a = who[which];
        double[][] L = a.stance(s, take.land, wear).L();
        float[][][][] all = kept;
        if (all == null) a.trails(L, s, take.land);
        else {
            if (came < 0) came = frame < 2 ? -COMES : frame;
            double x = clamp(frame * EACH, 0, all.length - 1), in = smooth(clamp((frame - came) / COMES, 0, 1));
            int i = (int) x, j = Math.min(all.length - 1, i + 1);
            double[][] without = null;
            if (in < 1) a.trails(without = L.clone(), s, take.land);
            for (int n = 0; n < a.bends.length; n++) turn(L, a.bends[n], fromQ(between(all[i][which][n], all[j][which][n], x - i)));
            if (without != null) L = blend(without, L, in);
        }
        if (s.n[Take.GRIP] > .001 && !a.held(s)) {
            Other[] there = new Other[2];
            int o = 1 - which;
            Take.Moment its = take.at(o, frame);
            there[o] = new Other(who[o], its, who[o].model.bones(who[o].stance(its, take.land, null).L()));
            a.grips(L, s, there);
        }
        a.gapes(L, s);
        return L;
    }
    static void turn(double[][] L, int bone, double[] by) {
        double[] l = L[bone];
        L[bone] = local(mul(l, by), l[9], l[10], l[11]);
    }
    private static double[] between(float[] a, float[] b, double t) {
        double same = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3] < 0 ? -1 : 1, all = 0;
        double[] q = new double[4];
        for (int c = 0; c < 4; c++) {
            q[c] = lerp(a[c], b[c] * same, t);
            all += q[c] * q[c];
        }
        return scale4(q, 1 / Math.sqrt(all));
    }
    private static double[] scale4(double[] q, double by) { return new double[]{q[0] * by, q[1] * by, q[2] * by, q[3] * by}; }

    // ---- and before that

    /** Both in one moment. */
    private final class Both {
        final Take.Moment[] s = new Take.Moment[2];
        final Stance[] stands = new Stance[2];
        final Other[] at = new Other[2];
        final int turns;
        double[][][] posed;
        /** {@code sway}: how far their tails are swung aside. */
        Both(int n, double[] sway) {
            int again = 1;
            for (int i = 0; i < 2; i++) {
                s[i] = take.at(i, n / EACH);
                stands[i] = who[i].stance(s[i], take.land, null);
                who[i].sways(stands[i].L(), sway[i]);
                who[i].trails(stands[i].L(), s[i], take.land);
                at[i] = new Other(who[i], s[i], who[i].model.bones(stands[i].L()));
                if (s[i].n[Take.HEAD] > .001) for (var h : s[i].heads) if (!h.what().point()) again = 2;
            }
            turns = again;
            if (s[0].n[Take.GRIP] + s[1].n[Take.GRIP] < .001) return;
            for (int i = 0; i < 2; i++) who[i].grips(stands[i].L(), s[i], at);
            for (int i = 0; i < 2; i++) if (who[i].held(s[i])) who[i].drags(stands[i].L(), s[i], at, take.land);
            for (int i = 0; i < 2; i++) at[i] = new Other(who[i], s[i], who[i].model.bones(stands[i].L()));
        }
        /** With each head so far out of the way: where all of both is then. */
        Other[] pose(double[][] push) {
            Other[] all = at;
            for (int turn = 0; turn < turns; turn++) {
                Other[] now = new Other[2];
                posed = new double[2][][];
                for (int i = 0; i < 2; i++) {
                    posed[i] = who[i].heads(stands[i], s[i], take.land, push[i], all);
                    now[i] = new Other(who[i], s[i], who[i].model.bones(posed[i]));
                }
                all = now;
            }
            return all;
        }
    }
    /** Goes through all of it. Takes a while: never on the game's own thread. */
    void settle() {
        var land = take.land;
        int moments = (int) Math.ceil((take.frames - 1) * EACH) + 1;
        double[][] sway = sways(moments);
        double[][][] pushed = new double[moments][][];
        double[][] was = {new double[3], new double[3]};
        double[] deep = new double[2];
        for (int n = 0; n < moments && !over; n++) {
            for (int i = 0; i < 2; i++) was[i] = scale(was[i], .86);
            Take.Moment a = take.at(0, n / EACH), b = take.at(1, n / EACH);
            boolean close = close(a, b);
            if (close || !land.flat() && (tight(0, a) || tight(1, b))) {
                Both both = new Both(n, sway[n]);
                for (int c = 0; c < 3; c++) {
                    double[][] out = Actor.shoves(both.pose(was), land, close, deep);
                    if (Math.max(deep[0], deep[1]) < .02) break;
                    for (int i = 0; i < 2; i++) was[i] = within(mad(was[i], out[i], .8), MOST);
                }
            }
            pushed[n] = was.clone();
        }
        double[][][] push = smoothed(pushed);
        // what is left of it after smoothing, once more
        for (int turn = 0; turn < 2; turn++) {
            double[][][] left = new double[moments][2][3];
            for (int n = 0; n < moments && !over; n++) {
                if (len(push[n][0]) + len(push[n][1]) < .02) continue;
                double[][] out = Actor.shoves(new Both(n, sway[n]).pose(push[n]), land, true, deep);
                if (Math.max(deep[0], deep[1]) > .03) left[n] = out;
            }
            left = smoothed(left);
            for (int n = 0; n < moments; n++) for (int i = 0; i < 2; i++) push[n][i] = within(mad(push[n][i], left[n][i], 1.5), WIDEST);
        }
        double[][][][] turns = new double[moments][2][][];
        for (int n = 0; n < moments && !over; n++) {
            Both both = new Both(n, sway[n]);
            both.pose(push[n]);
            for (int i = 0; i < 2; i++) {
                double[][] L = both.posed[i], free = both.stands[i].free();
                who[i].afloat(L, both.s[i], land);
                turns[n][i] = new double[who[i].bends.length][];
                for (int j = 0; j < who[i].bends.length; j++) turns[n][i][j] = toQ(mul(transpose(free[who[i].bends[j]]), L[who[i].bends[j]]));
            }
        }
        if (!over) kept = eased(turns);
    }
    /** The same for their tails, which swing aside in good time. */
    private double[][] sways(int moments) {
        double[][] out = new double[moments][2];
        for (int turn = 0; turn < 3; turn++) {
            double[][] left = new double[moments][2];
            for (int n = 0; n < moments && !over; n++) {
                if (!close(take.at(0, n / EACH), take.at(1, n / EACH)) && take.land.flat()) continue;
                double[] sway = out[n].clone();
                for (int c = 0; c < 3; c++) {
                    double[] by = Actor.sweeps(new Both(n, sway).at, take.land);
                    if (Math.abs(by[0]) + Math.abs(by[1]) < .01) break;
                    for (int i = 0; i < 2; i++) sway[i] = clamp(sway[i] + by[i], -SWAY, SWAY);
                }
                for (int i = 0; i < 2; i++) left[n][i] = sway[i] - out[n][i];
            }
            for (int n = 0; n < moments; n++) for (int i = 0; i < 2; i++) {
                double sum = 0, all = 0;
                for (int d = -AHEAD; d <= AHEAD; d++) {
                    double w = 1 + Math.cos(Math.PI * d / (AHEAD + 1));
                    sum += w * left[Math.clamp(n + d, 0, moments - 1)][i];
                    all += w;
                }
                out[n][i] = clamp(out[n][i] + sum / all * 1.3, -SWAY, SWAY);
            }
        }
        return out;
    }
    /** The most a tail swings aside, in radians; and over how many moments before and after it is asked to. */
    private static final double SWAY = .9;
    private static final int AHEAD = 6;
    private boolean close(Take.Moment a, Take.Moment b) { return Math.hypot(a.x() - b.x(), a.z() - b.z()) < (who[0].length + who[1].length) * .62; }
    /** Whether something stands where its head may be. */
    private boolean tight(int which, Take.Moment s) {
        double far = who[which].length * .36;
        return take.land.room(s.x() - Math.sin(s.heading()) * far, s.z() - Math.cos(s.heading()) * far) < 2.6;
    }
    private static double len(double[] v) { return Math.sqrt(dot(v, v)); }
    private static double[] within(double[] v, double most) { return len(v) > most ? scale(v, most / len(v)) : v; }
    private static double[][][] smoothed(double[][][] of) {
        double[][][] out = new double[of.length][2][];
        for (int n = 0; n < of.length; n++) for (int i = 0; i < 2; i++) {
            double[] v = new double[3];
            double all = 0;
            for (int j = 0; j < WEIGHTS.length; j++) {
                double[][] at = of[Math.clamp(n + j - 3, 0, of.length - 1)];
                if (at != null) v = mad(v, at[i], WEIGHTS[j]);
                all += WEIGHTS[j];
            }
            out[n][i] = scale(v, 1 / all);
        }
        return out;
    }
    /** Each turn with a little of those before and after it, so that nothing of them ever jumps. */
    private static float[][][][] eased(double[][][][] of) {
        float[][][][] out = new float[of.length][2][][];
        for (int n = 0; n < of.length; n++) for (int i = 0; i < 2; i++) {
            out[n][i] = new float[of[n][i].length][4];
            for (int j = 0; j < of[n][i].length; j++) {
                double[] q = of[n][i][j], o = scale4(q, 2);
                for (int d = -1; d <= 1; d += 2) {
                    double[] p = of[Math.clamp(n + d, 0, of.length - 1)][i][j];
                    double same = p[0] * q[0] + p[1] * q[1] + p[2] * q[2] + p[3] * q[3] < 0 ? -1 : 1;
                    for (int c = 0; c < 4; c++) o[c] += p[c] * same;
                }
                double l = Math.sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2] + o[3] * o[3]);
                for (int c = 0; c < 4; c++) out[n][i][j][c] = (float) (o[c] / l);
            }
        }
        return out;
    }
}
