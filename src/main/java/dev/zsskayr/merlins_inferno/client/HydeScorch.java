package dev.zsskayr.merlins_inferno.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What burning paws leave on the ground, by half blocks. What is lit are the corners of those, each for some 15 seconds: hot, then
 * ember, then ash. A piece shows which of its four corners are at a stage or past it, so the mark crumbles along its edge and
 * never follows the grid, as {@link BreathMarkModel} has it for whole blocks. It is only seen: no block is touched. Times are in ticks.
 */
final class HydeScorch {
    static final double LASTS = 300;
    static final int HOT = 0, EMBER = 1, ASH = 2, NONE = 9;
    /** Pieces along a side of a sheet, ways to crumble, and half blocks until the cracks come round. */
    static final int GRID = 48, WAYS = 4, ROUND = 6;
    /** How far a mark may lie over or under the paw that made it, and for how many ticks its place is taken as known. */
    private static final double REACH = .8, KNOWN = 40;

    interface Ground {
        /** The top of the ground there, near that height, or not a number. */
        double top(double x, double near, double z);
        int light(double x, double y, double z);
    }
    /** {@code x, z} is the corner towards the north west; {@code much} is how much of it there still is. */
    interface Pieces { void put(int stage, int piece, double x, double y, double z, float much, int light); }

    private record Corner(double t, float f, double y) {
        double age(double now) { return (now - t) / (LASTS * f); }
    }
    private record Cell(double top, int light, double known) {}

    private final Long2ObjectOpenHashMap<Corner> lit = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
    /** What was lit since it was last told. */
    private final LongOpenHashSet fresh = new LongOpenHashSet();

    private static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }
    /** Always the same for the same place, from nought to 1. */
    static float hash(int x, int z, int k) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ k * 0x165667B19E3779F9L;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        return ((h ^ h >>> 32) & 0xFFFFFF) / (float) 0x1000000;
    }

    boolean isEmpty() { return lit.isEmpty(); }
    int size() { return lit.size(); }
    boolean lit(int x, int z) { return lit.containsKey(key(x, z)); }

    // ---- what lights it

    /** The corner nearest to there, at the height of what lit it. */
    void light(double x, double y, double z, double now) { set(Mth.floor(x * 2 + .5), y, Mth.floor(z * 2 + .5), now); }
    private void set(int x, double y, int z, double now) {
        fresh.add(key(x, z));
        Corner was = lit.put(key(x, z), new Corner(now, .82F + .3F * hash(x, z, 2), y));
        if (was == null || Math.abs(was.y - y) > .3) forget(x, z);
    }
    private void forget(int x, int z) { for (int q = 0; q < 4; q++) cells.remove(key(x - q % 2, z - q / 2)); }

    /**
     * A paw was on the ground from one place to another, that far to the {@code right} of the middle of its Hyde. It burns all of
     * that and inwards to the middle, where it meets what the paws of the other side leave: one trail, and no four lines.
     */
    void tread(Vec3 from, Vec3 to, Vec3 go, Vec3 right, double side, double size, double now) {
        double along = to.subtract(from).dot(go), first = Math.min(0, along) - .27 * size, last = Math.max(0, along) + .27 * size, out = Math.signum(side), wide = Math.abs(side);
        for (double a = first; a < last + .25; a += .25) {
            double k = Math.min(a, last);
            Vec3 at = from.add(go.scale(k)).subtract(right.scale(side));
            double y = Mth.lerp(along == 0 ? 0 : Mth.clamp(k / along, 0, 1), from.y, to.y), more = hash(Mth.floor(at.x * 2), Mth.floor(at.z * 2), 7) < .16F ? .5 : 0;
            for (double s = 0; s < wide + more + .25; s += .25) {
                double w = Math.min(s, wide + more) * out;
                light(at.x + right.x * w, y, at.z + right.z * w, now);
            }
        }
    }
    /** The hands come down well ahead of where the feet left off: what drips from its belly joins the two. */
    void join(Vec3 from, Vec3 to, Vec3 right, double now) {
        double far = from.distanceTo(to);
        for (double a = 0; a < far; a += .25) {
            Vec3 at = from.lerp(to, a / far);
            light(at.x, at.y, at.z, now);
            float h = hash(Mth.floor(at.x * 2), Mth.floor(at.z * 2), 6);
            if (h >= .75F) continue;
            double out = h < .375F ? -.5 : .5;
            light(at.x + right.x * out, at.y, at.z + right.z * out, now);
        }
    }

    // ---- what is seen of it

    static int stage(double age) { return age < .16 ? HOT : age < .60 ? EMBER : ASH; }

    /** Drops what has gone out, and tells all that is to be seen no farther than that from a place. */
    void pieces(double now, Ground ground, double ex, double ez, double far, Pieces out) {
        fresh.clear();
        var all = lit.long2ObjectEntrySet().fastIterator();
        while (all.hasNext()) {
            var one = all.next();
            if (one.getValue().age(now) < 1) continue;
            int x = (int) (one.getLongKey() >> 32), z = (int) one.getLongKey();
            all.remove();
            forget(x, z);
        }
        for (Long2ObjectMap.Entry<Corner> one : lit.long2ObjectEntrySet()) {
            int cx = (int) (one.getLongKey() >> 32), cz = (int) one.getLongKey();
            double dx = cx * .5 - ex, dz = cz * .5 - ez;
            if (dx * dx + dz * dz > far * far) continue;
            around(cx, cz, true, now, ground, out);
        }
    }
    /** Only what was lit since the last time, over what was told then: a frame does not wait for the tick to see a paw burn the ground. */
    void fresh(double now, Ground ground, Pieces out) {
        if (fresh.isEmpty()) return;
        for (long key : fresh) around((int) (key >> 32), (int) key, false, now, ground, out);
        fresh.clear();
    }
    /** The four pieces that meet at a lit corner, but for those that an earlier corner of them tells: any lit one, if {@code all} are gone through, or else a fresh one. */
    private void around(int cx, int cz, boolean all, double now, Ground ground, Pieces out) {
        Corner[] about = new Corner[4];
        next: for (int own = 0; own < 4; own++) {
            int x = cx - own % 2, z = cz - own / 2;
            for (int q = 0; q < 4; q++) {
                long key = key(x + q % 2, z + q / 2);
                about[q] = lit.get(key);
                if (q < own && about[q] != null && (all || fresh.contains(key))) continue next;
            }
            Cell cell = cell(x, z, about, ground, now);
            if (!Double.isNaN(cell.top)) piece(x, z, about, cell, now, out);
        }
    }
    private Cell cell(int x, int z, Corner[] about, Ground ground, double now) {
        long key = key(x, z);
        Cell cell = cells.get(key);
        if (cell != null && now < cell.known) return cell;
        double cx = x * .5 + .25, cz = z * .5 + .25, top = Double.NaN;
        for (Corner c : about) {
            if (c == null) continue;
            top = ground.top(cx, c.y, cz);
            if (Math.abs(top - c.y) <= REACH) break;
            top = Double.NaN;
        }
        cells.put(key, cell = new Cell(top, Double.isNaN(top) ? 0 : ground.light(cx, top + .3, cz), now + KNOWN * (.75 + .5 * hash(x, z, 4))));
        return cell;
    }
    private static void piece(int x, int z, Corner[] about, Cell cell, double now, Pieces out) {
        int way = (int) (hash(Math.floorDiv(x, ROUND), Math.floorDiv(z, ROUND), 9) * WAYS), place = Math.floorMod(z, ROUND) * ROUND + Math.floorMod(x, ROUND);
        for (int stage = HOT, over = 0; stage <= ASH; stage++) {
            int corners = 0;
            double youngest = 1;
            for (int q = 0; q < 4; q++) {
                if (about[q] == null) continue;
                double age = about[q].age(now);
                if (stage(age) > stage) continue;
                corners |= 1 << q;
                youngest = Math.min(youngest, age);
            }
            // the same corners crumble the same way: what is over it hides all of it
            if (corners == over) continue;
            over = corners;
            float much = stage == ASH ? 1 - (float) HydeCloud.smooth((youngest - .72) / .28) : 1;
            out.put(stage, (corners * WAYS + way) * ROUND * ROUND + place, x * .5, cell.top, z * .5, much, cell.light);
            if (corners == 15) return; // nothing is seen of what is under a whole one
        }
    }
}
