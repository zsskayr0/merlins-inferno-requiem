package dev.zsskayr.merlins_inferno.client.ages;

import static dev.zsskayr.merlins_inferno.client.ages.Turn.*;

import java.util.Map;

/**
 * The body of one age and sex: where its joints and its corners are, with its soles on the ground whatever length its
 * legs have. As long as the model from snout to tail at any age: how large it is in the world is the entity's own size.
 */
final class AgeBody {
    final AgeRig rig;
    final double day;
    final boolean female;
    final Map<String, Double> stage;
    final double[] points;
    final double[][] pivot;
    /** How far a shift of a bone goes, and one of the whole body. */
    final double[] size;
    final double leg, flop, dark, pale, worn;
    /** By how much it was made longer or shorter to be of the model's length. */
    final double ratio;
    private final double sole;
    private final AgeForm form;
    private final double[][] grow, parts, held;

    AgeBody(AgeRig rig, AgeForm form, double day, boolean female) { this(rig, form, day, female, rig.stage(day, female)); }

    private AgeBody(AgeRig rig, AgeForm form, double day, boolean female, Map<String, Double> stage) {
        this.rig = rig;
        this.form = form;
        this.day = day;
        this.female = female;
        this.stage = stage;
        int n = rig.count;
        grow = new double[n][];
        pivot = new double[n][];
        for (int i = 0; i < n; i++) grow[i] = form.bone(rig.names[i], stage);
        for (int i = 0; i < n; i++) pivot[i] = rig.parent[i] < 0 ? rig.pivot[i].clone() : go(rig.parent[i], rig.pivot[i]);
        parts = new double[rig.cubes.length][];
        held = new double[rig.cubes.length][];
        for (int c = 0; c < rig.cubes.length; c++) {
            AgeRig.Cube cube = rig.cubes[c];
            if (cube.kind() != null) parts[c] = form.part(cube.kind(), stage);
            if (cube.kind() == null && !cube.stiff()) continue;
            double[] p = cube.root() != null ? cube.root() : cube.mid();
            held[c] = sub(form.warp(rig.names[cube.bone()], p, stage), p);
        }
        points = new double[rig.points.length];
        double[] p = new double[3];
        for (int q = 0; q < rig.cube.length; q++) for (int v = q * 12; v < q * 12 + 12; v += 3) {
            System.arraycopy(rig.points, v, p, 0, 3);
            System.arraycopy(corner(rig.cube[q], p), 0, points, v, 3);
        }
        sole = sole();
        ratio = rig.length / rig.span(points);
        for (int i = 0; i < n; i++) {
            if (i != rig.root) pivot[i][1] -= sole;
            pivot[i] = scale(pivot[i], ratio);
        }
        for (int v = 0; v < points.length; v += 3) {
            points[v] *= ratio;
            points[v + 1] = (points[v + 1] - sole) * ratio;
            points[v + 2] *= ratio;
        }
        size = new double[n];
        for (int i = 0; i < n; i++) {
            size[i] = (grow[i].length == 3 ? 1 : grow[i][0]) * ratio;
            for (int k = 0; k < grow[i].length; k++) grow[i][k] *= ratio;
        }
        leg = stage.get("leg") * ratio;
        flop = stage.getOrDefault("flop", 0D);
        dark = stage.get("dark");
        pale = stage.get("pale");
        worn = stage.get("worn");
    }

    private double sole() {
        Map<String, Double> whole = form.whole(stage);
        if (whole != null) return new AgeBody(rig, form, day, female, whole).sole;
        double sole = 0;
        for (AgeRig.Foot f : rig.feet) {
            double y = 1e9, was = 1e9;
            for (int b : f.all()) for (int v : rig.of[b]) { y = Math.min(y, points[v + 1]); was = Math.min(was, rig.points[v + 1]); }
            sole += (y - was) / rig.feet.length;
        }
        return sole;
    }

    /** Where a point of a bone of the adult is on this one. */
    private double[] go(int bone, double[] p) {
        double[] v = sub(p, rig.pivot[bone]), k = grow[bone], at = pivot[bone];
        if (k.length == 3) return new double[]{at[0] + v[0] * k[0], at[1] + v[1] * k[1], at[2] + v[2] * k[2]};
        double[] d = rig.dir[bone];
        double l = (k[1] - k[0]) * dot(v, d);
        return new double[]{at[0] + v[0] * k[0] + d[0] * l, at[1] + v[1] * k[0] + d[1] * l, at[2] + v[2] * k[0] + d[2] * l};
    }
    /** Where a corner of one of its cubes is: what is out of it grows out of where it is rooted. */
    double[] corner(int c, double[] p) {
        AgeRig.Cube cube = rig.cubes[c];
        if (parts[c] != null) {
            double[] e = sub(p, cube.root()), o = cube.root().clone();
            for (int a = 0; a < 3; a++) {
                double[] axis = cube.axes()[a];
                double k = dot(e, axis) * (a == cube.along() ? parts[c][0] : parts[c][1]);
                for (int i = 0; i < 3; i++) o[i] += axis[i] * k;
            }
            p = o;
        }
        if (held[c] == null) return worn(cube.bone(), p);
        return go(cube.bone(), new double[]{p[0] + held[c][0], p[1] + held[c][1], p[2] + held[c][2]});
    }
    /** Where something that lies on a bone of the adult lies on this one: a saddle, a plate of armor, a seat. */
    double[] worn(int bone, double[] p) { return go(bone, form.warp(rig.names[bone], p, stage)); }
}
