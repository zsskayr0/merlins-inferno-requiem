package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * The way over the ground for as far as a Hyde looks ahead: round what it cannot pass, up a wall where that is the shorter
 * way, down a drop, and through water or over lava only when going round costs more. It is worked out from corner to corner
 * of the blocks, which is where a body wider than one stands in a gap of two. Pure Java, no game state.
 */
public final class HydeRoute {
    /** How far ahead it is worked out, and how many places are looked at for it at the most. */
    public static final double REACH = 44;
    private static final int MOST = 2000, HARD = 600;
    /** What a block up a wall costs, in blocks on the flat, and what taking hold of one does. */
    private static final double CLIMB = 4, HOLD = 4;
    /** The straighter for it: how much more than the way so far what is left counts. */
    private static final double EAGER = 1.2;
    /** A drop deeper than this is a place of its own on the way, never run over unseen. */
    private static final double SHALLOW = 3;

    /** The land. Places are corners of blocks; {@code from} is how high it stands when it gets there. */
    public interface Land {
        /** How high it stands there, no more than a step up; not a number where it cannot. */
        double stand(int x, int z, double from);
        /** How high the top of the wall there is, coming from the place before it that way; not a number where there is none to climb. */
        double ledge(int x, int z, int dx, int dz, double from);
        /** What a block there costs, 1 on good ground. */
        double toll(int x, int z, double y);
        /** Whether it is water that it stands in or on there. */
        default boolean wet(int x, int z, double y) { return false; }
        /** Whether anything is known of it. */
        boolean known(int x, int z);
        /** What going down so far at once costs, in blocks on the flat, over what the way itself does. */
        default double fall(double drop) { return Math.max(0, drop - 1) * .15; }
        /** How wide a hole it clears in a bound, in blocks; none for one that keeps its feet on the ground. */
        default int leaps() { return 0; }
        /** Whether there is nothing there that would bear it, but room to go over it in a bound: a hole it does not come out of whole. */
        default boolean hole(int x, int z, double y) { return false; }
        /** Whether a bound has room there. */
        default boolean clears(int x, int z, double y) { return true; }
        default HydeLegs legs() { return HydeLegs.HYDE; }
    }
    /** {@code climbs}: the way to it is straight up the wall it is on top of. {@code leaps}: over a hole, in one bound. */
    public record Point(double x, double y, double z, boolean climbs, boolean leaps) {
        public Point(double x, double y, double z, boolean climbs) { this(x, y, z, climbs, false); }
    }
    /** Deeper than this it does not get out of again by a step. */
    static final double STEPS = 1.05;
    /** What gathering itself for a bound costs. */
    private static final double BOUND = 4;

    private record Spot(int x, int z, int level) {}
    private static final class Node {
        final int x, z;
        final double y;
        double cost = Double.MAX_VALUE, left, toll = 1;
        Node from;
        boolean climbs, leaps, done;
        Node(int x, int z, double y) {
            this.x = x;
            this.z = z;
            this.y = y;
        }
    }
    private record Open(Node node, double cost, double rank) {}

    private HydeRoute() {}

    /** From where it is to the goal, or as far towards it as can be seen; empty when there is no getting away from here. */
    public static List<Point> find(Land land, double x, double y, double z, double goalX, double goalZ) { return search(land, x, y, z, goalX, goalZ).way; }
    /** {@code hard}: it took looking all about. */
    record Way(List<Point> way, boolean hard) {}
    static Way search(Land land, double x, double y, double z, double goalX, double goalZ) { return search(land, x, y, z, goalX, goalZ, REACH); }
    /** {@code reach}: how far ahead; the faster it goes the sooner it has to know. */
    static Way search(Land land, double x, double y, double z, double goalX, double goalZ, double reach) {
        Map<Spot, Node> all = new HashMap<>();
        var open = new PriorityQueue<Open>((a, b) -> Double.compare(a.rank, b.rank));
        Node first = start(land, x, y, z);
        first.cost = 0;
        first.left = Math.hypot(goalX - first.x, goalZ - first.z);
        all.put(spot(first.x, first.z, first.y), first);
        open.add(new Open(first, 0, first.left * EAGER));
        Node best = first, end = null;
        int looked = 0;
        while (looked < MOST && !open.isEmpty()) {
            Open next = open.poll();
            Node at = next.node;
            if (at.done || next.cost > at.cost) continue;
            at.done = true;
            looked++;
            if (at.left < best.left) best = at;
            if (at.left < 1 || Math.hypot(at.x - x, at.z - z) >= reach) {
                end = at;
                break;
            }
            boolean edge = false;
            for (int dx = -1; dx <= 1 && !edge; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                int nx = at.x + dx, nz = at.z + dz;
                if (!land.known(nx, nz)) {
                    edge = at != first;
                    if (edge) break;
                    continue;
                }
                double stands = land.stand(nx, nz, at.y), toll = 1, cost;
                boolean climbs = false;
                if (!Double.isNaN(stands)) {
                    if (dx != 0 && dz != 0 && (Double.isNaN(land.stand(nx, at.z, at.y)) || Double.isNaN(land.stand(at.x, nz, at.y)))) continue;
                    toll = land.toll(nx, nz, stands);
                    cost = Math.hypot(dx, dz) * toll + (stands > at.y + .5 ? .5 : 0) + land.fall(at.y - stands);
                    if ((dx == 0 || dz == 0) && at.y - stands > STEPS) leap(land, all, open, at, dx, dz, goalX, goalZ);
                } else {
                    if (dx != 0 && dz != 0) continue;
                    if (land.hole(nx, nz, at.y)) {
                        leap(land, all, open, at, dx, dz, goalX, goalZ);
                        continue;
                    }
                    stands = land.ledge(nx, nz, dx, dz, at.y);
                    if (Double.isNaN(stands)) continue;
                    climbs = true;
                    cost = HOLD + CLIMB * (stands - at.y);
                }
                reached(all, open, at, nx, nz, stands, cost, toll, climbs, false, goalX, goalZ);
            }
            if (edge) {
                end = at;
                break;
            }
        }
        if (end == null) end = best;
        return new Way(end == first ? List.of() : drawn(land, end, x, y, z), looked > HARD);
    }
    private static void reached(Map<Spot, Node> all, PriorityQueue<Open> open, Node at, int x, int z, double y, double cost, double toll,
                                boolean climbs, boolean leaps, double goalX, double goalZ) {
        Node to = all.computeIfAbsent(spot(x, z, y), s -> new Node(x, z, y));
        if (to.done || at.cost + cost >= to.cost) return;
        to.cost = at.cost + cost;
        to.from = at;
        to.climbs = climbs;
        to.leaps = leaps;
        to.toll = toll;
        to.left = Math.hypot(goalX - x, goalZ - z);
        open.add(new Open(to, to.cost, to.cost + to.left * EAGER));
    }
    /** Over the hole that begins there, to where the ground goes on about as high. */
    private static void leap(Land land, Map<Spot, Node> all, PriorityQueue<Open> open, Node at, int dx, int dz, double goalX, double goalZ) {
        if (!land.clears(at.x + dx, at.z + dz, at.y)) return;
        for (int far = 2; far <= land.leaps(); far++) {
            int x = at.x + dx * far, z = at.z + dz * far;
            if (!land.clears(x, z, at.y)) return;
            double y = land.known(x, z) ? land.stand(x, z, at.y) : Double.NaN;
            if (Double.isNaN(y) && land.hole(x, z, at.y)) continue;
            if (Double.isNaN(y) || y > at.y + .1) return;
            if (at.y - y > STEPS) continue;
            double toll = land.toll(x, z, y);
            reached(all, open, at, x, z, y, far * toll + BOUND, toll, false, true, goalX, goalZ);
            return;
        }
    }
    private static Spot spot(int x, int z, double y) { return new Spot(x, z, (int) Math.floor(y + .01)); }

    /** The corner it sets out from: the nearest it can stand on. */
    private static Node start(Land land, double x, double y, double z) {
        int bx = (int) Math.round(x), bz = (int) Math.round(z);
        double nearest = Double.MAX_VALUE, height = y;
        int sx = bx, sz = bz;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            double stands = land.stand(bx + dx, bz + dz, y), away = Math.hypot(bx + dx - x, bz + dz - z);
            if (Double.isNaN(stands) || Math.abs(stands - y) > 1.1 || away >= nearest) continue;
            nearest = away;
            sx = bx + dx;
            sz = bz + dz;
            height = stands;
        }
        return new Node(sx, sz, height);
    }

    /** The same way with as few turns as the ground lets it have. */
    private static List<Point> drawn(Land land, Node end, double x, double y, double z) {
        var way = new ArrayList<Node>();
        for (Node at = end; at != null; at = at.from) way.addFirst(at);
        var out = new ArrayList<Point>();
        double fromX = x, fromY = y, fromZ = z;
        // leaning against something beside that corner it first comes square with it, or it only goes on rubbing along
        if (way.size() > 1 && !way.get(1).climbs && !way.get(1).leaps && Math.hypot(way.getFirst().x - x, way.getFirst().z - z) > .3
                && !straight(land, x, y, z, way.get(1), Double.MAX_VALUE)) {
            Node by = way.getFirst();
            out.add(new Point(by.x, by.y, by.z, false));
            fromX = by.x;
            fromY = by.y;
            fromZ = by.z;
        }
        for (int i = 0; i < way.size() - 1; ) {
            int to = i + 1;
            if (!way.get(to).climbs && !way.get(to).leaps) {
                double dearest = way.get(to).toll;
                for (int j = to + 1; j < way.size() && !way.get(j).climbs && !way.get(j).leaps; j++) {
                    dearest = Math.max(dearest, way.get(j).toll);
                    Node far = way.get(j);
                    if (straight(land, fromX, fromY, fromZ, far, dearest + .25)) to = j;
                    else if (j > to + 6) break;
                }
            }
            Node at = way.get(to);
            // a wall is met square on, and so is a hole, from the place before it
            if ((at.climbs || at.leaps) && Math.hypot(way.get(i).x - fromX, way.get(i).z - fromZ) > .3) {
                Node foot = way.get(i);
                out.add(new Point(foot.x, foot.y, foot.z, false));
            }
            out.add(new Point(at.x, at.y, at.z, at.climbs, at.leaps));
            fromX = at.x;
            fromY = at.y;
            fromZ = at.z;
            i = to;
        }
        return out;
    }
    private static boolean straight(Land land, double x, double y, double z, Node to, double dearest) {
        return Math.abs(goes(land, x, y, z, to.x, to.z, dearest, SHALLOW) - to.y) < 1.1;
    }
    /**
     * Whether it can run straight there, or that far towards it: with room for all of it, nothing dearer than that under it,
     * and nothing deep on the way, or that it would have to climb out of again.
     */
    static boolean open(Land land, double x, double y, double z, double toX, double toZ, double sees, double dearest) {
        double all = Math.hypot(toX - x, toZ - z), part = all <= sees ? 1 : sees / all;
        return all < .01 || !Double.isNaN(goes(land, x, y, z, x + (toX - x) * part, z + (toZ - z) * part, dearest, SHALLOW));
    }
    /** How high it stands there after running straight to it; not a number where that is not open. */
    static double height(Land land, double x, double y, double z, double toX, double toZ) { return goes(land, x, y, z, toX, toZ, Double.MAX_VALUE, SHALLOW); }
    /** How high it stands at the end of that straight way; not a number where it does not get there. */
    private static double goes(Land land, double x, double y, double z, double toX, double toZ, double dearest, double shallow) {
        double dx = toX - x, dz = toZ - z, far = Math.hypot(dx, dz);
        int steps = (int) Math.ceil(far * 2), lastX = Integer.MIN_VALUE, lastZ = 0;
        for (int i = 1; i <= steps; i++) {
            double px = x + dx * i / steps, pz = z + dz * i / steps;
            // both corners it passes between, so that a slanting way does not clip one of them
            boolean along = Math.abs(dx) >= Math.abs(dz);
            int ax = along ? (int) Math.round(px) : (int) Math.floor(px), az = along ? (int) Math.floor(pz) : (int) Math.round(pz);
            if (ax == lastX && az == lastZ) continue;
            lastX = ax;
            lastZ = az;
            double off = along ? pz - az : px - ax;
            double here = off > .9 ? Double.NaN : land.stand(ax, az, y), beside = off < .1 ? Double.NaN : land.stand(along ? ax : ax + 1, along ? az + 1 : az, y);
            if (off <= .9 && Double.isNaN(here) || off >= .1 && Double.isNaN(beside)) return Double.NaN;
            if (off <= .9 && land.toll(ax, az, here) > dearest || off >= .1 && land.toll(along ? ax : ax + 1, along ? az + 1 : az, beside) > dearest) return Double.NaN;
            double next = Double.isNaN(here) ? beside : Double.isNaN(beside) ? here : Math.max(here, beside);
            double low = Double.isNaN(here) ? beside : Double.isNaN(beside) ? here : Math.min(here, beside);
            if (y - low > shallow) return Double.NaN;
            y = next;
        }
        return y;
    }
}
