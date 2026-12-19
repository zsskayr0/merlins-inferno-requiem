package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.Arrays;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Oblivion's geology: what each block of a column is made of, once the land and its hollows are known.
 *
 * <p>Blightstone is the rock of the surface and of the ground under it; Carmite that of the depths. The line between the
 * two ({@link #line}) has no height of its own: it lies where most of the great caves begin, climbs under high land, is
 * drawn up over the great networks chosen to be Carmite through and through, swells up in places, and frays where it runs. It
 * never comes near the surface. Nodules of softer rock lie in both.
 *
 * <p>The biomes lay their own ground over that: on the land, and on every cave floor. Cave walls, vaults and pillars stay
 * bare rock but for patches. Since a cave floor is ground that any pickaxe digs, nobody is ever shut in by Carmite alone:
 * there is always something underfoot to build a way up with. Thread-safe.
 */
public final class OblivionStrata {
    /** Height the line runs about, where the country is neither high nor low. */
    static final double LINE = 44.0;
    /** Rock of the upper kind always kept between the surface and the line. */
    static final int COVER = 26;
    private static final int STEP = 16, SLOTS = 64, POCKET = 44;
    /** Under this far below the surface a place belongs to the caves' own map of biomes. */
    public static final int UNDERGROUND = 12;

    private final OblivionCaves caves;
    private final int bottom;
    private final long seed;
    private final Noise nBroad, nFine, nSkin;

    public OblivionStrata(OblivionWorld world, OblivionCaves caves, int bottom) {
        this.caves = caves;
        this.bottom = bottom;
        this.seed = world.seed();
        nBroad = new Noise(seed ^ 0x4F424C53545241L);
        nFine = new Noise(seed ^ 0x4F424C53545242L);
        nSkin = new Noise(seed ^ 0x4F424C53545243L);
    }

    // ----------------------------------------------------------------------------------------------------------- line

    private static final class Grid {
        OblivionStrata owner;
        final long[] keys = new long[SLOTS * SLOTS];
        final double[] values = new double[SLOTS * SLOTS];
        final double[] p = new double[2];
    }

    private static final ThreadLocal<Grid> GRID = ThreadLocal.withInitial(Grid::new);

    /** The height below which a column is mostly Carmite. */
    public double line(int x, int z, OblivionColumn c) {
        int gx = Math.floorDiv(x, STEP), gz = Math.floorDiv(z, STEP);
        double u = (x - gx * STEP) / (double) STEP, v = (z - gz * STEP) / (double) STEP;
        double broad = Noise.lerp(Noise.lerp(broad(gx, gz), broad(gx + 1, gz), u), Noise.lerp(broad(gx, gz + 1), broad(gx + 1, gz + 1), u), v);
        double line = broad + 0.3 * Math.max(-40.0, Math.min(110.0, c.height - 150.0)) + 8.0 * nFine.fbm(x / 61.0, z / 61.0, 3);
        // swells: broad backs of Carmite pushed up into the rock above, never steeper than a hillside
        line += 34.0 * Noise.smoothstep(0.1, 0.8, nBroad.noise(x / 460.0 - 401.0, z / 460.0 + 133.0));
        return Math.min(line, c.top - COVER - 10.0 * Math.abs(nFine.noise(x / 37.0 + 11.0, z / 37.0)));
    }

    private double broad(int gx, int gz) {
        Grid g = GRID.get();
        if (g.owner != this) {
            g.owner = this;
            Arrays.fill(g.keys, Long.MIN_VALUE);
        }
        long key = (long) gx << 32 ^ gz & 0xFFFFFFFFL;
        int slot = (gx & SLOTS - 1) * SLOTS + (gz & SLOTS - 1);
        if (g.keys[slot] != key) {
            double x = gx * STEP, z = gz * STEP, line = LINE + 46.0 * nBroad.fbm(x / 520.0, z / 520.0, 3);
            caves.warp(x, z, g.p);
            g.values[slot] = drawn(g.p[0], g.p[1], line);
            g.keys[slot] = key;
        }
        return g.values[slot];
    }

    /** Draws the line up over the networks that are Carmite's, and down under those that have no way out on foot. */
    private double drawn(double px, double pz, double line) {
        double up = line, down = line;
        for (int scale = 0; scale < CaveSystem.SCALES; scale++) {
            int size = CaveSystem.CELL[scale], cx = (int) Math.floor(px / size), cz = (int) Math.floor(pz / size);
            CaveSystem system = caves.system(scale, cx, cz);
            if (!system.exists()) {
                continue;
            }
            boolean red = system.red(), shut = system.shut();
            if (!red && !shut) {
                continue;
            }
            double far = scale == CaveSystem.MEGA ? 75 : scale == CaveSystem.LARGE ? 55 : 25;
            double edge = Math.min(Math.min(px - cx * size, (cx + 1) * size - px), Math.min(pz - cz * size, (cz + 1) * size - pz));
            double near = Noise.smoothstep(0, far, edge);
            for (CaveShape.Room room : system.rooms) {
                double w = near * (1.0 - Noise.smoothstep(0, far, Math.hypot(px - room.x, pz - room.z) - 1.25 * room.a));
                if (w > 0) {
                    up = red ? Math.max(up, Noise.lerp(line, Math.max(line, room.floor + room.height + 12), w)) : up;
                    down = shut ? Math.min(down, Noise.lerp(line, Math.min(line, room.floor - room.sink - 10), w)) : down;
                }
            }
            if (red) {
                // galleries too, but not the ways in: those are where one rock gives place to the other
                for (CaveShape.Passage way : system.passages) {
                    if (way.mouth > 0) {
                        continue;
                    }
                    for (int i = 0; i < way.x.length; i++) {
                        double w = near * (1.0 - Noise.smoothstep(0, far, Math.hypot(px - way.x[i], pz - way.z[i]) - 1.25 * way.radius[i]));
                        if (w > 0) {
                            up = Math.max(up, Noise.lerp(line, Math.max(line, way.floor[i] + way.height[i] + 8), w));
                        }
                    }
                }
            }
        }
        return down < line ? down : up;
    }

    /** True where the rock itself, under whatever a biome lays on it, is Carmite. */
    public boolean carmite(int x, int y, int z, double line) {
        double off = line - y;
        if (Math.abs(off) < 20.0) {
            // tongues of each rock reach into the other
            off += 15.0 * nFine.noise(x / 31.0 + y / 23.0, z / 31.0 - y / 41.0) + 5.0 * nFine.noise(x / 9.0 - y / 11.0, z / 9.0 + y / 7.0 + 50.0);
        }
        return off > 0;
    }

    // ------------------------------------------------------------------------------------------------------- nodules

    /** Nodules along a column: soft rock in the Carmite, netherrack and blackstone in the Blightstone. */
    private void nodules(int x, int z, double line, OblivionRock[] out, int from, int to) {
        int cx = Math.floorDiv(x, POCKET), cz = Math.floorDiv(z, POCKET);
        for (int cy = Math.floorDiv(bottom + from, POCKET); cy <= Math.floorDiv(bottom + to, POCKET); cy++) {
            long h = Noise.hash(seed, cx * 4099L + cy, cz, 971);
            double size = Noise.unit(Noise.hash(h, 1, 0, 0));
            double r = 5.0 + 9.0 * size * size, tall = r * (0.45 + 0.4 * Noise.unit(Noise.hash(h, 2, 0, 0))), room = r * 1.3 + 1;
            double ox = (cx + 0.5) * POCKET + (Noise.unit(Noise.hash(h, 3, 0, 0)) - 0.5) * (POCKET - 2 * room);
            double oz = (cz + 0.5) * POCKET + (Noise.unit(Noise.hash(h, 4, 0, 0)) - 0.5) * (POCKET - 2 * room);
            double d = Math.hypot(x - ox, z - oz) / (r * (1.0 + 0.3 * nFine.noise(x / 8.0 + cy * 19.0, z / 8.0)));
            if (d >= 1) {
                continue;
            }
            double oy = (cy + 0.5) * POCKET + (Noise.unit(Noise.hash(h, 5, 0, 0)) - 0.5) * (POCKET - 2 * room), half = tall * Math.sqrt(1 - d * d);
            boolean deep = oy < line;
            double kind = Noise.unit(Noise.hash(h, 6, 0, 0));
            OblivionRock rock = deep ? kind < 0.4 ? OblivionRock.BLIGHTSTONE : kind < 0.55 ? OblivionRock.BLACKSTONE : null
                    : kind < 0.5 ? OblivionRock.NETHERRACK : kind < 0.62 ? OblivionRock.BLACKSTONE : null;
            if (rock == null) {
                continue;
            }
            for (int y = Math.max(bottom + from, (int) Math.ceil(oy - half)); y <= Math.min(bottom + to, (int) Math.floor(oy + half)); y++) {
                OblivionRock was = out[y - bottom];
                if (was == (deep ? OblivionRock.CARMITE : OblivionRock.BLIGHTSTONE)) {
                    out[y - bottom] = rock;
                }
            }
        }
    }

    // -------------------------------------------------------------------------------------------------------- columns

    /** The shape of a column: true for ground, from the world's bottom up. */
    public void carve(OblivionColumn c, CaveColumn hollow, boolean[] solid) {
        Arrays.fill(solid, false);
        Arrays.fill(solid, 0, Math.min(solid.length, c.top - bottom + 1), true);
        for (int i = 0; i < hollow.count; i++) {
            Arrays.fill(solid, hollow.floor[i] - bottom + 1, Math.min(solid.length, hollow.ceiling[i] - bottom + 1), false);
        }
    }

    /** The biome a block belongs to: the land's own, or the caves' once well under it. */
    public OblivionBiome biome(int x, int y, int z, OblivionColumn c) {
        return y > c.top - UNDERGROUND ? c.biome : caves.biome(x, y, z);
    }

    /**
     * Fills {@code out} with a column, from the world's bottom up. {@code solid} is what {@link #carve} said, or that with
     * the changes a structure asked for.
     */
    public void fill(int x, int z, OblivionColumn c, CaveColumn hollow, boolean[] solid, OblivionRock[] out) {
        double line = line(x, z, c);
        int top = -1;
        for (int i = 0; i < out.length; i++) {
            if (solid[i]) {
                top = i;
                out[i] = carmite(x, i + bottom, z, line) ? OblivionRock.CARMITE : OblivionRock.BLIGHTSTONE;
            } else {
                out[i] = OblivionRock.AIR;
            }
        }
        if (top >= 0) {
            nodules(x, z, line, out, 0, top);
        }
        flood(c, hollow, solid, out);
        dress(x, z, c, solid, out, top);
        for (int i = 0; i < 5 && i < out.length; i++) {
            if (i == 0 || Noise.unit(Noise.hash(seed, x * 31L + i, z, 977)) > i / 5.0) {
                out[i] = OblivionRock.BEDROCK;
            }
        }
    }

    private void flood(OblivionColumn c, CaveColumn hollow, boolean[] solid, OblivionRock[] out) {
        if (c.lava != OblivionColumn.LAVA_NONE) {
            for (int i = Math.max(0, c.top + 1 - bottom); i <= c.fluidTop - bottom; i++) {
                if (!solid[i]) {
                    out[i] = OblivionRock.LAVA;
                }
            }
        }
        for (int k = 0; k < hollow.count; k++) {
            if (hollow.fluid[k] == CaveColumn.DRY) {
                continue;
            }
            for (int y = hollow.floor[k] + 1; y <= Math.min(hollow.fluidTop[k], hollow.ceiling[k]); y++) {
                if (!solid[y - bottom]) {
                    out[y - bottom] = OblivionRock.LAVA;
                }
            }
        }
    }

    /** Lays the biomes' ground on every floor of the column, and patches of it on the vaults. */
    private void dress(int x, int z, OblivionColumn c, boolean[] solid, OblivionRock[] out, int top) {
        double patch = nSkin.fbm(x / 34.0, z / 34.0, 3), fine = nSkin.noise(x / 9.0 + 400.0, z / 9.0), state = nSkin.fbm(x / 58.0 - 250.0, z / 58.0, 2);
        double deep = nSkin.noise(x / 14.0, z / 14.0 + 133.0);
        boolean land = true;
        for (int i = top; i > 0; i--) {
            if (!solid[i] || i + 1 < solid.length && solid[i + 1]) {
                continue;
            }
            // i is a floor; find how thick the ground under it is
            int y = i + bottom, under = i;
            while (under > 0 && solid[under - 1]) {
                under--;
            }
            OblivionRock above = i + 1 < out.length ? out[i + 1] : OblivionRock.AIR;
            if (above == OblivionRock.LAVA && land && c.biome == OblivionBiome.ASHEN_SHORE && y >= OblivionWorld.SEA_TOP - 5) {
                sand(deep, out, i, under);
            } else if (above == OblivionRock.LAVA) {
                bed(patch, fine, deep, out, i, under);
            } else if (land && y > c.top - UNDERGROUND) {
                land(y, c, patch, fine, state, deep, out, i, under);
            } else {
                cave(caves.biome(x, y, z), patch, fine, state, deep, out, i, under);
            }
            if (under > 0) {
                vault(caves.biome(x, under + bottom, z), patch, fine, state, out, under, i);
            }
            land = false;
        }
    }

    private static void lay(OblivionRock[] out, int i, int under, int from, int count, OblivionRock rock) {
        for (int k = from; k < from + count && i - k >= under; k++) {
            out[i - k] = rock;
        }
    }

    /** Grave sand over its own sandstone; the lowest block is always stone, so the sand never hangs over a cave. */
    private static void sand(double deep, OblivionRock[] out, int i, int under) {
        int skin = 3 + (int) (1.5 + 1.5 * deep);
        lay(out, i, under, 0, skin + 4, OblivionRock.GRAVE_SANDSTONE);
        lay(out, i, under, 0, Math.min(skin, i - under), OblivionRock.GRAVE_SAND);
    }

    /** The bed under standing lava. */
    private static void bed(double patch, double fine, double deep, OblivionRock[] out, int i, int under) {
        int depth = 3 + (int) (1.5 + 1.5 * deep);
        OblivionRock rock = patch > 0.22 ? OblivionRock.NETHERRACK : patch > -0.1 ? OblivionRock.BLACKSTONE : OblivionRock.BASALT;
        lay(out, i, under, 0, depth, rock);
        if (fine > 0.42) {
            lay(out, i, under, 0, 1, OblivionRock.MAGMA);
        } else if (fine < -0.5) {
            lay(out, i, under, 0, 2, OblivionRock.GRAVEL);
        }
    }

    private static void land(int y, OblivionColumn c, double patch, double fine, double state, double deep, OblivionRock[] out, int i, int under) {
        boolean shore = y >= OblivionWorld.SEA_TOP - 2 && y <= OblivionWorld.SEA_TOP + 3;
        int skin = 3 + (int) (1.5 + 1.5 * deep);
        if (c.volcano > 0 && (c.activeVolcano || c.volcano > 0.8)) {
            // the cone is its own rock, right through whatever biome it stands in
            int depth = 4 + (int) (8 * c.volcano);
            lay(out, i, under, 0, depth, patch > 0.05 ? OblivionRock.BLACKSTONE : OblivionRock.BASALT);
            lay(out, i, under, 0, 1, c.activeVolcano && c.volcano > 0.9 && fine > 0.3 ? OblivionRock.MAGMA
                    : fine > 0.25 ? OblivionRock.SMOOTH_BASALT : fine < -0.2 ? OblivionRock.BLACKSTONE : OblivionRock.BASALT);
            return;
        }
        switch (c.biome) {
            case ASHEN_FIELDS, HAUNTED_FOREST -> {
                if (state > 0.42) {
                    lay(out, i, under, 0, 1, OblivionRock.BLACKSTONE);
                } else if (fine + patch < 0.62) {
                    lay(out, i, under, 0, 1, OblivionRock.BLIGHTSTONE_NYLIUM);
                }
            }
            case CRIMSON_FOREST -> {
                lay(out, i, under, 0, 14 + (int) (6 * patch), OblivionRock.NETHERRACK);
                if (fine + patch < 0.55) {
                    lay(out, i, under, 0, 1, state > 0.45 ? OblivionRock.NETHER_WART_BLOCK : OblivionRock.CRIMSON_NYLIUM);
                }
            }
            case NETHER_WASTES -> {
                lay(out, i, under, 0, 30 + (int) (12 * patch), OblivionRock.NETHERRACK);
                if (shore && patch > 0) {
                    lay(out, i, under, 0, skin, state > 0 ? OblivionRock.SOUL_SAND : OblivionRock.GRAVEL);
                }
            }
            case SOUL_SAND_VALLEY -> {
                lay(out, i, under, 0, skin + 2, state > 0 ? OblivionRock.SOUL_SAND : OblivionRock.SOUL_SOIL);
                if (shore && patch > 0) {
                    lay(out, i, under, 0, skin, OblivionRock.GRAVEL);
                }
            }
            case BASALT_DELTAS -> {
                lay(out, i, under, 0, skin + 5, state > 0 ? OblivionRock.BASALT : OblivionRock.BLACKSTONE);
                if (shore && patch > 0) {
                    lay(out, i, under, 0, skin, OblivionRock.GRAVEL);
                }
            }
            case WITHERED_HILLS -> {
                lay(out, i, under, 0, skin + 7, OblivionRock.BLACKSTONE);
                lay(out, i, under, 0, skin + 2, state > 0 ? OblivionRock.BASALT : OblivionRock.BLACKSTONE);
            }
            case CARNAL_HEAP -> {
                lay(out, i, under, 0, 30 + (int) (12 * patch), OblivionRock.NETHERRACK);
                lay(out, i, under, 0, skin, patch > 0.15 ? OblivionRock.POROUS_FLESH : OblivionRock.FLESH);
            }
            case ASHEN_SHORE -> sand(deep, out, i, under);
        }
    }

    /**
     * The floor of a cave. The bare rock shows through in places, but never where the spot could not be left by digging
     * beside it: the outcrops are small and the ground between them is never thinner than two blocks.
     */
    private static void cave(OblivionBiome biome, double patch, double fine, double state, double deep, OblivionRock[] out, int i, int under) {
        if (fine > 0.46) {
            return;
        }
        int skin = 3 + (int) (1.5 + 1.5 * deep);
        switch (biome) {
            case SOUL_SAND_VALLEY -> lay(out, i, under, 0, skin, state > 0 ? OblivionRock.SOUL_SAND : OblivionRock.SOUL_SOIL);
            case BASALT_DELTAS -> lay(out, i, under, 0, skin + 1, state > 0 ? OblivionRock.BASALT : OblivionRock.BLACKSTONE);
            case CARNAL_HEAP -> {
                lay(out, i, under, 0, skin + 4, OblivionRock.NETHERRACK);
                lay(out, i, under, 0, skin, patch > 0.15 ? OblivionRock.POROUS_FLESH : OblivionRock.FLESH);
            }
            default -> {
                lay(out, i, under, 0, skin + 3, OblivionRock.NETHERRACK);
                if (patch > 0.28) {
                    lay(out, i, under, 0, 2, state > 0.1 ? OblivionRock.SOUL_SAND : OblivionRock.GRAVEL);
                }
            }
        }
    }

    /** Patches of the biome's stuff hanging on a vault; most of it is the bare rock. */
    private static void vault(OblivionBiome biome, double patch, double fine, double state, OblivionRock[] out, int under, int top) {
        double least = switch (biome) {
            case BASALT_DELTAS -> 0.1;
            case CARNAL_HEAP -> 0.1;
            default -> 0.2;
        };
        if (state + 0.25 * fine < least) {
            return;
        }
        OblivionRock rock = switch (biome) {
            case SOUL_SAND_VALLEY -> OblivionRock.SOUL_SOIL;
            case BASALT_DELTAS -> OblivionRock.BASALT;
            case CARNAL_HEAP -> OblivionRock.FLESH;
            default -> OblivionRock.NETHERRACK;
        };
        for (int k = 0; k < 2 + (patch > 0 ? 1 : 0) && under + k < top - 3; k++) {
            out[under + k] = rock;
        }
    }
}
