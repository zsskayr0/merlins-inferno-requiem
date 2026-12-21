package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * Where the lone Haunted Trees stand. Each {@value #CELL}-block cell holds one at most, at a place that is a function of the
 * seed alone, so the map, the chunk and the search for an arrival all agree on it. The Haunted Forest has one in nearly
 * every cell; the mass of the forest is grown around these by its own vegetation.
 */
public final class HauntedTrees {
    public static final int CELL = 40;

    private final OblivionWorld world;

    public HauntedTrees(OblivionWorld world) {
        this.world = world;
    }

    /** Chance of a tree in a cell of this biome. */
    public static double chance(OblivionBiome biome) {
        return switch (biome) {
            case HAUNTED_FOREST -> 0.95;
            case BLIGHTHOLLOW -> 0.075;
            case DREADSPIRE_HILLS -> 0.022;
            case SOUL_SAND_VALLEY -> 0.018;
            case NETHER_WASTES -> 0.009;
            case CRIMSON_FOREST, BASALT_DELTAS, CARNAL_HEAP, ASHEN_SHORE, MOLTEN_SEA, SCALDING_DEEP, PHLEGETHON, SANGUORIA_CAVES -> 0.0;
        };
    }

    /** The tree of a cell as {x, ground y, z}, or null; {@code c} is scratch space. */
    public int[] tree(int cx, int cz, OblivionColumn c) {
        int x = cx * CELL + 4 + (int) (Noise.unit(Noise.hash(world.seed(), cx, cz, 42)) * (CELL - 8));
        int z = cz * CELL + 4 + (int) (Noise.unit(Noise.hash(world.seed(), cx, cz, 43)) * (CELL - 8));
        world.sample(x, z, c);
        if (Noise.unit(Noise.hash(world.seed(), cx, cz, 41)) >= chance(c.biome) || c.lava != OblivionColumn.LAVA_NONE || c.volcano > 0.05) {
            return null;
        }
        OblivionBiome biome = c.biome;
        int y = c.top, low = y, high = y;
        // level, dry ground for the roots
        for (int i = 0; i < 4; i++) {
            world.sample(x + (i == 0 ? 3 : i == 1 ? -3 : 0), z + (i == 2 ? 3 : i == 3 ? -3 : 0), c);
            if (c.lava != OblivionColumn.LAVA_NONE) {
                return null;
            }
            low = Math.min(low, c.top);
            high = Math.max(high, c.top);
        }
        c.biome = biome;
        return high - low <= 4 ? new int[] {x, y, z} : null;
    }
}
