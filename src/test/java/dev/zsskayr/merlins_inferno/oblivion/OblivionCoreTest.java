package dev.zsskayr.merlins_inferno.oblivion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.HauntedTrees;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionArrival;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionBiome;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

/** The Oblivion core, with no game running: what the new terrain promises. Places are drawn near each other, as rivers are costly to start. */
class OblivionCoreTest {
    private static final long[] SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};
    private static final int REACH = 6000;

    @Test
    void columnsAreDeterministicAndInRange() {
        for (long seed : SEEDS) {
            OblivionWorld first = new OblivionWorld(seed), second = new OblivionWorld(seed);
            SplittableRandom random = new SplittableRandom(seed);
            int count = 20000;
            int[] xs = new int[count], zs = new int[count];
            double[] heights = new double[count];
            int[] fluids = new int[count];
            OblivionBiome[] biomes = new OblivionBiome[count];
            OblivionColumn c = new OblivionColumn();
            for (int i = 0; i < count; i++) {
                xs[i] = random.nextInt(-REACH, REACH);
                zs[i] = random.nextInt(-REACH, REACH);
                first.sample(xs[i], zs[i], c);
                heights[i] = c.height;
                fluids[i] = c.fluidTop;
                biomes[i] = c.biome;
                assertTrue(c.top >= (c.trench > 0 ? OblivionWorld.TRENCH_MIN : OblivionWorld.BED_MIN) && c.top <= (c.volcano > 0 ? OblivionWorld.VOLCANO_LIMIT : OblivionWorld.PEAK_LIMIT), "height " + c.top);
                assertEquals(c.lava != OblivionColumn.LAVA_NONE, c.fluidTop != OblivionColumn.NO_FLUID);
                assertTrue(c.lava != OblivionColumn.LAVA_NONE ? c.fluidTop > c.top : c.top >= OblivionWorld.SEA_TOP, "dry land over the ocean's level");
            }
            for (int i = count - 1; i >= 0; i--) {
                second.sample(xs[i], zs[i], c);
                assertEquals(heights[i], c.height, 0.0);
                assertEquals(fluids[i], c.fluidTop);
                assertEquals(biomes[i], c.biome);
            }
        }
    }

    /** Every block of river, lake and crater lava has ground or more lava on each side. */
    @Test
    void lavaIsAlwaysHeldByItsBanks() {
        int size = 384;
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionColumn c = new OblivionColumn();
            SplittableRandom random = new SplittableRandom(seed);
            for (int kind : new int[] {OblivionColumn.LAVA_RIVER, OblivionColumn.LAVA_RIVER, OblivionColumn.LAVA_LAKE, OblivionColumn.LAVA_CRATER}) {
                int ox = 0, oz = 0, tries = 0;
                do {
                    ox = random.nextInt(-REACH, REACH);
                    oz = random.nextInt(-REACH, REACH);
                    world.sample(ox, oz, c);
                } while (c.lava != kind && ++tries < 200000);
                int[] top = new int[size * size], fluid = new int[size * size];
                for (int k = 0; k < top.length; k++) {
                    world.sample(ox - size / 2 + k % size, oz - size / 2 + k / size, c);
                    top[k] = c.top;
                    fluid[k] = c.fluidTop;
                }
                for (int j = 1; j < size - 1; j++) {
                    for (int i = 1; i < size - 1; i++) {
                        int k = j * size + i;
                        for (int n : new int[] {k + 1, k - 1, k + size, k - size}) {
                            assertTrue(fluid[k] == OblivionColumn.NO_FLUID || fluid[n] != OblivionColumn.NO_FLUID || top[n] >= fluid[k],
                                    "seed " + seed + ": lava runs out at " + (ox - size / 2 + i) + "," + (oz - size / 2 + j));
                        }
                    }
                }
            }
        }
    }

    /** No river stops in the middle of the land: each runs on to the ocean or into a lake, ranges in the way or not. */
    @Test
    void riversRunToTheOceanOrALake() {
        int size = 1800, step = 2, margin = 3;
        for (long seed : new long[] {6797933909460951086L, 42L, 7L, 1234L}) { // each had rivers cut off at the foot of a range
            OblivionWorld world = new OblivionWorld(seed);
            byte[] lava = new byte[size * size];
            java.util.stream.IntStream.range(0, size).parallel().forEach(j -> {
                OblivionColumn c = new OblivionColumn();
                for (int i = 0; i < size; i++) {
                    world.sample((i - size / 2) * step, (j - size / 2) * step, c);
                    lava[j * size + i] = (byte) c.lava;
                }
            });
            boolean[] seen = new boolean[lava.length];
            int[] queue = new int[lava.length];
            for (int start = 0; start < lava.length; start++) {
                if (seen[start] || lava[start] != OblivionColumn.LAVA_RIVER) {
                    continue;
                }
                int head = 0, tail = 0;
                boolean arrives = false;
                queue[tail++] = start;
                seen[start] = true;
                while (head < tail) {
                    int k = queue[head++], x = k % size, z = k / size;
                    if (x < margin || z < margin || x >= size - margin || z >= size - margin) {
                        arrives = true; // it runs on out of the area
                    }
                    if (x < 2 || z < 2 || x >= size - 2 || z >= size - 2) {
                        continue;
                    }
                    arrives |= lava[k] == OblivionColumn.LAVA_LAKE;
                    for (int dz = -2; dz <= 2; dz++) {
                        for (int dx = -2; dx <= 2; dx++) {
                            int n = k + dz * size + dx;
                            arrives |= lava[n] == OblivionColumn.LAVA_OCEAN;
                            if (!seen[n] && (lava[n] == OblivionColumn.LAVA_RIVER || lava[n] == OblivionColumn.LAVA_LAKE)) {
                                seen[n] = true;
                                queue[tail++] = n;
                            }
                        }
                    }
                }
                assertTrue(arrives, "seed " + seed + ": a river ends at " + (start % size - size / 2) * step + "," + (start / size - size / 2) * step);
            }
        }
    }

    /**
     * The ocean is a country of its own: Molten Sea over the shelf, Scalding Deep over the trench in the heart of the wide
     * oceans, deep enough to hold Soul Lava, and no biome of the land out in the open lava. Great rivers are the Phlegethon.
     */
    @Test
    void theOceanHasItsOwnBiomesAndATrench() {
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionColumn c = new OblivionColumn();
            int ocean = 0, sea = 0, deep = 0, rivers = 0, shallow = 0;
            for (int z = -6000; z < 6000; z += 24) {
                for (int x = -6000; x < 6000; x += 24) {
                    world.sample(x, z, c);
                    boolean water = c.biome == OblivionBiome.MOLTEN_SEA || c.biome == OblivionBiome.SCALDING_DEEP;
                    assertTrue(!water || c.lava == OblivionColumn.LAVA_OCEAN, "seed " + seed + ": " + c.biome + " on land at " + x + "," + z);
                    if (c.biome == OblivionBiome.PHLEGETHON) {
                        rivers++;
                        assertTrue(c.lava == OblivionColumn.LAVA_RIVER && c.riverWidth > OblivionWorld.GREAT_RIVER, "seed " + seed + ": Phlegethon off a great river");
                    }
                    if (c.lava != OblivionColumn.LAVA_OCEAN) {
                        assertEquals(0.0, c.trench, 0.0);
                        continue;
                    }
                    ocean++;
                    sea += c.biome == OblivionBiome.MOLTEN_SEA ? 1 : 0;
                    if (c.biome == OblivionBiome.SCALDING_DEEP) {
                        deep++;
                        // reefs and the feet of island volcanoes stand up out of it here and there
                        shallow += c.trench == 1 && c.top >= OblivionWorld.SOUL_TOP - 20 ? 1 : 0;
                    } else if (c.trench == 0) {
                        assertTrue(c.top >= OblivionWorld.BED_MIN, "seed " + seed + ": Soul Lava on the shelf at " + x + "," + z);
                    }
                    if (c.elevation < -0.1 && c.biome != OblivionBiome.BASALT_DELTAS) {
                        assertTrue(water, "seed " + seed + ": " + c.biome + " out on the ocean at " + x + "," + z);
                    }
                }
            }
            assertTrue(sea > deep && deep * 20 > ocean, "seed " + seed + ": sea " + sea + ", deep " + deep + " of " + ocean);
            assertTrue(shallow * 20 < deep, "seed " + seed + ": " + shallow + " of " + deep + " columns of the trench hold no Soul Lava to speak of");
            assertTrue(rivers > 0, "seed " + seed + ": no great river");
        }
    }

    /** Veins of basalt cross the open ocean now and then: some of it, never most of it, and the bed stays under the lava. */
    @Test
    void reefsCrossTheOpenOceanHereAndThere() {
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionColumn c = new OblivionColumn();
            int open = 0, reefs = 0;
            for (int z = -4500; z < 4500; z += 12) {
                for (int x = -4500; x < 4500; x += 12) {
                    world.sample(x, z, c);
                    if (c.lava != OblivionColumn.LAVA_OCEAN || c.elevation > -0.13) {
                        continue;
                    }
                    open++;
                    assertTrue(c.top < c.fluidTop, "seed " + seed + ": the bed comes out of the ocean at " + x + "," + z);
                    reefs += c.fluidTop - c.top <= 7 && c.biome == OblivionBiome.BASALT_DELTAS ? 1 : 0;
                }
            }
            assertTrue(open < 5000 || reefs > 0 && reefs * 8 < open, "seed " + seed + ": " + reefs + " of " + open);
        }
    }

    /** The old terrain had steps over one block on 18 to 21 in 100 pairs of columns. Stay under 1, ranges included. */
    @Test
    void theLandCanBeRiddenWithoutJumping() {
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionColumn c = new OblivionColumn();
            SplittableRandom random = new SplittableRandom(seed);
            long pairs = 0, steps = 0;
            for (int line = 0; line < 300; line++) {
                int x0 = random.nextInt(-REACH, REACH), z = random.nextInt(-REACH, REACH), prev = Integer.MIN_VALUE;
                for (int x = x0; x < x0 + 500; x++) {
                    world.sample(x, z, c);
                    if (c.lava != OblivionColumn.LAVA_NONE) {
                        prev = Integer.MIN_VALUE;
                        continue;
                    }
                    if (prev != Integer.MIN_VALUE) {
                        pairs++;
                        steps += Math.abs(c.top - prev) > 1 ? 1 : 0;
                    }
                    prev = c.top;
                }
            }
            assertTrue(pairs > 10000 && steps * 100 < pairs, "seed " + seed + ": " + steps + " steps in " + pairs);
        }
    }

    @Test
    void everyBiomeIsThereAndTreesKeepToTheirs() {
        Set<OblivionBiome> seen = EnumSet.noneOf(OblivionBiome.class);
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            HauntedTrees trees = new HauntedTrees(world);
            OblivionColumn c = new OblivionColumn();
            for (int cz = -120; cz < 120; cz++) {
                for (int cx = -120; cx < 120; cx++) {
                    world.sample(cx * 50, cz * 50, c);
                    seen.add(c.biome);
                    int[] tree = trees.tree(cx, cz, c);
                    if (tree != null) {
                        world.sample(tree[0], tree[2], c);
                        assertEquals(tree[1], c.top);
                        assertEquals(OblivionColumn.LAVA_NONE, c.lava);
                        assertTrue(HauntedTrees.chance(c.biome) > 0, "no tree stands in " + c.biome);
                    }
                }
            }
        }
        // the Sanguoria Caves are underground only: the surface never answers with them
        assertEquals(EnumSet.complementOf(EnumSet.of(OblivionBiome.SANGUORIA_CAVES)), seen);
    }

    /** Wherever a portal is raised, wood for a first boat can be fetched on foot. */
    @Test
    void everyArrivalHasWoodWithinAWalk() {
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionArrival arrival = new OblivionArrival(world);
            OblivionColumn c = new OblivionColumn();
            SplittableRandom random = new SplittableRandom(seed);
            for (int i = 0; i < 12; i++) {
                int x = random.nextInt(-REACH, REACH), z = random.nextInt(-REACH, REACH);
                OblivionArrival.Place place = arrival.find(x, z, 6000, true);
                assertNotNull(place, "seed " + seed + ": nowhere to arrive from " + x + "," + z);
                assertTrue(place.walk() >= 0 && place.walk() <= OblivionArrival.MAX_WALK);
                assertTrue(world.habitable(place.x(), place.z(), c));
            }
        }
    }
}
