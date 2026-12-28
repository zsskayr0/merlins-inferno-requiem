package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

/**
 * How a nest sits in the land it was given. Its middle takes the place of whatever was there; towards its edge every
 * column is moved up or down, ever more, until it meets the ground that is there by nature. Trees move as a whole.
 */
public final class NestFit {
    /** How high the natural ground is in a column: its topmost block that is not water. */
    public interface Ground { int top(int x, int z); }
    /** Where it is built. Nothing here asks what lies there but {@link #keep}. */
    public interface Canvas {
        void set(int x, int y, int z, Stuff b);
        /** The natural ground of that column is to end at {@code y} now, looking as it did. */
        void keep(int x, int z, int y);
        /** Whatever is hollow from there down, to the first firm ground. */
        void fill(int x, int y, int z, Stuff b);
    }

    private static final int SEA_TOP = 62, CHUNK = 4;
    /** Within this share of the edge the ground is the land's own, and only what stands on it is the nest's. */
    private static final double NATURAL = .55;
    /** But not where it would have to rise or sink further than this, in blocks: earth does not stand so steep. */
    private static final int RISE = 5;

    public final NestSite site;
    public final NestLand land;
    private final Ground ground;
    private final boolean coast;
    private final Stuff body;
    private final BitSet grown;
    /** By chunk: x, y, z and what, of all that grew there. */
    private final Map<Long, int[]> trees = new HashMap<>();
    private final Waves rough;

    public NestFit(NestSite site, NestLand land, Ground ground) {
        this.site = site; this.land = land; this.ground = ground;
        this.coast = site.kind() == WildNests.Kind.SOLSTICE;
        this.body = site.kind() == WildNests.Kind.BOREAL ? Stuff.DEEPSLATE : Stuff.STONE;
        this.rough = new Waves(site.seed() + 9);
        this.grown = new BitSet(land.span * land.span * land.high);
        for (NestLand.Growth tree : land.growths) stand(tree);
    }

    private void stand(NestLand.Growth tree) {
        int up = site.y() + shift(tree.x(), tree.z());
        // where the ground is the land's own, so are its trees, and none stands in the sea
        boolean gone = site.kind() != WildNests.Kind.VERDANT && (edge(tree.x(), tree.z()) > NATURAL || coast && up + land.ground(tree.x(), tree.z()) < SEA_TOP + 1);
        NestLand.Places places = tree.places();
        for (int i = 0; i < places.size; i++) {
            if (grown.get(places.at[i])) continue;
            grown.set(places.at[i]);
            int[] p = land.place(places.at[i]);
            Stuff b = land.get(p[0], p[1], p[2]);
            if (gone || b == Stuff.AIR) continue;
            int x = site.worldX(p[0], p[2]), z = site.worldZ(p[0], p[2]);
            trees.merge(chunk(x >> CHUNK, z >> CHUNK), new int[]{x, p[1] + up, z, turned(b).ordinal()}, NestFit::join);
        }
    }
    private static int[] join(int[] a, int[] b) {
        // the first number of a grown list is its length: made room for in doubles, as thousands of leaves come one by one
        int[] list = a.length == 4 ? new int[]{5, a[0], a[1], a[2], a[3], 0, 0, 0, 0} : a;
        if (list[0] + 4 > list.length) list = Arrays.copyOf(list, list.length * 2);
        System.arraycopy(b, 0, list, list[0], 4);
        list[0] += 4;
        return list;
    }
    private static long chunk(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    /** A log lying one way lies the other way once all of it has been turned. */
    private Stuff turned(Stuff b) {
        if ((site.turn() & 1) == 0) return b;
        String name = b.name();
        return name.endsWith("_X") ? Stuff.ALL[b.ordinal() + 1] : name.endsWith("_Z") ? Stuff.ALL[b.ordinal() - 1] : b;
    }

    /** 0 where the nest has its own way, 1 at the edge. */
    private double edge(int x, int z) {
        double blend = site.kind() != WildNests.Kind.BOREAL ? 22 : z > 0 ? 30 : 42;
        return smooth((hypot(x, z) - (land.reach - blend)) / blend);
    }
    private int shift(int x, int z) {
        double e = Math.min(1, edge(x, z));
        return e <= 0 ? 0 : Shapes.round(e * (ground.top(site.worldX(x, z), site.worldZ(x, z)) - site.y() - land.ground(x, z)));
    }
    /** Where somebody or something of the nest is in the world: height included. */
    public double[] world(double x, double y, double z) {
        double[] p = site.world(x, z);
        return new double[]{p[0], y + site.y() + shift(floor(x), floor(z)), p[1]};
    }

    /** How far from the middle of the bed each of the two lies, as a share of its width. */
    private static final double ASIDE = .42;
    /** Where one of the two lies in that bed: {@code side} is the bed's own for her, the other for him. */
    public double[] lies(Bed bed, int side) {
        double aside = side * bed.wide * ASIDE;
        return world(bed.x + .5 - sin(bed.facing) * aside, bed.y + 1, bed.z + .5 + cos(bed.facing) * aside);
    }

    /** Builds what of it lies between these columns, both included, within one chunk. */
    public void build(Canvas canvas, int fromX, int fromZ, int toX, int toZ) {
        for (int x = fromX; x <= toX; x++) for (int z = fromZ; z <= toZ; z++) {
            int i = site.localX(x, z), k = site.localZ(x, z);
            if (hypot(i, k) <= land.reach) column(canvas, x, z, i, k);
        }
        int[] list = trees.get(chunk(fromX >> CHUNK, fromZ >> CHUNK));
        if (list == null) return;
        int from = list.length == 4 ? 0 : 1, end = list.length == 4 ? 4 : list[0];
        for (int i = from; i < end; i += 4) if (list[i] >= fromX && list[i] <= toX && list[i + 2] >= fromZ && list[i + 2] <= toZ) canvas.set(list[i], list[i + 1], list[i + 2], Stuff.ALL[list[i + 3]]);
    }

    private void column(Canvas canvas, int x, int z, int i, int k) {
        int natural = ground.top(x, z), low = land.ground(i, k), up = shift(i, k), base = site.y() + up;
        double e = edge(i, k);
        if (e > NATURAL + .12 * rough.at(x / 6.0, 3, z / 6.0) && Math.abs(natural - low - base) <= RISE && lid(i, k) <= low) {
            if (natural != low + base) canvas.keep(x, z, low + base);
            return;
        }
        boolean shore = site.kind() == WildNests.Kind.BOREAL && (land.get(i, low, k) == Stuff.WATER || low <= 3) && e > 0;
        Stuff over = null;
        int deep = 0, top = Math.max(land.high - 1, natural - base + 1);
        for (int j = top; j >= 0; j--) {
            Stuff b = j < land.high && !grown.get(index(i, j, k)) ? land.get(i, j, k) : Stuff.AIR;
            int y = base + j;
            if (b == Stuff.SEA || b == Stuff.SHOAL || coast && b == Stuff.AIR && y <= SEA_TOP) b = y <= SEA_TOP ? Stuff.WATER : Stuff.AIR;
            else if (b == Stuff.ROCK) b = ++deep <= 3 && over != null ? under(over) : body;
            else if (b.full() || b == Stuff.LAVA) {
                if (shore && j == low) b = Stuff.SNOW; // its water ends before the ground begins to rise or fall
                over = b;
                deep = 0;
            } else if (b == Stuff.WATER && shore) over = b = Stuff.SNOW;
            canvas.set(x, y, z, turned(b));
        }
        canvas.fill(x, base - 1, z, body);
    }
    private int index(int x, int y, int z) { return (y * land.span + z + land.reach) * land.span + x + land.reach; }
    /** How high the nest itself reaches in that column, trees aside. */
    private int lid(int x, int z) {
        int y = land.high - 1;
        while (y >= 0 && (grown.get(index(x, y, z)) || !land.get(x, y, z).full())) y--;
        return y;
    }
    /** What lies under such ground. */
    private Stuff under(Stuff top) {
        return switch (top) {
            case GRASS_SUMMER, GRASS_AUTUMN, GRASS_SPRING, PODZOL, MOSS_BLOCK, DIRT -> Stuff.DIRT;
            case SNOW, WATER, PACKED_ICE, BLUE_ICE -> body;
            case LAVA, MAGMA -> Stuff.BLACKSTONE;
            default -> top;
        };
    }
}
