package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * What those who live in a nest know of it, in the world's own places: the round that is flown over it, and for every bed the
 * way through the air out into the open. After the watch of the approved preview (docs: wyvern/wild_nests/v07/source/life.js).
 */
public final class NestPlan {
    /** {@code hers}, {@code his}: where each of the two lies; {@code yaw}: which way they look, in the engine's radians; {@code way}: from over the bed to the open sky. */
    public record Home(double[] middle, double wide, double yaw, double[] hers, double[] his, List<double[]> way) {}

    /** Points of the round; how high it keeps over what lies under it, and how much of it is climbed in one point at most. */
    private static final int POINTS = 180;
    private static final double OVER = 8, HALF = 10, CLIMBS = .8;
    private static final double[] SHARES = {.62, .74, .86};
    /** The shortest a turn of the watch lasts; so long before it one sets out, and so long he stays with the one who takes over from him; seconds. */
    static final double TURN = 60;
    public static final double LEAD = 14, STAYS = 3;

    public final NestSite site;
    public final List<Home> homes = new ArrayList<>();
    /** The block each egg was laid in. */
    public final List<double[]> eggs = new ArrayList<>();
    /** The middle of each piece of open ground where there is game: x and z. */
    public final List<double[]> glades = new ArrayList<>();
    private final double[][] round = new double[POINTS][];
    private final double[] along = new double[POINTS + 1];
    /** Blocks a second on the round. */
    public final double pace;

    public NestPlan(NestFit nest) {
        site = nest.site;
        pace = site.kind() == WildNests.Kind.BOREAL ? 17 : 19;
        Air air = new Air(nest.land);
        ring(nest, air);
        for (Bed bed : nest.land.beds) {
            double facing = site.facing(bed.facing);
            List<double[]> way = new ArrayList<>();
            for (int[] p : air.out(bed)) way.add(nest.world(p[0] + .5, p[1] + .5, p[2] + .5));
            homes.add(new Home(nest.world(bed.x + .5, bed.y + 1, bed.z + .5), bed.wide, atan2(-cos(facing), -sin(facing)), nest.lies(bed, bed.side), nest.lies(bed, -bed.side), way));
        }
        for (double[] egg : nest.land.eggs) eggs.add(nest.world(egg[0], egg[1], egg[2]));
    }

    // ---- the round

    private void ring(NestFit nest, Air air) {
        double least = Double.MAX_VALUE;
        for (double share : SHARES) {
            double[] need = new double[POINTS], y = new double[POINTS];
            double[][] at = new double[POINTS][];
            for (int i = 0; i < POINTS; i++) {
                double a = i * Shapes.TURN / POINTS, r = site.reach() * share, high = 0;
                for (int o = -1; o <= 1; o++) {
                    double off = Math.min(r + o * HALF, site.reach() - 1);
                    int x = Shapes.round(cos(a) * off), z = Shapes.round(sin(a) * off);
                    high = Math.max(high, nest.world(x, air.high(x, z) + 1, z)[1]);
                }
                at[i] = nest.world(cos(a) * r, 0, sin(a) * r);
                need[i] = high + OVER;
            }
            for (int i = 0; i < POINTS; i++) for (int j = -20; j <= 20; j++) y[i] = Math.max(y[i], need[Math.floorMod(i + j, POINTS)] - Math.abs(j) * CLIMBS);
            for (int q = 0; q < 6; q++) {
                double[] was = y.clone();
                for (int i = 0; i < POINTS; i++) {
                    double s = 0;
                    for (int j = -6; j <= 6; j++) s += was[Math.floorMod(i + j, POINTS)];
                    y[i] = s / 13;
                }
            }
            double up = 0;
            for (int i = 0; i < POINTS; i++) up = Math.max(up, Math.abs(y[i] - y[(i + 9) % POINTS]));
            double cost = up * 2.2 + (Arrays.stream(y).max().orElse(0) - site.y()) * .35 - share * 20;
            if (cost >= least) continue;
            least = cost;
            for (int i = 0; i < POINTS; i++) round[i] = new double[]{at[i][0], y[i], at[i][2]};
        }
        for (int i = 0; i < POINTS; i++) {
            double[] a = round[i], b = round[(i + 1) % POINTS];
            along[i + 1] = along[i] + hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        }
    }
    /** Seconds once round. */
    public double lap() { return along[POINTS] / pace; }
    /** A place on the round, by the share of it that is flown. */
    public double[] at(double share) {
        double l = (share - Math.floor(share)) * along[POINTS];
        int i = Arrays.binarySearch(along, l);
        i = Math.min(POINTS - 1, i < 0 ? -i - 2 : i);
        double k = (l - along[i]) / (along[i + 1] - along[i]);
        double[] a = round[i], b = round[(i + 1) % POINTS];
        return new double[]{mix(a[0], b[0], k), mix(a[1], b[1], k), mix(a[2], b[2], k)};
    }

    // ---- the watch: it follows from the time alone, and so nobody has to tell anybody

    /** How many of so many are up at once. */
    public static int guards(int all) { return all < 3 ? 1 : all < 6 ? 2 : 3; }
    /** Seconds from one relief to the next: rounds less the share between two guards, so that whoever comes up finds the one he relieves at his own place. */
    double shift(int all) {
        double share = 1.0 / guards(all);
        int laps = 1;
        while (lap() * (laps - share) < TURN) laps++;
        return lap() * (laps - share);
    }
    /** Seconds since the last turn of the {@code i}th of them began. One alone is up for half of the time. */
    private double turn(int all, int i, double time) {
        double whole = Math.max(2, all) * shift(all), t = time - i * shift(all);
        return t - Math.floor(t / whole) * whole;
    }
    public boolean up(int all, int i, double time) {
        double t = turn(all, i, time);
        return t < guards(all) * shift(all) + STAYS || t > Math.max(2, all) * shift(all) - LEAD;
    }
    /** Where on the round he belongs at that time, up or not. */
    public double share(int all, int i, double time) {
        double t = turn(all, i, time), whole = Math.max(2, all) * shift(all), s = (t > whole - LEAD ? t - whole : t) / lap();
        return s - Math.floor(s);
    }
    /** 1 while he flies beside the one who takes over from him, or whom he relieves; he keeps to the outside of him then. */
    public boolean besides(int all, int i, double time) { return turn(all, i, time) > guards(all) * shift(all); }

    // ---- the air in it

    /** Where there is room to fly, looked for in steps of two blocks. */
    private static final class Air {
        private static final int STEP = 2, FAR = 10;
        /** Room for a body, and what it would rather have; blocks counted along the axes. */
        private static final int FITS = 4;
        private static final double NARROW = .4, LEAVES = 3;
        private final NestLand land;
        private final int reach, span, high;
        private final byte[] room;
        private final short[] about, near;

        Air(NestLand land) {
            this.land = land;
            reach = land.reach;
            span = land.span;
            high = land.high + 24;
            room = new byte[span * span * high];
            short[] tops = new short[span * span];
            Arrays.fill(room, (byte) FAR);
            for (int y = 0; y < land.high; y++) for (int z = -reach; z <= reach; z++) for (int x = -reach; x <= reach; x++) {
                Stuff b = land.get(x, y, z);
                boolean solid = b.full() || b == Stuff.LAVA || b == Stuff.WATER || b == Stuff.SEA || b == Stuff.SHOAL;
                if (solid) room[index(x, y, z)] = 0;
                if (solid || b.shape == Stuff.Shape.LEAF) tops[(z + reach) * span + x + reach] = (short) y;
            }
            int all = room.length, row = span, layer = span * span;
            for (int i = 0; i < all; i++) {
                int d = room[i];
                if (i % row > 0) d = Math.min(d, room[i - 1] + 1);
                if (i % layer >= row) d = Math.min(d, room[i - row] + 1);
                if (i >= layer) d = Math.min(d, room[i - layer] + 1);
                room[i] = (byte) d;
            }
            for (int i = all - 1; i >= 0; i--) {
                int d = room[i];
                if (i % row < row - 1) d = Math.min(d, room[i + 1] + 1);
                if (i % layer < layer - row) d = Math.min(d, room[i + row] + 1);
                if (i < all - layer) d = Math.min(d, room[i + layer] + 1);
                room[i] = (byte) d;
            }
            about = most(most(tops, 1, 12), span, 12);
            near = most(most(tops, 1, 5), span, 5);
        }
        /** The highest of each and of so many on either side of it, along a row or across them. */
        private short[] most(short[] of, int by, int wide) {
            short[] out = new short[of.length];
            for (int i = 0; i < of.length; i++) for (int j = -wide; j <= wide; j++) {
                int k = i + j * by;
                if (k >= 0 && k < of.length && (by != 1 || k / span == i / span)) out[i] = (short) Math.max(out[i], of[k]);
            }
            return out;
        }
        private int index(int x, int y, int z) { return (y * span + z + reach) * span + x + reach; }
        private boolean in(int x, int y, int z) { return Math.abs(x) < reach && Math.abs(z) < reach && y >= 0 && y < high; }
        /** The highest thing within a few blocks of there. */
        int high(int x, int z) { return in(x, 0, z) ? near[(z + reach) * span + x + reach] : 0; }
        private int room(int x, int y, int z) { return in(x, y, z) ? room[index(x, y, z)] : 0; }
        /** Over everything near it. */
        private boolean open(int x, int y, int z) { return y > about[(z + reach) * span + x + reach] + 4; }

        /** From over a bed to where nothing stands round it any more; only the bends of it. Empty where there is none. */
        List<int[]> out(Bed bed) {
            int[] from = null;
            for (int up = 4; up < 9 && from == null; up++) for (int o = 0; o < 6 && from == null; o++) {
                int x = bed.x + Shapes.round(cos(bed.facing) * o), z = bed.z + Shapes.round(sin(bed.facing) * o);
                if (room(x, bed.y + up, z) >= FITS) from = new int[]{x, bed.y + up, z};
            }
            if (from == null) return List.of();
            int[] before = new int[room.length];
            float[] cost = new float[room.length];
            Arrays.fill(cost, Float.MAX_VALUE);
            record Reached(int at, float cost) {}
            var next = new PriorityQueue<Reached>((a, b) -> Float.compare(a.cost, b.cost));
            int start = index(from[0], from[1], from[2]), end = -1;
            cost[start] = 0;
            before[start] = -1;
            next.add(new Reached(start, 0));
            while (!next.isEmpty()) {
                Reached one = next.poll();
                if (one.cost > cost[one.at]) continue;
                int x = one.at % span - reach, z = one.at / span % span - reach, y = one.at / span / span;
                if (open(x, y, z)) {
                    end = one.at;
                    break;
                }
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
                    if (i == 0 && j == 0 && k == 0) continue;
                    int a = x + i * STEP, b = y + j * STEP, c = z + k * STEP, r = room(a, b, c);
                    if (r < FITS || room(x + i, y + j, z + k) < FITS) continue;
                    int at = index(a, b, c);
                    float now = one.cost + (float) (STEP * hypot(i, j, k) * (1 + (FAR - r) * NARROW + (land.get(a, b, c).shape == Stuff.Shape.LEAF ? LEAVES : 0)));
                    if (now >= cost[at]) continue;
                    cost[at] = now;
                    before[at] = one.at;
                    next.add(new Reached(at, now));
                }
            }
            if (end < 0) return List.of();
            var way = new ArrayDeque<int[]>();
            for (int at = end; at >= 0; at = before[at]) way.addFirst(new int[]{at % span - reach, at / span / span, at / span % span - reach});
            return bends(new ArrayList<>(way));
        }
        private List<int[]> bends(List<int[]> way) {
            List<int[]> out = new ArrayList<>(List.of(way.getFirst()));
            for (int i = 0; i < way.size() - 1; ) {
                int j = way.size() - 1;
                while (j > i + 1 && !straight(way.get(i), way.get(j), way.subList(i, j + 1))) j--;
                out.add(way.get(i = j));
            }
            return out;
        }
        /** Whether going straight there has all the room that the way itself has. */
        private boolean straight(int[] a, int[] b, List<int[]> way) {
            int least = way.stream().mapToInt(p -> room(p[0], p[1], p[2])).min().orElse(0), n = (int) Math.ceil(hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]));
            for (int i = 0; i <= n; i++) {
                double k = i / (double) n;
                if (room(Shapes.round(mix(a[0], b[0], k)), Shapes.round(mix(a[1], b[1], k)), Shapes.round(mix(a[2], b[2], k))) < Math.min(least, 7)) return false;
            }
            return true;
        }
    }
}
