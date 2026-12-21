package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import dev.zsskayr.merlins_inferno.worldgen.elysium.ElysiumSeed;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.HauntedTrees;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionArrival;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionCaves;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionStrata;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.RoadRuins;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.TrenchTunnels;

/**
 * The Oblivion of the running world. Everything here is a function of the seed, so any thread may ask for any column in
 * any order; each thread keeps the columns it read last, because the biome source, the generator and the structures all
 * come back to the same ones.
 *
 * <p>A cave network is built whole the first time a column needs it, and a great one takes up to a second. Generation
 * therefore asks for the networks ahead of it ({@link #prepare}), which two threads of their own build in advance.
 */
public final class OblivionTerrain {
    public static final int MIN_Y = -64, HEIGHT = OblivionWorld.WORLD_TOP - MIN_Y;
    private static final int COLUMNS = 64, HOLLOWS = 32;

    /** One world's core. */
    public record Core(long seed, OblivionWorld world, OblivionCaves caves, OblivionStrata strata, HauntedTrees trees, OblivionArrival arrival, RoadRuins roads,
            TrenchTunnels tunnels) {
        static Core of(long seed) {
            OblivionWorld world = new OblivionWorld(seed);
            OblivionCaves caves = new OblivionCaves(world, MIN_Y);
            RoadRuins roads = new RoadRuins(world, seed, OblivionWorld.WORLD_TOP);
            return new Core(seed, world, caves, new OblivionStrata(world, caves, MIN_Y), new HauntedTrees(world), new OblivionArrival(world), roads,
                    new TrenchTunnels(world, roads, seed));
        }
    }

    private static volatile Core current;

    private static final ExecutorService AHEAD = ahead();

    private static ExecutorService ahead() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
            Thread thread = new Thread(task, "Oblivion caves");
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    private static final class Cache {
        Core core;
        final long[] columnKeys = new long[COLUMNS * COLUMNS], hollowKeys = new long[HOLLOWS * HOLLOWS];
        final OblivionColumn[] columns = new OblivionColumn[COLUMNS * COLUMNS];
        final CaveColumn[] hollows = new CaveColumn[HOLLOWS * HOLLOWS];
    }

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private OblivionTerrain() {
    }

    /** The core for the current world seed ({@link ElysiumSeed} holds the seed for every dimension of this mod). */
    public static Core core() {
        long seed = ElysiumSeed.get();
        Core core = current;
        if (core == null || core.seed != seed) {
            synchronized (OblivionTerrain.class) {
                core = current;
                if (core == null || core.seed != seed) {
                    core = Core.of(seed);
                    current = core;
                }
            }
        }
        return core;
    }

    private static Cache cache(Core core) {
        Cache cache = CACHE.get();
        if (cache.core != core) {
            cache.core = core;
            Arrays.fill(cache.columns, null);
            Arrays.fill(cache.hollows, null);
        }
        return cache;
    }

    /** The land at a block position. The returned object belongs to the cache: read it, do not keep it. */
    public static OblivionColumn column(int x, int z) {
        Core core = core();
        Cache cache = cache(core);
        int slot = (x & COLUMNS - 1) * COLUMNS + (z & COLUMNS - 1);
        long key = (long) x << 32 ^ z & 0xFFFFFFFFL;
        OblivionColumn column = cache.columns[slot];
        if (column != null && cache.columnKeys[slot] == key) {
            return column;
        }
        if (column == null) {
            column = cache.columns[slot] = new OblivionColumn();
        }
        core.world.sample(x, z, column);
        cache.columnKeys[slot] = key;
        return column;
    }

    /** The hollows under a block position; like {@link #column}, the cache's own. */
    public static CaveColumn hollows(int x, int z) {
        OblivionColumn column = column(x, z);
        Core core = core();
        Cache cache = cache(core);
        int slot = (x & HOLLOWS - 1) * HOLLOWS + (z & HOLLOWS - 1);
        long key = (long) x << 32 ^ z & 0xFFFFFFFFL;
        CaveColumn hollows = cache.hollows[slot];
        if (hollows != null && cache.hollowKeys[slot] == key) {
            return hollows;
        }
        if (hollows == null) {
            hollows = cache.hollows[slot] = new CaveColumn();
        }
        core.caves.sample(x, z, column, hollows);
        cache.hollowKeys[slot] = key;
        return hollows;
    }

    /** Has the networks around a place built before generation gets there; returns at once. */
    public static void prepare(int x, int z) {
        core().caves.prepare(x, z, AHEAD);
    }
}
