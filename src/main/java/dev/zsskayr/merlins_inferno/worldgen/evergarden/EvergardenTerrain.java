package dev.zsskayr.merlins_inferno.worldgen.evergarden;

import java.util.Arrays;

import dev.zsskayr.merlins_inferno.worldgen.elysium.ElysiumSeed;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.RiverBed;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WildFlora;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WildGrass;

/**
 * The Evergarden of the running world, and a per-thread cache of the columns chunk generation keeps asking about:
 * the density function, the biome source and the generator's own passes all read the same column many times over.
 */
public final class EvergardenTerrain {
    private static final int SIZE = 4096;
    private static volatile EvergardenWorld current;
    private static volatile WildGrass grass;
    private static volatile Flowers flowers;

    private record Flowers(EvergardenWorld world, WildFlora flora, RiverBed bed) {
    }

    private static final class Cache {
        EvergardenWorld world;
        final long[] keys = new long[SIZE];
        final Column[] columns = new Column[SIZE];
    }

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private EvergardenTerrain() {
    }

    /** The core for the current world seed (captured by {@link ElysiumSeed}, which holds the seed for every dimension of this mod). */
    public static EvergardenWorld world() {
        long seed = ElysiumSeed.get();
        EvergardenWorld world = current;
        if (world == null || world.seed() != seed) {
            world = new EvergardenWorld(seed);
            current = world;
        }
        return world;
    }

    /** Where grass grows in the running world. */
    public static WildGrass grass() {
        EvergardenWorld world = world();
        WildGrass field = grass;
        if (field == null || field.world() != world) {
            field = new WildGrass(world);
            grass = field;
        }
        return field;
    }

    /** Where the wild flora grows in the running world. */
    public static WildFlora flora() {
        return flowers().flora();
    }

    /** The bed of its rivers. */
    public static RiverBed riverBed() {
        return flowers().bed();
    }

    private static Flowers flowers() {
        EvergardenWorld world = world();
        Flowers field = flowers;
        if (field == null || field.world() != world) {
            field = new Flowers(world, new WildFlora(world.seed()), new RiverBed(world.seed()));
            flowers = field;
        }
        return field;
    }

    /** The column at a block position. The returned object belongs to the cache: read it, do not keep it. */
    public static Column column(int x, int z) {
        Cache cache = CACHE.get();
        EvergardenWorld world = world();
        if (cache.world != world) {
            cache.world = world;
            Arrays.fill(cache.keys, Long.MIN_VALUE);
        }
        int slot = (x & 63) << 6 | (z & 63);
        long key = (long) x << 32 ^ (z & 0xFFFFFFFFL);
        Column column = cache.columns[slot];
        if (column == null) {
            column = new Column();
            cache.columns[slot] = column;
        } else if (cache.keys[slot] == key) {
            return column;
        }
        world.sample(x, z, column);
        cache.keys[slot] = key;
        return column;
    }
}
