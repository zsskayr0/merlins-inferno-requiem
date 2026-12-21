package dev.zsskayr.merlins_inferno.oblivion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.RoadRuins;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.TrenchTunnels;

class TrenchTunnelsTest {
    private static final long[] SEEDS = {1234L, 5714381885023517874L};
    private static final int LOW = -64, HEIGHT = 384, REGIONS = 3;

    /** What a tunnel laid, a chunk at a time; 0 where it laid nothing. */
    private static final class Store implements TrenchTunnels.Sink {
        final Map<Long, byte[]> chunks = new HashMap<>();

        @Override
        public void set(int x, int y, int z, TrenchTunnels.Block block) {
            chunks.computeIfAbsent((long) (x >> 4) << 32 ^ z >> 4 & 0xFFFFFFFFL, k -> new byte[256 * HEIGHT])[((y - LOW) * 16 + (z & 15)) * 16 + (x & 15)] = (byte) (block.ordinal() + 1);
        }

        int get(int x, int y, int z) {
            byte[] chunk = chunks.get((long) (x >> 4) << 32 ^ z >> 4 & 0xFFFFFFFFL);
            return chunk == null || y < LOW || y >= LOW + HEIGHT ? 0 : chunk[((y - LOW) * 16 + (z & 15)) * 16 + (x & 15)];
        }
    }

    private record World(OblivionWorld world, RoadRuins roads, TrenchTunnels tunnels, Map<Long, int[]> columns) {
        static World of(long seed) {
            OblivionWorld world = new OblivionWorld(seed);
            RoadRuins roads = new RoadRuins(world, seed, OblivionWorld.WORLD_TOP);
            return new World(world, roads, new TrenchTunnels(world, roads, seed), new HashMap<>());
        }

        /** The top of the ground and the kind of lava of a column. */
        int[] column(int x, int z) {
            return columns.computeIfAbsent((long) x << 32 ^ z & 0xFFFFFFFFL, k -> {
                OblivionColumn c = new OblivionColumn();
                world.sample(x, z, c);
                return new int[] {c.top, c.lava};
            });
        }

        /** The regions with the most tunnels among those round the origin. */
        List<int[]> busiest() {
            List<int[]> regions = new ArrayList<>();
            for (int rx = -REGIONS; rx < REGIONS; rx++) {
                for (int rz = -REGIONS; rz < REGIONS; rz++) {
                    regions.add(new int[] {rx, rz, tunnels.network(rx, rz).legs.size()});
                }
            }
            regions.sort((a, b) -> b[2] - a[2]);
            return regions.subList(0, 2);
        }
    }

    @Test
    void theTrenchesHaveStationsAndWaysBetweenThem() {
        for (long seed : SEEDS) {
            World w = World.of(seed);
            int stations = 0, legs = 0, flights = 0, broken = 0, mines = 0, towers = 0;
            for (int rx = -REGIONS; rx < REGIONS; rx++) {
                for (int rz = -REGIONS; rz < REGIONS; rz++) {
                    TrenchTunnels.Network net = w.tunnels.network(rx, rz);
                    stations += net.stations.size();
                    mines += net.mines.size();
                    legs += net.legs.size();
                    for (TrenchTunnels.Station s : net.stations) {
                        OblivionColumn c = new OblivionColumn();
                        w.world.sample(s.x, s.z, c);
                        assertEquals(OblivionColumn.LAVA_OCEAN, c.lava, "a station out of the lava at " + s.x + "," + s.z);
                        assertTrue(c.trench > 0.5, "a station out of the trench at " + s.x + "," + s.z);
                        assertEquals(0, Math.floorMod(s.y, TrenchTunnels.FLIGHT), "a station between two steps of height");
                        towers += s.deck != RoadRuins.NONE ? 1 : 0;
                        assertTrue(s.y <= TrenchTunnels.HIGHEST && s.y > c.top + 8, "a station at " + s.y + " over a bed at " + c.top);
                    }
                    for (TrenchTunnels.Leg leg : net.legs) {
                        for (int bay = 0; bay < leg.bays; bay++) {
                            flights += leg.kind(bay) == 2 || leg.kind(bay) == 3 ? 1 : 0;
                            broken += leg.kind(bay) == 5 ? 1 : 0;
                        }
                        for (int t = 0; t < leg.len; t++) {
                            assertTrue(leg.over[t] < OblivionWorld.SOUL_TOP + 2, "a hall's roof out of the Soul Lava: " + leg.over[t]);
                        }
                    }
                }
            }
            assertTrue(stations >= 20 && legs >= 12, "seed " + seed + ": " + stations + " stations, " + legs + " halls");
            assertTrue(flights >= legs / 2, "the halls hardly change height: " + flights + " flights in " + legs + " halls");
            assertTrue(broken > 0, "no stretch gave way");
            assertTrue(mines > 0, "no mine opens off a hall");
            assertTrue(towers > 0, "no tower comes down from a road");
        }
    }

    @Test
    void aChunkLaidAloneMatchesTheWhole() {
        for (long seed : SEEDS) {
            World w = World.of(seed);
            for (int[] region : w.busiest()) {
                int x0 = region[0] * TrenchTunnels.REGION, z0 = region[1] * TrenchTunnels.REGION, size = TrenchTunnels.REGION;
                Store whole = new Store(), parts = new Store();
                w.tunnels.paint(x0, z0, x0 + size - 1, z0 + size - 1, (x, z) -> w.column(x, z)[0], whole);
                assertTrue(!whole.chunks.isEmpty(), "nothing laid in the busiest region");
                for (int cx = x0 >> 4; cx < x0 + size >> 4; cx++) {
                    for (int cz = z0 >> 4; cz < z0 + size >> 4; cz++) {
                        w.tunnels.paint(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15, (x, z) -> w.column(x, z)[0], parts);
                    }
                }
                assertEquals(whole.chunks.size(), parts.chunks.size(), "chunks touched");
                for (Map.Entry<Long, byte[]> chunk : whole.chunks.entrySet()) {
                    assertTrue(Arrays.equals(chunk.getValue(), parts.chunks.get(chunk.getKey())), "a chunk laid alone differs from the whole");
                }
            }
        }
    }

    /** No air of a tunnel touches the lava, but for the pools, whose lava lies under the air. */
    @Test
    void noHallIsOpenToTheLava() {
        int air = TrenchTunnels.Block.AIR.ordinal() + 1, soulLava = TrenchTunnels.Block.SOUL_LAVA.ordinal() + 1;
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (long seed : SEEDS) {
            World w = World.of(seed);
            for (int[] region : w.busiest()) {
                int x0 = region[0] * TrenchTunnels.REGION, z0 = region[1] * TrenchTunnels.REGION, size = TrenchTunnels.REGION;
                Store store = new Store();
                // a hall may cross into the next region: its blocks past the border are laid too, and only this region's air is asked
                w.tunnels.paint(x0 - 16, z0 - 16, x0 + size + 15, z0 + size + 15, (x, z) -> w.column(x, z)[0], store);
                long cells = 0;
                for (Map.Entry<Long, byte[]> chunk : store.chunks.entrySet()) {
                    int cx = (int) (chunk.getKey() >> 32), cz = chunk.getKey().intValue();
                    byte[] blocks = chunk.getValue();
                    for (int i = 0; i < blocks.length; i++) {
                        if (blocks[i] != air) {
                            continue;
                        }
                        cells++;
                        int x = (cx << 4) + (i & 15), z = (cz << 4) + (i >> 4 & 15), y = LOW + (i >> 8);
                        if (x < x0 || x >= x0 + size || z < z0 || z >= z0 + size) {
                            continue;
                        }
                        for (int[] side : sides) {
                            int nx = x + side[0], ny = y + side[1], nz = z + side[2], there = store.get(nx, ny, nz);
                            if (there == soulLava) {
                                assertEquals(-1, side[1], "lava beside or over the air at " + x + "," + y + "," + z);
                            } else if (there == 0) {
                                int[] column = w.column(nx, nz);
                                boolean lava = column[1] != OblivionColumn.LAVA_NONE && ny > column[0] && ny <= OblivionWorld.SEA_LEVEL;
                                assertTrue(!lava, "open to the lava at " + x + "," + y + "," + z + " towards " + nx + "," + ny + "," + nz);
                            }
                        }
                    }
                }
                assertTrue(cells > 50_000, "hardly any room in the tunnels: " + cells);
            }
        }
    }

    @Test
    void roadsRunLowOverATrench() {
        for (long seed : SEEDS) {
            World w = World.of(seed);
            List<RoadRuins.Group> all = new ArrayList<>();
            w.roads.near(-6000, -6000, 6000, 6000, all);
            int over = 0;
            for (RoadRuins.Group group : all) {
                int deck = w.roads.deck(group);
                OblivionColumn c = new OblivionColumn();
                w.world.sample(group.pierX(0), group.pierZ(0), c);
                if (deck != RoadRuins.NONE && c.lava == OblivionColumn.LAVA_OCEAN && c.trench > 0.5) {
                    over++;
                    assertTrue(deck - c.fluidTop <= 40, "a road " + (deck - c.fluidTop) + " over the lava of a trench");
                }
            }
            assertTrue(over > 3, "hardly a road over a trench: " + over);
        }
    }
}
