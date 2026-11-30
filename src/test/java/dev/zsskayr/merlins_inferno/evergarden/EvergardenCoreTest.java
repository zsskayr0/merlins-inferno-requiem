package dev.zsskayr.merlins_inferno.evergarden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.DayCycle;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;

/** The Evergarden core, with no game running: the properties chunk generation relies on. */
class EvergardenCoreTest {
    private static final long[] SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};

    @Test
    void columnsAreDeterministicWhateverTheOrder() {
        for (long seed : SEEDS) {
            EvergardenWorld first = new EvergardenWorld(seed), second = new EvergardenWorld(seed);
            SplittableRandom random = new SplittableRandom(seed);
            int[] xs = new int[1500], zs = new int[1500];
            double[] heights = new double[1500];
            Column c = new Column();
            for (int i = 0; i < xs.length; i++) {
                xs[i] = random.nextInt(-40000, 40000);
                zs[i] = random.nextInt(-40000, 40000);
                first.sample(xs[i], zs[i], c);
                heights[i] = c.height;
                assertNotNull(c.biome);
                assertTrue(c.top >= 0 && c.top <= EvergardenWorld.MAX_HEIGHT, "height in range at " + xs[i] + "," + zs[i]);
                assertTrue(c.fluidTop == Column.NO_FLUID || c.fluidTop > c.top, "raised fluid stands above its bed");
            }
            for (int i = xs.length - 1; i >= 0; i--) {
                second.sample(xs[i], zs[i], c);
                assertEquals(heights[i], c.height, 0.0, "seed " + seed + " at " + xs[i] + "," + zs[i]);
            }
        }
    }

    @Test
    void raisedWaterIsAlwaysHeldByABank() {
        for (long seed : SEEDS) {
            EvergardenWorld world = new EvergardenWorld(seed);
            // find a raised river or lake, then check the window around it
            Column c = new Column();
            int ox = 0, oz = 0;
            search:
            for (int z = -6000; z < 6000; z += 96) {
                for (int x = -6000; x < 6000; x += 96) {
                    world.sample(x, z, c);
                    if (c.fluidTop != Column.NO_FLUID && !c.lava) {
                        ox = x;
                        oz = z;
                        break search;
                    }
                }
            }
            int size = 384;
            int[] top = new int[size * size], fluid = new int[size * size], water = new int[size * size];
            for (int j = 0; j < size; j++) {
                for (int i = 0; i < size; i++) {
                    world.sample(ox - size / 2 + i, oz - size / 2 + j, c);
                    top[j * size + i] = c.top;
                    fluid[j * size + i] = c.fluidTop;
                    water[j * size + i] = c.water;
                }
            }
            int[] neighbours = {1, -1, size, -size};
            for (int j = 1; j < size - 1; j++) {
                for (int i = 1; i < size - 1; i++) {
                    int k = j * size + i;
                    if (fluid[k] == Column.NO_FLUID) {
                        continue;
                    }
                    for (int n : neighbours) {
                        // a fall into water at sea level (a river mouth, the sea) is a step, not a leak
                        boolean held = fluid[k + n] != Column.NO_FLUID || top[k + n] >= fluid[k]
                                || (water[k + n] != Column.WATER_NONE && top[k + n] < EvergardenWorld.SEA_TOP)
                                || (top[k + n] < EvergardenWorld.SEA_TOP && fluid[k] - EvergardenWorld.SEA_TOP <= 1);
                        assertTrue(held, "seed " + seed + ": open water at " + (ox - size / 2 + i) + "," + (oz - size / 2 + j));
                    }
                }
            }
        }
    }

    @Test
    void arrivalsFindLandWorthArrivingOn() {
        for (long seed : SEEDS) {
            EvergardenWorld world = new EvergardenWorld(seed);
            Column c = new Column();
            int found = 0;
            for (int z = -8000; z <= 8000; z += 500) {
                for (int x = -8000; x <= 8000; x += 500) {
                    if (world.habitable(x, z, c)) {
                        found++;
                        assertEquals(Column.WATER_NONE, c.water);
                        assertTrue(c.top >= 64);
                    }
                }
            }
            assertTrue(found > 100, "seed " + seed + " offers too little land to arrive on: " + found);
        }
    }

    @Test
    void everyGroveHasAHeartInsideIt() {
        for (long seed : SEEDS) {
            EvergardenWorld world = new EvergardenWorld(seed);
            Column c = new Column();
            int groves = 0;
            java.util.Set<Long> hearts = new java.util.HashSet<>();
            for (int z = -20000; z <= 20000; z += 400) {
                for (int x = -20000; x <= 20000; x += 400) {
                    world.sample(x, z, c);
                    if (c.biome != dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome.EMERALD_GROVE) {
                        continue;
                    }
                    groves++;
                    double[] heart = world.groveHeart(x, z);
                    assertNotNull(heart, "a grove column knows its heart");
                    hearts.add(((long) heart[0] << 32) ^ ((long) heart[1] & 0xFFFFFFFFL));
                }
            }
            assertTrue(groves > 0 && hearts.size() >= 2, "seed " + seed + " has Emerald Groves: " + groves + " samples, " + hearts.size() + " hearts");
        }
    }

    @Test
    void theDayOutlastsTheNight() {
        // the sun is up for DayCycle.DAY_TICKS of the 24000 ticks; the sky shows a vanilla day over them, then a night
        int day = DayCycle.DAY_TICKS, night = 24000 - day;
        assertEquals(0L, DayCycle.skyTime(0L));
        assertEquals(12000L, DayCycle.skyTime(day));
        assertEquals(18000L, DayCycle.skyTime(day + night / 2));
        assertEquals(24000L, DayCycle.skyTime(24000L));
        assertEquals(24000L * 3 + 6000L, DayCycle.skyTime(24000L * 3 + day / 2));
        long previous = -1;
        for (long t = 0; t < 48000; t += 7) {
            long shown = DayCycle.skyTime(t);
            assertTrue(shown >= previous, "the sky never runs backwards");
            previous = shown;
        }
    }
}
