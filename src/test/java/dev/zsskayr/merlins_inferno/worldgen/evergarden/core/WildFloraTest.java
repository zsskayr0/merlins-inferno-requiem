package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WildFlora.Plant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The Evergarden's wild flora, with no game running: every biome gets its own plants, in the shares its rules ask for, and no others. */
class WildFloraTest {
    private static final double[] BARE = new double[256], WOODS = new double[256];
    static {
        Arrays.fill(BARE, 8);
        Arrays.fill(WOODS, 6.5); // in the shade, but not beside a trunk
    }

    @Test
    void everyBiomeGrowsItsOwn() {
        EvergardenWorld world = new EvergardenWorld(7);
        WildGrass grass = new WildGrass(world);
        WildFlora flora = new WildFlora(world.seed());
        Map<EvergardenBiome, List<int[]>> chunks = new EnumMap<>(EvergardenBiome.class);
        Column column = new Column();
        for (int cz = 0; cz < 1400; cz += 8) {
            for (int cx = 0; cx < 1400; cx += 8) {
                world.sample(cx * 16 + 8, cz * 16 + 8, column);
                if (WildFlora.RULES.containsKey(column.biome)) chunks.computeIfAbsent(column.biome, b -> new ArrayList<>()).add(new int[] {cx, cz});
            }
        }
        List<Runnable> checks = new ArrayList<>();
        WildFlora.RULES.forEach((biome, colonies) -> {
            boolean shade = colonies.stream().anyMatch(c -> c.on() == WildFlora.On.SHADE);
            int soil = 0, shallow = 0;
            Map<Plant, Integer> land = new EnumMap<>(Plant.class), water = new EnumMap<>(Plant.class);
            List<int[]> places = chunks.getOrDefault(biome, List.of());
            for (int i = 0; i < places.size(); i += Math.max(1, places.size() / 500)) {
                int cx = places.get(i)[0], cz = places.get(i)[1];
                WildGrass.Ground ground = grass.ground(cx, cz);
                if (biome != EvergardenBiome.RIVER && ground.biomes.length > 1) continue;
                WildFlora.Growth grown = flora.chunk(cx, cz, ground, grass.chunk(cx, cz, ground), shade ? WOODS : BARE);
                for (int at = 0; at < 256; at++) {
                    if (ground.wet(at & 15, at >> 4) <= 0) shallow++;
                    else {
                        soil++;
                        if (grown.land()[at] != null) land.merge(grown.land()[at], 1, Integer::sum);
                    }
                    if (grown.water()[at] != null) water.merge(grown.water()[at], 1, Integer::sum);
                }
            }
            System.out.printf("%s: %d columns of land, %d of water, %s, in water %s%n", biome, soil, shallow, land, water);
            Set<Plant> own = EnumSet.noneOf(Plant.class);
            for (WildFlora.Colony colony : colonies) own.addAll(Arrays.asList(colony.plants()));
            if (biome == EvergardenBiome.RIVER) {
                checks.add(() -> assertTrue(water.size() == 2 && land.containsKey(Plant.MARSH_IRIS) && land.containsKey(Plant.SOFT_RUSH), "reeds line the rivers"));
                return;
            }
            int all = soil;
            checks.add(() -> assertTrue(all > 15000, biome + " was found often enough"));
            checks.add(() -> assertTrue(own.containsAll(land.keySet()) && own.containsAll(water.keySet()), biome + " grows only its own: " + land));
            WildFlora.Colony first = colonies.get(0);
            if (first.on() == WildFlora.On.WATER || first.on() == WildFlora.On.SHORE || biome == EvergardenBiome.EMERALD_GROVE) return;
            // of the main plant; later ones may stand in its place, so it may fall a little short
            double share = land.getOrDefault(first.plants()[0], 0) / (double) all, wanted = first.share() / (1 + (first.trunk() - 1) * first.woods());
            checks.add(() -> assertEquals(wanted, share, wanted * .45, biome + " " + first.plants()[0]));
        });
        checks.forEach(Runnable::run);
    }

    @Test
    void aChunkIsTheSameWhateverCameBefore() {
        EvergardenWorld world = new EvergardenWorld(42);
        WildGrass grass = new WildGrass(world);
        WildFlora first = new WildFlora(42), second = new WildFlora(42);
        Plant[][] seen = new Plant[64][];
        for (int i = 0; i < 64; i++) seen[i] = grow(first, grass, i);
        for (int i = 63; i >= 0; i--) assertArrayEquals(seen[i], grow(second, grass, i));
    }

    private static Plant[] grow(WildFlora flora, WildGrass grass, int i) {
        int cx = i % 8 * 11, cz = i / 8 * -13;
        WildGrass.Ground ground = grass.ground(cx, cz);
        return flora.chunk(cx, cz, ground, grass.chunk(cx, cz, ground), BARE).land();
    }
}
