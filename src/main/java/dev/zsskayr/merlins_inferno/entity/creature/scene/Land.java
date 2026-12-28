package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The ground around a scene, in cells of one block: how high it is, and how tall whatever stands on it is. Everything about it is
 * measured from {@link #x}, {@link #y} and {@link #z}, in blocks. Once made it never changes, so any thread may read it.
 */
public final class Land {
    /** Cells from the middle to its edge, and from edge to edge. */
    public static final int HALF = 40, SIDE = HALF * 2;
    /** What is over this many blocks high is a wall and not a step. */
    private static final double STEP = 1.05;
    /** How far from a wall it is still of interest, in cells. */
    private static final int NEAR = 7;

    public final int x, z;
    public final double y;
    private final float[] height, thing, room = new float[SIDE * SIDE];
    private final boolean flat;
    private float[] rolling;
    /** It is all lava, whose surface is at 0: nobody stands on it. */
    public final boolean lava;
    /** How far that goes; null once it has been sent. */
    final Pool pool;
    static Land lava(int x, double y, int z, Pool pool) { return new Land(x, y, z, new float[SIDE * SIDE], new float[SIDE * SIDE], true, pool); }

    /** {@code height} and {@code thing}: by rows of x, from the least z on. */
    public Land(int x, double y, int z, float[] height, float[] thing) { this(x, y, z, height, thing, false, null); }
    private Land(int x, double y, int z, float[] height, float[] thing, boolean lava, Pool pool) {
        this.pool = pool;
        this.lava = lava;
        this.x = x;
        this.y = y;
        this.z = z;
        this.height = height;
        this.thing = thing;
        boolean level = true;
        for (int c = 0; c < height.length && level; c++) level = thing[c] == 0 && height[c] == 0;
        flat = level;
        Arrays.fill(room, 12);
        for (int j = 0; j < SIDE; j++) for (int i = 0; i < SIDE; i++) if (wall(i, j))
            for (int v = Math.max(0, j - NEAR); v <= Math.min(SIDE - 1, j + NEAR); v++) for (int u = Math.max(0, i - NEAR); u <= Math.min(SIDE - 1, i + NEAR); u++)
                room[v * SIDE + u] = (float) Math.min(room[v * SIDE + u], Math.max(0, Math.hypot(u - i, v - j) - .5));
    }
    private boolean wall(int i, int j) {
        int c = j * SIDE + i;
        return thing[c] > 0 || i > 0 && steep(c, c - 1) || i < SIDE - 1 && steep(c, c + 1) || j > 0 && steep(c, c - SIDE) || j < SIDE - 1 && steep(c, c + SIDE);
    }
    private boolean steep(int a, int b) { return Math.abs(height[a] - height[b]) > STEP; }

    public boolean flat() { return flat; }
    private static int cell(double x, double z) {
        return Math.clamp((int) Math.floor(z) + HALF, 0, SIDE - 1) * SIDE + Math.clamp((int) Math.floor(x) + HALF, 0, SIDE - 1);
    }

    /** The ground as a rolling one, never under the real one: for what passes over it fast. */
    public double soft(double x, double z) {
        if (flat) return 0;
        float[] r = rolling;
        if (r == null) {
            float[] all = height.clone();
            for (int c = 0; c < all.length; c++) if (thing[c] <= 1) all[c] += thing[c];
            rolling = r = around(around(all, false), true);
        }
        return between(r, x, z);
    }
    private static float[] around(float[] of, boolean mean) {
        float[] out = new float[of.length];
        for (int j = 0; j < SIDE; j++) for (int i = 0; i < SIDE; i++) {
            float v = mean ? 0 : -99;
            for (int k = -1; k <= 1; k++) for (int e = -1; e <= 1; e++) {
                float q = of[Math.clamp(j + k, 0, SIDE - 1) * SIDE + Math.clamp(i + e, 0, SIDE - 1)];
                v = mean ? v + q / 9 : Math.max(v, q);
            }
            out[j * SIDE + i] = v;
        }
        return out;
    }
    private static double between(float[] of, double x, double z) {
        double u = clamp(x + HALF - .5, 0, SIDE - 1.01), v = clamp(z + HALF - .5, 0, SIDE - 1.01);
        int i = (int) u, j = (int) v, c = j * SIDE + i;
        return lerp(lerp(of[c], of[c + 1], u - i), lerp(of[c + SIDE], of[c + SIDE + 1], u - i), v - j);
    }

    /** Where a foot stands: the top of its block, and at the foot of a step it is already on the way up. */
    public double at(double x, double z) {
        if (flat) return 0;
        double h0 = height[cell(x, z)], i = Math.floor(x), j = Math.floor(z), y = h0;
        for (int v = -1; v <= 1; v++) for (int u = -1; u <= 1; u++) {
            if (u == 0 && v == 0) continue;
            double h = height[cell(x + u, z + v)];
            if (h <= h0 || h > h0 + STEP) continue;
            double dx = u == 0 ? 0 : u > 0 ? i + 1 - x : x - i, dz = v == 0 ? 0 : v > 0 ? j + 1 - z : z - j, d = Math.hypot(dx, dz) / .34;
            if (d < 1) y = Math.max(y, h0 + (h - h0) * smooth(1 - d));
        }
        return y;
    }
    private static final double[][] FOOT = {{.55, 0}, {.35, .34}, {.35, -.34}, {-.3, 0}};
    /** The same for a whole foot, claws and all: the highest thing under any of it. */
    public double tread(double x, double z, double heading) {
        if (flat) return 0;
        double s = Math.sin(heading), c = Math.cos(heading), own = at(x, z), y = own;
        for (double[] f : FOOT) y = Math.max(y, at(x - s * f[0] + c * f[1], z - c * f[0] - s * f[1]));
        return Math.min(y, own + 1);
    }
    public double thing(double x, double z) { return flat ? 0 : thing[cell(x, z)]; }
    public double floor(double x, double z) { return flat ? 0 : height[cell(x, z)]; }
    public double top(double x, double z) {
        int c = cell(x, z);
        return height[c] + thing[c];
    }
    /** What a body so wide to either side stands on there: the highest under it that is no more than a step. */
    public double stands(double x, double z, double wide) {
        double own = floor(x, z), y = own;
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) {
            double h = floor(x + i * wide, z + j * wide);
            if (h <= own + STEP && thing(x + i * wide, z + j * wide) == 0) y = Math.max(y, h);
        }
        return y;
    }
    /** How far it is from a place to the nearest thing nobody walks through, in blocks. */
    public double room(double x, double z) {
        if (Math.abs(x) > HALF - 2 || Math.abs(z) > HALF - 2) return 0;
        return flat ? 12 : between(room, x, z);
    }

    /** A round that is not to be walked into. */
    public record Round(double x, double z, double r) {
        boolean holds(double x, double z) { return Math.hypot(x - this.x, z - this.z) < r; }
    }
    private boolean free(double x, double z, double wide, List<Round> shun) {
        if (room(x, z) < wide) return false;
        for (Round s : shun) if (s.holds(x, z)) return false;
        return true;
    }
    public boolean clear(double[] p, double[] q, double wide, List<Round> shun) {
        int n = (int) Math.ceil(Math.hypot(q[0] - p[0], q[1] - p[1]) / .5);
        for (int i = 1; i <= n; i++) if (!free(lerp(p[0], q[0], i / (double) n), lerp(p[1], q[1], i / (double) n), wide, shun)) return false;
        return true;
    }

    private record Open(double cost, int cell) {}
    /** The way on foot from one place (x, z) to another for one so wide to either side, as few straight stretches as will do; null when there is none. */
    public List<double[]> way(double[] p, double[] q, double wide, List<Round> shun) {
        if (clear(p, q, wide, shun)) return List.of(p, q);
        if (!free(q[0], q[1], wide, shun)) return null;
        double[] cost = new double[SIDE * SIDE];
        int[] from = new int[SIDE * SIDE];
        Arrays.fill(cost, 1e9);
        Arrays.fill(from, -1);
        int start = cell(p[0], p[1]), end = cell(q[0], q[1]), ex = end % SIDE, ez = end / SIDE;
        PriorityQueue<Open> open = new PriorityQueue<>((a, b) -> Double.compare(a.cost, b.cost));
        open.add(new Open(0, start));
        cost[start] = 0;
        for (int n = 0; !open.isEmpty() && n < 6000; n++) {
            int c = open.poll().cell, i = c % SIDE, j = c / SIDE;
            if (c == end) return straight(p, q, from, c, wide, shun);
            for (int v = -1; v <= 1; v++) for (int u = -1; u <= 1; u++) {
                int a = i + u, b = j + v, to = b * SIDE + a;
                if (u == 0 && v == 0 || a < 2 || b < 2 || a > SIDE - 3 || b > SIDE - 3) continue;
                double x = a - HALF + .5, z = b - HALF + .5, is = room(x, z);
                // where it stands to begin with may be tighter than it would choose
                if (!free(x, z, wide, shun) && !(Math.hypot(x - p[0], z - p[1]) < wide + .8 && is > wide * .8)) continue;
                double g = cost[c] + Math.hypot(u, v) * (1 + Math.max(0, wide + 3 - is) * .4) + Math.abs(height[to] - height[c]) * .5;
                if (g >= cost[to]) continue;
                cost[to] = g;
                from[to] = c;
                open.add(new Open(g + Math.hypot(a - ex, b - ez), to));
            }
        }
        return null;
    }
    private List<double[]> straight(double[] p, double[] q, int[] from, int end, double wide, List<Round> shun) {
        LinkedList<double[]> all = new LinkedList<>();
        all.add(q);
        for (int k = from[end]; k >= 0 && from[k] >= 0; k = from[k]) all.addFirst(new double[]{k % SIDE - HALF + .5, k / SIDE - HALF + .5});
        all.addFirst(p);
        List<double[]> path = new ArrayList<>(all), out = new ArrayList<>();
        out.add(p);
        for (int k = 0; k < path.size() - 1; ) {
            int m = path.size() - 1;
            while (m > k + 1 && !clear(path.get(k), path.get(m), wide, shun)) m--;
            out.add(path.get(m));
            k = m;
        }
        return out;
    }

    // ---- as it is sent: sixteenths of a block, and runs of what is the same

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(x);
        buf.writeDouble(y);
        buf.writeVarInt(z);
        buf.writeBoolean(lava);
        if (lava) return;
        write(buf, height);
        write(buf, thing);
    }
    public static Land read(FriendlyByteBuf buf) {
        int x = buf.readVarInt();
        double y = buf.readDouble();
        int z = buf.readVarInt();
        return buf.readBoolean() ? lava(x, y, z, null) : new Land(x, y, z, cells(buf), cells(buf));
    }
    private static int sixteenths(float v) { return Math.round(v * 16); }
    private static void write(FriendlyByteBuf buf, float[] of) {
        for (int c = 0; c < of.length; ) {
            int v = sixteenths(of[c]), n = 1;
            while (c + n < of.length && sixteenths(of[c + n]) == v) n++;
            buf.writeVarInt(n);
            buf.writeVarInt(v << 1 ^ v >> 31);
            c += n;
        }
    }
    private static float[] cells(FriendlyByteBuf buf) {
        float[] out = new float[SIDE * SIDE];
        for (int c = 0; c < out.length; ) {
            int n = buf.readVarInt(), v = buf.readVarInt();
            if (n < 1 || n > out.length - c) throw new IllegalArgumentException("A run of " + n + " cells at " + c);
            Arrays.fill(out, c, c + n, (v >>> 1 ^ -(v & 1)) / 16F);
            c += n;
        }
        return out;
    }
}
