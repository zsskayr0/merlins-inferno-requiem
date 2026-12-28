package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.IceGrowth;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceSpike;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.DoubleSupplier;
import java.util.function.IntPredicate;
import net.minecraft.util.Mth;

/**
 * A Boreal's spikes as cubes. All of them stand on the grid of the world, none is turned: a spike leans in steps, as ice of blocks does, only finer.
 * Each is worked out whole, and slides out of what it stands on; what of it is out by then is worked out at so many stages, a little before each is
 * needed. It takes longer than there is in a frame: all of this is done aside.
 */
final class IceCarving {
    /** What there is about the ice: whether a block keeps it out, and whether it hides all that is behind it. Counted from where the ice is. */
    interface Around { boolean firm(int x, int y, int z); boolean hides(int x, int y, int z); }
    static final Around NOTHING = new Around() {
        @Override public boolean firm(int x, int y, int z) { return y < 0; }
        @Override public boolean hides(int x, int y, int z) { return y < 0; }
    };
    /** Stages from nothing to all of it. */
    static final int STAGES = 24;
    /** What it is made of, from the point down, and how far down the first two go. */
    static final String[] MADE = {"snow", "packed_ice", "blue_ice"};
    private static final double SNOW = .20, PACKED = .52;
    /** How a lump falls: blocks a second, each second. */
    private static final double PULL = 15;

    /** Faces: twelve numbers of place and eight on the picture of its block each, what of, which way it looks and its colour, darker to the foot. */
    static final class Mesh {
        final int faces;
        final float[] points, uvs;
        final byte[] made, way;
        final int[] colour;
        private Mesh(int faces) {
            this.faces = faces;
            points = new float[faces * 12];
            uvs = new float[faces * 8];
            made = new byte[faces];
            way = new byte[faces];
            colour = new int[faces];
        }
    }
    /** One piece of a spike that comes down: how high it was, how long it waits, and the way it goes, in blocks a second. */
    record Lump(Mesh mesh, double low, double waits, double goX, double goZ) {
        /** How far down it is so many seconds after its spike began to fall, or -1 when it is broken on the ground. */
        double fallen(double since) {
            double t = Math.max(0, since - waits), d = PULL / 2 * t * t;
            return d >= low + .3 ? -1 : d;
        }
    }
    static final class Piece {
        final IceSpike spike;
        /** The cubes it is of, with how far along it each of them is; and how many of those make one of what it is made of. */
        private final Int2FloatOpenHashMap cells;
        private final int coarse;
        private final AtomicReferenceArray<Mesh> grown = new AtomicReferenceArray<>(STAGES + 1);
        /** The stage it was last drawn at: none before that is needed. */
        private volatile int shown;
        /** All the way out, without what the others cover. */
        volatile Mesh stood;
        /** What it comes down in, and how much of all of them was out for that. */
        volatile List<Lump> lumps;
        private volatile double broke = -1;
        private Piece(IceSpike spike, Int2FloatOpenHashMap cells, int coarse) {
            this.spike = spike;
            this.cells = cells;
            this.coarse = coarse;
        }
        static int stage(double grown) { return Math.clamp((int) Math.ceil(grown * STAGES), 1, STAGES); }
        /** What is out of it at that stage, or at the last one before that is there. */
        Mesh at(int stage) {
            Mesh now = grown.get(stage);
            if (now != null && shown < stage) {
                for (int k = shown; k < stage; k++) grown.set(k, null);
                shown = stage;
            }
            for (int k = stage; now == null && k > 0; k--) now = grown.get(k);
            return now;
        }
    }

    final List<Piece> pieces = new ArrayList<>();
    /** The smallest cube, and how many of them make a block. */
    private final double fine;
    private final int block;
    private final double size;
    private final Around around;
    private final IntOpenHashSet taken = new IntOpenHashSet();
    /** The stages of all of them, in the order they are needed in. */
    private record Need(double when, Piece piece, int stage) {}
    private final List<Need> needs = new ArrayList<>();
    private volatile int met;

    IceCarving(IceGrowth ice, Around around) {
        this.around = around;
        size = ice.size;
        fine = size > 1.5 ? .5 : .25;
        block = (int) Math.round(1 / fine);
        List<IceSpike> roots = new ArrayList<>(ice.roots());
        roots.sort(Comparator.comparingDouble(one -> -one.length));
        for (IceSpike root : roots) {
            boolean big = root.length > 3 * Math.max(1, size * .8);
            Int2FloatOpenHashMap cells = filled(root, ice.spikes(), big ? fine * 2 : fine);
            Piece piece = new Piece(root, cells, big ? 2 : 1);
            pieces.add(piece);
            for (int k = 1; k <= STAGES; k++) needs.add(new Need(root.start + (1 - root.start) * (k - 1) / STAGES, piece, k));
        }
        needs.sort(Comparator.comparingDouble(Need::when));
    }

    // ---- made ahead

    /** Whether there is something left to make for so much of all of it to be out, and for it to come down. */
    boolean lacks(double grows, boolean ended) {
        return met < needs.size() && needs.get(met).when <= grows || ended && !pieces.isEmpty() && (pieces.getLast().broke != grows || grows >= 1 && pieces.getLast().stood == null);
    }
    /** Every stage that is still needed, one after the other, for as long as it grows. */
    void grow(DoubleSupplier grows) {
        while (met < needs.size()) {
            Need need = needs.get(met);
            if (need.when > grows.getAsDouble()) return;
            Piece piece = need.piece;
            if (piece.shown <= need.stage) {
                IntPredicate out = out(piece, need.stage / (double) STAGES, piece.spike.under);
                piece.grown.set(need.stage, mesh(piece, piece.cells, out, need.stage / (double) STAGES, piece.spike.open ? piece.cells::containsKey : c -> piece.cells.containsKey(c) && out.test(c)));
            }
            met++;
        }
    }
    /** As it stands, when all of it is out, and what it comes down in. */
    void end(double grows) {
        if (grows >= 1 && pieces.getLast().stood == null) {
            // each cube is of the longest that has it: the others need not show it, nor what it covers
            for (Piece piece : pieces) {
                IntOpenHashSet mine = new IntOpenHashSet();
                for (int c : piece.cells.keySet()) if (taken.add(c)) mine.add(c);
                own.add(mine);
            }
            for (int i = 0; i < pieces.size(); i++) {
                Piece piece = pieces.get(i);
                piece.stood = mesh(piece, piece.cells, own.get(i)::contains, 1, c -> taken.contains(c) || around.hides(Math.floorDiv(x(c), block), Math.floorDiv(y(c), block), Math.floorDiv(z(c), block)));
            }
            own.clear();
        }
        for (Piece piece : pieces) if (piece.broke != grows) {
            piece.lumps = lumps(piece, piece.spike.grown(grows));
            piece.broke = grows;
        }
    }
    private final List<IntOpenHashSet> own = new ArrayList<>();

    private double away(IceSpike root, int c) {
        return ((x(c) + .5) * fine - root.at[0]) * root.out[0] + ((y(c) + .5) * fine - root.at[1]) * root.out[1] + ((z(c) + .5) * fine - root.at[2]) * root.out[2];
    }
    /** Whether a cube of it is out by then, or no farther within than so. */
    private IntPredicate out(Piece piece, double grown, double within) {
        double least = piece.spike.deep(grown) - within;
        return c -> away(piece.spike, c) > least;
    }

    private List<Lump> lumps(Piece piece, double grown) {
        List<Lump> all = new ArrayList<>();
        if (grown <= 0) return all;
        IceSpike spike = piece.spike;
        double[] off = spike.down(grown);
        IntPredicate out = out(piece, grown, .3);
        int many = (int) Math.round(1.5 * Math.max(1, size * 1.2) / fine);
        Int2ObjectMap<IntArrayList> some = new Int2ObjectOpenHashMap<>();
        java.util.function.IntUnaryOperator lump = c -> Math.floorDiv(y(c), many) + 64 << 14 | Math.floorDiv(x(c), many) + 64 << 7 | Math.floorDiv(z(c), many) + 64;
        for (int c : piece.cells.keySet()) if (out.test(c)) some.computeIfAbsent(lump.applyAsInt(c), k -> new IntArrayList()).add(c);
        for (var one : some.int2ObjectEntrySet()) {
            int low = Integer.MAX_VALUE, key = one.getIntKey();
            double along = 0;
            for (int c : one.getValue()) {
                low = Math.min(low, y(c));
                along += piece.cells.get(c);
            }
            IceGrowth.Random random = new IceGrowth.Random(spike.seed + key * 7);
            double wait = Math.max(0, along / one.getValue().size() - 1 + grown) * .34 + random.next() * .16;
            IntPredicate mine = c -> lump.applyAsInt(c) == key && piece.cells.containsKey(c) && out.test(c);
            all.add(new Lump(mesh(piece, piece.cells, mine, 1, mine), Math.max(0, low * fine + off[1] - spike.floor), wait, (random.next() - .5) * 1.6 + spike.dir[0], (random.next() - .5) * 1.6 + spike.dir[2]));
        }
        return all;
    }

    // ---- which cubes it fills

    private static int cell(int x, int y, int z) { return x + 512 << 20 | y + 512 << 10 | z + 512; }
    private static int x(int c) { return (c >>> 20) - 512; }
    private static int y(int c) { return (c >> 10 & 1023) - 512; }
    private static int z(int c) { return (c & 1023) - 512; }
    /** From 0 to 1, always the same for the same place. */
    private static double noise(int x, int y, int z, int k) {
        int h = x * 374761393 ^ z * 668265263 ^ y * 974634777 ^ k * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
    }
    private void put(Int2FloatOpenHashMap to, double g, int x, int y, int z, double along) {
        int k = (int) Math.round(g / fine);
        for (int a = 0; a < k; a++) for (int b = 0; b < k; b++) for (int c = 0; c < k; c++) {
            int X = x * k + a, Y = y * k + b, Z = z * k + c;
            if (Math.abs(X) > 510 || Math.abs(Y) > 510 || Math.abs(Z) > 510) continue;
            int id = cell(X, Y, Z);
            if (!to.containsKey(id) && !around.firm(Math.floorDiv(X, block), Math.floorDiv(Y, block), Math.floorDiv(Z, block))) to.put(id, (float) along);
        }
    }
    private record Ledge(double g, int x, int y, int z, double along) {}

    /** The small cubes a spike fills with all its splinters, and how far along it each of them is. Where it is thick it is built of the larger ones. */
    private Int2FloatOpenHashMap filled(IceSpike root, List<IceSpike> all, double coarse) {
        Int2FloatOpenHashMap out = new Int2FloatOpenHashMap();
        List<Ledge> ledges = new ArrayList<>();
        for (IceSpike one : all) {
            if (one.root() != root) continue;
            int n = (int) Math.ceil(one.length / fine * 2), under = one.on != null ? 0 : (int) Math.ceil((.5 + one.thick * .8) / one.length * n);
            int flat = Math.abs(one.dir[1]) > .6 ? 1 : Math.abs(one.dir[2]) > Math.abs(one.dir[0]) ? 2 : 0;
            for (double g = coarse; g >= fine; g /= 2) for (int i = -under; i <= n; i++) {
                double s = i / (double) n, wide = one.wide(s);
                boolean thick = wide >= coarse * 1.15;
                if (g == fine ? thick && coarse > fine : !thick) continue;
                double[] c = one.along(s);
                if (s < 0) for (int k = 0; k < 3; k++) c[k] = one.dir[k] * s * one.length;
                double x = one.at[0] + c[0], y = one.at[1] + c[1], z = one.at[2] + c[2], along = one.on == null ? Math.max(0, s) : one.share + Math.max(0, s) * one.length / root.length;
                int m = (int) Math.ceil(wide / g + 1), cx = Mth.floor(x / g), cy = Mth.floor(y / g), cz = Mth.floor(z / g);
                put(out, g, cx, cy, cz, along);
                if (wide < g) {
                    int back = one.dir[flat] < 0 ? 1 : -1;
                    put(out, g, flat == 0 ? cx + back : cx, flat == 1 ? cy + back : cy, flat == 2 ? cz + back : cz, along);
                }
                for (int a = -m; a <= m; a++) for (int e = -m; e <= m; e++) {
                    int X = flat == 0 ? cx : cx + a, Y = flat == 0 ? cy + a : flat == 1 ? cy : cy + e, Z = flat == 2 ? cz : cz + e;
                    double px = (X + .5) * g - x, py = (Y + .5) * g - y, pz = (Z + .5) * g - z, on = px * one.dir[0] + py * one.dir[1] + pz * one.dir[2];
                    double ox = px - on * one.dir[0], oy = py - on * one.dir[1], oz = pz - on * one.dir[2], d = Math.sqrt(ox * ox + oy * oy + oz * oz);
                    if (d > wide * 1.3) continue;
                    double way = Math.atan2(px, pz) + py, edge = .92 + .13 * Math.sin(way * 3 + one.seed) + .08 * Math.sin(way * 5 + one.seed * 2 + y * .4);
                    if (d >= wide * edge * (1 + (noise(X, Mth.floor(Y * g / 1.5), Z, one.seed) - .5) * .2)) continue;
                    put(out, g, X, Y, Z, along);
                    if (one == root && s > .04 && s < .6 && d > wide * .55) ledges.add(new Ledge(g, X, Y, Z, along));
                }
            }
        }
        needles(root, out, ledges);
        return out;
    }
    /** Here and there a needle of it stands up from a ledge, thinner at its end. */
    private void needles(IceSpike root, Int2FloatOpenHashMap out, List<Ledge> ledges) {
        IntOpenHashSet seen = new IntOpenHashSet();
        double low = (root.out[1] > .6 ? root.at[1] : root.floor) / fine + 3;
        for (Ledge on : ledges) {
            int k = (int) Math.round(on.g / fine), x = on.x * k, y = on.y * k + k, z = on.z * k, id = on.x * 4096 + on.z;
            if (y < low || seen.contains(id) || out.containsKey(cell(x, y, z)) || noise(on.x, on.y, on.z, 5) > .10) continue;
            seen.add(id);
            long high = Math.round((1.5 + noise(on.x, on.y, on.z, 9) * 4) * Math.min(1, root.length / 7) * 1.6);
            for (int i = 0; i < high; i++) for (int a = 0; a < k; a++) for (int e = 0; e < k; e++)
                if (i < high * .45 || a == 0 && e == 0) put(out, fine, x + a, y + i, z + e, on.along);
        }
    }

    // ---- what of it shows

    /** The axis each side looks along, and which way. */
    static final int[] AXIS = {0, 0, 1, 2, 2, 1}, SIGN = {1, -1, 1, 1, -1, -1};

    /**
     * The faces of those of some cubes that are {@code drawn} and have none of the {@code same} before them, joined where they lie in one block of
     * the world: a block's own picture cannot run on past its edge. {@code grown}: how far it is out, which is where its point is.
     */
    private Mesh mesh(Piece piece, Int2FloatMap cells, IntPredicate drawn, double grown, IntPredicate same) {
        int k = piece.coarse;
        Int2ObjectMap<IntArrayList> flat = new Int2ObjectOpenHashMap<>();
        for (var it : cells.int2FloatEntrySet()) {
            int c = it.getIntKey();
            if (!drawn.test(c)) continue;
            int x = x(c), y = y(c), z = z(c), made = -1;
            for (int f = 0; f < 6; f++) {
                int a = AXIS[f], s = SIGN[f];
                if (same.test(cell(a == 0 ? x + s : x, a == 1 ? y + s : y, a == 2 ? z + s : z))) continue;
                if (made < 0) {
                    double deep = 1 - it.getFloatValue() / grown + (noise(Math.floorDiv(x, k), Math.floorDiv(y, k), Math.floorDiv(z, k), 21) - .5) * .20;
                    made = deep < SNOW ? 0 : deep < PACKED ? 1 : 2;
                }
                flat.computeIfAbsent((made * 8 + f) * 4096 + (a == 0 ? x : a == 1 ? y : z) + 2048, key -> new IntArrayList()).add(c);
            }
        }
        List<int[]> all = new ArrayList<>();
        for (var one : flat.int2ObjectEntrySet()) {
            int f = one.getIntKey() >> 12 & 7, made = one.getIntKey() >> 15, a = AXIS[f], at = (one.getIntKey() & 4095) - 2048;
            IntOpenHashSet on = new IntOpenHashSet();
            for (int c : one.getValue()) on.add((a == 0 ? z(c) : x(c)) + 512 | (a == 1 ? z(c) : y(c)) + 512 << 10);
            int[] order = on.toIntArray();
            java.util.Arrays.sort(order);
            for (int c : order) {
                if (!on.contains(c)) continue;
                int u = (c & 1023) - 512, v = (c >> 10) - 512, w = 1, h = 1, endU = (Math.floorDiv(u, block) + 1) * block, endV = (Math.floorDiv(v, block) + 1) * block;
                while (u + w < endU && on.contains(c + w)) w++;
                grow: while (v + h < endV) {
                    for (int i = 0; i < w; i++) if (!on.contains(c + i + (h << 10))) break grow;
                    h++;
                }
                for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) on.remove(c + i + (j << 10));
                int first = a == 0 ? cell(at, v, u) : a == 1 ? cell(u, at, v) : cell(u, v, at);
                all.add(new int[]{made, f, at, u, v, w, h, colour(1 - cells.get(first) / grown)});
            }
        }
        Mesh out = new Mesh(all.size());
        for (int q = 0; q < out.faces; q++) {
            int[] r = all.get(q);
            int f = r[1], a = AXIS[f], u = r[3], v = r[4];
            boolean turned = a == 2 ? SIGN[f] < 0 : SIGN[f] > 0; // so that they go round as seen from without
            out.made[q] = (byte) r[0];
            out.way[q] = (byte) f;
            float left = Math.floorMod(u, block) / (float) block, low = Math.floorMod(v, block) / (float) block;
            for (int c = 0; c < 4; c++) {
                int corner = turned ? 3 - c : c, i = corner == 1 || corner == 2 ? r[5] : 0, j = corner > 1 ? r[6] : 0, p = q * 12 + c * 3;
                float across = (float) ((u + i) * fine), up = (float) ((v + j) * fine), on = (float) ((r[2] + (SIGN[f] > 0 ? 1 : 0)) * fine);
                out.points[p] = a == 0 ? on : across;
                out.points[p + 1] = a == 1 ? on : up;
                out.points[p + 2] = a == 2 ? on : a == 0 ? across : up;
                float s = left + i / (float) block, t = low + j / (float) block;
                out.uvs[q * 8 + c * 2] = s;
                out.uvs[q * 8 + c * 2 + 1] = a == 1 ? t : 1 - t;
            }
            out.colour[q] = r[7];
        }
        return out;
    }
    /** What the game's own picture is darkened by, so far down from the point. */
    static int colour(double deep) {
        double u = Mth.clamp((deep - .15) / .85, 0, 1), much = u * u * (3 - 2 * u);
        return 0xFF000000 | (int) Math.round(255 * (1 - .58 * much)) << 16 | (int) Math.round(255 * (1 - .28 * much)) << 8 | (int) Math.round(255 * (1 - .20 * much));
    }
}
