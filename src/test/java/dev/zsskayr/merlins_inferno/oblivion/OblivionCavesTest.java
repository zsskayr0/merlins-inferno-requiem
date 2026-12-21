package dev.zsskayr.merlins_inferno.oblivion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveShape;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionBiome;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveSystem;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionCaves;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

/** The Oblivion's depths, with no game running, for both depths of world under consideration. */
class OblivionCavesTest {
    private static final long[] SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};
    private static final int[] BOTTOMS = {OblivionWorld.MIN_Y, -64};
    private static final int SIZE = 1500;

    /** A square of columns around the great network nearest the origin. */
    private static final class Area {
        final CaveColumn[] caves = new CaveColumn[SIZE * SIZE];
        final int[] top = new int[SIZE * SIZE], fluid = new int[SIZE * SIZE];

        Area(OblivionWorld world, OblivionCaves depths) {
            int cell = CaveSystem.CELL[CaveSystem.MEGA];
            double[] p = new double[2];
            double best = Double.MAX_VALUE;
            int x0 = 0, z0 = 0;
            for (int j = -2; j < 2; j++) {
                for (int i = -2; i < 2; i++) {
                    double d = Math.hypot(i + 0.5, j + 0.5);
                    if (d < best && depths.system(CaveSystem.MEGA, i, j).exists()) {
                        best = d;
                        depths.unwarp((i + 0.5) * cell, (j + 0.5) * cell, p);
                        x0 = (int) p[0] - SIZE / 2;
                        z0 = (int) p[1] - SIZE / 2;
                    }
                }
            }
            assertTrue(best < Double.MAX_VALUE, "no great network near the origin");
            int west = x0, north = z0;
            IntStream.range(0, SIZE).parallel().forEach(row -> {
                OblivionColumn c = new OblivionColumn();
                for (int k = row * SIZE; k < (row + 1) * SIZE; k++) {
                    int x = west + k % SIZE, z = north + row;
                    world.sample(x, z, c);
                    depths.sample(x, z, c, caves[k] = new CaveColumn());
                    top[k] = c.top;
                    fluid[k] = c.lava != OblivionColumn.LAVA_NONE ? c.fluidTop : Integer.MIN_VALUE;
                }
            });
        }
    }

    @Test
    void columnsAreDeterministicAndWellFormed() {
        for (long seed : SEEDS) {
            for (int bottom : BOTTOMS) {
                OblivionWorld world = new OblivionWorld(seed);
                OblivionCaves first = new OblivionCaves(world, bottom), second = new OblivionCaves(new OblivionWorld(seed), bottom);
                SplittableRandom random = new SplittableRandom(seed);
                int count = 8000;
                int[] xs = new int[count], zs = new int[count], prints = new int[count];
                OblivionColumn c = new OblivionColumn();
                CaveColumn h = new CaveColumn();
                for (int i = 0; i < count; i++) {
                    xs[i] = random.nextInt(-3000, 3000);
                    zs[i] = random.nextInt(-3000, 3000);
                    world.sample(xs[i], zs[i], c);
                    int top = c.top;
                    double height = c.height;
                    first.sample(xs[i], zs[i], c, h);
                    assertEquals(top, c.top, "the depths changed the surface");
                    assertEquals(height, c.height, 0.0);
                    for (int k = 0; k < h.count; k++) {
                        assertTrue(h.floor[k] >= bottom + 3, "floor " + h.floor[k] + " at the bottom of the world");
                        assertTrue(h.ceiling[k] > h.floor[k] && h.ceiling[k] <= top);
                        assertTrue(k == 0 || h.floor[k] >= h.ceiling[k - 1], "hollows out of order");
                    }
                    prints[i] = print(h);
                }
                for (int i = count - 1; i >= 0; i--) { // the other way round: the order of asking must not matter
                    world.sample(xs[i], zs[i], c);
                    second.sample(xs[i], zs[i], c, h);
                    assertEquals(prints[i], print(h), "column " + xs[i] + ", " + zs[i]);
                }
            }
        }
    }

    private static int print(CaveColumn h) {
        int n = h.count;
        return Arrays.hashCode(new int[] {n, Arrays.hashCode(Arrays.copyOf(h.floor, n)), Arrays.hashCode(Arrays.copyOf(h.ceiling, n)), Arrays.hashCode(Arrays.copyOf(h.fluid, n))});
    }

    /** Lava below stays in its lake, lava above stays above, and rock lies over every hollow that is not a way in. */
    @Test
    void lavaIsHeldAndRoofsStand() {
        for (long seed : SEEDS) {
            for (int bottom : BOTTOMS) {
                OblivionWorld world = new OblivionWorld(seed);
                Area a = new Area(world, new OblivionCaves(world, bottom));
                int lakes = 0;
                for (int k = 0; k < a.caves.length; k++) {
                    CaveColumn h = a.caves[k];
                    boolean lava = a.fluid[k] != Integer.MIN_VALUE;
                    assertTrue(!lava || !h.open, "opened under lava");
                    for (int i = 0; i < h.count; i++) {
                        assertTrue(!lava || a.top[k] - h.ceiling[i] >= 10, "thin bed under lava");
                        assertTrue(h.ceiling[i] == a.top[k] || a.top[k] - h.ceiling[i] >= 4, "thin crust");
                    }
                    if (k % SIZE == 0 || k % SIZE == SIZE - 1 || k < SIZE || k >= SIZE * (SIZE - 1)) {
                        continue;
                    }
                    for (int d : new int[] {1, -1, SIZE, -SIZE}) {
                        CaveColumn o = a.caves[k + d];
                        for (int i = 0; i < h.count; i++) {
                            for (int y = h.floor[i] + 1; h.fluid[i] != CaveColumn.DRY && y <= h.fluidTop[i]; y++) {
                                int m = o.at(y);
                                assertTrue(m < 0 || o.fluid[m] == h.fluid[i] && o.fluidTop[m] == h.fluidTop[i], "cave lava runs out, seed " + seed + " bottom " + bottom);
                                lakes++;
                            }
                        }
                        for (int y = a.top[k] + 1; lava && y <= a.fluid[k]; y++) {
                            assertTrue(o.at(y) < 0, "surface lava runs in, seed " + seed + " bottom " + bottom);
                        }
                        // the bed itself must not be undercut from the side
                        assertTrue(!lava || o.at(a.top[k]) < 0, "bed open from the side");
                    }
                }
                assertTrue(lakes > 0, "no cave lava in the whole area, seed " + seed);
            }
        }
    }

    /** No network without a way in, and none of the greatest that can only be fallen into. */
    @Test
    void everyNetworkHasAWayIn() {
        for (long seed : SEEDS) {
            for (int bottom : BOTTOMS) {
                OblivionCaves depths = new OblivionCaves(new OblivionWorld(seed), bottom);
                int[] found = new int[CaveSystem.SCALES];
                for (int scale = 0; scale < CaveSystem.SCALES; scale++) {
                    int n = scale == CaveSystem.SMALL ? 3 : 2;
                    for (int j = -n; j < n; j++) {
                        for (int i = -n; i < n; i++) {
                            CaveSystem s = depths.system(scale, i, j);
                            if (s.exists()) {
                                found[scale]++;
                                assertTrue(!s.mouths.isEmpty(), "sealed network");
                                assertTrue(scale != CaveSystem.MEGA || s.mouths.stream().anyMatch(m -> m.kind().walkable()), "no walkable way in");
                            }
                        }
                    }
                }
                assertTrue(found[CaveSystem.MEGA] > 2, "great networks: " + Arrays.toString(found));
            }
        }
    }

    /** Some great networks are Carnal Heap from end to end, wider than the rest, and a ravine goes down to most of them. */
    @Test
    void carnalNetworksAreVastAndRavinesReachThem() {
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionCaves depths = new OblivionCaves(world, -64);
            OblivionColumn c = new OblivionColumn();
            CaveColumn h = new CaveColumn();
            double[] p = new double[2];
            int carnal = 0, plain = 0, ravines = 0, reached = 0;
            for (int j = -3; j < 3; j++) {
                for (int i = -3; i < 3; i++) {
                    CaveSystem s = depths.system(CaveSystem.MEGA, i, j);
                    if (!s.exists()) {
                        continue;
                    }
                    if (!s.carnal()) {
                        plain++;
                        continue;
                    }
                    carnal++;
                    assertTrue(s.rooms.stream().anyMatch(r -> r.radius() > 180), "no great hall in a carnal network");
                    reached += s.mouths.stream().anyMatch(m -> m.kind() == CaveSystem.Entrance.RAVINE) ? 1 : 0;
                    for (CaveSystem.Mouth m : s.mouths) {
                        if (m.kind() != CaveSystem.Entrance.RAVINE) {
                            continue;
                        }
                        ravines++;
                        world.sample(m.x(), m.z(), c);
                        assertTrue(c.lava == OblivionColumn.LAVA_NONE, "a ravine under lava");
                    }
                    CaveShape.Room room = s.rooms.get(0);
                    depths.unwarp(room.x, room.z, p);
                    int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]);
                    world.sample(x, z, c);
                    depths.sample(x, z, c, h);
                    assertTrue(h.count > 0, "no hollow in the middle of a chamber");
                    assertEquals(OblivionBiome.CARNAL_HEAP, depths.biome(x, h.floor[0] + 1, z), "a carnal network's first chamber");
                }
            }
            assertTrue(carnal > 0 && plain > carnal && reached * 2 >= carnal,
                    "carnal " + carnal + ", plain " + plain + ", reached by a ravine " + reached + " (" + ravines + " ravines), seed " + seed);
        }
    }

    /** From the sky, through air alone, nearly all of a whole great network can be reached on foot. */
    @Test
    void depthsCanBeWalkedFromTheSurface() {
        for (long seed : new long[] {1L, 8675309L}) {
            OblivionWorld world = new OblivionWorld(seed);
            Area a = new Area(world, new OblivionCaves(world, -64));
            boolean[][] seen = new boolean[a.caves.length][];
            int[] queue = new int[a.caves.length * 2], which = new int[queue.length];
            int head = 0, tail = 0, walked = 0, dry = 0;
            for (int k = 0; k < seen.length; k++) {
                CaveColumn h = a.caves[k];
                seen[k] = new boolean[h.count];
                for (int i = 0; i < h.count; i++) {
                    dry += h.fluid[i] == CaveColumn.DRY ? 1 : 0;
                }
                if (k % SIZE == 0 || k % SIZE == SIZE - 1 || k < SIZE || k >= SIZE * (SIZE - 1) || !h.open) {
                    continue;
                }
                for (int d : new int[] {1, -1, SIZE, -SIZE}) {
                    int m = h.count - 1;
                    if (!a.caves[k + d].open && Math.abs(a.top[k + d] - h.floor[m]) <= 1 && !seen[k][m]) {
                        seen[k][m] = true;
                        queue[tail] = k;
                        which[tail++] = m;
                    }
                }
            }
            while (head < tail) {
                int k = queue[head], m = which[head++];
                walked++;
                if (k % SIZE == 0 || k % SIZE == SIZE - 1 || k < SIZE || k >= SIZE * (SIZE - 1)) {
                    continue;
                }
                CaveColumn h = a.caves[k];
                for (int d : new int[] {1, -1, SIZE, -SIZE}) {
                    CaveColumn o = a.caves[k + d];
                    for (int i = 0; i < o.count; i++) {
                        int rise = o.floor[i] - h.floor[m];
                        if (!seen[k + d][i] && o.fluid[i] == CaveColumn.DRY && rise <= 1 && rise >= -3
                                && Math.min(o.ceiling[i], h.ceiling[m]) - Math.max(o.floor[i], h.floor[m]) >= 2) {
                            seen[k + d][i] = true;
                            queue[tail] = k + d;
                            which[tail++] = i;
                        }
                    }
                }
            }
            // what is missing belongs to networks cut by the edge of the area, or small ones entered by a pit
            assertTrue(walked > 0.75 * dry, "walked " + walked + " of " + dry + ", seed " + seed);
        }
    }

    /** The map of biomes below is its own: it does not follow the one above. */
    @Test
    void biomesBelowDoNotFollowTheSurface() {
        OblivionWorld world = new OblivionWorld(42L);
        OblivionCaves depths = new OblivionCaves(world, -64);
        OblivionColumn c = new OblivionColumn();
        int[][] pairs = new int[32][32];
        int n = 160, same = 0;
        for (int k = 0; k < n * n; k++) {
            int x = (k % n - n / 2) * 60, z = (k / n - n / 2) * 60;
            world.sample(x, z, c);
            int above = c.biome.ordinal(), below = depths.biome(x, 10, z).ordinal();
            pairs[above][below]++;
            same += above == below ? 1 : 0;
        }
        assertTrue(same < 0.6 * n * n, "same biome above and below in " + same);
        long mixed = Arrays.stream(pairs).filter(r -> Arrays.stream(r).filter(v -> v > 0).count() > 1).count();
        assertTrue(mixed > 2, "surface biomes with more than one biome below: " + mixed);
    }
}
