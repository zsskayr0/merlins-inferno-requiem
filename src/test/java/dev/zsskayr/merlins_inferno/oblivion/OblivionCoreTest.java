package dev.zsskayr.merlins_inferno.oblivion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

/** The Oblivion core, with no game running: what the new terrain promises. */
class OblivionCoreTest {
    private static final long[] SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};

    @Test
    void columnsAreDeterministicAndInRange() {
        for (long seed : SEEDS) {
            OblivionWorld first = new OblivionWorld(seed), second = new OblivionWorld(seed);
            SplittableRandom random = new SplittableRandom(seed);
            int[] xs = new int[4000], zs = new int[4000];
            double[] heights = new double[4000];
            OblivionColumn c = new OblivionColumn();
            for (int i = 0; i < xs.length; i++) {
                xs[i] = random.nextInt(-200000, 200000);
                zs[i] = random.nextInt(-200000, 200000);
                first.sample(xs[i], zs[i], c);
                heights[i] = c.height;
                if (c.sea) {
                    assertTrue(c.top >= OblivionWorld.BED_MIN && c.top < OblivionWorld.SEA_TOP, "ocean bed under the lava");
                } else {
                    assertTrue(c.top >= OblivionWorld.SEA_TOP && c.top <= OblivionWorld.PEAK_LIMIT, "land over the lava");
                }
            }
            for (int i = xs.length - 1; i >= 0; i--) {
                second.sample(xs[i], zs[i], c);
                assertEquals(heights[i], c.height, 0.0);
            }
        }
    }

    /** The old terrain had steps over one block on 18 to 21 in 100 pairs of columns. Outside the ranges, stay under 1. */
    @Test
    void openCountryCanBeRiddenWithoutJumping() {
        for (long seed : SEEDS) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionColumn c = new OblivionColumn();
            SplittableRandom random = new SplittableRandom(seed);
            long pairs = 0, steps = 0;
            for (int line = 0; line < 300; line++) {
                int x0 = random.nextInt(-20000, 20000), z = random.nextInt(-20000, 20000), prev = Integer.MIN_VALUE;
                for (int x = x0; x < x0 + 500; x++) {
                    world.sample(x, z, c);
                    if (c.sea || c.belt > 0.05) {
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
}
