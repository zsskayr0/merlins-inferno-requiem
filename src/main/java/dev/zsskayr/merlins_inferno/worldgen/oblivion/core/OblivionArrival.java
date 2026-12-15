package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Where a traveller may come out: the nearest settled land from which Haunted Wood can be reached on foot, with no lava to
 * cross and no mount. It only chooses among places the world already offers; nothing is added to the land for it.
 */
public final class OblivionArrival {
    /** Farthest walk to the wood, in blocks actually walked. */
    public static final int MAX_WALK = 256;
    /** One tree is wood for several boats; the second covers for the first being spoiled by something built over it. */
    public static final int TREES = 2;
    private static final int RING = 32;
    private static final int UNKNOWN = Integer.MIN_VALUE, LAVA = Integer.MIN_VALUE + 1;

    private final OblivionWorld world;
    private final HauntedTrees trees;

    public OblivionArrival(OblivionWorld world) {
        this.world = world;
        this.trees = new HauntedTrees(world);
    }

    /** {@code distance} from the place asked for; {@code walk} to the last tree needed, or -1 when wood was not asked for. */
    public record Place(int x, int z, int distance, int walk) {
    }

    /** What one search has learnt of the land: neighbouring candidates walk over the same ground. */
    private final class Survey {
        private static final int TILE = 32;
        final OblivionColumn c = new OblivionColumn();
        private final Map<Long, int[]> tiles = new HashMap<>(), cells = new HashMap<>();
        private static final int[] BARE = {};

        int top(int x, int z) {
            int[] tile = tiles.computeIfAbsent((long) Math.floorDiv(x, TILE) << 32 ^ Math.floorDiv(z, TILE) & 0xFFFFFFFFL, k -> {
                int[] fresh = new int[TILE * TILE];
                Arrays.fill(fresh, UNKNOWN);
                return fresh;
            });
            int at = Math.floorMod(z, TILE) * TILE + Math.floorMod(x, TILE);
            if (tile[at] == UNKNOWN) {
                world.sample(x, z, c);
                tile[at] = c.lava != OblivionColumn.LAVA_NONE ? LAVA : c.top;
            }
            return tile[at];
        }

        int[] tree(int cx, int cz) {
            int[] tree = cells.computeIfAbsent((long) cx << 32 ^ cz & 0xFFFFFFFFL, k -> {
                int[] found = trees.tree(cx, cz, c);
                return found == null ? BARE : found;
            });
            return tree == BARE ? null : tree;
        }
    }

    /** The place nearest to (x, z) that will do, within {@code reach} blocks, or null. Without {@code wood}, any settled land. */
    public Place find(int x, int z, int reach, boolean wood) {
        OblivionColumn c = new OblivionColumn();
        Survey survey = new Survey();
        for (int ring = 0; ring * RING <= reach; ring++) {
            int r = ring * RING, points = Math.max(1, ring * 6);
            for (int i = 0; i < points; i++) {
                double angle = i * 2.0 * Math.PI / points;
                int px = x + (int) Math.round(r * Math.cos(angle)), pz = z + (int) Math.round(r * Math.sin(angle));
                if (world.habitable(px, pz, c)) {
                    int walk = wood ? walk(survey, px, pz, MAX_WALK, TREES) : -1;
                    if (!wood || walk >= 0) {
                        return new Place(px, pz, r, walk);
                    }
                }
            }
        }
        return null;
    }

    /** Blocks walked from (x, z) to reach {@code count} trees: up one block at a time, down three, never into lava. Or -1. */
    public int walk(int x, int z, int limit, int count) {
        return walk(new Survey(), x, z, limit, count);
    }

    private int walk(Survey survey, int x, int z, int limit, int count) {
        int side = limit * 2 + 1, cell = HauntedTrees.CELL, near = 0;
        boolean[] goal = new boolean[side * side];
        for (int cz = Math.floorDiv(z - limit, cell); cz <= Math.floorDiv(z + limit, cell); cz++) {
            for (int cx = Math.floorDiv(x - limit, cell); cx <= Math.floorDiv(x + limit, cell); cx++) {
                int[] tree = survey.tree(cx, cz);
                if (tree != null && Math.abs(tree[0] - x) + Math.abs(tree[2] - z) <= limit) {
                    goal[(tree[2] - z + limit) * side + tree[0] - x + limit] = true;
                    near++;
                }
            }
        }
        if (near < count) {
            return -1;
        }
        int[] top = new int[side * side], queue = new int[side * side], steps = new int[side * side];
        Arrays.fill(top, UNKNOWN);
        Arrays.fill(steps, -1);
        int head = 0, tail = 0, start = limit * side + limit, found = 0;
        world.sample(x, z, survey.c);
        top[start] = survey.c.top;
        steps[start] = 0;
        queue[tail++] = start;
        int[] next = new int[4];
        while (head < tail) {
            int k = queue[head++];
            if (goal[k] && ++found >= count) {
                return steps[k];
            }
            if (steps[k] >= limit) {
                continue; // which also keeps the search inside the square
            }
            next[0] = k - 1;
            next[1] = k + 1;
            next[2] = k - side;
            next[3] = k + side;
            for (int n : next) {
                if (steps[n] >= 0) {
                    continue;
                }
                if (top[n] == UNKNOWN) {
                    top[n] = survey.top(x - limit + n % side, z - limit + n / side);
                }
                if (top[n] != LAVA && top[n] - top[k] <= 1 && top[k] - top[n] <= 3) {
                    steps[n] = steps[k] + 1;
                    queue[tail++] = n;
                }
            }
        }
        return -1;
    }
}
