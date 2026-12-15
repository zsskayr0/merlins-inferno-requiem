package dev.zsskayr.merlins_inferno.evergarden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;

/**
 * Pins the Evergarden's terrain, so work on the Oblivion's core (which shares its noise) can never move it unnoticed.
 * When the Evergarden itself is changed on purpose, replace the signatures with the ones the failure prints.
 */
class EvergardenSignatureTest {
    private static final long[][] SIGNATURES = {
            {1L, -6039849393153960860L},
            {42L, -2199774443663527416L},
            {20261123L, 9145361758654444227L},
            {-7745112233L, -9123441974756261016L},
            {8675309L, 6733156776044029725L}
    };

    @Test
    void terrainIsUnchanged() {
        for (long[] pinned : SIGNATURES) {
            assertEquals(pinned[1], signature(pinned[0]), "the Evergarden's terrain changed for seed " + pinned[0]);
        }
    }

    static long signature(long seed) {
        EvergardenWorld world = new EvergardenWorld(seed);
        SplittableRandom random = new SplittableRandom(seed ^ 0x51474EL);
        Column c = new Column();
        long h = 1125899906842597L;
        // a few far apart areas, sampled densely: every new area has to work out its rivers first, which is the slow part
        for (int area = 0; area < 6; area++) {
            int ax = random.nextInt(-30000, 30000), az = random.nextInt(-30000, 30000);
            for (int run = 0; run < 400; run++) {
                int x = ax + random.nextInt(-700, 700), z = az + random.nextInt(-700, 700);
                for (int i = 0; i < 6; i++) {
                    world.sample(x + i * 3, z, c);
                    h = h * 31 + c.top;
                    h = h * 31 + c.fluidTop;
                    h = h * 31 + c.water;
                    h = h * 31 + c.biome.path.hashCode();
                    h = h * 31 + Math.round(c.height * 100.0);
                    h = h * 31 + (c.lava ? 1 : 0) + (c.nest > 0.2 ? 2 : 0);
                }
            }
        }
        return h;
    }
}
