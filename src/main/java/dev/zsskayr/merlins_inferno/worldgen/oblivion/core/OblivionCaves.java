package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.zsskayr.merlins_inferno.worldgen.GridCaches;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Oblivion's depths: cave networks of three scales ({@link CaveSystem}) under the land and a little way out under the
 * oceans. Each column holds a short list of hollows, every one a floor and a ceiling, so there is no loose rock in the air
 * and every floor is ground that can be crossed; the depth comes from hollows lying over and running into each other.
 *
 * <p>The plan is warped before any shape is drawn on it, all shapes together, so nothing keeps the outline it was made
 * with while whatever was connected stays connected. Hollows are dry unless a {@link CaveSystem.Lake} stands in them, and
 * keep their distance from the surface except at a network's own ways in.
 *
 * <p>Besides the networks, ravines of the Carnal Heap gash the land here and there ({@link #ravines}); those that go all the
 * way down belong to the networks that are Carnal Heap themselves, see {@link CaveSystem#carnal()}. Thread-safe.
 */
public final class OblivionCaves {
    /** A sheet of rock thinner than this between two hollows is gone, and they are one. */
    private static final double SHEET = 5.0;
    /** Networks of each scale kept in memory, and how far ahead of generation they are built. */
    private static final int[] KEPT = {64, 256, 4096}, AHEAD = {1100, 700, 260};
    private static final int PILLARS = 72, ROOF_TILE = 64, ROOF_STEP = 8, ROOF_N = ROOF_TILE / ROOF_STEP + 1, MOST = 64;

    /** No floor is dug below this. */
    final double lowest;
    final OblivionWorld world;
    final Noise walls;
    private final long seed;
    private final Noise nWarp, nFloor, nRegion;
    private final List<ConcurrentHashMap<Long, Cell>> systems = new ArrayList<>();
    private final ConcurrentHashMap<Long, float[]> roofs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, double[]> pillars = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, CaveShape[]> ravines = new ConcurrentHashMap<>();

    public OblivionCaves(OblivionWorld world) {
        this(world, OblivionWorld.MIN_Y);
    }

    /** For a world whose lowest block is {@code bottom}. */
    public OblivionCaves(OblivionWorld world, int bottom) {
        this.lowest = bottom + 6.0;
        this.world = world;
        this.seed = world.seed();
        nWarp = new Noise(seed ^ 0x4F42444550544831L);
        walls = new Noise(seed ^ 0x4F42444550544832L);
        nFloor = new Noise(seed ^ 0x4F42444550544833L);
        nRegion = new Noise(seed ^ 0x4F42444550544834L);
        for (int i = 0; i < CaveSystem.SCALES; i++) {
            systems.add(new ConcurrentHashMap<>());
        }
    }

    /** The network of one cell of a scale; it may be empty, see {@link CaveSystem#exists()}. */
    public CaveSystem system(int scale, int cx, int cz) {
        Cell cell = cell(scale, cx, cz);
        CaveSystem system = cell.system;
        return system != null ? system : cell.build(this, scale, cx, cz);
    }

    /**
     * The place of one network in the cache. Whoever needs it first builds it, and only those who need that same one wait.
     * A network only ever asks for those of greater scales, so no two can wait for each other.
     */
    private static final class Cell {
        volatile CaveSystem system;
        private final AtomicBoolean asked = new AtomicBoolean();

        synchronized CaveSystem build(OblivionCaves caves, int scale, int cx, int cz) {
            if (system == null) {
                system = new CaveSystem(caves, scale, cx, cz, Noise.hash(caves.seed, cx, cz, 900 + scale));
            }
            return system;
        }
    }

    private Cell cell(int scale, int cx, int cz) {
        ConcurrentHashMap<Long, Cell> cache = systems.get(scale);
        long k = GridCaches.key(cx, cz);
        Cell cell = cache.get(k);
        if (cell == null) {
            GridCaches.trim(cache, KEPT[scale], k);
            cell = cache.computeIfAbsent(k, kk -> new Cell());
        }
        return cell;
    }

    /** Has {@code executor} build the networks that lie within reach of a place, unless that was asked for before. */
    public void prepare(int x, int z, Executor executor) {
        double[] p = new double[2];
        warp(x, z, p);
        for (int scale = 0; scale < CaveSystem.SCALES; scale++) {
            int at = scale, size = CaveSystem.CELL[scale];
            int x0 = (int) Math.floor((p[0] - AHEAD[scale]) / size), x1 = (int) Math.floor((p[0] + AHEAD[scale]) / size);
            int z0 = (int) Math.floor((p[1] - AHEAD[scale]) / size), z1 = (int) Math.floor((p[1] + AHEAD[scale]) / size);
            for (int cz = z0; cz <= z1; cz++) {
                for (int cx = x0; cx <= x1; cx++) {
                    Cell cell = cell(scale, cx, cz);
                    if (cell.system == null && cell.asked.compareAndSet(false, true)) {
                        int i = cx, j = cz;
                        executor.execute(() -> system(at, i, j));
                    }
                }
            }
        }
    }

    /** How many networks of each scale are kept, for measuring. */
    public int[] held() {
        return systems.stream().mapToInt(m -> (int) m.values().stream().filter(c -> c.system != null).count()).toArray();
    }

    private CaveSystem around(int scale, double px, double pz) {
        int size = CaveSystem.CELL[scale];
        return system(scale, (int) Math.floor(px / size), (int) Math.floor(pz / size));
    }

    // ----------------------------------------------------------------------------------------------------------- plan

    /** From a real place to its place on the plan. */
    public void warp(double x, double z, double[] out) {
        out[0] = x + 50.0 * nWarp.noise(x / 310.0, z / 310.0) + 15.0 * nWarp.noise(x / 92.0 + 31.0, z / 92.0) + 4.0 * nWarp.noise(x / 29.0, z / 29.0 + 57.0);
        out[1] = z + 50.0 * nWarp.noise(x / 310.0 + 103.0, z / 310.0 - 71.0) + 15.0 * nWarp.noise(x / 92.0, z / 92.0 + 83.0)
                + 4.0 * nWarp.noise(x / 29.0 - 41.0, z / 29.0);
    }

    /** And back, near enough. */
    public void unwarp(double px, double pz, double[] out) {
        double x = px, z = pz;
        for (int i = 0; i < 7; i++) {
            warp(x, z, out);
            x += 0.85 * (px - out[0]);
            z += 0.85 * (pz - out[1]);
        }
        out[0] = x;
        out[1] = z;
    }

    // --------------------------------------------------------------------------------------------------------- sample

    private static final class Scratch {
        final double[] p = new double[2], floor = new double[MOST], ceiling = new double[MOST], in = new double[MOST], moved = new double[MOST];
        final boolean[] mouth = new boolean[MOST], sky = new boolean[MOST];
        final int[] fluid = new int[MOST], level = new int[MOST];
        final CaveShape.Hit hit = new CaveShape.Hit();
        int n;
        /** How much a chamber, and how much a passage, this place is: pillars stand in the one and not in the other. */
        double hall, way;
        /** How far the ground swells and sinks here: the whole column alike, so ways and chambers keep meeting. */
        double swell;

        void clear() {
            n = 0;
            hall = 0;
            way = 0;
            swell = 0;
        }
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    /** Fills {@code out} with the hollows of a column whose surface is already in {@code c}. */
    public void sample(int x, int z, OblivionColumn c, CaveColumn out) {
        Scratch s = SCRATCH.get();
        warp(x, z, s.p);
        double px = s.p[0], pz = s.p[1];
        // networks first: building one samples columns of its own
        CaveSystem mega = around(CaveSystem.MEGA, px, pz), large = around(CaveSystem.LARGE, px, pz), small = around(CaveSystem.SMALL, px, pz);
        s.clear();
        gather(mega.shapes(px, pz), px, pz, s);
        gather(large.shapes(px, pz), px, pz, s);
        gather(small.shapes(px, pz), px, pz, s);
        gather(ravines(px, pz), px, pz, s);
        out.count = 0;
        out.open = false;
        if (s.n > 0) {
            shape(x, z, c, s);
            lakes(mega, px, pz, s);
            lakes(large, px, pz, s);
            lakes(small, px, pz, s);
            if (s.hall > 0) {
                pillars(px, pz, s);
            }
            finish(c, s, out);
        }
    }

    /** The hollows of one network alone, before its lakes: what a lake is fitted to. */
    void hollows(CaveSystem system, int x, int z, OblivionColumn c, CaveColumn out) {
        Scratch s = new Scratch();
        warp(x, z, s.p);
        double px = s.p[0], pz = s.p[1];
        gather(system.shapes(px, pz), px, pz, s);
        out.count = 0;
        out.open = false;
        if (s.n > 0) {
            shape(x, z, c, s);
            finish(c, s, out);
        }
    }

    private static void gather(CaveShape[] shapes, double px, double pz, Scratch s) {
        CaveShape.Hit hit = s.hit;
        for (CaveShape shape : shapes) {
            if (px < shape.minX || px > shape.maxX || pz < shape.minZ || pz > shape.maxZ || s.n == MOST || !shape.at(px, pz, hit)) {
                continue;
            }
            int i = s.n++;
            s.floor[i] = hit.floor;
            s.ceiling[i] = hit.ceiling;
            s.in[i] = Noise.smoothstep(0.0, 0.35, hit.in);
            s.mouth[i] = hit.mouth;
            s.sky[i] = hit.sky;
            if (shape instanceof CaveShape.Room room) {
                s.hall = Math.max(s.hall, room.pillars * Noise.smoothstep(0.12, 0.3, hit.in));
                s.swell = Math.max(s.swell, room.swell * Noise.smoothstep(0.0, 0.5, hit.in));
            } else {
                s.way = Math.max(s.way, Noise.smoothstep(0.0, 0.2, hit.in));
                if (!hit.sky) {
                    s.in[i] *= 9.0; // a way keeps its slope where it runs out into a chamber: the floor there comes to meet it
                }
            }
        }
    }

    /** True when a network of a greater scale than {@code scale} has a hollow near these heights at a place of the plan. */
    boolean occupied(int scale, double px, double pz, double low, double high) {
        CaveShape.Hit hit = new CaveShape.Hit();
        for (int o = 0; o < scale; o++) {
            CaveSystem system = around(o, px, pz);
            for (CaveShape shape : system.shapes(px, pz)) {
                if (shape.at(px, pz, hit) && hit.floor - 18 < high && hit.ceiling + 18 > low) {
                    return true;
                }
            }
            for (CaveSystem.Lake l : system.lakes(px, pz)) {
                if (Math.hypot(l.x() - px, l.z() - pz) < l.extent() && l.level() - l.depth() - 18 < high && l.level() + 18 > low) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Runs like floors together, lays unevenness on them, keeps the roof, and merges what touches. */
    private void shape(int x, int z, OblivionColumn c, Scratch s) {
        int n = s.n;
        // floors near in height draw each other level, so neighbouring pieces meet in a slope and not in a step
        for (int pass = 0; pass < 2 && n > 1; pass++) {
            for (int i = 0; i < n; i++) {
                double sum = 0, weight = 0;
                for (int j = 0; j < n; j++) {
                    double d = (s.floor[i] - s.floor[j]) / 16.0, w = (s.in[j] + (i == j ? 1e-6 : 0)) * Math.exp(-d * d);
                    sum += w * s.floor[j];
                    weight += w;
                }
                s.moved[i] = sum / weight;
            }
            for (int i = 0; i < n; i++) {
                s.ceiling[i] += Math.max(0.0, s.moved[i] - s.floor[i]);
                s.floor[i] = s.moved[i];
            }
        }
        double ground = 3.2 * nFloor.fbm(x / 88.0, z / 88.0, 3) + 0.9 * nFloor.noise(x / 13.0 + 71.0, z / 13.0);
        double land = s.swell * 1.3 * nFloor.fbm(x / 165.0 + 301.0, z / 165.0 - 113.0, 2);
        double vault = nFloor.fbm(x / 95.0 - 91.0, z / 95.0 + 17.0, 4), teeth = Math.max(0.0, nFloor.noise(x / 7.0, z / 7.0 + 203.0) - 0.35);
        double roof = Math.min(roof(x, z), c.top) - CaveSystem.ROOF + 1;
        int kept = 0;
        for (int i = 0; i < n; i++) {
            double h = s.ceiling[i] - s.floor[i], soft = Math.min(1.0, h / 14.0);
            double f = Math.max(lowest - 1, s.floor[i] + ground * soft + land), top = s.ceiling[i];
            boolean sky = s.sky[i];
            if (!sky) {
                top += ground * soft + Math.max(0.0, land) + Math.min(15.0, 0.22 * h) * vault - Math.min(7.0, 0.12 * h) * teeth;
                if (!s.mouth[i] || c.lava != OblivionColumn.LAVA_NONE) {
                    top = Math.min(top, roof);
                } else if (c.height - top < SHEET) {
                    sky = true;
                }
            }
            if (sky && (c.lava != OblivionColumn.LAVA_NONE || f >= c.height - 0.5)) {
                continue;
            }
            if (sky || top - f >= 2.2) {
                s.floor[kept] = f;
                s.ceiling[kept] = sky ? OblivionWorld.WORLD_TOP : top;
                kept++;
            }
        }
        // from the lowest up, dropping the sheets of rock too thin to stand
        for (int i = 1; i < kept; i++) {
            double f = s.floor[i], t = s.ceiling[i];
            int j = i - 1;
            for (; j >= 0 && s.floor[j] > f; j--) {
                s.floor[j + 1] = s.floor[j];
                s.ceiling[j + 1] = s.ceiling[j];
            }
            s.floor[j + 1] = f;
            s.ceiling[j + 1] = t;
        }
        int m = 0;
        for (int i = 0; i < kept; i++) {
            if (m > 0 && s.floor[i] - s.ceiling[m - 1] < SHEET) {
                // vaults run into each other without the sharp rib two domes would leave, but no higher than the roof allows
                double a = s.ceiling[m - 1], b = s.ceiling[i], high = Math.max(a, b), k = Math.max(0.0, 1.0 - Math.abs(a - b) / 22.0);
                s.ceiling[m - 1] = high >= roof ? high : Math.min(roof, high + 5.5 * k * k * Math.min(1.0, (high - s.floor[m - 1]) / 40.0));
            } else {
                s.floor[m] = s.floor[i];
                s.ceiling[m] = s.ceiling[i];
                m++;
            }
        }
        s.n = m;
        for (int i = 0; i < m; i++) {
            s.fluid[i] = CaveColumn.DRY;
        }
    }

    /** Sinks the beds of a network's lakes, and raises their shores where the floor would let the lava out. */
    private void lakes(CaveSystem system, double px, double pz, Scratch s) {
        for (CaveSystem.Lake l : system.lakes(px, pz)) {
            double d = Math.hypot(px - l.x(), pz - l.z()), wave = Math.max(12.0, l.radius() * 0.8);
            double ragged = Math.max(-1.0, Math.min(1.0, 1.3 * walls.fbm(px / wave + l.salt(), pz / wave - l.salt(), 2)));
            double shore = d - l.radius() * (1.0 + 0.22 * ragged);
            if (shore >= CaveSystem.Lake.SHORE) {
                continue;
            }
            double bed = l.level() - 0.6 - l.depth() * Noise.smoothstep(0.0, Math.min(16.0, 0.6 * l.radius()), -shore);
            int host = -1;
            for (int i = 0; i < s.n && host < 0; i++) {
                if (s.ceiling[i] > l.level() + 1 && s.floor[i] < l.level() + 14) {
                    host = i;
                }
            }
            double under = l.level() - l.depth() - 6.0;
            if (host >= 0 && s.floor[host] < under + 1) {
                // the chamber runs into a deeper one here: the bed of the lake parts the two
                if (s.floor[host] < under - 8 && s.n < MOST) {
                    for (int i = s.n++; i > host; i--) {
                        s.floor[i] = s.floor[i - 1];
                        s.ceiling[i] = s.ceiling[i - 1];
                        s.fluid[i] = s.fluid[i - 1];
                        s.level[i] = s.level[i - 1];
                    }
                    s.ceiling[host] = under;
                    host++; // the lower part keeps whatever lava it had
                }
                s.fluid[host] = CaveColumn.DRY;
                s.floor[host] = under + 1;
            }
            if (host >= 0) {
                double f = s.floor[host];
                if (shore < 0) {
                    f = Math.min(f, bed) + Math.max(0.0, f - l.level() - 2.0);
                    s.level[host] = l.level();
                    s.fluid[host] = CaveColumn.LAVA;
                } else {
                    f = Math.max(f, l.level() + 0.3 - Math.max(0.0, shore - 5.0) * 0.6);
                }
                s.floor[host] = f;
            }
            for (int i = 0; i < s.n; i++) {
                if (i != host && s.floor[i] < l.level()) {
                    s.ceiling[i] = Math.min(s.ceiling[i], under);
                }
            }
        }
    }

    /** Turns heights into blocks. */
    private static void finish(OblivionColumn c, Scratch s, CaveColumn out) {
        int n = 0;
        for (int i = 0; i < s.n && n < CaveColumn.MAX; i++) {
            boolean sky = s.ceiling[i] >= OblivionWorld.WORLD_TOP;
            int floor = (int) Math.floor(s.floor[i]), ceiling = sky ? c.top : (int) Math.floor(s.ceiling[i]);
            if (ceiling - floor < 2) {
                continue;
            }
            out.floor[n] = floor;
            out.ceiling[n] = ceiling;
            out.fluid[n] = s.fluid[i] != CaveColumn.DRY && floor < s.level[i] ? s.fluid[i] : CaveColumn.DRY;
            out.fluidTop[n] = s.level[i];
            out.open |= sky;
            n++;
        }
        out.count = n;
    }

    private void pillars(double px, double pz, Scratch s) {
        int ix = (int) Math.floor(px / PILLARS), iz = (int) Math.floor(pz / PILLARS);
        for (int j = iz - 1; j <= iz + 1; j++) {
            for (int i = ix - 1; i <= ix + 1; i++) {
                double[] at = pillarOf(i, j);
                double d = at.length == 0 ? 99 : Math.hypot(px - at[0], pz - at[1]);
                if (d > 62) {
                    continue;
                }
                double fade = 1.0 - Noise.smoothstep(44.0, 62.0, d);
                d *= 1.0 + 0.35 * walls.fbm(px / 17.0 + 5.0, pz / 17.0, 2);
                for (int k = 0; k < s.n; k++) {
                    double gap = s.ceiling[k] - s.floor[k], tall = Noise.smoothstep(12.0, 22.0, gap);
                    if (tall <= 0 || s.ceiling[k] >= OblivionWorld.WORLD_TOP) {
                        continue;
                    }
                    // a waist, and feet that spread into floor and vault
                    double r = 2.5 + Math.min(15.0, 0.13 * gap) * at[2], close = tall * fade * 0.53 * Math.exp(-Math.max(0.0, d - r) / (0.45 * r + 1.5));
                    s.floor[k] += gap * close * 0.8;
                    s.ceiling[k] -= gap * close * 1.2;
                }
            }
        }
    }

    private static final double[] NO_PILLAR = {};

    /** The pillar of one cell of the plan: its place and girth. It stands whole or not at all, and never in the way of a passage. */
    private double[] pillarOf(int i, int j) {
        long k = GridCaches.key(i, j);
        double[] at = pillars.get(k);
        if (at == null) {
            double x = (i + 0.15 + 0.7 * Noise.unit(Noise.hash(seed, i, j, 951))) * PILLARS, z = (j + 0.15 + 0.7 * Noise.unit(Noise.hash(seed, i, j, 952))) * PILLARS;
            Scratch s = new Scratch();
            double hall = 0;
            for (int n = 0; n < 17; n++) {
                double r = n == 0 ? 0 : n < 9 ? 14 : 28, t = n * Math.PI / 4, px = x + Math.cos(t) * r, pz = z + Math.sin(t) * r;
                for (int scale = 0; scale < CaveSystem.SCALES; scale++) {
                    gather(around(scale, px, pz).shapes(px, pz), px, pz, s);
                    s.n = 0;
                }
                hall = n == 0 ? s.hall : hall;
            }
            at = s.way > 0 || Noise.unit(Noise.hash(seed, i, j, 950)) >= hall * 0.85 ? NO_PILLAR : new double[] {x, z, 0.35 + Noise.unit(Noise.hash(seed, i, j, 953))};
            GridCaches.trim(pillars, 8192, k);
            pillars.put(k, at);
        }
        return at;
    }

    // -------------------------------------------------------------------------------------------------------- ravines

    /** Width of a ravine's cell of the plan, and how many cells have one. */
    private static final int RAVINE_CELL = 400;
    private static final double RAVINE_CHANCE = 0.8;
    private static final CaveShape[] NO_RAVINE = {};

    /** The ravine of the cell a place of the plan lies in: one {@link CaveShape.Passage} open from end to end, or none. */
    CaveShape[] ravines(double px, double pz) {
        int cx = (int) Math.floor(px / RAVINE_CELL), cz = (int) Math.floor(pz / RAVINE_CELL);
        long k = GridCaches.key(cx, cz);
        CaveShape[] found = ravines.get(k);
        if (found == null) {
            found = buildRavine(cx, cz); // outside the map: building one may build networks
            GridCaches.trim(ravines, 4096, k);
            CaveShape[] old = ravines.putIfAbsent(k, found);
            found = old != null ? old : found;
        }
        return found;
    }

    /**
     * A gash in the land with the Carnal Heap at the bottom of it: it sinks from the ground at one end, long and easy, and
     * comes up short at the other. It keeps clear of lava, of volcanoes and of every hollow of the networks.
     */
    private CaveShape[] buildRavine(int cx, int cz) {
        SplittableRandom random = new SplittableRandom(Noise.hash(seed, cx, cz, 970));
        if (random.nextDouble() >= RAVINE_CHANCE) {
            return NO_RAVINE;
        }
        OblivionColumn c = new OblivionColumn();
        double[] p = new double[2];
        attempts:
        for (int attempt = 0; attempt < 8; attempt++) {
            double length = 130 + 230 * random.nextDouble(), width = 4.0 + 4.5 * random.nextDouble(), depth = Math.min(18 + 34 * random.nextDouble(), 0.2 * length);
            double angle = 2 * Math.PI * random.nextDouble(), dx = Math.cos(angle), dz = Math.sin(angle), room = RAVINE_CELL - length - 80;
            double mx = (cx + 0.5) * RAVINE_CELL + room * (random.nextDouble() - 0.5), mz = (cz + 0.5) * RAVINE_CELL + room * (random.nextDouble() - 0.5);
            double bend = (0.5 * random.nextDouble() - 0.25) * length, phase = 2 * Math.PI * random.nextDouble(), beat = 2 * Math.PI / (45 + 40 * random.nextDouble());
            double salt = 512 * random.nextDouble();
            int n = Math.max(10, (int) (length / 9));
            double[] x = new double[n], z = new double[n], f = new double[n], h = new double[n], w = new double[n], g = new double[n];
            for (int i = 0; i < n; i++) {
                double t = i / (n - 1.0), d = (t - 0.5) * length, arch = Math.sin(Math.PI * t);
                double off = bend * arch * arch + 7.0 * Math.sin(phase + beat * d) * arch;
                x[i] = mx + dx * d - dz * off;
                z[i] = mz + dz * d + dx * off;
                w[i] = width * (1.0 + 0.3 * Math.sin(3 * phase + 1.7 * beat * d)) * (0.55 + 0.45 * Noise.smoothstep(0.0, 0.2, arch));
                h[i] = 8;
                if (Math.abs(x[i] - (cx + 0.5) * RAVINE_CELL) > RAVINE_CELL / 2.0 - 30 || Math.abs(z[i] - (cz + 0.5) * RAVINE_CELL) > RAVINE_CELL / 2.0 - 30) {
                    continue attempts;
                }
                double low = Double.MAX_VALUE;
                // the middle, both lips, and the ground a way back from them: all dry land
                for (int k = 0; k < 5; k++) {
                    double side = k == 0 ? 0 : (k < 3 ? w[i] * 1.35 : w[i] * 1.35 + 20) * (k % 2 == 0 ? 1 : -1);
                    unwarp(x[i] - dz * side, z[i] + dx * side, p);
                    world.sample((int) Math.floor(p[0]), (int) Math.floor(p[1]), c);
                    if (c.lava != OblivionColumn.LAVA_NONE || c.elevation < 0.012 || c.volcano > 0 || c.belt > 0.5) {
                        continue attempts;
                    }
                    low = k < 3 ? Math.min(low, c.top) : low;
                }
                g[i] = low;
                f[i] = low - 1.0 - depth * Noise.smoothstep(0.0, 0.42, t) * Noise.smoothstep(0.0, 0.1, 1.0 - t);
                if (f[i] < lowest + 2) {
                    continue attempts;
                }
                for (int k = 0; k < 3; k++) {
                    double side = k == 0 ? 0 : w[i] * (k == 1 ? 1.2 : -1.2);
                    if (occupied(CaveSystem.SCALES, x[i] - dz * side, z[i] + dx * side, f[i], low)) {
                        continue attempts;
                    }
                }
            }
            return new CaveShape[] {new CaveShape.Passage(walls, salt, x, z, f, h, w, n, n, g)};
        }
        return NO_RAVINE;
    }

    // ----------------------------------------------------------------------------------------------------------- roof

    /** A height no ground or lava bed around the column lies below: smooth, so it never shows as steps in a ceiling. */
    private double roof(int x, int z) {
        int tx = Math.floorDiv(x, ROOF_TILE), tz = Math.floorDiv(z, ROOF_TILE);
        long k = GridCaches.key(tx, tz);
        float[] low = roofs.get(k);
        if (low == null) {
            GridCaches.trim(roofs, 4096, k);
            low = roofs.computeIfAbsent(k, kk -> buildRoof(tx, tz));
        }
        double u = (x - tx * ROOF_TILE) / (double) ROOF_STEP, v = (z - tz * ROOF_TILE) / (double) ROOF_STEP;
        int i = (int) u, j = (int) v, at = j * ROOF_N + i;
        return Noise.lerp(Noise.lerp(low[at], low[at + 1], u - i), Noise.lerp(low[at + ROOF_N], low[at + ROOF_N + 1], u - i), v - j);
    }

    private float[] buildRoof(int tx, int tz) {
        int n = ROOF_N + 2;
        float[] top = new float[n * n], low = new float[ROOF_N * ROOF_N];
        OblivionColumn c = new OblivionColumn();
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                world.sample(tx * ROOF_TILE + (i - 1) * ROOF_STEP, tz * ROOF_TILE + (j - 1) * ROOF_STEP, c);
                top[j * n + i] = c.top;
            }
        }
        for (int j = 0; j < ROOF_N; j++) {
            for (int i = 0; i < ROOF_N; i++) {
                float m = Float.MAX_VALUE;
                for (int b = 0; b < 3; b++) {
                    for (int a = 0; a < 3; a++) {
                        m = Math.min(m, top[(j + b) * n + i + a]);
                    }
                }
                low[j * ROOF_N + i] = m;
            }
        }
        return low;
    }

    // ---------------------------------------------------------------------------------------------------------- biome

    private static final ThreadLocal<double[]> PLACE = ThreadLocal.withInitial(() -> new double[2]);

    /** True in the ground of a network that is Carnal Heap from end to end, and in and under a ravine. */
    private boolean carnal(int x, int z) {
        double[] p = PLACE.get();
        warp(x, z, p);
        double px = p[0], pz = p[1];
        for (int scale = CaveSystem.MEGA; scale <= CaveSystem.LARGE; scale++) {
            CaveSystem system = around(scale, px, pz);
            if (system.carnal() && system.shapes(px, pz).length > 0) {
                return true;
            }
        }
        for (CaveShape ravine : ravines(px, pz)) {
            if (px > ravine.minX && px < ravine.maxX && pz > ravine.minZ && pz < ravine.maxZ) {
                return true;
            }
        }
        return false;
    }

    /** True in the ground of a network grown through with Red Lyrium. */
    public boolean sanguoria(int x, int z) {
        double[] p = PLACE.get();
        warp(x, z, p);
        for (int scale = CaveSystem.MEGA; scale <= CaveSystem.LARGE; scale++) {
            CaveSystem system = around(scale, p[0], p[1]);
            if (system.sanguoria() && system.shapes(p[0], p[1]).length > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * The biome underground, on a map of its own that knows nothing of the one above. Only biomes the dimension already has
     * for now; a new one needs no more than its place in here.
     */
    public OblivionBiome biome(int x, int y, int z) {
        if (sanguoria(x, z)) {
            return OblivionBiome.SANGUORIA_CAVES;
        }
        if (carnal(x, z)) {
            return OblivionBiome.CARNAL_HEAP;
        }
        double ragged = 0.05 * nRegion.fbm(x / 41.0, z / 41.0 + 0.02 * y, 2);
        double soul = nRegion.fbm(x / 1500.0 + 211.0, z / 1500.0 - 87.0, 2) + ragged, fire = nRegion.fbm(x / 1700.0 - 503.0, z / 1700.0 + 61.0, 2) + ragged;
        double flesh = nRegion.fbm(x / 1100.0 + 907.0, z / 1100.0 + 311.0, 2) + ragged;
        // deeper is hotter: basalt reaches further the lower it lies
        if (fire > 0.16 + 0.0012 * (y - 50)) {
            return OblivionBiome.BASALT_DELTAS;
        }
        if (soul > 0.14) {
            return OblivionBiome.SOUL_SAND_VALLEY;
        }
        return flesh > 0.3 ? OblivionBiome.CARNAL_HEAP : OblivionBiome.NETHER_WASTES;
    }
}
