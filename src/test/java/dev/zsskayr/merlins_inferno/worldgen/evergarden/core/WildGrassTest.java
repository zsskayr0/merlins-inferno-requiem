package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The Evergarden's grass, with no game running: each biome gets the shares its rule asks for, whatever the order of the chunks. */
class WildGrassTest {
    /** Chunks to a side of the land that is searched, and how many of a biome are measured in each world. */
    private static final int LAND = 1000, WANTED = 150;

    @Test
    void everyBiomeComesOutAsAsked() {
        int[] soil = new int[EvergardenBiome.values().length], plants = soil.clone(), tall = soil.clone(), vanilla = soil.clone(), thin = soil.clone();
        for (long seed : new long[] {7, 4242}) {
            WildGrass grass = new WildGrass(new EvergardenWorld(seed));
            Map<EvergardenBiome, List<int[]>> chunks = new EnumMap<>(EvergardenBiome.class);
            Column column = new Column();
            for (int cz = 0; cz < LAND; cz += 8) {
                for (int cx = 0; cx < LAND; cx += 8) {
                    grass.world().sample(cx * 16 + 8, cz * 16 + 8, column);
                    if (WildGrass.RULES.containsKey(column.biome) && column.biome != EvergardenBiome.RIVER) chunks.computeIfAbsent(column.biome, b -> new ArrayList<>()).add(new int[] {cx, cz});
                }
            }
            chunks.forEach((biome, places) -> {
                int b = biome.ordinal();
                for (int i = 0; i < places.size(); i += Math.max(1, places.size() / WANTED)) {
                    int cx = places.get(i)[0], cz = places.get(i)[1];
                    WildGrass.Ground ground = grass.new Ground(cx * 16, cz * 16);
                    if (ground.biomes.length > 1) continue; // borders blend, and rivers have a rule of their own
                    byte[] grown = grass.chunk(cx, cz);
                    for (int at = 0; at < 256; at++) {
                        if (ground.wet(at & 15, at >> 4) <= 0) continue;
                        soil[b]++;
                        if (grown[at] == WildGrass.THIN) {
                            thin[b]++;
                            continue;
                        }
                        if (grown[at] != WildGrass.NONE) plants[b]++;
                        if (grown[at] == WildGrass.TALL_WILD) tall[b]++;
                        else if (grown[at] != WildGrass.WILD && grown[at] != WildGrass.NONE) vanilla[b]++;
                    }
                }
            });
        }
        WildGrass.RULES.forEach((biome, rule) -> {
            if (biome == EvergardenBiome.RIVER) return;
            int b = biome.ordinal();
            System.out.printf("%s: %d columns, cover %.1f of %.0f, tall %.0f of %.0f, vanilla %.0f of %.0f, thin %.1f, all %.1f, bare %.1f%n", biome, soil[b], 100.0 * plants[b] / soil[b], rule.cover() * 100,
                    100.0 * tall[b] / plants[b], rule.tall() * 100, 100.0 * vanilla[b] / plants[b], rule.vanilla() * 100,
                    100.0 * thin[b] / soil[b], 100.0 * (thin[b] + plants[b]) / soil[b], 100.0 * (soil[b] - thin[b] - plants[b]) / soil[b]);
        });
        WildGrass.RULES.forEach((biome, rule) -> {
            if (biome == EvergardenBiome.RIVER) return;
            int b = biome.ordinal();
            assertTrue(soil[b] > 15000, biome + " was found often enough");
            assertEquals(rule.cover(), (double) plants[b] / soil[b], .06, biome + " cover");
            // a little less than asked: none grows in the thick of a patch
            assertEquals(rule.fill() * .93, (double) thin[b] / (soil[b] - plants[b]), .08, biome + " thin grass between the patches");
            assertEquals(rule.tall(), (double) tall[b] / plants[b], .08, biome + " tall share");
            assertEquals(rule.vanilla(), (double) vanilla[b] / plants[b], .08, biome + " vanilla share");
        });
    }

    @Test
    void aChunkIsTheSameWhateverCameBefore() {
        WildGrass first = new WildGrass(new EvergardenWorld(42)), second = new WildGrass(new EvergardenWorld(42));
        byte[][] seen = new byte[64][];
        for (int i = 0; i < 64; i++) seen[i] = first.chunk(i % 8 * 11, i / 8 * -13);
        for (int i = 63; i >= 0; i--) assertArrayEquals(seen[i], second.chunk(i % 8 * 11, i / 8 * -13));
    }

    /** Patches must not break where two chunks meet: the line between them reads the same from both. */
    @Test
    void chunksAgreeOnTheirBorder() {
        WildGrass grass = new WildGrass(new EvergardenWorld(42));
        int compared = 0;
        for (int c = 0; c < 400; c++) {
            WildGrass.Ground west = grass.new Ground(c % 20 * 112, c / 20 * -144), east = grass.new Ground(c % 20 * 112 + 16, c / 20 * -144);
            if (!west.grows || !east.grows) continue;
            compared++;
            for (int z = 0; z < 16; z++) {
                // the west chunk's last two columns run on in a straight line to the border
                assertEquals(2 * west.wet(15, z) - west.wet(14, z), east.wet(0, z), .1);
                assertEquals(2 * west.low(15, z) - west.low(14, z), east.low(0, z), .1);
                for (int biome : west.biomes) assertEquals(2 * west.share(biome, 15, z) - west.share(biome, 14, z), east.share(biome, 0, z), 1e-9);
            }
        }
        assertTrue(compared > 200);
    }

    @Test
    void snowComesInEveryAmountAndLessByATrunk() {
        WildGrass grass = new WildGrass(new EvergardenWorld(42));
        double[] open = new double[5], sheltered = new double[5];
        for (int i = 0; i < 40000; i++) {
            int x = i * 37 % 4001, z = i * 91 % 3989;
            open[grass.snow(x, z, 5)] += 1 / 40000.0;
            sheltered[grass.snow(x, z, 1)] += 1 / 40000.0;
        }
        System.out.printf("snow in the open: %.3f %.3f %.3f %.3f, by a trunk: %.3f %.3f %.3f %.3f%n", open[1], open[2], open[3], open[4], sheltered[1], sheltered[2], sheltered[3], sheltered[4]);
        for (int amount = 1; amount <= 4; amount++) assertTrue(open[amount] > .02, "amount " + amount);
        assertTrue(open[4] < .1, "almost white stays rare");
        assertTrue(sheltered[1] > open[1] + .1, "a trunk shelters");
    }
}
