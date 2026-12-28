package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * One spike of a Boreal's ice: a bent line, thick at its foot and nothing at its point. In blocks, from the corner of the growth it belongs to.
 * It is whole from the first, down inside what it comes out of, and slides out along its own way.
 */
public final class IceSpike {
    /** A box of it, and how far its middle is out of what it stands on. */
    private record Box(AABB at, double out) {}
    /** How far within what it stands on its boxes still count, and how long one of them is. */
    private static final double WITHIN = .3, STEP = .5;

    /** Where it stands, the way it points, and how it bends on its way there. */
    public final double[] at, dir, bend;
    public final double length, thick;
    /** Its middle from where it stands, and how thick it is there, at even steps along it. */
    public final double[][] line;
    public final double[] wide;
    public final int seed;
    /** The great one it stands on, if it is a splinter of one; and how far along that. */
    public final IceSpike on;
    public final double share;
    /** Its edges, at the same steps: what its splinters stand on. */
    final double[][][] edges;
    final int sides;

    // of those that stand on something themselves
    /** Straight out of that. */
    public double[] out = {0, 1, 0};
    /** How far all of it has to be until this one begins, from 0 to 1; and seconds until it comes down, since the first of them did. */
    public double start, gone;
    /** How far within what it stands on it is still drawn, and how high the ground is under it. */
    public double under = 2, floor;
    /** There is enough of that round it for what is within not to be seen. */
    public boolean open = true;
    /** How far down it is at first, so that not even its point shows. */
    double way;
    private List<Box> boxes;
    private AABB room;

    IceSpike(double[] at, double[] dir, double length, double thick, double[] bend, int seed, IceSpike on, double share) {
        this.at = at;
        this.dir = dir;
        this.length = length;
        this.thick = thick;
        this.bend = bend;
        this.seed = seed;
        this.on = on;
        this.share = share;
        IceGrowth.Random random = new IceGrowth.Random(seed);
        sides = length > 5 ? 6 : 5;
        int steps = (int) Mth.clamp(Math.floor(length / 1.5 + .5), 3, 7);
        double first = random.next() * Mth.TWO_PI;
        double[] angle = new double[sides], own = new double[sides];
        for (int i = 0; i < sides; i++) angle[i] = first + (i + (random.next() - .5) * .5) * Mth.TWO_PI / sides;
        for (int i = 0; i < sides; i++) own[i] = .82 + random.next() * .34;
        double flat = .74 + random.next() * .2, turn = random.next() * Mth.TWO_PI, narrower = 1;
        double[] x = Vec.unit(Vec.cross(dir, Math.abs(dir[0]) > .9 ? new double[]{0, 0, 1} : new double[]{1, 0, 0})), z = Vec.cross(x, dir);
        line = new double[steps + 1][3];
        wide = new double[steps + 1];
        edges = new double[steps + 1][sides][3];
        for (int j = 0; j <= steps; j++) {
            double s = j / (double) steps;
            for (int k = 0; k < 3; k++) line[j][k] = dir[k] * length * s + bend[k] * length * s * s;
            if (j > 1 && j < steps && random.next() < .45) narrower *= .86; // a ledge, where it grew on narrower
            wide[j] = j == steps ? 0 : (on != null && j == 0 ? .5 : 1) * thick * Math.pow(1 - s * .97, .82) * narrower * (1 + (random.next() - .5) * .12);
            for (int i = 0; i < sides; i++) {
                double u = Math.cos(angle[i] + turn) * wide[j] * own[i], v = Math.sin(angle[i] + turn) * wide[j] * own[i] * flat;
                for (int k = 0; k < 3; k++) edges[j][i][k] = line[j][k] + x[k] * u + z[k] * v;
            }
        }
    }

    public int steps() { return line.length - 1; }
    public IceSpike root() { return on == null ? this : on; }
    /** Its middle at a share of its length, from where it stands. */
    public double[] along(double s) {
        double j = Mth.clamp(s, 0, 1) * steps();
        int e = Math.min(steps() - 1, (int) j);
        return Vec.mix(line[e], line[e + 1], j - e);
    }
    public double wide(double s) {
        double j = Mth.clamp(s, 0, 1) * steps();
        int e = Math.min(steps() - 1, (int) j);
        return wide[e] + (wide[e + 1] - wide[e]) * (j - e);
    }

    /** With those that stand on it: how far down it has to begin. */
    void sinks(List<IceSpike> all, double size) {
        double most = 0, aside = Math.sqrt(Math.max(0, 1 - Mth.square(Vec.dot(dir, out))));
        for (IceSpike one : all) if (one.root() == this) for (int j = 0; j < one.line.length; j++)
            most = Math.max(most, Vec.dot(Vec.mad(Vec.mad(one.at, one.line[j], 1), at, -1), out) + one.wide[j] * aside);
        way = (most + .3 * Math.max(1, size)) / Vec.dot(dir, out);
    }
    /** How much of it is out when so much of all of them is. */
    public double grown(double all) { return Mth.clamp((all - root().start) / (1 - root().start), 0, 1); }
    /** How far it still is from its place then. */
    public double[] down(double grown) { return Vec.scale(root().dir, -(1 - grown) * root().way); }
    /** How far out of what it stands on something of it has to come to rest, to be out by then. */
    public double deep(double grown) { return (1 - grown) * root().way * Vec.dot(root().dir, root().out); }

    // ---- as a thing in the way

    private List<Box> boxes() {
        if (boxes != null) return boxes;
        List<Box> all = new ArrayList<>();
        IceSpike root = root();
        double[] aside = new double[3];
        for (int k = 0; k < 3; k++) aside[k] = Math.sqrt(Math.max(0, 1 - dir[k] * dir[k]));
        // the axis it runs along: it is round about that
        int run = Math.abs(dir[1]) >= Math.max(Math.abs(dir[0]), Math.abs(dir[2])) ? 1 : Math.abs(dir[0]) > Math.abs(dir[2]) ? 0 : 2, p = run == 0 ? 1 : 0, q = 3 - run - p;
        int n = (int) Math.ceil(length / STEP);
        for (int i = 0; i < n; i++) {
            double[] a = along(i / (double) n), b = along((i + 1.0) / n), middle = Vec.mad(at, Vec.mix(a, b, .5), 1);
            double w = wide((i + .5) / n) * .94, far = Vec.dot(Vec.mad(middle, root.at, -1), root.out);
            double[][] cuts = w > .5 ? new double[][]{{1, .5}, {.8, .8}, {.5, 1}} : new double[][]{{.9, .9}};
            for (double[] cut : cuts) {
                double[] half = new double[3];
                for (int k = 0; k < 3; k++) half[k] = Math.abs(b[k] - a[k]) / 2 + w * aside[k] * (k == p ? cut[0] : k == q ? cut[1] : 1);
                all.add(new Box(new AABB(middle[0] - half[0], middle[1] - half[1], middle[2] - half[2], middle[0] + half[0], middle[1] + half[1], middle[2] + half[2]), far));
            }
        }
        return boxes = all;
    }
    /** All that it takes up once it is out. */
    AABB room() {
        if (room == null) for (Box one : boxes()) room = room == null ? one.at : room.minmax(one.at);
        return room;
    }
    /** Adds those of its boxes that are within there, when it is so far out. */
    void within(AABB there, double grown, List<AABB> to) {
        if (grown <= 0) return;
        double[] off = down(grown);
        AABB rest = there.move(-off[0], -off[1], -off[2]);
        if (!room().intersects(rest)) return;
        double deep = deep(grown) - WITHIN;
        for (Box one : boxes()) if (one.out > deep && one.at.intersects(rest)) to.add(one.at.move(off[0], off[1], off[2]));
    }
}
