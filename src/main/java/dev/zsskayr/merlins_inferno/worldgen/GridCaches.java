package dev.zsskayr.merlins_inferno.worldgen;

import java.util.Arrays;
import java.util.Map;

/**
 * Bounds for worldgen caches keyed by grid cell ({@code (long) a << 32 ^ (b & 0xFFFFFFFFL)}). A full cache drops the half
 * farthest from the cell being asked for, instead of everything: generation keeps the cells around where it is working,
 * so a crowded cache never forces the whole neighbourhood to be rebuilt at once.
 */
public final class GridCaches {
    private GridCaches() {
    }

    public static long key(int a, int b) {
        return ((long) a << 32) ^ (b & 0xFFFFFFFFL);
    }

    private static int a(long key) {
        return (int) (key >> 32);
    }

    private static int b(long key) {
        return (int) key;
    }

    /** When the cache holds more than {@code cap} cells, drops the farthest half from {@code near}. */
    public static void trim(Map<Long, ?> cache, int cap, long near) {
        if (cache.size() <= cap) {
            return;
        }
        int na = a(near), nb = b(near);
        Long[] keys = cache.keySet().toArray(Long[]::new);
        long[] distances = new long[keys.length];
        for (int i = 0; i < keys.length; i++) {
            distances[i] = Math.max(Math.abs((long) a(keys[i]) - na), Math.abs((long) b(keys[i]) - nb));
        }
        long[] sorted = distances.clone();
        Arrays.sort(sorted);
        long limit = sorted[sorted.length / 2];
        for (int i = 0; i < keys.length; i++) {
            if (distances[i] > limit) {
                cache.remove(keys[i]);
            }
        }
        if (cache.size() > cap) {
            // many cells at the same distance: fall back to dropping those at the limit too
            for (int i = 0; i < keys.length && cache.size() > cap / 2; i++) {
                if (distances[i] == limit) {
                    cache.remove(keys[i]);
                }
            }
        }
    }
}
