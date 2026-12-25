package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WildFlora.Plant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The rivers of the riverside biomes on their own terrain, with no game running. */
class RiverBedTest {
    private static final double[] BARE = new double[256];
    static {
        Arrays.fill(BARE, 8);
    }

    private static final Set<EvergardenBiome> MILD = EnumSet.of(EvergardenBiome.EVERSPRING, EvergardenBiome.EMERALD_GROVE, EvergardenBiome.AMBERWOOD);

    private final EvergardenWorld world = new EvergardenWorld(7);
    private final Column column = new Column();

    private int[] floors(int cx, int cz) {
        int[] floors = new int[RiverBed.SIDE * RiverBed.SIDE];
        for (int dz = -RiverBed.MARGIN; dz < 16 + RiverBed.MARGIN; dz++) {
            for (int dx = -RiverBed.MARGIN; dx < 16 + RiverBed.MARGIN; dx++) {
                world.sample(cx * 16 + dx, cz * 16 + dz, column);
                floors[RiverBed.at(dx, dz)] = column.top + 1;
            }
        }
        return floors;
    }

    @Test
    void riversGetTheirBedReedsWeedsAndLilies() {
        WildGrass grass = new WildGrass(world);
        WildFlora flora = new WildFlora(world.seed());
        RiverBed bed = new RiverBed(world.seed());
        int wet = 0, shallow = 0, banks = 0, reeds = 0, shelves = 0, foreign = 0, missed = 0, calm = 0, lilies = 0, seagrass = 0;
        int[] kinds = new int[5];
        Map<Plant, Integer> weeds = new EnumMap<>(Plant.class);
        long end = System.nanoTime() + 25_000_000_000L;
        for (int n = 0; n < 40000 && wet < 60000 && System.nanoTime() < end; n++) {
            int cx = n % 200 * 3 - 300, cz = n / 200 * 3 - 300;
            world.sample(cx * 16 + 8, cz * 16 + 8, column);
            if (column.biome != EvergardenBiome.RIVER) continue;
            WildGrass.Ground ground = grass.ground(cx, cz);
            WildFlora.Growth grown = flora.chunk(cx, cz, ground, grass.chunk(cx, cz, ground), BARE);
            int[] floors = floors(cx, cz), water = new int[256];
            for (int i = 0; i < 256; i++) {
                world.sample(cx * 16 + (i & 15), cz * 16 + (i >> 4), column);
                water[i] = column.fluidTop != Column.NO_FLUID ? column.fluidTop : EvergardenWorld.SEA_TOP;
            }
            RiverBed.Laid laid = bed.lay(cx, cz, floors, water, grown);
            for (int i = 0; i < 256; i++) {
                int floor = floors[RiverBed.at(i & 15, i >> 4)];
                world.sample(cx * 16 + (i & 15), cz * 16 + (i >> 4), column);
                if (water[i] < floor) {
                    assertEquals(RiverBed.NONE, laid.kind()[i], "dry land is left alone");
                    continue;
                }
                assertFalse(grown.stream()[i] != null && grown.seagrass()[i], "vanilla seagrass stays out of the new rivers");
                if (column.biome != EvergardenBiome.RIVER) continue;
                boolean own = MILD.contains(EvergardenWorld.banks(column));
                if (!own) {
                    foreign++;
                    if (grown.seagrass()[i]) seagrass++;
                    continue;
                }
                wet++;
                if (laid.kind()[i] == RiverBed.NONE) {
                    missed++;
                    continue;
                }
                kinds[laid.kind()[i]]++;
                assertTrue(laid.low()[i] < floor && laid.low()[i] >= floor - 4);
                int depth = water[i] - laid.floor()[i] + 1;
                assertTrue(depth >= 1, "a shelf never breaks the surface");
                if (laid.floor()[i] > floor) shelves++;
                boolean bank = false;
                for (int q = -2; q <= 2; q++) for (int p = -2; p <= 2; p++) bank |= floors[RiverBed.at((i & 15) + p, (i >> 4) + q)] > water[i];
                if (bank) banks++;
                boolean reed = depth == 1 && bank && grown.water()[i] != null;
                if (reed) reeds++;
                else if (grown.bed()[i] != null) weeds.merge(grown.bed()[i], 1, Integer::sum);
                if (depth <= 2) {
                    calm++;
                    if (!reed && grown.surface()[i] != null) lilies++;
                }
                if (depth == 1) shallow++;
            }
        }
        int weed = weeds.values().stream().mapToInt(Integer::intValue).sum();
        System.out.printf("%d columns of river: gravel %.3f, clay %.3f, missed %d; by the bank %d, of it reeds %.3f, shelves %d, one deep %d; weeds %.3f %s; lilies %.3f of %d; elsewhere %d, seagrass %d%n",
                wet, kinds[RiverBed.GRAVEL] / (double) wet, kinds[RiverBed.CLAY] / (double) wet, missed, banks, reeds / (double) banks, shelves, shallow,
                weed / (double) wet, weeds, lilies / (double) calm, calm, foreign, seagrass);
        assertTrue(wet > 15000, "rivers were found often enough: " + wet);
        assertTrue(missed <= wet / 5000, "holes in the bed, at most a few where biomes meet: " + missed);
        assertEquals(.05, kinds[RiverBed.CLAY] / (double) wet, .025, "clay in small patches");
        assertTrue(kinds[RiverBed.MUD] + kinds[RiverBed.SAND] <= wet / 5000, "gravel and clay, but for a few where lands meet: " + Arrays.toString(kinds));
        assertEquals(.16, reeds / (double) banks, .07, "reeds line the banks");
        assertEquals(.27, weed / (double) wet, .08, "weeds");
        assertEquals(3, weeds.size());
        assertEquals(.10, lilies / (double) calm, .04, "lilies");
    }

    @Test
    void theBedMeetsItselfAcrossChunks() {
        WildGrass grass = new WildGrass(world);
        int seen = 0;
        for (int n = 0; n < 3000 && seen < 60; n++) {
            int cx = n % 60 * 5 - 150, cz = n / 60 * 5 - 150;
            world.sample(cx * 16 + 15, cz * 16 + 8, column);
            if (column.biome != EvergardenBiome.RIVER) continue;
            seen++;
            WildGrass.Ground here = grass.ground(cx, cz), next = grass.ground(cx + 1, cz);
            for (int dz = 0; dz < 16; dz += 2) {
                world.sample(cx * 16 + 16, cz * 16 + dz, column);
                boolean own = column.biome == EvergardenBiome.RIVER && WildFlora.STREAMS.containsKey(EvergardenWorld.banks(column));
                assertEquals(own, next.stream(0, dz) != null);
                if (own) assertTrue(here.stream(15, dz) != null, "a column by the edge reads its neighbour");
            }
        }
        assertTrue(seen > 20);
    }

    /** Every land's own bed and plants, in about the shares its rule asks for, and no others. */
    @Test
    void everyLandHasItsOwnRiver() {
        WildGrass grass = new WildGrass(world);
        WildFlora flora = new WildFlora(world.seed());
        RiverBed bed = new RiverBed(world.seed());
        Map<EvergardenBiome, int[]> kinds = new EnumMap<>(EvergardenBiome.class);
        Map<EvergardenBiome, Map<Plant, Integer>> plants = new EnumMap<>(EvergardenBiome.class);
        long end = System.nanoTime() + 35_000_000_000L;
        for (int n = 0; n < 160000 && System.nanoTime() < end; n++) {
            int cx = n % 400 * 2 - 400, cz = n / 400 * 7 % 400 * 2 - 400;
            world.sample(cx * 16 + 8, cz * 16 + 8, column);
            EvergardenBiome land = column.biome == EvergardenBiome.RIVER ? EvergardenWorld.banks(column) : column.biome;
            if (column.biome != EvergardenBiome.RIVER && land != EvergardenBiome.GLOOMMIRE || !WildFlora.STREAMS.containsKey(land)) continue;
            int[] seen = kinds.computeIfAbsent(land, b -> new int[5]);
            if (Arrays.stream(seen).sum() > 9000) continue;
            WildGrass.Ground ground = grass.ground(cx, cz);
            WildFlora.Growth grown = flora.chunk(cx, cz, ground, grass.chunk(cx, cz, ground), BARE);
            int[] floors = floors(cx, cz), water = new int[256];
            Arrays.fill(water, 400); // all of it as if deep under water: what is asked is only which
            RiverBed.Laid laid = bed.lay(cx, cz, floors, water, grown);
            for (int i = 0; i < 256; i++) {
                EvergardenBiome own = grown.stream()[i];
                if (own == null) {
                    assertTrue(laid.kind()[i] == RiverBed.NONE && grown.bed()[i] == null && grown.surface()[i] == null);
                    continue;
                }
                WildFlora.Stream stream = WildFlora.STREAMS.get(own);
                byte kind = laid.kind()[i];
                assertTrue(kind == stream.bed() || kind == stream.other() || kind == RiverBed.CLAY, own + " " + kind);
                kinds.computeIfAbsent(own, b -> new int[5])[kind]++;
                for (Plant plant : new Plant[] {grown.bed()[i], grown.surface()[i]}) {
                    if (plant != null) plants.computeIfAbsent(own, b -> new EnumMap<>(Plant.class)).merge(plant, 1, Integer::sum);
                }
            }
        }
        WildFlora.STREAMS.forEach((land, stream) -> {
            assertNotNull(BedLook.of(land.path), land + " has a look for its gravel");
            int[] seen = kinds.getOrDefault(land, new int[5]);
            double all = Arrays.stream(seen).sum();
            Map<Plant, Integer> grew = plants.getOrDefault(land, Map.of());
            System.out.printf("%s: %.0f columns, bed %s, %s%n", land, all, Arrays.toString(seen), grew);
            if (all < 5000) return; // too few on this seed to judge the shares
            assertEquals(.05, seen[RiverBed.CLAY] / all, .035, land + " clay");
            Set<Plant> own = EnumSet.noneOf(Plant.class);
            for (WildFlora.Colony colony : stream.plants()) {
                List<Plant> kindsOf = List.of(colony.plants());
                own.addAll(kindsOf);
                assertEquals(colony.share(), grew.entrySet().stream().filter(e -> kindsOf.contains(e.getKey())).mapToInt(Map.Entry::getValue).sum() / all,
                        colony.share() * .45, land + " " + colony.on());
            }
            assertTrue(own.containsAll(grew.keySet()), land + " grows only its own: " + grew);
        });
        assertTrue(kinds.values().stream().filter(k -> Arrays.stream(k).sum() >= 5000).count() >= 8, "most lands were found");
    }
}
