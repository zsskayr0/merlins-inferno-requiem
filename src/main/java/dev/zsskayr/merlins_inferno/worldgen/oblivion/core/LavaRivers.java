package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

import dev.zsskayr.merlins_inferno.worldgen.GridCaches;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Oblivion's rivers of lava: the drainage principle of the Evergarden, over this world's own ground.
 *
 * <p>One node per {@value #CELL}-block cell (jittered) drains into its lowest neighbour, so every river runs downhill to the
 * ocean or to a lake in a basin with no way out, gathering tributaries on the way. A node's flow is the number of nodes that
 * reach it within {@value #HOPS} hops, a local count: any column can be answered from the cells around it, with no seam. The
 * lava always lies under the lowest the ground can be beside it and only ever falls downstream, in single steps or, where the
 * land drops away, in a lavafall. The relief yields to the rivers, which is what opens their valleys.
 *
 * <p>A river is whole: it rises at the foot of a range, not inside it, and from its spring on it is never left out again, so
 * one that meets another range further down cuts its valley through.
 *
 * <p>Thread-safe; node regions and per-cell river lists are computed lazily and cached.
 */
public final class LavaRivers {
    /** What the rivers need to know of the land: the continental field, and the lowest the ground can lie at a point. */
    interface Ground {
        double elevation(double x, double z);

        double lowest(double x, double z);

        /** Blocks of mountain standing over a point, were there no rivers. */
        double uplift(double x, double z);

        /** Whether the land around a point is low and level enough for a lake standing at {@code level}. */
        boolean holdsLake(double x, double z, double radius, int level);
    }

    public static final int CELL = 256;
    /** How far upstream a node counts its flow. */
    public static final int HOPS = 32;
    /** Nodes with less flow than this carry no visible stream. */
    public static final int MIN_FLOW = 2;
    /** A river that meets the ocean with less flow than this is left out, whole: the coasts are not fringed with brooks. */
    private static final int MIN_MOUTH = 4;
    private static final int SEA_TOP = OblivionWorld.SEA_TOP;

    private static final int REGION = 16;
    /** A basin looks this many hops down a candidate outlet before trusting it. */
    private static final int SPILL_HOPS = 12;
    private static final int HALO = HOPS + SPILL_HOPS + 2;
    private static final int SIDE = REGION + 2 * HALO;
    private static final int[] DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final int[] DZ = {-1, -1, -1, 0, 0, 1, 1, 1};
    /** Floats per river sub-segment: x0 z0 x1 z1 halfWidth0 halfWidth1 level0 level1. */
    private static final int SEG = 8;
    private static final int SUBDIV = 8;
    static final double MAX_VALLEY = 320.0;
    /** Mountain uplift, in blocks, above which no river rises. */
    private static final double MOUNTAIN_FOOT = 6.0;

    private final long seed;
    private final Ground ground;
    private final Noise nMeander;
    private final ConcurrentHashMap<Long, Region> regions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, float[]> cellSegments = new ConcurrentHashMap<>();

    LavaRivers(long seed, Ground ground) {
        this.seed = seed;
        this.ground = ground;
        nMeander = new Noise(seed ^ 0x4F424C4D45414EL);
    }

    /** The channels wander at two scales: broad loops, and the smaller bends within them. */
    private double meanderX(double x, double z) {
        return x + 52.0 * nMeander.fbm(x / 420.0, z / 420.0, 2) + 26.0 * nMeander.fbm(x / 150.0 + 311.0, z / 150.0 - 97.0, 2)
                + 6.0 * nMeander.fbm(x / 55.0 - 71.0, z / 55.0 + 13.0, 1);
    }

    private double meanderZ(double x, double z) {
        return z + 52.0 * nMeander.fbm(x / 420.0 + 57.0, z / 420.0 - 41.0, 2) + 26.0 * nMeander.fbm(x / 150.0 - 233.0, z / 150.0 + 179.0, 2)
                + 6.0 * nMeander.fbm(x / 55.0 + 88.0, z / 55.0 - 140.0, 1);
    }

    /** The drainage nodes of a block of cells, with the halo their flow count needs. */
    private final class Region {
        final int originX, originZ; // cell coordinates of local (0, 0)
        final float[] x = new float[SIDE * SIDE], z = new float[SIDE * SIDE];
        final double[] e = new double[SIDE * SIDE];
        final byte[] down = new byte[SIDE * SIDE];
        final boolean[] basin = new boolean[SIDE * SIDE];
        final int[] flow = new int[SIDE * SIDE];
        final int[] level = new int[SIDE * SIDE];
        /** Lowest level bound met on the way to the node downstream (the lava must pass under it). */
        final int[] pass = new int[SIDE * SIDE];
        /** Part of a river too slight to reach the ocean as one. */
        final boolean[] slight = new boolean[SIDE * SIDE];
        /** Outside the ranges, or downstream of a node that is: where a river may run. */
        final boolean[] risen = new boolean[SIDE * SIDE];

        Region(int rx, int rz) {
            originX = rx * REGION - HALO;
            originZ = rz * REGION - HALO;
            for (int j = 0; j < SIDE; j++) {
                for (int i = 0; i < SIDE; i++) {
                    int cx = originX + i, cz = originZ + j, k = j * SIDE + i;
                    long h = Noise.hash(seed, cx, cz, 1);
                    x[k] = (float) ((cx + 0.5 + (Noise.unit(h) - 0.5) * 0.6) * CELL);
                    z[k] = (float) ((cz + 0.5 + (Noise.unit(h >>> 7 ^ h << 23) - 0.5) * 0.6) * CELL);
                    e[k] = ground.elevation(x[k], z[k]);
                }
            }
            for (int j = 0; j < SIDE; j++) {
                for (int i = 0; i < SIDE; i++) {
                    int k = j * SIDE + i;
                    down[k] = -1;
                    if (e[k] < 0 || i == 0 || j == 0 || i == SIDE - 1 || j == SIDE - 1) {
                        continue;
                    }
                    double best = e[k];
                    for (int d = 0; d < 8; d++) {
                        double en = e[k + DZ[d] * SIDE + DX[d]];
                        if (en < best) {
                            best = en;
                            down[k] = (byte) d;
                        }
                    }
                }
            }
            // a basin overflows through its lowest rim, unless that only leads to a basin no lower than itself
            byte[] spill = new byte[SIDE * SIDE];
            for (int j = 1; j < SIDE - 1; j++) {
                for (int i = 1; i < SIDE - 1; i++) {
                    int k = j * SIDE + i;
                    spill[k] = -1;
                    if (e[k] < 0 || down[k] >= 0) {
                        continue;
                    }
                    basin[k] = true;
                    boolean[] tried = new boolean[8];
                    for (int attempt = 0; attempt < 8 && spill[k] < 0; attempt++) {
                        int pick = -1;
                        for (int d = 0; d < 8; d++) {
                            if (!tried[d] && (pick < 0 || e[k + DZ[d] * SIDE + DX[d]] < e[k + DZ[pick] * SIDE + DX[pick]])) {
                                pick = d;
                            }
                        }
                        tried[pick] = true;
                        int at = k + DZ[pick] * SIDE + DX[pick];
                        boolean ok = true;
                        for (int hop = 0; hop < SPILL_HOPS; hop++) {
                            if (at == k) {
                                ok = false;
                                break;
                            }
                            if (e[at] < 0) {
                                break;
                            }
                            if (down[at] < 0) {
                                int ax = at % SIDE, az = at / SIDE;
                                boolean edge = ax == 0 || az == 0 || ax == SIDE - 1 || az == SIDE - 1;
                                ok = edge || e[at] < e[k];
                                break;
                            }
                            at += DZ[down[at]] * SIDE + DX[down[at]];
                        }
                        if (ok) {
                            spill[k] = (byte) pick;
                        }
                    }
                }
            }
            for (int k = 0; k < spill.length; k++) {
                if (basin[k] && spill[k] >= 0) {
                    down[k] = spill[k];
                }
            }
            // lava only ever falls: a node stands no higher than anything that reaches it within HOPS hops
            for (int k = 0; k < level.length; k++) {
                level[k] = e[k] < 0 ? levelOf(e[k]) : Math.min(levelOf(e[k]), levelBound(x[k], z[k]));
                pass[k] = Integer.MAX_VALUE;
                if (e[k] >= 0 && down[k] >= 0) {
                    // the ground between two nodes may dip below both: the lava has to go under it, so the reach
                    // downstream of the dip is lowered to it
                    int to = k + DZ[down[k]] * SIDE + DX[down[k]];
                    for (int q = 1; q <= 3; q++) {
                        double t = q / 4.0;
                        pass[k] = Math.min(pass[k], levelBound(x[k] + (x[to] - x[k]) * t, z[k] + (z[to] - z[k]) * t));
                    }
                }
            }
            for (int hop = 0; hop < HOPS; hop++) {
                int[] before = level.clone();
                boolean any = false;
                for (int k = 0; k < level.length; k++) {
                    if (e[k] >= 0 && down[k] >= 0) {
                        int to = k + DZ[down[k]] * SIDE + DX[down[k]];
                        int carried = Math.min(before[k], pass[k]);
                        if (carried < level[to]) {
                            level[to] = carried;
                            any = true;
                        }
                    }
                }
                if (!any) {
                    break;
                }
            }
            // flow = nodes reaching this one within HOPS hops, itself included
            int[] ring = new int[SIDE * SIDE], next = new int[SIDE * SIDE];
            for (int k = 0; k < ring.length; k++) {
                ring[k] = e[k] >= 0 ? 1 : 0;
                flow[k] = ring[k];
            }
            for (int hop = 0; hop < HOPS; hop++) {
                Arrays.fill(next, 0);
                boolean any = false;
                for (int k = 0; k < ring.length; k++) {
                    if (ring[k] != 0 && down[k] >= 0) {
                        next[k + DZ[down[k]] * SIDE + DX[down[k]]] += ring[k];
                        any = true;
                    }
                }
                if (!any) {
                    break;
                }
                for (int k = 0; k < ring.length; k++) {
                    flow[k] += next[k];
                }
                int[] t = ring;
                ring = next;
                next = t;
            }
            boolean[] wave = new boolean[SIDE * SIDE];
            for (int k = 0; k < wave.length; k++) {
                risen[k] = wave[k] = e[k] < 0 || ground.uplift(x[k], z[k]) <= MOUNTAIN_FOOT;
            }
            for (int hop = 0; hop < HOPS; hop++) {
                boolean[] on = new boolean[SIDE * SIDE];
                boolean any = false;
                for (int k = 0; k < wave.length; k++) {
                    if (wave[k] && e[k] >= 0 && down[k] >= 0) {
                        int to = k + DZ[down[k]] * SIDE + DX[down[k]];
                        if (!risen[to]) {
                            risen[to] = on[to] = any = true;
                        }
                    }
                }
                if (!any) {
                    break;
                }
                wave = on;
            }
            // flow only grows downstream, so such a river is never longer than its flow at the mouth
            for (int k = 0; k < slight.length; k++) {
                int at = k;
                for (int hop = 0; hop < MIN_MOUTH && e[at] >= 0 && down[at] >= 0 && flow[at] < MIN_MOUTH; hop++) {
                    at += DZ[down[at]] * SIDE + DX[down[at]];
                    slight[k] = e[at] < 0;
                }
            }
        }
    }

    /** Highest lava block of a river or lake node at this elevation. */
    private static int levelOf(double e) {
        return Math.max(SEA_TOP, (int) Math.floor(OblivionWorld.floorY(e)) - 1);
    }

    /** Highest lava a river may carry at a point: a block and more under the lowest the ground can lie there. */
    private int levelBound(double x, double z) {
        return Math.max(SEA_TOP, (int) Math.floor(ground.lowest(x, z) - 1.0));
    }

    private Region region(int cx, int cz) {
        int rx = Math.floorDiv(cx, REGION), rz = Math.floorDiv(cz, REGION);
        long k = GridCaches.key(rx, rz);
        Region r = regions.get(k);
        if (r == null) {
            GridCaches.trim(regions, 128, k);
            r = regions.computeIfAbsent(k, kk -> new Region(rx, rz));
        }
        return r;
    }

    /** A node as seen from its own region, where its flow is exact. */
    public static final class Node {
        public double x, z, e;
        /** Nodes drained through this one, and the direction it drains in (see {@link #stepX}), or -1 with no way out. */
        public int flow, down;
        public int level;
        int pass;
        public boolean sea, basin;
        boolean slight, risen;

        public int stepX() {
            return DX[down];
        }

        public int stepZ() {
            return DZ[down];
        }

        public boolean stream() {
            return !sea && flow >= MIN_FLOW && !slight && risen;
        }
    }

    public void node(int cx, int cz, Node out) {
        Region r = region(cx, cz);
        int k = (cz - r.originZ) * SIDE + (cx - r.originX);
        out.x = r.x[k];
        out.z = r.z[k];
        out.e = r.e[k];
        out.flow = r.flow[k];
        out.down = r.down[k];
        out.sea = out.e < 0;
        out.level = r.level[k];
        out.pass = r.pass[k];
        out.basin = r.basin[k];
        out.slight = r.slight[k];
        out.risen = r.risen[k];
    }

    /** Full channel width for a flow. */
    public static double widthOf(int flow) {
        // even the smallest stream is a proper brook, a few strides across
        return Math.min(190.0, 6.0 + 1.6 * Math.pow(flow, 1.1));
    }

    /** Lake radius for the flow gathered by a basin with no way out. */
    private static double lakeRadius(int flow) {
        return Math.min(360.0, 60.0 + 22.0 * Math.sqrt(flow));
    }

    // ---------------------------------------------------------------------------------------------- river segments

    /** Every river sub-segment that can shape a column of this cell. */
    private float[] segments(int cx, int cz) {
        long k = GridCaches.key(cx, cz);
        float[] s = cellSegments.get(k);
        if (s == null) {
            GridCaches.trim(cellSegments, 8192, k);
            s = cellSegments.computeIfAbsent(k, kk -> buildSegments(cx, cz));
        }
        return s;
    }

    private float[] buildSegments(int cx, int cz) {
        double reach = 100.0 + MAX_VALLEY + 40.0;
        double minX = cx * (double) CELL - reach, maxX = (cx + 1) * (double) CELL + reach;
        double minZ = cz * (double) CELL - reach, maxZ = (cz + 1) * (double) CELL + reach;
        float[] buf = new float[SEG * 64];
        int n = 0;
        Node b = new Node(), a = new Node(), d = new Node();
        for (int j = cz - 3; j <= cz + 3; j++) {
            for (int i = cx - 3; i <= cx + 3; i++) {
                node(i, j, b);
                boolean hasDown = !b.sea && b.down >= 0;
                if (!b.sea && !b.stream()) {
                    continue; // a land node that carries no stream has none above it either
                }
                double endX = b.x, endZ = b.z, endLevel = b.level;
                if (hasDown) {
                    node(i + DX[b.down], j + DZ[b.down], d);
                    endX = (b.x + d.x) * 0.5;
                    endZ = (b.z + d.z) * 0.5;
                    endLevel = Math.min((b.level + d.level) * 0.5, b.pass);
                }
                boolean fed = false;
                for (int u = 0; u < 8; u++) {
                    node(i + DX[u], j + DZ[u], a);
                    if (!a.stream() || a.down != 7 - u) {
                        continue; // direction u seen from b is 7 - u seen from the neighbour
                    }
                    fed = true;
                    double wa = widthOf(a.flow) * 0.5;
                    double wb = b.sea ? Math.min(120.0, wa * 2.2) : hasDown ? widthOf(b.flow) * 0.5 : wa;
                    if (n + SUBDIV * SEG > buf.length) {
                        buf = Arrays.copyOf(buf, buf.length * 2);
                    }
                    n = curve(buf, n, (a.x + b.x) * 0.5, (a.z + b.z) * 0.5, b.x, b.z, endX, endZ, wa, wa, wb,
                            Math.min((a.level + b.level) * 0.5, a.pass), b.level, endLevel, minX, maxX, minZ, maxZ);
                }
                if (!fed && hasDown) {
                    // a spring: the stream starts at the node itself
                    double wb = widthOf(b.flow) * 0.5;
                    if (n + SUBDIV * SEG > buf.length) {
                        buf = Arrays.copyOf(buf, buf.length * 2);
                    }
                    n = curve(buf, n, b.x, b.z, (b.x * 3 + endX) * 0.25, (b.z * 3 + endZ) * 0.25, endX, endZ, 2.0, wb * 0.8, wb,
                            b.level, b.level, endLevel, minX, maxX, minZ, maxZ);
                }
            }
        }
        return Arrays.copyOf(buf, n);
    }

    /** Appends a quadratic curve as sub-segments, keeping those near the box; width and level run start, middle, end. */
    private int curve(float[] buf, int n, double x0, double z0, double cx, double cz, double x1, double z1,
            double w0, double wm, double w1, double l0, double lm, double l1, double minX, double maxX, double minZ, double maxZ) {
        double px = x0, pz = z0, pw = w0, pl = l0;
        for (int s = 1; s <= SUBDIV; s++) {
            double t = s / (double) SUBDIV, it = 1 - t;
            double qx = it * it * x0 + 2 * it * t * cx + t * t * x1, qz = it * it * z0 + 2 * it * t * cz + t * t * z1;
            double qw = t <= 0.5 ? Noise.lerp(w0, wm, t * 2) : Noise.lerp(wm, w1, t * 2 - 1);
            double ql = t <= 0.5 ? Noise.lerp(l0, lm, t * 2) : Noise.lerp(lm, l1, t * 2 - 1);
            if (s < SUBDIV && s != SUBDIV / 2) {
                // the lava stays under the ground beside it all along and never rises again downstream; nor does it
                // drop below where this stretch has to arrive, since the next one starts there
                ql = Math.max(t <= 0.5 ? lm : l1, Math.min(Math.min(ql, pl), levelBound(qx, qz)));
            }
            double pad = Math.max(pw, qw);
            if (Math.max(px, qx) + pad >= minX && Math.min(px, qx) - pad <= maxX
                    && Math.max(pz, qz) + pad >= minZ && Math.min(pz, qz) - pad <= maxZ) {
                buf[n++] = (float) px;
                buf[n++] = (float) pz;
                buf[n++] = (float) qx;
                buf[n++] = (float) qz;
                buf[n++] = (float) pw;
                buf[n++] = (float) qw;
                buf[n++] = (float) pl;
                buf[n++] = (float) ql;
            }
            px = qx;
            pz = qz;
            pw = qw;
            pl = ql;
        }
        return n;
    }

    /** The river nearest a point. */
    public static final class RiverHit {
        /** Distance to the lava's edge: negative inside the channel. {@link Double#MAX_VALUE} with no river near. */
        public double edge;
        public double width;
        public int level;
        /**
         * 0..1: how far out of every river's valley the point is. Taken over all of them, not the nearest, so the land never
         * jumps where one river's reach meets another's.
         */
        public double open;
        /** The height the ground must keep here so the banks beside it hold their lava in; set by the valley. */
        public double hold;
    }

    /**
     * The ground beside the rivers, for a column outside every channel: each river within reach pulls the ground down
     * toward its lava along a valley side about one block down for five across, and each holds its banks up above its
     * lava near it. Taking the lowest pull and the highest hold over all of them (not just the nearest river) keeps the
     * ground continuous where two reaches at different levels pass close, instead of standing a wall between them.
     *
     * @param hit takes the height the banks must keep, in {@link RiverHit#hold}
     */
    double valleyGround(double x, double z, double natural, double e, RiverHit hit) {
        double mx = meanderX(x, z), mz = meanderZ(x, z);
        float[] s = segments(Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(z), CELL));
        int coastCap = SEA_TOP + (int) (e * 400.0);
        double low = natural, hold = -1e9;
        for (int i = 0; i < s.length; i += SEG) {
            double ax = s[i], az = s[i + 1], dx = s[i + 2] - ax, dz = s[i + 3] - az;
            double len2 = dx * dx + dz * dz;
            double t = len2 < 1e-6 ? 0 : ((mx - ax) * dx + (mz - az) * dz) / len2;
            t = t < 0 ? 0 : t > 1 ? 1 : t;
            double ox = mx - (ax + dx * t), oz = mz - (az + dz * t);
            double half = s[i + 4] + (s[i + 5] - s[i + 4]) * t;
            double edge = Math.max(0, Math.sqrt(ox * ox + oz * oz) - half);
            double len = Math.sqrt(len2);
            // the bank answers for the lava a few blocks upstream of it too, where a step in the level lies beside it
            double bank = Math.floor(reachLevel(s, i, Math.max(0, t - 3.0 / Math.max(1.0, len)), len, BANK_RAMP) + 1e-4);
            double level = Math.min(bank, coastCap);
            // the valley sides come down to the banks' level, which past a lavafall slopes down after the lava
            double drop = natural - (level + 1.2);
            double side = Math.max(12.0 + 0.24 * half, Math.min(MAX_VALLEY, 6.0 + drop * 5.0));
            if (edge < side) {
                low = Math.min(low, Noise.lerp(Math.min(natural, level + 0.6), natural, Noise.smoothstep(0.0, 1.0, edge / side)));
            }
            // the bank holds its lava in, flush with it (no step up from the lava), and falls away gently behind
            // (the lava's own cap toward the coast comes from its own column, which may lie a block higher)
            hold = Math.max(hold, Math.min(bank, coastCap + 1) + 0.3 - Math.max(0, edge - 4.0) * 0.4);
        }
        hit.hold = hold;
        return Math.max(low, hold);
    }

    /**
     * Lava level along one stretch at {@code t}. A small drop runs down it in single steps; a big one (where the land
     * falls away under the river) is taken at once, in a lavafall a few blocks across at the middle of the stretch,
     * instead of a long staircase of rapids.
     */
    private static double reachLevel(float[] s, int i, double t, double len, double ramp) {
        double l0 = s[i + 6], l1 = s[i + 7], drop = l0 - l1;
        if (drop < 2.5) {
            return l0 + (l1 - l0) * t;
        }
        double span = Math.max(1.0, len);
        double w = Math.min(0.5, 1.5 / span);
        return l0 - drop * Noise.smoothstep(0.5 - w, Math.min(1.0, 0.5 + w + ramp / span), t);
    }

    /**
     * Blocks over which the ground beside a lavafall comes down after it: the lava drops at once, the banks follow
     * on a slope (always above the lava, so the pool above stays held), never as a wall across the valley.
     */
    private static final double BANK_RAMP = 18.0;

    /** Finds the river whose bank is nearest to a column (after the meander warp). */
    public void river(double x, double z, RiverHit hit) {
        double mx = meanderX(x, z), mz = meanderZ(x, z);
        float[] s = segments(Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(z), CELL));
        double best = Double.MAX_VALUE, bestW = 0, bestL = 0, open = 1.0;
        for (int i = 0; i < s.length; i += SEG) {
            double ax = s[i], az = s[i + 1], dx = s[i + 2] - ax, dz = s[i + 3] - az;
            double len2 = dx * dx + dz * dz;
            double t = len2 < 1e-6 ? 0 : ((mx - ax) * dx + (mz - az) * dz) / len2;
            t = t < 0 ? 0 : t > 1 ? 1 : t;
            double ox = mx - (ax + dx * t), oz = mz - (az + dz * t);
            double half = s[i + 4] + (s[i + 5] - s[i + 4]) * t;
            double edge = Math.sqrt(ox * ox + oz * oz) - half;
            double out = Math.max(0.0, edge) / Math.min(MAX_VALLEY, 30.0 + 5.0 * half);
            open = Math.min(open, out);
            double len = Math.sqrt(len2);
            if (edge < best) {
                best = edge;
                bestW = half * 2;
                bestL = reachLevel(s, i, t, len, 0.0);
            }
        }
        hit.open = Noise.smoothstep(0.0, 1.0, open);
        hit.edge = best;
        hit.width = bestW;
        hit.level = (int) Math.floor(bestL + 1e-4);
        hit.hold = -1e9;
    }

    // --------------------------------------------------------------------------------------------------------- lakes

    private static final ThreadLocal<Node> NODE = ThreadLocal.withInitial(Node::new);

    /**
     * A basin holds a lake wherever its floor lies under the level its rivers arrive at, out to a radius set by its flow.
     * Other lakes lie along the rivers themselves ({@link #tarn}). The land comes down to the shore around them, but never
     * under {@code hold}, the banks of the rivers running in.
     */
    double lake(int x, int z, double e, double floor, double h, double hold, OblivionColumn c) {
        int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
        Node n = NODE.get();
        double mx = Double.NaN, mz = 0;
        double rim = -1e9;
        for (int j = cz - 2; j <= cz + 2; j++) {
            for (int i = cx - 2; i <= cx + 2; i++) {
                node(i, j, n);
                if (n.sea || !n.basin || n.flow < MIN_FLOW) {
                    continue;
                }
                if (Double.isNaN(mx)) {
                    mx = x + 22.0 * nMeander.fbm(x / 140.0 + 9.0, z / 140.0, 2);
                    mz = z + 22.0 * nMeander.fbm(x / 140.0, z / 140.0 + 9.0, 2);
                }
                double radius = lakeRadius(n.flow);
                double d = Math.sqrt((mx - n.x) * (mx - n.x) + (mz - n.z) * (mz - n.z));
                if (d >= radius + 90.0) {
                    continue;
                }
                double pond = 30.0 + radius * 0.12;
                double below = n.level + 1.5 - floor;
                double under = d < pond ? Math.max(below, 3.0 * (1.0 - d / pond)) : below;
                if (d < radius && under > 0 && e > 0.012) {
                    double fade = Math.min(1.0, (radius - d) / 24.0);
                    h = Math.min(h, n.level - 1.0 - Math.min(14.0, under * 2.5) * fade);
                    if (h < n.level) {
                        c.lava = OblivionColumn.LAVA_LAKE;
                        c.riverWidth = 0;
                        c.fluidTop = Math.max(c.fluidTop, n.level);
                    }
                } else if (c.lava != OblivionColumn.LAVA_RIVER) {
                    // the shore: level with the lava, then up at about one block for every four
                    double away = Math.max(0, d - radius);
                    double cap = n.level + 1.2 + 4.0 * Math.max(0, -below) + away * 0.25;
                    h = Math.min(h, Noise.lerp(Math.max(cap, hold), Math.max(h, hold), Noise.smoothstep(40.0, 90.0, away)));
                    // the rim holds the lake in and falls away gently behind it, never as a wall
                    rim = Math.max(rim, n.level + 0.3 - Math.max(0, away - 6.0) * 0.4);
                }
            }
        }
        int tx = Math.floorDiv(cx, TARN_CELLS), tz = Math.floorDiv(cz, TARN_CELLS);
        for (int j = tz - 1; j <= tz + 1; j++) {
            for (int i = tx - 1; i <= tx + 1; i++) {
                double[] tarn = tarn(i, j);
                if (tarn.length == 0 || Math.abs(x - tarn[0]) > 480.0 || Math.abs(z - tarn[1]) > 480.0) {
                    continue;
                }
                // a ragged shore, with arms and points
                double d = Math.hypot(x - tarn[0], z - tarn[1]) * (1.0 + 0.34 * nMeander.fbm(x / 190.0 + 431.0, z / 190.0 - 271.0, 3));
                double radius = tarn[2];
                int level = (int) tarn[3];
                if (d >= radius + 90.0) {
                    continue;
                }
                if (d < radius) {
                    h = Math.min(h, level - 1.0 - Math.min(9.0, (radius - d) * 0.12));
                    c.lava = OblivionColumn.LAVA_LAKE;
                    c.riverWidth = 0;
                    c.fluidTop = level;
                } else if (c.lava == OblivionColumn.LAVA_NONE) {
                    double away = d - radius;
                    double cap = Math.max(level + 1.2 + away * 0.25, hold);
                    h = Math.min(h, Noise.lerp(cap, Math.max(h, hold), Noise.smoothstep(40.0, 90.0, away)));
                    rim = Math.max(rim, level + 0.3 - Math.max(0, away - 6.0) * 0.4);
                }
            }
        }
        return c.lava == OblivionColumn.LAVA_NONE ? Math.max(h, rim) : h;
    }

    /** River cells to a side of the square that may hold one tarn. */
    private static final int TARN_CELLS = 6;
    private static final double[] NO_TARN = new double[0];
    private final ConcurrentHashMap<Long, double[]> tarns = new ConcurrentHashMap<>();

    /**
     * A lake strung on a river: {x, z, radius, level}, or nothing. It opens at the strongest node of its square, in low
     * country away from the shore and the ranges, so a river runs in on one side and out on the other.
     */
    public double[] tarn(int tx, int tz) {
        long k = GridCaches.key(tx, tz);
        double[] t = tarns.get(k);
        if (t == null) {
            GridCaches.trim(tarns, 4096, k);
            t = tarns.computeIfAbsent(k, kk -> buildTarn(tx, tz));
        }
        return t;
    }

    /** Blocks to a side of the square that may hold one tarn. */
    public static int tarnSize() {
        return TARN_CELLS * CELL;
    }

    /** The lavafalls whose stretch of river lies in a cell, as {x, z, blocks}, before the river's own wandering. */
    public double[][] falls(int cx, int cz) {
        float[] s = segments(cx, cz);
        double[][] found = new double[s.length / SEG][];
        int n = 0;
        for (int i = 0; i < s.length; i += SEG) {
            double x = (s[i] + s[i + 2]) * 0.5, z = (s[i + 1] + s[i + 3]) * 0.5;
            // the same drop from which reachLevel lets the lava fall at once
            if (s[i + 6] - s[i + 7] >= 2.5 && Math.floor(x / CELL) == cx && Math.floor(z / CELL) == cz) {
                found[n++] = new double[] {x, z, s[i + 6] - s[i + 7]};
            }
        }
        return Arrays.copyOf(found, n);
    }

    private double[] buildTarn(int tx, int tz) {
        if (Noise.unit(Noise.hash(seed, tx, tz, 51)) > 0.9) {
            return NO_TARN;
        }
        Node n = new Node();
        double[] best = NO_TARN;
        int flow = 3;
        for (int j = 1; j < TARN_CELLS - 1; j++) {
            for (int i = 1; i < TARN_CELLS - 1; i++) {
                node(tx * TARN_CELLS + i, tz * TARN_CELLS + j, n);
                if (!n.stream() || n.basin || n.flow <= flow || n.level <= SEA_TOP + 2) {
                    continue;
                }
                double radius = Math.min(215.0, 70.0 + 14.0 * Math.sqrt(n.flow) + 70.0 * Noise.unit(Noise.hash(seed, tx, tz, 52)));
                if (ground.holdsLake(n.x, n.z, radius, n.level)) {
                    flow = n.flow;
                    best = new double[] {n.x, n.z, radius, n.level};
                }
            }
        }
        return best;
    }
}
