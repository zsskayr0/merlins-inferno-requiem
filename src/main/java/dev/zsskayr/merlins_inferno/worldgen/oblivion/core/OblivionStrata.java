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

    private final OblivionWorld world;
    private final OblivionCaves caves;
    private final int bottom;
    private final long seed;
    private final Noise nBroad, nFine, nSkin;

    public OblivionStrata(OblivionWorld world, OblivionCaves caves, int bottom) {
        this.world = world;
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

    /**
     * The biome a block belongs to: the land's own, or the caves' once well under it. The Scalding Deep is the Soul Lava
     * of a trench and no more: the lava over it, and the air over that, are the Molten Sea.
     */
    public OblivionBiome biome(int x, int y, int z, OblivionColumn c) {
        if (c.biome == OblivionBiome.SCALDING_DEEP && y > OblivionWorld.SOUL_TOP) {
            return OblivionBiome.MOLTEN_SEA;
        }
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
        shell(x, z, c, hollow, out);
        flood(c, hollow, solid, out);
        dress(x, z, c, solid, out, top);
        spires(x, z, out);
        for (int i = 0; i < 5 && i < out.length; i++) {
            if (i == 0 || Noise.unit(Noise.hash(seed, x * 31L + i, z, 977)) > i / 5.0) {
                out[i] = OblivionRock.BEDROCK;
            }
        }
    }

    private void flood(OblivionColumn c, CaveColumn hollow, boolean[] solid, OblivionRock[] out) {
        if (c.lava != OblivionColumn.LAVA_NONE) {
            // the trench of the ocean holds Soul Lava, under the lava of the shelf's own depth
            int soul = c.lava == OblivionColumn.LAVA_OCEAN ? OblivionWorld.SOUL_TOP - bottom : -1;
            for (int i = Math.max(0, c.top + 1 - bottom); i <= c.fluidTop - bottom; i++) {
                if (!solid[i]) {
                    out[i] = i <= soul ? OblivionRock.SOUL_LAVA : OblivionRock.LAVA;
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
            } else if (land && c.lava == OblivionColumn.LAVA_OCEAN && (above == OblivionRock.LAVA || above == OblivionRock.SOUL_LAVA)) {
                seabed(c, patch, fine, state, deep, out, i, under);
            } else if (above == OblivionRock.LAVA || above == OblivionRock.SOUL_LAVA) {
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

    private static final int INNER = 3, SHELL = 7;
    private static final int[] RING = {3, 6};

    private static final class Near {
        final OblivionColumn column = new OblivionColumn();
        final CaveColumn hollow = new CaveColumn();
        double[] least = {};
    }

    private static final ThreadLocal<Near> NEAR = ThreadLocal.withInitial(Near::new);

    /**
     * The rock around a hollow of the Sanguoria Caves, whatever the ground there was: Blightstone for the first blocks from
     * the air, then a layer of Carmite that closes it all round, as the shell of a geode does.
     */
    private void shell(int x, int z, OblivionColumn c, CaveColumn hollow, OblivionRock[] out) {
        if (!caves.sanguoria(x, z) && !caves.sanguoria(x - SHELL, z - SHELL) && !caves.sanguoria(x + SHELL, z - SHELL)
                && !caves.sanguoria(x - SHELL, z + SHELL) && !caves.sanguoria(x + SHELL, z + SHELL)) {
            return;
        }
        Near n = NEAR.get();
        if (n.least.length < out.length) {
            n.least = new double[out.length];
        }
        double[] least = n.least;
        Arrays.fill(least, 0, out.length, SHELL);
        near(hollow, c, 0, least, out.length);
        for (int ring : RING) {
            // a corner of the outer ring is farther off than the shell is thick
            for (int k = 0; k < 8; k += ring == RING[1] ? 2 : 1) {
                int dx = (k == 0 || k == 1 || k == 7 ? 1 : k == 3 || k == 4 || k == 5 ? -1 : 0) * ring;
                int dz = (k == 1 || k == 2 || k == 3 ? 1 : k == 5 || k == 6 || k == 7 ? -1 : 0) * ring;
                world.sample(x + dx, z + dz, n.column);
                caves.sample(x + dx, z + dz, n.column, n.hollow);
                near(n.hollow, n.column, Math.hypot(dx, dz), least, out.length);
            }
        }
        int high = Math.min(out.length - 1, c.top - 4 - bottom);
        for (int i = 5; i <= high; i++) {
            if (least[i] < SHELL && out[i].solid()) {
                out[i] = least[i] >= INNER ? OblivionRock.CARMITE : vein(x, i + bottom, z) ? OblivionRock.RED_LYRIUM : OblivionRock.BLIGHTSTONE;
            }
        }
    }

    /** Lowers {@code least} to how far each height is from the hollows of a column {@code away} blocks off. */
    private void near(CaveColumn hollow, OblivionColumn c, double away, double[] least, int height) {
        for (int k = 0; k < hollow.count; k++) {
            if (hollow.open && k == hollow.count - 1 || hollow.floor[k] > c.top - UNDERGROUND) {
                continue;
            }
            int floor = hollow.floor[k] - bottom, ceiling = hollow.ceiling[k] - bottom;
            for (int i = Math.max(0, floor - SHELL); i <= Math.min(height - 1, ceiling + SHELL + 1); i++) {
                double gap = i <= floor ? floor - i : i > ceiling ? i - ceiling - 1 : -1;
                double d = away == 0 ? gap : Math.hypot(away, gap + 1) - 1;
                if (d < least[i]) {
                    least[i] = d;
                }
            }
        }
    }

    // --------------------------------------------------------------------------------------------- Red Lyrium spires

    private static final int SPIRE_CELL = 24, SPIRE_SLOTS = 64;
    private static final double BURIED = 3.0;

    /** One crystal: from {@code b} along the unit {@code d} for {@code len} blocks, {@code r} thick where it leaves the rock. */
    private record Shard(double bx, double by, double bz, double dx, double dy, double dz, double len, double r) {
    }

    private static final Shard[] NO_SHARDS = {};

    private static final class Spires {
        OblivionStrata owner;
        final long[] keys = new long[SPIRE_SLOTS];
        final Shard[][] values = new Shard[SPIRE_SLOTS][];
    }

    private static final ThreadLocal<Spires> SPIRES = ThreadLocal.withInitial(Spires::new);

    /**
     * The crystals of one cell of the Sanguoria Caves: none in one of five; else one tall spire of Red Lyrium and a few
     * shorter ones leaning out of its foot, standing on the floor of the greatest hollow there or hanging from its vault.
     * One cell in eight has a giant.
     */
    private Shard[] cluster(int cx, int cz) {
        Spires cache = SPIRES.get();
        if (cache.owner != this) {
            cache.owner = this;
            Arrays.fill(cache.keys, Long.MIN_VALUE);
        }
        long key = (long) cx << 32 ^ cz & 0xFFFFFFFFL;
        int slot = (cx & 7) * 8 + (cz & 7);
        if (cache.keys[slot] != key) {
            cache.keys[slot] = key;
            cache.values[slot] = grow(cx, cz);
        }
        return cache.values[slot];
    }

    private Shard[] grow(int cx, int cz) {
        long hash = Noise.hash(seed, cx, cz, 983);
        if (Noise.unit(hash) >= 0.8) {
            return NO_SHARDS;
        }
        java.util.SplittableRandom random = new java.util.SplittableRandom(hash);
        int sx = cx * SPIRE_CELL + 4 + random.nextInt(SPIRE_CELL - 8), sz = cz * SPIRE_CELL + 4 + random.nextInt(SPIRE_CELL - 8);
        if (!caves.sanguoria(sx, sz)) {
            return NO_SHARDS;
        }
        Near n = NEAR.get();
        world.sample(sx, sz, n.column);
        caves.sample(sx, sz, n.column, n.hollow);
        int best = -1, room = 7;
        for (int k = 0; k < n.hollow.count; k++) {
            int high = n.hollow.ceiling[k] - n.hollow.floor[k];
            if (!(n.hollow.open && k == n.hollow.count - 1) && n.hollow.ceiling[k] <= n.column.top - UNDERGROUND && high > room) {
                best = k;
                room = high;
            }
        }
        if (best < 0) {
            return NO_SHARDS;
        }
        boolean down = random.nextDouble() < 0.3, giant = random.nextDouble() < 0.125;
        double by = down ? n.hollow.ceiling[best] + 1 : n.hollow.floor[best] + 1;
        Shard[] shards = new Shard[5 + random.nextInt(giant ? 6 : 4)];
        for (int k = 0; k < shards.length; k++) {
            double tilt = k == 0 ? random.nextDouble(0.0, 0.3) : random.nextDouble(0.35, 1.05), turn = random.nextDouble(2 * Math.PI);
            double len = (k == 0 ? random.nextDouble(12, 22) : random.nextDouble(5, 15)) * (giant ? 1.6 : 1.0);
            len = Math.min(Math.min(len, 0.8 * room / Math.cos(tilt)), 15.0 / Math.sin(Math.max(tilt, 0.05)));
            double off = k == 0 ? 0 : 2.0;
            shards[k] = new Shard(sx + 0.5 + random.nextDouble(-off, off + 1e-9), by, sz + 0.5 + random.nextDouble(-off, off + 1e-9),
                    Math.sin(tilt) * Math.cos(turn), down ? -Math.cos(tilt) : Math.cos(tilt), Math.sin(tilt) * Math.sin(turn), len, 0.7 + 0.085 * len);
        }
        return shards;
    }

    /** Cuts the crystals of the cells around a column into its air and lava, and strews small ones about their feet. */
    private void spires(int x, int z, OblivionRock[] out) {
        if (!caves.sanguoria(x, z)) {
            return;
        }
        double px = x + 0.5, pz = z + 0.5;
        int cx = Math.floorDiv(x, SPIRE_CELL), cz = Math.floorDiv(z, SPIRE_CELL);
        for (int j = cz - 1; j <= cz + 1; j++) {
            for (int i = cx - 1; i <= cx + 1; i++) {
                Shard[] shards = cluster(i, j);
                for (Shard s : shards) {
                    // how near the column passes to the crystal seen from above
                    double ax = s.bx - BURIED * s.dx, az = s.bz - BURIED * s.dz, ex = (s.len + BURIED) * s.dx, ez = (s.len + BURIED) * s.dz;
                    double span = ex * ex + ez * ez, t = span < 1e-9 ? 0 : Math.max(0, Math.min(1, ((px - ax) * ex + (pz - az) * ez) / span));
                    if (Math.hypot(px - ax - t * ex, pz - az - t * ez) > s.r + 0.5) {
                        continue;
                    }
                    double y0 = s.by - BURIED * s.dy, y1 = s.by + s.len * s.dy;
                    int low = Math.max(5, (int) Math.floor(Math.min(y0, y1) - s.r - 1) - bottom);
                    int high = Math.min(out.length - 1, (int) Math.ceil(Math.max(y0, y1) + s.r + 1) - bottom);
                    for (int k = low; k <= high; k++) {
                        if (out[k].solid()) {
                            continue;
                        }
                        double qx = px - s.bx, qy = k + bottom + 0.5 - s.by, qz = pz - s.bz, along = qx * s.dx + qy * s.dy + qz * s.dz;
                        if (along < -BURIED || along > s.len) {
                            continue;
                        }
                        double thick = along < 0 ? s.r : 0.3 + (s.r - 0.3) * (1.0 - along / s.len);
                        if (qx * qx + qy * qy + qz * qz - along * along <= thick * thick) {
                            out[k] = OblivionRock.RED_LYRIUM;
                        }
                    }
                }
                if (shards.length > 0) {
                    Shard s = shards[0];
                    double far = Math.hypot(px - s.bx, pz - s.bz);
                    if (far < 7 && Noise.unit(Noise.hash(seed, x, z, 984)) < 0.4 * (1.0 - far / 7)) {
                        boolean down = s.dy < 0;
                        int base = (int) s.by - bottom;
                        for (int k = Math.max(6, base - 4); k <= Math.min(out.length - 2, base + 4); k++) {
                            if (out[k] == OblivionRock.AIR && out[down ? k + 1 : k - 1].solid() && out[down ? k - 1 : k + 1] == OblivionRock.AIR) {
                                out[k] = down ? OblivionRock.LYRIUM_CRYSTAL_DOWN : OblivionRock.LYRIUM_CRYSTAL;
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    /** True along the veins of Red Lyrium that creep over the walls of the Sanguoria Caves, in the stretches that have any. */
    private boolean vein(int x, int y, int z) {
        return Math.abs(nFine.noise(x / 13.0 + y / 17.0 + 700.0, z / 13.0 - y / 19.0)) < 0.06
                && nSkin.fbm(x / 45.0 + 300.0, z / 45.0 + y / 60.0, 2) > 0.0;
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

    /**
     * The ocean's bed: burnt rock, blackstone with the Oblivion's own Blightstone in great patches, and what
     * {@link OblivionWorld} says stands on it. Basalt is kept for what is seen from the side: columns, vents and the steps of
     * the trench's wall. Under the trench's ridges the rock of the depths comes out in long backs, never all around a spot.
     */
    private static void seabed(OblivionColumn c, double patch, double fine, double state, double deep, OblivionRock[] out, int i, int under) {
        int depth = 4 + (int) (1.5 + 1.5 * deep);
        OblivionRock base = patch + 0.12 * fine > -0.12 ? OblivionRock.BLACKSTONE : OblivionRock.BLIGHTSTONE;
        switch (c.seabed) {
            case OblivionColumn.BED_SAND -> sand(deep, out, i, under);
            case OblivionColumn.BED_SANDSTONE -> {
                lay(out, i, under, 0, depth, base);
                lay(out, i, under, 0, 3, OblivionRock.GRAVE_SANDSTONE);
            }
            case OblivionColumn.BED_FISSURE -> {
                lay(out, i, under, 0, depth, base);
                lay(out, i, under, 0, 2, OblivionRock.MAGMA);
            }
            case OblivionColumn.BED_SOUL_FISSURE -> {
                lay(out, i, under, 0, depth, base);
                lay(out, i, under, 0, 2, OblivionRock.SOUL_MAGMA);
            }
            case OblivionColumn.BED_COLUMN -> lay(out, i, under, 0, c.bedRise + depth, OblivionRock.BASALT);
            case OblivionColumn.BED_TERRACE -> lay(out, i, under, 0, depth + 2, OblivionRock.BASALT);
            case OblivionColumn.BED_CARMITE -> lay(out, i, under, 0, depth + 2, OblivionRock.CARMITE);
            case OblivionColumn.BED_SOUL -> {
                lay(out, i, under, 0, depth, base);
                lay(out, i, under, 0, 3, state > 0 ? OblivionRock.SOUL_SAND : OblivionRock.SOUL_SOIL);
            }
            case OblivionColumn.BED_FUMAROLE, OblivionColumn.BED_VENT -> {
                lay(out, i, under, 0, c.bedRise + depth, OblivionRock.BASALT);
                if (c.seabed == OblivionColumn.BED_VENT) {
                    lay(out, i, under, 0, 3, OblivionRock.MAGMA);
                }
            }
            case OblivionColumn.BED_BONE -> {
                lay(out, i, under, c.bedRise, depth, base);
                lay(out, i, under, 0, c.bedRise, OblivionRock.BONE);
            }
            default -> lay(out, i, under, 0, depth, base);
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
            case BLIGHTHOLLOW, HAUNTED_FOREST -> {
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
            case DREADSPIRE_HILLS -> {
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
            case SANGUORIA_CAVES -> {
                // bare Blightstone: the Red Lyrium here is crystal, not ground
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
            case SANGUORIA_CAVES -> 9.0;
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
