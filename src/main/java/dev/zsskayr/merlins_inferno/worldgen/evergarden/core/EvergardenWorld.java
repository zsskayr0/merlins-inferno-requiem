package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.concurrent.ConcurrentHashMap;

/**
 * The Evergarden's geography, as a pure function of the world seed and a block column: continents and seas, mountain
 * belts, a drainage network of rivers and lakes, volcanoes and the biome on top. No Minecraft types, so the same code
 * shapes the chunks in game and draws the audit maps offline ({@code tools/evergarden/Preview.java}).
 *
 * <p><b>Elevation.</b> {@link #elevation} is a smooth continental field: below 0 is sea floor, above it land rising
 * inland and under the mountain belts. {@link #floorY} turns it into the height of the valley floor, and hills and
 * ridges are only ever added on top of that floor.
 *
 * <p><b>Rivers.</b> One node per {@value #CELL}-block cell (jittered). A node drains into its lowest neighbour, so every
 * river runs downhill to the sea or to a lake in a basin with no way out. Its flow is the number of nodes that reach it
 * within {@value #HOPS} hops, a purely local count: any column can be answered from the cells around it, with no seam
 * anywhere. Because the water level of a node is a function of its elevation alone, levels only ever fall downstream,
 * in one-block steps. Rivers come first and the relief yields to them: hills and ridges fade toward the channel, which
 * is what opens the valleys.
 *
 * <p>Thread-safe; the node regions and per-cell river lists are computed lazily and cached.
 */
public final class EvergardenWorld {
    /** Highest water block of the sea ({@code sea_level} 63). */
    public static final int SEA_TOP = 62;
    public static final int CELL = 256;
    /** How far upstream a node counts its flow. */
    public static final int HOPS = 32;
    /** Nodes with less flow than this carry no visible stream. */
    public static final int MIN_FLOW = 2;
    public static final int MAX_HEIGHT = 300;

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
    private static final double MAX_VALLEY = 320.0;
    private static final int VOLCANO_CELL = 2600;
    /** Full width from which a river is strong enough to cut its valley through a mountain belt. */
    private static final double GIANT_RIVER = 46.0;
    /** Mountain uplift, in blocks, above which lesser rivers are left out. */
    private static final double MOUNTAIN_FOOT = 10.0;

    private final long seed;
    private final Noise nCont, nWarp, nBelt, nRidge, nHill, nEro, nIsle, nClimate, nMeander, nDetail;
    private final ConcurrentHashMap<Long, Region> regions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Waters> cellWaters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Volcano> volcanoes = new ConcurrentHashMap<>();

    public EvergardenWorld(long seed) {
        this.seed = seed;
        nCont = new Noise(seed ^ 0x45564552L);
        nWarp = new Noise(seed ^ 0x57415250L);
        nBelt = new Noise(seed ^ 0x42454C54L);
        nRidge = new Noise(seed ^ 0x52494447L);
        nHill = new Noise(seed ^ 0x48494C4CL);
        nEro = new Noise(seed ^ 0x45524F53L);
        nIsle = new Noise(seed ^ 0x49534C45L);
        nClimate = new Noise(seed ^ 0x434C494DL);
        nMeander = new Noise(seed ^ 0x4D45414EL);
        nDetail = new Noise(seed ^ 0x44455441L);
    }

    public long seed() {
        return seed;
    }

    // ------------------------------------------------------------------------------------------- continental fields

    /** 0..1: inside a mountain belt. Belts follow the zero line of a very wide noise, so they run long and connected. */
    private double belt(double wx, double wz) {
        double line = 1.0 - Math.abs(nBelt.fbm(wx / 6400.0, wz / 6400.0, 2));
        double band = Noise.smoothstep(0.74, 0.93, line);
        double patch = Noise.smoothstep(-0.35, 0.15, nBelt.fbm(wx / 3800.0 + 211.0, wz / 3800.0 - 97.0, 2));
        return band * patch;
    }

    /** Mountain belt strength at a block position (the belt field reads warped coordinates). */
    private double beltAt(double x, double z) {
        double wx = x + 650.0 * nWarp.fbm(x / 2900.0, z / 2900.0, 2);
        double wz = z + 650.0 * nWarp.fbm(x / 2900.0 + 91.7, z / 2900.0 - 37.3, 2);
        return belt(wx, wz);
    }

    /** The continental field: below 0 sea floor, above it land, higher inland and under the belts. */
    public double elevation(double x, double z) {
        double wx = x + 650.0 * nWarp.fbm(x / 2900.0, z / 2900.0, 2);
        double wz = z + 650.0 * nWarp.fbm(x / 2900.0 + 91.7, z / 2900.0 - 37.3, 2);
        double c = nCont.fbm(wx / 5200.0, wz / 5200.0, 4) * 1.35 + 0.13;
        double e = c + 0.30 * belt(wx, wz) * Noise.smoothstep(-0.02, 0.2, c);
        // trunk valleys: long shallow troughs that gather the streams of a region into one river
        double trunk = 1.0 - Math.abs(nBelt.fbm(wx / 3100.0 - 517.0, wz / 3100.0 + 263.0, 2));
        e -= 0.10 * Noise.smoothstep(0.78, 1.0, trunk) * Noise.smoothstep(0.04, 0.22, c);
        // archipelagos: clusters of islands on the shelf of some seas
        double shelf = Noise.smoothstep(-0.62, -0.3, c) * (1.0 - Noise.smoothstep(-0.1, -0.02, c));
        if (shelf > 0) {
            double cluster = Noise.smoothstep(0.1, 0.45, nIsle.fbm(x / 3000.0 + 13.0, z / 3000.0 - 7.0, 2));
            if (cluster > 0) {
                double isle = nIsle.fbm(x / 460.0, z / 460.0, 3) - 0.12;
                if (isle > 0) {
                    e += shelf * cluster * isle * 2.1;
                }
            }
        }
        // the shore line wanders: coves, points and bars, so a beach never runs as one ruled line with its steps
        // parallel to the water
        double shore = Math.abs(e);
        if (shore < 0.045) {
            double wander = 0.0045 * nDetail.fbm(x / 120.0 + 733.0, z / 120.0 - 291.0, 2) + 0.0016 * nDetail.fbm(x / 33.0 - 58.0, z / 33.0 + 144.0, 2);
            e += wander * (1.0 - Noise.smoothstep(0.015, 0.045, shore));
        }
        return e;
    }

    /** Height of the valley floor (land) or sea floor for a continental elevation; monotonic. */
    public static double floorY(double e) {
        if (e < 0) {
            double d = -e;
            // a short shelf, then a real drop: open sea lies 35 to 50 blocks deep
            // the bed leaves the shore at once, a block under the water, and keeps sinking: no flat sill of uniform
            // depth runs along the beach
            return d < 0.03 ? 61.9 - 263.0 * d : 54.0 - 29.0 * Noise.smoothstep(0.03, 0.22, d) - 13.0 * Noise.smoothstep(0.22, 0.65, d);
        }
        if (e < 0.012) {
            // the shore starts flush with the water (top block at sea level), not a block above it
            return 62.2 + 256.7 * e;
        }
        return 65.28 + 13.0 * Noise.smoothstep(0.012, 0.30, e) + 46.0 * Noise.smoothstep(0.25, 0.95, e);
    }

    /** Highest water block of a river or lake node at this elevation. */
    private static int levelOf(double e) {
        return Math.max(SEA_TOP, (int) Math.floor(floorY(e)) - 1);
    }

    /**
     * The lowest the land can lie at a point: the valley floor less the small unevenness, brought down where an Emerald
     * Grove levels the ground or a marsh lies almost at the water. Rivers are kept under it, so no river ever runs
     * above the plain beside it on a bank of its own.
     */
    private double groundFloor(double x, double z) {
        double e = elevation(x, z);
        double g = floorY(e) - 0.9;
        if (e <= 0) {
            return g;
        }
        double[] at = new double[3];
        double raw = groveRaw((int) Math.floor(x), (int) Math.floor(z), at);
        if (raw > -0.4) {
            double level = Noise.smoothstep(-0.4, 0.04, raw) * Noise.smoothstep(0.0, 0.07, e);
            g = Math.min(g, Noise.lerp(g, at[2] - 3.4, level));
        }
        if (e < 0.17) {
            double cliff = Noise.smoothstep(0.3, 0.5, nEro.fbm(x / 1500.0 - 301.0, z / 1500.0 + 77.0, 2));
            double marsh = marsh(x, z, e, humidity(x, z), cliff) * (1.0 - Noise.smoothstep(-0.35, -0.05, raw));
            g = Noise.lerp(g, Math.min(g, SEA_TOP + 0.3), marsh);
        }
        return g;
    }

    /** Highest water a river may carry at a point: a block and more under the lowest the ground can lie there. */
    private int levelBound(double x, double z) {
        return Math.max(SEA_TOP, (int) Math.floor(groundFloor(x, z) - 1.0));
    }

    /** Wet lowland weight by the coast and the river mouths (0 to 1). */
    private double marsh(double x, double z, double e, double humidity, double cliff) {
        // every condition fades in and out, so a marsh never ends on a line where the ground jumps
        if (e < 0.17 && humidity > -0.1 && cliff < 0.5) {
            double away = (1.0 - Noise.smoothstep(0.3, 0.5, cliff)) * (1.0 - Noise.smoothstep(0.0, 0.12, beltAt(x, z)));
            return away * Noise.smoothstep(-0.1, 0.25, humidity) * (1.0 - Noise.smoothstep(0.11, 0.17, e)) * Noise.smoothstep(0.004, 0.014, e)
                    * Noise.smoothstep(0.05, 0.3, nEro.fbm(x / 1700.0 + 613.0, z / 1700.0 - 207.0, 2) + 0.45);
        }
        return 0;
    }

    public double temperature(double x, double z) {
        return nClimate.fbm(x / 7000.0, z / 7000.0, 2) * 1.5;
    }

    public double humidity(double x, double z) {
        return nClimate.fbm(x / 2100.0 + 733.0, z / 2100.0 + 119.0, 3) * 1.4;
    }

    // ------------------------------------------------------------------------------------------------- river nodes

    /** The drainage nodes of a block of cells, with the halo their flow count needs. */
    private final class Region {
        final int originX, originZ; // cell coordinates of local (0, 0)
        final float[] x = new float[SIDE * SIDE], z = new float[SIDE * SIDE];
        final double[] e = new double[SIDE * SIDE];
        final byte[] down = new byte[SIDE * SIDE];
        final boolean[] basin = new boolean[SIDE * SIDE];
        final int[] flow = new int[SIDE * SIDE];
        final int[] level = new int[SIDE * SIDE];
        /** Lowest level bound met on the way to the node downstream (the water must pass under it). */
        final int[] pass = new int[SIDE * SIDE];

        Region(int rx, int rz) {
            originX = rx * REGION - HALO;
            originZ = rz * REGION - HALO;
            for (int j = 0; j < SIDE; j++) {
                for (int i = 0; i < SIDE; i++) {
                    int cx = originX + i, cz = originZ + j, k = j * SIDE + i;
                    long h = Noise.hash(seed, cx, cz, 1);
                    x[k] = (float) ((cx + 0.5 + (Noise.unit(h) - 0.5) * 0.6) * CELL);
                    z[k] = (float) ((cz + 0.5 + (Noise.unit(h >>> 7 ^ h << 23) - 0.5) * 0.6) * CELL);
                    e[k] = elevation(x[k], z[k]);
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
            // water only ever falls: a node stands no higher than anything that reaches it within HOPS hops
            for (int k = 0; k < level.length; k++) {
                level[k] = e[k] < 0 ? levelOf(e[k]) : Math.min(levelOf(e[k]), levelBound(x[k], z[k]));
                pass[k] = Integer.MAX_VALUE;
                if (e[k] >= 0 && down[k] >= 0) {
                    // the ground between two nodes may dip below both: the water has to go under it, so the reach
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
                java.util.Arrays.fill(next, 0);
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
        }
    }

    private static long key(int a, int b) {
        return ((long) a << 32) ^ (b & 0xFFFFFFFFL);
    }

    private Region region(int cx, int cz) {
        int rx = Math.floorDiv(cx, REGION), rz = Math.floorDiv(cz, REGION);
        long k = key(rx, rz);
        Region r = regions.get(k);
        if (r == null) {
            dev.zsskayr.merlins_inferno.worldgen.GridCaches.trim(regions, 96, k);
            r = regions.computeIfAbsent(k, kk -> new Region(rx, rz));
        }
        return r;
    }

    /** A node as seen from its own region, where its flow is exact. */
    private static final class Node {
        double x, z, e;
        int flow, down, level, pass;
        boolean sea, basin;

        boolean stream() {
            return !sea && flow >= MIN_FLOW;
        }
    }

    private void node(int cx, int cz, Node out) {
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
    }

    /** Full channel width for a flow. */
    public static double widthOf(int flow) {
        // even the smallest stream is a proper brook, a few strides across
        return Math.min(190.0, 6.0 + 1.1 * Math.pow(flow, 1.1));
    }

    /** Lake radius for the flow gathered by a basin with no way out. */
    private static double lakeRadius(int flow) {
        return Math.min(360.0, 60.0 + 22.0 * Math.sqrt(flow));
    }

    // ---------------------------------------------------------------------------------------------- river segments

    /** The rivers and lakes that can shape a column of one cell. */
    private static final class Waters {
        final float[] segments;
        /** Per segment, the box round it and its greatest half width: {@value #BOX} floats, min x, max x, min z, max z, half width. */
        final float[] boxes;
        /** Basins that may hold a lake: x, z, flow and level of each. */
        final double[] basins;

        Waters(float[] segments, double[] basins) {
            this.segments = segments;
            this.basins = basins;
            boxes = new float[segments.length / SEG * BOX];
            for (int i = 0, b = 0; i < segments.length; i += SEG, b += BOX) {
                boxes[b] = Math.min(segments[i], segments[i + 2]);
                boxes[b + 1] = Math.max(segments[i], segments[i + 2]);
                boxes[b + 2] = Math.min(segments[i + 1], segments[i + 3]);
                boxes[b + 3] = Math.max(segments[i + 1], segments[i + 3]);
                boxes[b + 4] = Math.max(segments[i + 4], segments[i + 5]);
            }
        }

        /** Whether the water's edge of a segment surely lies more than {@code reach} blocks from a point. */
        boolean beyond(int b, double x, double z, double reach) {
            double dx = Math.max(0, Math.max(boxes[b] - x, x - boxes[b + 1])), dz = Math.max(0, Math.max(boxes[b + 2] - z, z - boxes[b + 3]));
            double far = reach + boxes[b + 4] + 0.01; // the hundredth covers rounding
            return far < 0 || dx * dx + dz * dz > far * far;
        }
    }

    private static final int BOX = 5;

    private Waters waters(int cx, int cz) {
        long k = key(cx, cz);
        Waters w = cellWaters.get(k);
        if (w == null) {
            if (cellWaters.size() > 8192) {
                cellWaters.clear();
            }
            w = cellWaters.computeIfAbsent(k, kk -> new Waters(buildSegments(cx, cz), buildBasins(cx, cz)));
        }
        return w;
    }

    private double[] buildBasins(int cx, int cz) {
        double[] buf = new double[4 * 25];
        int count = 0;
        Node n = new Node();
        for (int j = cz - 2; j <= cz + 2; j++) {
            for (int i = cx - 2; i <= cx + 2; i++) {
                node(i, j, n);
                if (n.sea || !n.basin || n.flow < MIN_FLOW) {
                    continue;
                }
                buf[count++] = n.x;
                buf[count++] = n.z;
                buf[count++] = n.flow;
                buf[count++] = n.level;
            }
        }
        return java.util.Arrays.copyOf(buf, count);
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
                    continue; // a land node too small to carry a stream has no stream above it either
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
                        buf = java.util.Arrays.copyOf(buf, buf.length * 2);
                    }
                    n = curve(buf, n, (a.x + b.x) * 0.5, (a.z + b.z) * 0.5, b.x, b.z, endX, endZ, wa, wa, wb,
                            Math.min((a.level + b.level) * 0.5, a.pass), b.level, endLevel, minX, maxX, minZ, maxZ);
                }
                if (!fed && hasDown) {
                    // a spring: the stream starts at the node itself
                    double wb = widthOf(b.flow) * 0.5;
                    if (n + SUBDIV * SEG > buf.length) {
                        buf = java.util.Arrays.copyOf(buf, buf.length * 2);
                    }
                    n = curve(buf, n, b.x, b.z, (b.x * 3 + endX) * 0.25, (b.z * 3 + endZ) * 0.25, endX, endZ, 2.0, wb * 0.8, wb,
                            b.level, b.level, endLevel, minX, maxX, minZ, maxZ);
                }
            }
        }
        return java.util.Arrays.copyOf(buf, n);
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
                // the water stays under the ground beside it all along and never rises again downstream; nor does it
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
        /** Distance to the water's edge: negative inside the channel. {@link Double#MAX_VALUE} with no river near. */
        public double edge;
        public double width;
        public int level;
        /** Highest level among the channels within a bank's width of the point, or {@link Integer#MIN_VALUE}. */
        public int held;
        /** What the search found on the way, for the rest of the same column: its cell's waters and its place after the meander warp. */
        private Waters waters;
        private double mx, mz;
    }

    /**
     * The ground beside the rivers, for a column outside every channel: each river within reach pulls the ground down
     * toward its water along a valley side about one block down for five across, and each holds its banks up above its
     * water near it. Taking the lowest pull and the highest hold over all of them (not just the nearest river) keeps the
     * ground continuous where two reaches at different levels pass close, instead of standing a wall between them.
     *
     * @param hit what {@link #river} found for this very column
     * @param uplift mountain uplift here: lesser rivers' valleys fade out as it grows (they do not cut the ranges)
     */
    private double valleyGround(RiverHit hit, double natural, double e, double uplift) {
        double fade = Noise.smoothstep(MOUNTAIN_FOOT * 0.4, MOUNTAIN_FOOT * 2.5, uplift);
        double mx = hit.mx, mz = hit.mz;
        Waters waters = hit.waters;
        float[] s = waters.segments;
        int coastCap = SEA_TOP + (int) (e * 400.0);
        double low = natural, hold = -1e9;
        // no pull below brings the ground under this, so a bank that would hold it no higher does not count
        double least = Math.min(natural, SEA_TOP) - 0.01;
        for (int i = 0, b = 0; i < s.length; i += SEG, b += BOX) {
            if (fade >= 1.0 && waters.boxes[b + 4] * 2 < GIANT_RIVER - 0.01) {
                continue;
            }
            // past both the foot of its valley side and the reach of its bank, a river changes nothing here
            double lowest = Math.min(Math.min(s[i + 6], s[i + 7]) - 1.0, coastCap), highest = Math.min(Math.max(s[i + 6], s[i + 7]) + 0.01, coastCap + 1);
            double sides = Math.max(12.0 + 0.24 * waters.boxes[b + 4], Math.min(MAX_VALLEY, 6.0 + (natural - (lowest + 1.2)) * 5.0));
            if (waters.beyond(b, mx, mz, Math.max(sides, 4.0 + (highest + 0.3 - least) / 0.4))) {
                continue;
            }
            double ax = s[i], az = s[i + 1], dx = s[i + 2] - ax, dz = s[i + 3] - az;
            double len2 = dx * dx + dz * dz;
            double t = len2 < 1e-6 ? 0 : ((mx - ax) * dx + (mz - az) * dz) / len2;
            t = t < 0 ? 0 : t > 1 ? 1 : t;
            double ox = mx - (ax + dx * t), oz = mz - (az + dz * t);
            double half = s[i + 4] + (s[i + 5] - s[i + 4]) * t;
            boolean lesser = half * 2 < GIANT_RIVER;
            if (lesser && fade >= 1.0) {
                continue;
            }
            double edge = Math.max(0, Math.sqrt(ox * ox + oz * oz) - half);
            double len = Math.sqrt(len2);
            // the bank answers for the water a few blocks upstream of it too, where a step in the level lies beside it
            double bank = Math.floor(reachLevel(s, i, Math.max(0, t - 3.0 / Math.max(1.0, len)), len, BANK_RAMP) + 1e-4);
            double level = Math.min(bank, coastCap);
            // the valley sides come down to the banks' level, which past a waterfall slopes down after the water
            double drop = natural - (level + 1.2);
            double side = Math.max(12.0 + 0.24 * half, Math.min(MAX_VALLEY, 6.0 + drop * 5.0));
            if (edge < side) {
                double pulled = Noise.lerp(Math.min(natural, level + 0.6), natural, Noise.smoothstep(0.0, 1.0, edge / side));
                low = Math.min(low, lesser ? Noise.lerp(pulled, natural, fade) : pulled);
            }
            // the bank holds its water in, flush with it (no step up from the water), and falls away gently behind
            // (the water's own cap toward the coast comes from its own column, which may lie a block higher)
            hold = Math.max(hold, Math.min(bank, coastCap + 1) + 0.3 - Math.max(0, edge - 4.0) * 0.4);
        }
        return Math.max(low, hold);
    }

    /**
     * Water level along one stretch at {@code t}. A small drop runs down it in single steps; a big one (where the land
     * falls away under the river) is taken at once, in a waterfall a few blocks across at the middle of the stretch,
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
     * Blocks over which the ground beside a waterfall comes down after it: the water drops at once, the banks follow
     * on a slope (always above the water, so the pool above stays held), never as a wall across the valley.
     */
    private static final double BANK_RAMP = 18.0;

    /** Finds the river whose bank is nearest to a column (after the meander warp). */
    public void river(double x, double z, RiverHit hit) {
        // the channels wander at two scales: broad loops, and the smaller bends within them
        double mx = x + 52.0 * nMeander.fbm(x / 420.0, z / 420.0, 2) + 26.0 * nMeander.fbm(x / 150.0 + 311.0, z / 150.0 - 97.0, 2)
                + 6.0 * nMeander.fbm(x / 55.0 - 71.0, z / 55.0 + 13.0, 1);
        double mz = z + 52.0 * nMeander.fbm(x / 420.0 + 57.0, z / 420.0 - 41.0, 2) + 26.0 * nMeander.fbm(x / 150.0 - 233.0, z / 150.0 + 179.0, 2)
                + 6.0 * nMeander.fbm(x / 55.0 + 88.0, z / 55.0 - 140.0, 1);
        Waters waters = waters(Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(z), CELL));
        float[] s = waters.segments;
        hit.waters = waters;
        hit.mx = mx;
        hit.mz = mz;
        double best = Double.MAX_VALUE, bestW = 0, bestL = 0, held = -1e9;
        for (int i = 0, b = 0; i < s.length; i += SEG, b += BOX) {
            if (waters.beyond(b, mx, mz, Math.max(best, 5.0))) {
                continue;
            }
            double ax = s[i], az = s[i + 1], dx = s[i + 2] - ax, dz = s[i + 3] - az;
            double len2 = dx * dx + dz * dz;
            double t = len2 < 1e-6 ? 0 : ((mx - ax) * dx + (mz - az) * dz) / len2;
            t = t < 0 ? 0 : t > 1 ? 1 : t;
            double ox = mx - (ax + dx * t), oz = mz - (az + dz * t);
            double half = s[i + 4] + (s[i + 5] - s[i + 4]) * t;
            double edge = Math.sqrt(ox * ox + oz * oz) - half;
            double len = Math.sqrt(len2);
            if (edge < 5.0) {
                held = Math.max(held, reachLevel(s, i, t, len, BANK_RAMP));
            }
            if (edge < best) {
                best = edge;
                bestW = half * 2;
                bestL = reachLevel(s, i, t, len, 0.0);
            }
        }
        hit.edge = best;
        hit.width = bestW;
        hit.level = (int) Math.floor(bestL + 1e-4);
        hit.held = held < -1e8 ? Integer.MIN_VALUE : (int) Math.floor(held + 1e-4);
    }

    // ----------------------------------------------------------------------------------------------------- volcanoes

    private static final class Volcano {
        static final Volcano NONE = new Volcano();
        double x, z, radius, base, peak, crater;
        boolean active;
    }

    private Volcano volcano(int vx, int vz) {
        long k = key(vx, vz);
        Volcano v = volcanoes.get(k);
        if (v == null) {
            if (volcanoes.size() > 4096) {
                volcanoes.clear();
            }
            v = volcanoes.computeIfAbsent(k, kk -> buildVolcano(vx, vz));
        }
        return v;
    }

    private Volcano buildVolcano(int vx, int vz) {
        long h = Noise.hash(seed, vx, vz, 2);
        if (Noise.unit(h) > 0.42) {
            return Volcano.NONE;
        }
        Volcano v = new Volcano();
        v.x = (vx + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, vx, vz, 3))) * VOLCANO_CELL;
        v.z = (vz + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, vx, vz, 4))) * VOLCANO_CELL;
        double e = elevation(v.x, v.z);
        // cones rise from open sea shelves (volcanic islands) or from land away from the high interior
        if (e < -0.5 || e > 0.45) {
            return Volcano.NONE;
        }
        v.radius = 200.0 + 190.0 * Noise.unit(Noise.hash(seed, vx, vz, 5));
        RiverHit hit = new RiverHit();
        river(v.x, v.z, hit);
        if (hit.edge < v.radius * 0.9) {
            return Volcano.NONE; // rivers keep their valleys
        }
        double height = 85.0 + 110.0 * Noise.unit(Noise.hash(seed, vx, vz, 6));
        v.base = e < 0 ? floorY(e) : floorY(e) + 2.0;
        v.peak = Math.min(MAX_HEIGHT - 8.0, Math.max(v.base, 63.0) + height);
        v.crater = v.radius * (0.11 + 0.05 * Noise.unit(Noise.hash(seed, vx, vz, 7)));
        v.active = Noise.unit(Noise.hash(seed, vx, vz, 8)) < 0.16;
        return v;
    }

    // --------------------------------------------------------------------------------------------------------- sample

    /** Fills {@code c} for one block column. */
    public void sample(int x, int z, Column c) {
        double e = elevation(x, z);
        double floor = floorY(e);
        double temperature = temperature(x, z), humidity = humidity(x, z);
        c.elevation = e;
        c.temperature = temperature;
        c.humidity = humidity;
        c.fluidTop = Column.NO_FLUID;
        c.lava = false;
        c.water = Column.WATER_NONE;
        c.riverWidth = 0;
        c.volcano = 0;
        c.activeVolcano = false;
        c.belt = 0;
        c.marsh = 0;
        c.region = nClimate.fbm(x / 2600.0 + 311.0, z / 2600.0 - 97.0, 2) * 1.4;
        c.wild = nClimate.fbm(x / 3400.0 + 901.0, z / 3400.0 - 455.0, 2) * 1.5;
        c.nest = e > 0.05 ? nest(x, z) : 0;
        double[] groveAt = new double[3];
        double groveRaw = e > -0.05 ? groveRaw(x, z, groveAt) : -1;
        c.grove = Math.max(0, groveRaw);
        // now and then a grove holds a sodden hollow: Gloommire under the giants
        c.shore = nDetail.fbm(x / 26.0 - 377.0, z / 26.0 + 812.0, 2);
        // the groves hold no marsh of their own: the Gloommire lies apart from them
        c.mire = 0;

        double h;
        boolean beachable = false;
        if (e < 0) {
            // the sea floor rolls more the deeper it lies, and never rises out of the water: land begins at the shore line
            h = Math.min(SEA_TOP - 0.4, floor + (0.6 + 3.4 * Noise.smoothstep(0.0, 0.08, -e)) * nDetail.fbm(x / 95.0, z / 95.0, 2)
                    + 0.7 * nDetail.fbm(x / 21.0 + 57.0, z / 21.0 - 160.0, 2) * (1.0 - Noise.smoothstep(0.0, 0.03, -e)));
            beachable = Noise.smoothstep(0.3, 0.5, nEro.fbm(x / 1500.0 - 301.0, z / 1500.0 + 77.0, 2)) < 0.5;
            RiverHit hit = HIT.get();
            river(x, z, hit);
            if (hit.edge < 0) {
                // an estuary keeps its channel a little way out to sea, with the river's own cross-section, so the bed runs
                // on from the land without a step and its sides rise to the sea floor without walls
                double half = hit.width * 0.5;
                double in = Math.min(1.0, -hit.edge / half);
                h = Math.min(h, SEA_TOP - 1.0 - Math.min(9.0, 0.8 + hit.width * 0.08) * in * (2.0 - in));
            }
            c.water = Column.WATER_OCEAN;
        } else {
            RiverHit hit = HIT.get();
            river(x, z, hit);
            double valley = Math.min(MAX_VALLEY, 30.0 + 2.5 * hit.width);
            double open = hit.edge >= valley ? 1.0 : hit.edge <= 0 ? 0.0 : Noise.smoothstep(0.0, 1.0, hit.edge / valley);

            double wx = x + 650.0 * nWarp.fbm(x / 2900.0, z / 2900.0, 2);
            double wz = z + 650.0 * nWarp.fbm(x / 2900.0 + 91.7, z / 2900.0 - 37.3, 2);
            // some coasts are low beaches, others keep their hills right up to the water
            double cliff = Noise.smoothstep(0.3, 0.5, nEro.fbm(x / 1500.0 - 301.0, z / 1500.0 + 77.0, 2));
            // relief grows in over a wide strip behind the shore, so the land rises from the beach instead of standing
            // over it as a wall; only the rarer cliff coasts keep it close
            double coast = Noise.smoothstep(0.0, Noise.lerp(0.12, 0.025, cliff), e);
            beachable = cliff < 0.5;

            double flat = Noise.smoothstep(-0.15, 0.3, nEro.fbm(x / 2300.0, z / 2300.0, 2));
            // broad, soft hills: few octaves, so slopes stay long and even instead of rippling into mounds
            double roll = nHill.fbm(x / 460.0, z / 460.0, 3) * 0.5 + 0.5;
            double swell = nHill.fbm(x / 1100.0 + 400.0, z / 1100.0 - 250.0, 2) * 0.5 + 0.5;
            double hills = Noise.lerp(22.0, 2.0, flat) * roll * roll + Noise.lerp(14.0, 1.5, flat) * swell;
            // a grove lies in gentle ground: the hills settle toward its heart
            hills *= 1.0 - 0.6 * Noise.smoothstep(0.0, 0.35, c.grove);

            // ranges rise well back from the sea: a shore is never the foot of a mountain wall
            double belt = belt(wx, wz) * Noise.smoothstep(0.02, 0.3, e);
            c.belt = belt;
            // marshes: wet lowlands by the coast and the river mouths lie almost level with the water
            double marsh = marsh(x, z, e, humidity, cliff) * (1.0 - Noise.smoothstep(-0.35, -0.05, groveRaw));
            c.marsh = marsh;
            double mountains = 0;
            if (belt > 0) {
                double rx = x + 120.0 * nRidge.fbm(x / 700.0 + 31.0, z / 700.0, 2), rz = z + 120.0 * nRidge.fbm(x / 700.0, z / 700.0 + 47.0, 2);
                double ridge = 1.0 - Math.abs(nRidge.fbm(rx / 1150.0, rz / 1150.0, 4));
                ridge *= ridge;
                double tall = 0.62 + 0.38 * nRidge.fbm(x / 1700.0 - 88.0, z / 1700.0 + 140.0, 2);
                mountains = belt * (38.0 + 165.0 * ridge * tall);
            }

            // only a giant river cuts through the mountains; a lesser stream does not exist where they stand, so no
            // thread of water saws a range in two. It ends against the foot of the slope and runs on beyond it; its
            // valley closes up gradually as the slope rises, so the range never stands over it as a wall.
            boolean dry = false;
            if (hit.width < GIANT_RIVER) {
                open = Noise.lerp(open, 1.0, Noise.smoothstep(MOUNTAIN_FOOT * 0.4, MOUNTAIN_FOOT * 2.5, mountains * coast));
                dry = mountains * coast > MOUNTAIN_FOOT * 0.4;
            }

            double natural = floor + coast * (hills * (0.3 + 0.7 * open) + mountains * open);
            if (groveRaw > -0.4) {
                // an Emerald Grove is level ground, all of it: it settles onto the height of its heart, and the ramp to the
                // land around lies outside its edge. Toward a shore it comes down to the beach instead of ending in a wall.
                double level = Noise.smoothstep(-0.4, 0.04, groveRaw) * Noise.smoothstep(0.0, 0.07, e);
                natural = Noise.lerp(natural, groveAt[2] + 1.2 * nDetail.fbm(x / 90.0 + 17.0, z / 90.0 - 5.0, 2) - 2.5 * c.mire, level);
            }
            if (marsh > 0) {
                double mire = SEA_TOP + 0.9 + 1.7 * nDetail.fbm(x / 23.0 + 5.0, z / 23.0 - 3.0, 2) + 0.9 * nDetail.fbm(x / 70.0, z / 70.0 + 11.0, 2);
                natural = Noise.lerp(natural, mire, marsh);
            }
            // a little unevenness, a block or so, so long gentle slopes do not read as perfect stairs; on the sand it is
            // dunes and swales, never dipping under the sea beside it
            natural += 1.1 * nDetail.fbm(x / 19.0 + 301.0, z / 19.0 - 77.0, 2) * Noise.smoothstep(0.004, 0.03, e)
                    + 0.9 * nDetail.fbm(x / 13.0 - 411.0, z / 13.0 + 95.0, 2) * Noise.smoothstep(0.0, 0.004, e) * (1.0 - Noise.smoothstep(0.004, 0.03, e));
            if (e < 0.03 && marsh == 0) {
                natural = Math.max(natural, SEA_TOP + 0.05);
            }
            h = natural;
            // the valley side runs as far back as the drop needs, about one block down for every five across, so a
            // river lies in a valley and never at the foot of a wall
            if (hit.edge >= 0 || dry) {
                h = valleyGround(hit, natural, e, mountains * coast);
            } else if (hit.edge < 0) {
                // toward the coast a river comes down to the sea in single steps
                int level = Math.min(hit.level, SEA_TOP + (int) (e * 400.0));
                if (hit.edge < 0) {
                    double half = hit.width * 0.5;
                    double in = Math.min(1.0, -hit.edge / half);
                    double depth = Math.min(9.0, 0.8 + hit.width * 0.08);
                    // the bed leaves the bank a block under the water and deepens from there
                    h = level - 0.6 - depth * in * (2.0 - in);
                    c.water = Column.WATER_RIVER;
                    c.riverWidth = hit.width;
                    if (level > SEA_TOP) {
                        c.fluidTop = level;
                    }
                }
            }
            h = lake(hit.waters.basins, x, z, e, floor, h, c);
        }
        h = volcano(x, z, h, c);
        if (h > MAX_HEIGHT) {
            h = MAX_HEIGHT;
        }
        c.height = h;
        c.top = (int) Math.floor(h);
        if (c.water == Column.WATER_OCEAN && c.top > SEA_TOP) {
            c.water = Column.WATER_NONE;
        }
        if (c.fluidTop != Column.NO_FLUID && c.fluidTop <= c.top) {
            c.fluidTop = Column.NO_FLUID;
            c.water = Column.WATER_NONE;
        }
        c.biome = biome(c, beachable);
    }

    private static final ThreadLocal<RiverHit> HIT = ThreadLocal.withInitial(RiverHit::new);
    private static final ThreadLocal<Node> NODE = ThreadLocal.withInitial(Node::new);

    /** A basin holds a lake wherever its floor lies under the level its rivers arrive at, out to a radius set by its flow. */
    private double lake(double[] basins, int x, int z, double e, double floor, double h, Column c) {
        double mx = Double.NaN, mz = 0;
        for (int i = 0; i < basins.length; i += 4) {
            double nx = basins[i], nz = basins[i + 1];
            int flow = (int) basins[i + 2], level = (int) basins[i + 3];
            if (Double.isNaN(mx)) {
                mx = x + 22.0 * nMeander.fbm(x / 140.0 + 9.0, z / 140.0, 2);
                mz = z + 22.0 * nMeander.fbm(x / 140.0, z / 140.0 + 9.0, 2);
            }
            double radius = lakeRadius(flow);
            double d = Math.sqrt((mx - nx) * (mx - nx) + (mz - nz) * (mz - nz));
            if (d >= radius + 90.0) {
                continue;
            }
            double pond = 30.0 + radius * 0.12;
            double under = d < pond ? Math.max(level + 1.5 - floor, 3.0 * (1.0 - d / pond)) : level + 1.5 - floor;
            if (d < radius && under > 0 && e > 0.012) {
                double fade = Math.min(1.0, (radius - d) / 24.0);
                double bed = level - 1.0 - Math.min(14.0, under * 2.5) * fade;
                h = Math.min(h, bed);
                if (h < level) {
                    c.water = Column.WATER_LAKE;
                    c.riverWidth = 0;
                    c.fluidTop = level > SEA_TOP ? level : Column.NO_FLUID;
                }
            } else if (c.water != Column.WATER_RIVER) {
                // the rim holds the lake in and falls away gently behind it, never as a wall
                h = Math.max(h, level + 0.3 - Math.max(0, d - radius - 6.0) * 0.4);
            }
        }
        return h;
    }

    private double volcano(int x, int z, double h, Column c) {
        int vx = Math.floorDiv(x, VOLCANO_CELL), vz = Math.floorDiv(z, VOLCANO_CELL);
        for (int j = vz - 1; j <= vz + 1; j++) {
            for (int i = vx - 1; i <= vx + 1; i++) {
                Volcano v = volcano(i, j);
                if (v == Volcano.NONE) {
                    continue;
                }
                double dx = x - v.x, dz = z - v.z;
                if (Math.abs(dx) > v.radius || Math.abs(dz) > v.radius) {
                    continue;
                }
                double lobes = 1.0 + 0.16 * nDetail.fbm(x / 130.0 + 71.0, z / 130.0 - 19.0, 2);
                double d = Math.sqrt(dx * dx + dz * dz) * lobes;
                if (d >= v.radius) {
                    continue;
                }
                double t = 1.0 - d / v.radius;
                double rimT = 1.0 - v.crater / v.radius;
                double cone = v.base + (v.peak - v.base) * Math.pow(Math.min(t, rimT) / rimT, 1.75);
                if (d < v.crater) {
                    double in = 1.0 - d / v.crater;
                    cone -= Math.min(34.0, v.crater * 0.7) * in * (2.0 - in);
                }
                if (cone <= h) {
                    continue;
                }
                h = cone;
                c.volcano = Math.min(1.0, t * 1.6);
                c.activeVolcano = v.active;
                c.water = Column.WATER_NONE;
                c.fluidTop = Column.NO_FLUID;
                c.riverWidth = 0;
                if (d < v.crater) {
                    int level = (int) Math.floor(v.peak) - (v.active ? 12 : 7);
                    if (h < level) {
                        c.fluidTop = level;
                        c.lava = v.active;
                        c.water = Column.WATER_CRATER;
                    }
                }
            }
        }
        return h;
    }

    /** How far out, in elevation, the shore biome runs under the sea: about a dozen blocks. */
    private static final double SHALLOWS = 0.007;

    private static EvergardenBiome biome(Column c, boolean beachable) {
        double t = c.temperature;
        // the shore reaches a few blocks out under the water, so sand (or shingle, or black rock) runs on below the
        // surf and the waterline never falls on a seam between the sea's ground and the beach's
        boolean sea = c.water == Column.WATER_OCEAN || (c.elevation < 0 && c.top <= SEA_TOP);
        // where the beach's sand gives way to the sea's bed wanders, so the change is a ragged fringe and not a line
        if (sea && c.elevation < -SHALLOWS * (1.0 + 0.7 * c.shore)) {
            boolean deep = c.top < 40;
            if (t < -0.5) {
                return deep ? EvergardenBiome.DEEP_FROZEN_OCEAN : EvergardenBiome.FROZEN_OCEAN;
            }
            if (t < -0.18) {
                return deep ? EvergardenBiome.DEEP_COLD_OCEAN : EvergardenBiome.COLD_OCEAN;
            }
            if (t < 0.22) {
                return deep ? EvergardenBiome.DEEP_OCEAN : EvergardenBiome.OCEAN;
            }
            if (t < 0.5 || deep) {
                return deep ? EvergardenBiome.DEEP_LUKEWARM_OCEAN : EvergardenBiome.LUKEWARM_OCEAN;
            }
            return EvergardenBiome.WARM_OCEAN;
        }
        if (c.water == Column.WATER_RIVER || c.water == Column.WATER_LAKE) {
            return EvergardenBiome.RIVER;
        }
        return landBiome(c, c.top, beachable);
    }

    /** The biome of the land a river's or lake's column lies in, read at the height the ground would have without it. */
    static EvergardenBiome banks(Column c) {
        return landBiome(c, Math.max(c.top, (int) Math.floor(floorY(c.elevation))), true);
    }

    private static EvergardenBiome landBiome(Column c, int top, boolean beachable) {
        double t = c.temperature;
        // Vestra is the tropical coast: it needs warmth, so it never turns up on the icy shores
        boolean volcanicShore = c.volcano > 0 && top <= 70 && t > 0.0;
        boolean warmShore = t > 0.12 && c.region < 0.15;
        if (volcanicShore || (warmShore && top <= 68 && c.elevation < 0.03 && c.volcano == 0)) {
            return EvergardenBiome.VESTRA;
        }
        if (c.marsh > 0.4) {
            return EvergardenBiome.GLOOMMIRE;
        }
        if (c.volcano == 0 && top <= 65 && c.elevation < 0.014) {
            return !beachable ? EvergardenBiome.STONY_SHORE : t < -0.5 ? EvergardenBiome.SNOWY_BEACH : EvergardenBiome.BEACH;
        }
        if (!beachable && c.volcano == 0 && c.elevation < 0.01) {
            return EvergardenBiome.STONY_SHORE;
        }
        // a grove is one round, ragged-edged stand: whatever the climate or relief under it (only water, shores and
        // the rivers within it keep their own biome)
        if (c.grove > 0 && c.volcano == 0) {
            return EvergardenBiome.EMERALD_GROVE;
        }
        if (c.belt > 0.7 || top > 150) {
            return EvergardenBiome.RUNIC_HIGHLANDS;
        }
        if (t < -0.4) {
            return EvergardenBiome.FROSTPINE_WOODS;
        }
        if (c.wild > WILD) {
            // the wild country: dense forest where it is wet, open moor where it is dry
            return c.humidity > -0.05 ? EvergardenBiome.BLACKBRIAR_FOREST : EvergardenBiome.DROWNVEIL;
        }
        if (c.humidity > 0.08) {
            return EvergardenBiome.SPOREBLOOM;
        }
        if (c.humidity > -0.35 && c.region > 0.0 && t < 0.45) {
            return EvergardenBiome.AMBERWOOD;
        }
        return EvergardenBiome.EVERSPRING;
    }

    private static final double WILD = 0.22;
    private static final int NEST_CELL = 1500;
    private final ConcurrentHashMap<Long, double[]> nests = new ConcurrentHashMap<>();
    private static final double[] NO_NEST = new double[0];

    /** A nest cell: {x, z, radius}, or nothing. Nests sit under land, well inland. */
    private double[] nestCell(int nx, int nz) {
        long k = key(nx, nz);
        double[] n = nests.get(k);
        if (n == null) {
            if (nests.size() > 4096) {
                nests.clear();
            }
            n = nests.computeIfAbsent(k, kk -> {
                if (Noise.unit(Noise.hash(seed, nx, nz, 11)) > 0.4) {
                    return NO_NEST;
                }
                double x = (nx + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, nx, nz, 12))) * NEST_CELL;
                double z = (nz + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, nx, nz, 13))) * NEST_CELL;
                if (elevation(x, z) < 0.12) {
                    return NO_NEST;
                }
                return new double[] {x, z, 170.0 + 150.0 * Noise.unit(Noise.hash(seed, nx, nz, 14))};
            });
        }
        return n;
    }

    /** 0..1: how deep inside a Webbed Nest this column's underground is. */
    private double nest(int x, int z) {
        int nx = Math.floorDiv(x, NEST_CELL), nz = Math.floorDiv(z, NEST_CELL);
        double best = 0;
        for (int j = nz - 1; j <= nz + 1; j++) {
            for (int i = nx - 1; i <= nx + 1; i++) {
                double[] n = nestCell(i, j);
                if (n.length == 0) {
                    continue;
                }
                double dx = x - n[0], dz = z - n[1];
                if (Math.abs(dx) > n[2] * 1.3 || Math.abs(dz) > n[2] * 1.3) {
                    continue;
                }
                double ragged = 1.0 + 0.25 * nDetail.fbm(x / 110.0 - 37.0, z / 110.0 + 81.0, 2);
                best = Math.max(best, 1.0 - Math.sqrt(dx * dx + dz * dz) * ragged / n[2]);
            }
        }
        return best < 0 ? 0 : best;
    }

    private static final int GROVE_CELL = 3600;
    /** No grove reaches nearer than this to the world's origin: the first ones are found some 5000 to 6000 blocks out. */
    private static final double GROVE_CLEAR = 4700.0;
    private final ConcurrentHashMap<Long, double[]> groves = new ConcurrentHashMap<>();

    /** A grove cell: {x, z, radius} of its heart and reach, or nothing. Groves grow on temperate, settled land. */
    private double[] groveCell(int gx, int gz) {
        long k = key(gx, gz);
        double[] g = groves.get(k);
        if (g == null) {
            if (groves.size() > 4096) {
                groves.clear();
            }
            g = groves.computeIfAbsent(k, kk -> {
                if (Noise.unit(Noise.hash(seed, gx, gz, 21)) > 0.95) {
                    return NO_NEST;
                }
                // a few places in the cell are tried, the later ones smaller, until one is a lowland that holds a grove
                for (int attempt = 0; attempt < 6; attempt++) {
                    double x = (gx + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, gx * 7 + attempt, gz, 22))) * GROVE_CELL;
                    double z = (gz + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, gx, gz * 7 + attempt, 23))) * GROVE_CELL;
                    double radius = (attempt < 3 ? 950.0 + 550.0 * Noise.unit(Noise.hash(seed, gx, gz, 24 + attempt)) : 900.0);
                    if (Math.hypot(x, z) - radius * 1.1 < GROVE_CLEAR) {
                        continue;
                    }
                    double[] g2 = stand(x, z, radius);
                    if (g2.length > 0) {
                        return g2;
                    }
                }
                return NO_NEST;
            });
        }
        return g;
    }

    /** {x, z, radius, level} of a grove standing there, or nothing when the ground will not hold one. */
    private double[] stand(double x, double z, double radius) {
                double e = elevation(x, z);
                if (e < 0.04 || e > 0.5 || temperature(x, z) < -0.5) {
                    return NO_NEST;
                }
                // the disc must lie on land, or the sea would bite it into odd shapes: all of its inner half, and all but a
                // stretch of its rim (a grove may run down to one shore)
                int wet = 0;
                for (int step = 0; step < 16; step++) {
                    double a = step * Math.PI / 8;
                    if (elevation(x + Math.cos(a) * radius * 0.5, z + Math.sin(a) * radius * 0.5) < 0.02) {
                        return NO_NEST;
                    }
                    if (elevation(x + Math.cos(a) * radius, z + Math.sin(a) * radius) < 0.0) {
                        wet++;
                    }
                    // no mountains under it: a grove fills a lowland, it never butts against a range
                    for (double reach : new double[] {0.35, 0.7, 1.0}) {
                        double px = x + Math.cos(a) * radius * reach, pz = z + Math.sin(a) * radius * reach;
                        if (beltAt(px, pz) > (reach < 1.0 ? 0.3 : 0.5) || elevation(px, pz) > 0.5) {
                            return NO_NEST;
                        }
                    }
                }
                if (wet > 4) {
                    return NO_NEST;
                }
                // the grove lies level at the height of the ground at its heart
                return new double[] {x, z, radius, Math.min(floorY(e) + 4.0, 92.0)};
    }

    private volatile double[] firstGrove;

    /**
     * The grove nearest the origin, so every world has one within reach: its edge some 5000 blocks out and its heart some 6000, in the first
     * direction (from a seeded start) where the ground holds it.
     */
    private double[] firstGrove() {
        double[] g = firstGrove;
        if (g == null) {
            g = NO_NEST;
            double start = Noise.unit(Noise.hash(seed, 0, 0, 25)) * 2 * Math.PI;
            // nearest first; a smaller grove where no large one fits
            double[][] tries = {{6200, 1150}, {6900, 1150}, {6000, 950}, {6700, 950}, {7600, 1150}, {7400, 950}, {8300, 950}};
            for (int t = 0; t < tries.length && g.length == 0; t++) {
                for (int step = 0; step < 48 && g.length == 0; step++) {
                    double a = start + step * 2 * Math.PI / 48;
                    g = stand(Math.cos(a) * tries[t][0], Math.sin(a) * tries[t][0], tries[t][1]);
                }
            }
            firstGrove = g;
        }
        return g;
    }

    /** 0..1: how deep inside an Emerald Grove this column is; the grove's heart goes in {@code heart} ({x, z}) when asked. */
    private double grove(int x, int z, double[] heart) {
        return Math.max(0, groveRaw(x, z, heart));
    }

    /** Like {@link #grove}, but going negative outside the edge (down to -0.3 near a grove), for ramps that lie outside it. */
    private double groveRaw(int x, int z, double[] heart) {
        int gx = Math.floorDiv(x, GROVE_CELL), gz = Math.floorDiv(z, GROVE_CELL);
        double best = -1;
        for (int j = gz - 1; j <= gz + 2; j++) {
            for (int i = gx - 1; i <= gx + 1; i++) {
                double[] g = j == gz + 2 ? (i == gx ? firstGrove() : NO_NEST) : groveCell(i, j);
                if (g.length == 0) {
                    continue;
                }
                double dx = x - g[0], dz = z - g[1];
                if (Math.abs(dx) > g[2] * 1.3 || Math.abs(dz) > g[2] * 1.3) {
                    continue;
                }
                double ragged = 1.0 + 0.22 * nDetail.fbm(x / 140.0 + 53.0, z / 140.0 - 29.0, 2);
                double strength = 1.0 - Math.sqrt(dx * dx + dz * dz) * ragged / g[2];
                if (strength > best) {
                    best = strength;
                    if (heart != null) {
                        heart[0] = g[0];
                        heart[1] = g[1];
                        heart[2] = g[3];
                    }
                }
            }
        }
        return best;
    }

    /** The heart of the Emerald Grove this column lies in, as {x, z}, or null outside every grove. */
    public double[] groveHeart(int x, int z) {
        double[] heart = new double[3];
        return grove(x, z, heart) > 0 ? heart : null;
    }

    /** True where an arrival can be raised: dry, well inland, off the cones and off small islands. */
    public boolean habitable(int x, int z, Column scratch) {
        sample(x, z, scratch);
        if (scratch.water != Column.WATER_NONE || scratch.volcano > 0 || scratch.elevation < 0.06 || scratch.top < 64
                || scratch.biome == EvergardenBiome.BLACKBRIAR_FOREST || scratch.biome == EvergardenBiome.DROWNVEIL) {
            return false;
        }
        // an island big enough to hold a river node is not a stranded islet
        Node n = NODE.get();
        node(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), n);
        return !n.sea && n.flow >= 1 && elevation(x + 400, z) > 0 && elevation(x - 400, z) > 0
                && elevation(x, z + 400) > 0 && elevation(x, z - 400) > 0;
    }
}
