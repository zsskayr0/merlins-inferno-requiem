package dev.zsskayr.merlins_inferno.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.feature.YmirTouchedRoll;

/** The 3% roll of the Ymir-Touched trunks, with no game running. */
class YmirTouchedRollTest {
    private static final long THRESHOLD = (long) (0.03F * 4294967296.0);
    private static final long[] SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};

    @Test
    void theSameBlockAlwaysRollsTheSame() {
        for (long seed : SEEDS) {
            for (int i = 0; i < 1000; i++) {
                assertEquals(YmirTouchedRoll.roll(seed, i * 7, i % 300, -i * 3), YmirTouchedRoll.roll(seed, i * 7, i % 300, -i * 3));
            }
        }
    }

    @Test
    void aboutThreePercentOfBlocksAreTouchedOnEverySeed() {
        for (long seed : SEEDS) {
            SplittableRandom random = new SplittableRandom(seed);
            int n = 400_000, hits = 0;
            for (int i = 0; i < n; i++) {
                if (YmirTouchedRoll.roll(seed, random.nextInt(-30000, 30000), random.nextInt(0, 320), random.nextInt(-30000, 30000)) < THRESHOLD) hits++;
            }
            double share = hits / (double) n;
            assertTrue(Math.abs(share - 0.03) < 0.002, "seed " + seed + " touched " + share);
        }
    }

    @Test
    void neighbouringBlocksDoNotClump() {
        // a solid 40x40x40 trunk-like block: every 8x8x8 cube must hold some, none may be all touched
        long seed = 42L;
        int total = 0;
        for (int x = 0; x < 40; x++) for (int y = 0; y < 40; y++) for (int z = 0; z < 40; z++)
            if (YmirTouchedRoll.roll(seed, x, y, z) < THRESHOLD) total++;
        assertTrue(total > 1500 && total < 2400, "touched " + total + " of 64000");
    }
}
