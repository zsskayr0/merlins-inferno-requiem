package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WaterSealTest {
    /** The river of the Emerald Grove whose bed a cave had opened, right at the edge of a chunk. */
    @Test void noCaveOpensARiver() {
        EvergardenWorld world = new EvergardenWorld(7898305049125372187L);
        Column c = new Column();
        int wet = 0, dry = 0;
        for (int cz = 478; cz < 486; cz++) for (int cx = -388; cx < -376; cx++) {
            WaterSeal seal = new WaterSeal(cx, cz, (x, z) -> { world.sample(x, z, c); return c; });
            Column own = new Column();
            for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
                int x = (cx << 4) + dx, z = (cz << 4) + dz;
                world.sample(x, z, own);
                if (own.fluidTop != Column.NO_FLUID) {
                    wet++;
                    for (int y = own.top - WaterSeal.BED + 1; y <= own.fluidTop; y++) assertTrue(seal.holds(dx, y, dz), "opened at " + x + " " + y + " " + z);
                    assertFalse(seal.holds(dx, own.top - 40, dz), "the deep below it is free");
                    // and nothing beside it lets it out
                    for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) if ((dx + d[0] & ~15) == 0 && (dz + d[1] & ~15) == 0)
                        for (int y = own.top + 1; y <= own.fluidTop; y++) assertTrue(seal.holds(dx + d[0], y, dz + d[1]));
                } else if (!seal.holds(dx, own.top, dz)) dry++;
            }
        }
        assertTrue(wet > 1000, "a river runs through it: " + wet);
        assertTrue(dry > 1000, "caves still open on dry land: " + dry);
    }
}
