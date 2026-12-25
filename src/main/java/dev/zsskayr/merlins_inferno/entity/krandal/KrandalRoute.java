package dev.zsskayr.merlins_inferno.entity.krandal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The way somewhere for a body this size, on land and through the lava alike. Where the straight line is open it goes
 * straight; where it is not, it looks for a way round, over or under, and heads for the furthest bend of it in sight.
 */
final class KrandalRoute {
    /** Blocks between two places of the search, how many it opens at most, and how far from its start it looks. */
    private static final int CELL = 2, OPENED = 900, FAR = 48;
    /** Ticks between two looks at the way, and between two searches for one. */
    private static final int LOOKS = 4, SEARCHES = 30;

    private record Node(int x, int y, int z, double walked, double guess, Node from) {}

    private final KrandalEntity mob;
    private List<Vec3> way;
    private Vec3 heading, sought;
    private int looked, searched;

    KrandalRoute(KrandalEntity mob) { this.mob = mob; }

    /** Where to head now to get to a place: the place itself when the way is open, or else the next bend of a way round. */
    Vec3 towards(Vec3 goal) {
        if (heading != null && mob.tickCount - looked < LOOKS && goal.distanceToSqr(sought) < 9) return heading == sought ? goal : heading;
        looked = mob.tickCount;
        boolean moved = sought == null || goal.distanceToSqr(sought) > 36;
        sought = goal;
        Vec3 from = mob.position();
        if (open(from, goal)) {
            way = null;
            return heading = goal;
        }
        if (way == null || mob.tickCount - searched >= SEARCHES || moved) {
            searched = mob.tickCount;
            way = search(from, goal);
        }
        if (way.isEmpty()) return heading = goal;
        // What is behind it is done with; of what is left, the furthest in sight.
        int nearest = 0;
        for (int i = 1; i < way.size(); i++) if (way.get(i).distanceToSqr(from) < way.get(nearest).distanceToSqr(from)) nearest = i;
        for (int i = way.size() - 1; i > nearest; i--) if (open(from, way.get(i))) return heading = way.get(i);
        return heading = way.get(Math.min(way.size() - 1, nearest + 1));
    }

    void forget() {
        way = null;
        heading = sought = null;
    }

    /** Whether there is room for its body at a place. */
    boolean free(Vec3 at) {
        // On dry land what it can step onto is not in its way.
        double low = wet(at) ? .1 : KrandalTuning.STEP_HEIGHT;
        return empty(at, low, Math.max(low + .5, KrandalTuning.HEIGHT * mob.getScale()));
    }

    private boolean empty(Vec3 at, double low, double high) {
        double half = KrandalTuning.WIDTH * mob.getScale() * .5 - .05;
        if (!mob.level().isLoaded(BlockPos.containing(at))) return false;
        return !mob.level().getBlockCollisions(mob, new AABB(at.x - half, at.y + low, at.z - half, at.x + half, at.y + high, at.z + half))
                .iterator().hasNext();
    }

    private boolean wet(Vec3 at) { return !mob.level().getFluidState(BlockPos.containing(at.x, at.y + .2, at.z)).isEmpty(); }

    /** Somewhere it can be: room for it, and lava or water to swim in or ground to stand on. */
    private boolean holds(Vec3 at) { return free(at) && (wet(at) || !empty(at, -1.5, -.05)); }

    /** Whether it can go straight from one place to the other. */
    private boolean open(Vec3 from, Vec3 to) {
        Vec3 line = to.subtract(from);
        double length = line.length();
        // Far off, only the first of the way is looked at: the rest is looked at as it gets there.
        for (double step = 1.5; step < Math.min(length, FAR) - 1; step += 1.5) {
            Vec3 at = from.add(line.scale(step / length));
            if (!free(at) || !wet(at) && empty(at, -3.5, -.05)) return false;
        }
        return true;
    }

    private List<Vec3> search(Vec3 start, Vec3 goal) {
        Map<Long, Node> best = new HashMap<>();
        Map<Long, Boolean> known = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.walked + a.guess, b.walked + b.guess));
        Node first = new Node(0, 0, 0, 0, start.distanceTo(goal), null), closest = first;
        open.add(first);
        best.put(BlockPos.asLong(0, 0, 0), first);
        for (int count = 0; count < OPENED && !open.isEmpty(); count++) {
            Node node = open.poll();
            if (node != best.get(BlockPos.asLong(node.x, node.y, node.z))) continue;
            if (node.guess < closest.guess) closest = node;
            if (node.guess < 4) break;
            boolean swimming = wet(place(start, node.x, node.y, node.z));
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    // Straight up or down, only in something to swim in.
                    if (swimming) for (int dy : new int[]{2, -2}) reach(start, goal, node, 0, dy, 0, best, known, open);
                    continue;
                }
                for (int dy : new int[]{0, 1, -1, -2}) if (reach(start, goal, node, dx, dy, dz, best, known, open)) break;
            }
        }
        List<Vec3> found = new ArrayList<>();
        for (Node node = closest; node.from != null; node = node.from) found.add(0, place(start, node.x, node.y, node.z));
        return found;
    }

    private static Vec3 place(Vec3 start, int x, int y, int z) { return start.add(x * CELL, y, z * CELL); }

    /** Takes a step into the search; false when it cannot be there. */
    private boolean reach(Vec3 start, Vec3 goal, Node from, int dx, int dy, int dz, Map<Long, Node> best, Map<Long, Boolean> known,
                          PriorityQueue<Node> open) {
        int x = from.x + dx, y = from.y + dy, z = from.z + dz;
        if (Math.abs(x * CELL) > FAR || Math.abs(z * CELL) > FAR || Math.abs(y) > FAR / 2) return false;
        long key = BlockPos.asLong(x, y, z);
        Vec3 at = place(start, x, y, z);
        if (!known.computeIfAbsent(key, k -> holds(at))) return false;
        double walked = from.walked + Math.sqrt((dx * dx + dz * dz) * CELL * CELL + dy * dy);
        Node had = best.get(key);
        if (had == null || walked < had.walked) {
            Node node = new Node(x, y, z, walked, at.distanceTo(goal), from);
            best.put(key, node);
            open.add(node);
        }
        return true;
    }
}
