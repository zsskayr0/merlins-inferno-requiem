package dev.zsskayr.merlins_inferno.oblivion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveSystem;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionBiome;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionCaves;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionRock;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionStrata;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

/** The Oblivion's geology, with no game running. */
class OblivionStrataTest {
    private static final long[] SEEDS = {1L, 42L, 20261123L, -7745112233L};
    private static final int BOTTOM = -64, HEIGHT = OblivionWorld.WORLD_TOP - BOTTOM;

    /** One column and what fills it. */
    private static final class Probe {
        final OblivionWorld world;
        final OblivionCaves caves;
        final OblivionStrata strata;
        final ThreadLocal<OblivionColumn> column = ThreadLocal.withInitial(OblivionColumn::new);

        Probe(long seed) {
            world = new OblivionWorld(seed);
            caves = new OblivionCaves(world, BOTTOM);
            strata = new OblivionStrata(world, caves, BOTTOM);
        }

        OblivionRock[] rock(int x, int z, CaveColumn hollow) {
            OblivionColumn c = column.get();
            boolean[] solid = new boolean[HEIGHT];
            OblivionRock[] out = new OblivionRock[HEIGHT];
            world.sample(x, z, c);
            caves.sample(x, z, c, hollow);
            strata.carve(c, hollow, solid);
            strata.fill(x, z, c, hollow, solid, out);
            return out;
        }

        int print(int chunkX, int chunkZ) {
            int print = 1;
            CaveColumn hollow = new CaveColumn();
            for (int i = 0; i < 256; i += 3) {
                for (OblivionRock rock : rock(chunkX * 16 + (i & 15), chunkZ * 16 + (i >> 4), hollow)) {
                    print = 31 * print + rock.ordinal();
                }
            }
            return print;
        }
    }

    /** Chunks asked for at once from many threads, in any order, with or without the networks built ahead, are the same. */
    @Test
    void chunksDoNotDependOnOrderOrThreads() throws Exception {
        for (long seed : SEEDS) {
            List<int[]> chunks = new ArrayList<>();
            for (int region = 0; region < 4; region++) {
                for (int i = 0; i < 64; i++) {
                    chunks.add(new int[] {(region & 1) * 250 - 125 + i % 8, (region >> 1) * 250 - 125 + i / 8, chunks.size()});
                }
            }
            int[] first = new int[chunks.size()], second = new int[chunks.size()];
            Probe alone = new Probe(seed), shared = new Probe(seed);
            for (int[] chunk : chunks) {
                first[chunk[2]] = alone.print(chunk[0], chunk[1]);
            }
            Collections.shuffle(chunks, new Random(seed));
            ExecutorService workers = Executors.newFixedThreadPool(8), ahead = Executors.newFixedThreadPool(2);
            try {
                List<Callable<Void>> tasks = new ArrayList<>();
                for (int[] chunk : chunks) {
                    tasks.add(() -> {
                        shared.caves.prepare(chunk[0] * 16, chunk[1] * 16, ahead);
                        second[chunk[2]] = shared.print(chunk[0], chunk[1]);
                        return null;
                    });
                }
                for (var done : workers.invokeAll(tasks)) {
                    done.get();
                }
            } finally {
                workers.shutdownNow();
                ahead.shutdownNow();
            }
            assertTrue(Arrays.equals(first, second), "seed " + seed);
        }
    }

    /** Blightstone above, Carmite below, and the surface never Carmite but where a cave opens it. */
    @Test
    void carmiteKeepsToTheDepths() {
        for (long seed : SEEDS) {
            Probe probe = new Probe(seed);
            long[] high = new long[2], low = new long[2];
            long shallow = 0, crust = 0;
            CaveColumn hollow = new CaveColumn();
            for (int k = 0; k < 90 * 90; k++) {
                int x = (k % 90 - 45) * 53, z = (k / 90 - 45) * 53;
                OblivionRock[] rock = probe.rock(x, z, hollow);
                int top = probe.column.get().top - BOTTOM;
                assertEquals(OblivionRock.BEDROCK, rock[0]);
                for (int i = 5; i <= top; i++) {
                    int which = rock[i] == OblivionRock.CARMITE ? 1 : rock[i] == OblivionRock.BLIGHTSTONE ? 0 : -1;
                    if (which >= 0 && i + BOTTOM >= 80) {
                        high[which]++;
                    } else if (which >= 0 && i + BOTTOM < 16) {
                        low[which]++;
                    }
                    // the trench of the ocean is the one place where the rock of the depths lies bare
                    if (i > top - 16 && probe.column.get().trench == 0) {
                        crust++;
                        shallow += which == 1 ? 1 : 0;
                    }
                }
            }
            // higher up there is only what stands around the great caves that are Carmite through and through
            assertTrue(high[0] > 4 * high[1], "Carmite high up: " + Arrays.toString(high) + ", seed " + seed);
            assertTrue(low[1] > 10 * low[0], "little Carmite low down: " + Arrays.toString(low) + ", seed " + seed);
            assertTrue(shallow < 0.002 * crust, "Carmite at the surface: " + shallow + " of " + crust + ", seed " + seed);
        }
    }

    /** Wherever a cave floor can be stood on, ground that any pickaxe digs lies within a few steps, Carmite or not. */
    @Test
    void nobodyIsShutInByCarmite() {
        int size = 640, reach = 8;
        for (long seed : SEEDS) {
            Probe probe = new Probe(seed);
            double[] p = new double[2];
            for (int scale : new int[] {CaveSystem.MEGA, CaveSystem.LARGE}) {
                CaveSystem system = null;
                for (int n = 0; system == null || !system.exists(); n++) {
                    system = probe.caves.system(scale, n, 0);
                }
                probe.caves.unwarp(system.rooms.get(0).x, system.rooms.get(0).z, p);
                int x0 = (int) p[0] - size / 2, z0 = (int) p[1] - size / 2;
                // per column: the floors of its hollows, and which of them are soft
                int[][] floors = new int[size * size][];
                boolean[][] soft = new boolean[size * size][];
                IntStream.range(0, size).parallel().forEach(row -> {
                    CaveColumn hollow = new CaveColumn();
                    for (int i = 0; i < size; i++) {
                        OblivionRock[] rock = probe.rock(x0 + i, z0 + row, hollow);
                        int k = row * size + i;
                        floors[k] = Arrays.copyOf(hollow.floor, hollow.count);
                        soft[k] = new boolean[hollow.count];
                        for (int h = 0; h < hollow.count; h++) {
                            OblivionRock at = rock[hollow.floor[h] - BOTTOM];
                            soft[k][h] = at != OblivionRock.CARMITE && at != OblivionRock.BEDROCK;
                            if (hollow.fluid[h] != CaveColumn.DRY) {
                                floors[k][h] = Integer.MIN_VALUE;
                            }
                        }
                    }
                });
                int stood = 0, shut = 0;
                for (int z = reach; z < size - reach; z += 2) {
                    for (int x = reach; x < size - reach; x += 2) {
                        for (int floor : floors[z * size + x]) {
                            if (floor == Integer.MIN_VALUE) {
                                continue;
                            }
                            stood++;
                            boolean found = false;
                            for (int dz = -reach; dz <= reach && !found; dz++) {
                                for (int dx = -reach; dx <= reach && !found; dx++) {
                                    int k = (z + dz) * size + x + dx;
                                    for (int h = 0; h < floors[k].length && !found; h++) {
                                        found = soft[k][h] && Math.abs((long) floors[k][h] - floor) <= Math.max(Math.abs(dx), Math.abs(dz)) + 1;
                                    }
                                }
                            }
                            shut += found ? 0 : 1;
                        }
                    }
                }
                assertTrue(stood > 2000, "hardly a floor to stand on, seed " + seed);
                assertTrue(shut < 0.002 * stood, shut + " of " + stood + " places with nothing to dig, seed " + seed);
            }
        }
    }

    @Test
    void ashenShoresAreSandThatNeverHangs() {
        for (long seed : SEEDS) {
            Probe probe = new Probe(seed);
            CaveColumn hollow = new CaveColumn();
            int shores = 0, sanded = 0;
            for (int k = 0; k < 1500 * 1500; k++) {
                int x = (k % 1500 - 750) * 8, z = (k / 1500 - 750) * 8;
                OblivionColumn c = probe.column.get();
                probe.world.sample(x, z, c);
                if (c.biome != OblivionBiome.ASHEN_SHORE) {
                    continue;
                }
                assertTrue(c.top <= OblivionWorld.SEA_TOP + 12, "a shore " + (c.top - OblivionWorld.SEA_TOP) + " blocks over the lava at " + x + " " + z + ", seed " + seed);
                OblivionRock[] rock = probe.rock(x, z, hollow);
                int top = probe.column.get().top - BOTTOM;
                shores++;
                sanded += rock[top] == OblivionRock.GRAVE_SAND ? 1 : 0;
                for (int i = 1; i <= top; i++) {
                    assertTrue(rock[i] != OblivionRock.GRAVE_SAND || rock[i - 1].solid(), "sand over nothing at " + x + " " + (i + BOTTOM) + " " + z + ", seed " + seed);
                }
            }
            assertTrue(shores > 200, "only " + shores + " columns of Ashen Shore, seed " + seed);
            assertTrue(sanded > 0.9 * shores, sanded + " of " + shores + " shore columns end in sand, seed " + seed);
        }
    }
}
