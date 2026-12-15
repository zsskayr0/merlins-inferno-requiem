package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Oblivion's geography, as a pure function of the world seed and a block column: continents parted by oceans of lava,
 * mountain belts, plateaus, hills and plains. Derived from the Evergarden's core, but a world of its own: nothing here
 * feeds back into that dimension, and only its {@link Noise} is shared. No Minecraft types, so the same code can shape
 * chunks and draws the audit maps offline ({@code tools/oblivion/Preview.java}).
 *
 * <p>The surface is one height per column. Relief is only ever added on top of a valley floor that rises smoothly inland,
 * so the ground is continuous; anything three-dimensional belongs underground.
 *
 * <p>Not wired to the game yet: rivers, lakes, volcanoes, biomes and caves are still to come. Immutable and thread-safe.
 */
public final class OblivionWorld {
    /** The lava ocean's {@code sea_level}; its highest lava block is {@link #SEA_TOP}. */
    public static final int SEA_LEVEL = 128, SEA_TOP = SEA_LEVEL - 1;
    public static final int MIN_Y = 0, WORLD_TOP = 320;
    /** Peaks bend toward this height instead of being cut off at it. */
    public static final double PEAK_LIMIT = 280.0;
    private static final double PEAK_KNEE = 225.0;
    /** The ocean bed never lies deeper than this: lava is opaque, and every block of it is a light source. */
    public static final int BED_MIN = 104;

    /** Width of a continent's noise, and how much of the field is land. The bias is what parts the continents. */
    public static final double CONTINENT_SCALE = 4200.0, LAND_BIAS = -0.08;

    private final long seed;
    private final Noise nCont, nWarp, nBelt, nRidge, nHill, nEro, nIsle, nPlateau, nDetail;

    public OblivionWorld(long seed) {
        this.seed = seed;
        // salts of its own, so the same world seed never draws the Evergarden's map here
        nCont = new Noise(seed ^ 0x4F424C434F4E54L);
        nWarp = new Noise(seed ^ 0x4F424C57415250L);
        nBelt = new Noise(seed ^ 0x4F424C42454C54L);
        nRidge = new Noise(seed ^ 0x4F424C52494447L);
        nHill = new Noise(seed ^ 0x4F424C48494C4CL);
        nEro = new Noise(seed ^ 0x4F424C45524F53L);
        nIsle = new Noise(seed ^ 0x4F424C49534C45L);
        nPlateau = new Noise(seed ^ 0x4F424C504C4154L);
        nDetail = new Noise(seed ^ 0x4F424C44455441L);
    }

    public long seed() {
        return seed;
    }

    private double warpX(double x, double z) {
        return x + 650.0 * nWarp.fbm(x / 2900.0, z / 2900.0, 2);
    }

    private double warpZ(double x, double z) {
        return z + 650.0 * nWarp.fbm(x / 2900.0 + 91.7, z / 2900.0 - 37.3, 2);
    }

    /** 0..1: inside a mountain belt. Belts follow the zero line of a very wide noise, so they run long and connected. */
    private double belt(double wx, double wz) {
        double line = 1.0 - Math.abs(nBelt.fbm(wx / 6400.0, wz / 6400.0, 2));
        double band = Noise.smoothstep(0.77, 0.95, line);
        return band <= 0 ? 0 : band * Noise.smoothstep(-0.35, 0.15, nBelt.fbm(wx / 3800.0 + 211.0, wz / 3800.0 - 97.0, 2));
    }

    /** The continental field: below 0 ocean bed, above it land, higher inland and under the belts. */
    public double elevation(double x, double z) {
        double wx = warpX(x, z), wz = warpZ(x, z);
        return elevation(x, z, wx, wz, belt(wx, wz), mainland(wx, wz));
    }

    /** The continents alone, before ranges, valleys, islands and the fretting of the shores. */
    private double mainland(double wx, double wz) {
        return nCont.fbm(wx / CONTINENT_SCALE, wz / CONTINENT_SCALE, 4) * 1.35 + LAND_BIAS;
    }

    private double elevation(double x, double z, double wx, double wz, double belt, double c) {
        double e = c + 0.30 * belt * Noise.smoothstep(-0.02, 0.2, c);
        // trunk valleys: long shallow troughs, where the rivers of a region will gather
        double trunk = 1.0 - Math.abs(nBelt.fbm(wx / 3100.0 - 517.0, wz / 3100.0 + 263.0, 2));
        e -= 0.10 * Noise.smoothstep(0.78, 1.0, trunk) * Noise.smoothstep(0.04, 0.22, c);
        // archipelagos: clusters of islands on the shelf of some oceans
        double shelf = Noise.smoothstep(-0.62, -0.3, c) * (1.0 - Noise.smoothstep(-0.1, -0.02, c));
        if (shelf > 0) {
            double cluster = Noise.smoothstep(0.1, 0.45, nIsle.fbm(x / 3000.0 + 13.0, z / 3000.0 - 7.0, 2));
            if (cluster > 0) {
                double isle = nIsle.fbm(x / 620.0, z / 620.0, 3) - 0.17;
                if (isle > 0) {
                    // islands stand clear of the shelf but stay low: none rises like a continent's heartland
                    e += shelf * cluster * 0.85 * (1.0 - Math.exp(-isle * 3.2));
                }
            }
        }
        // bays, headlands and peninsulas, then the coves, points and bars of the shore line itself
        double fret = 1.0 - Noise.smoothstep(0.05, 0.2, Math.abs(e));
        if (fret > 0) {
            e += fret * 0.11 * nDetail.fbm(x / 780.0 - 419.0, z / 780.0 + 87.0, 3);
        }
        double shore = Math.abs(e);
        if (shore < 0.06) {
            double wander = 0.013 * nDetail.fbm(x / 170.0 + 733.0, z / 170.0 - 291.0, 2)
                    + 0.0024 * nDetail.fbm(x / 38.0 - 58.0, z / 33.0 + 144.0, 2);
            e += wander * (1.0 - Noise.smoothstep(0.015, 0.06, shore));
        }
        return e;
    }

    /** Height of the valley floor (land) or of the ocean bed for a continental elevation; monotonic. */
    public static double floorY(double e) {
        if (e < 0) {
            double d = -e;
            // the bed leaves the shore at once and keeps sinking to a shallow ocean floor, 12 to 20 blocks down
            return d < 0.03 ? SEA_TOP - 0.1 - 200.0 * d
                    : SEA_TOP - 6.1 - 8.0 * Noise.smoothstep(0.03, 0.22, d) - 4.5 * Noise.smoothstep(0.22, 0.65, d);
        }
        if (e < 0.012) {
            return SEA_TOP + 0.2 + 256.7 * e; // the shore starts flush with the lava
        }
        return SEA_TOP + 3.28 + 13.0 * Noise.smoothstep(0.012, 0.30, e) + 28.0 * Noise.smoothstep(0.25, 0.95, e);
    }

    /** Fills {@code c} for one block column. */
    public void sample(int x, int z, OblivionColumn c) {
        double wx = warpX(x, z), wz = warpZ(x, z);
        double belt = belt(wx, wz);
        double mainland = mainland(wx, wz);
        double e = elevation(x, z, wx, wz, belt, mainland);
        double floor = floorY(e);
        c.elevation = e;
        c.belt = 0;
        c.plateau = 0;
        c.flat = 0;
        c.cliff = Noise.smoothstep(0.3, 0.5, nEro.fbm(x / 1500.0 - 301.0, z / 1500.0 + 77.0, 2));
        double h;
        if (e < 0) {
            h = Math.min(SEA_TOP - 0.4, floor + (0.5 + 2.0 * Noise.smoothstep(0.0, 0.08, -e)) * nDetail.fbm(x / 95.0, z / 95.0, 2));
            h = Math.max(h, BED_MIN);
        } else {
            h = land(x, z, e, floor, belt * Noise.smoothstep(-0.02, 0.16, mainland), c);
        }
        c.sea = e < 0;
        c.height = h;
        c.top = (int) Math.floor(h);
    }

    private double land(int x, int z, double e, double floor, double belt, OblivionColumn c) {
        // relief grows in over a wide strip behind the shore; only the rarer cliff coasts keep it close
        double coast = Noise.smoothstep(0.0, Noise.lerp(0.12, 0.025, c.cliff), e);
        double flat = Noise.smoothstep(-0.15, 0.3, nEro.fbm(x / 2300.0, z / 2300.0, 2));
        c.flat = flat;
        double roll = nHill.fbm(x / 460.0, z / 460.0, 3) * 0.5 + 0.5;
        double swell = nHill.fbm(x / 1100.0 + 400.0, z / 1100.0 - 250.0, 2) * 0.5 + 0.5;
        double hills = Noise.lerp(38.0, 3.0, flat) * roll * roll + Noise.lerp(18.0, 2.0, flat) * swell;

        // ranges rise well back from the ocean: a shore is never the foot of a mountain wall
        belt *= Noise.smoothstep(0.02, 0.3, e);
        c.belt = belt;
        double mountains = 0;
        if (belt > 0) {
            double rx = x + 120.0 * nRidge.fbm(x / 700.0 + 31.0, z / 700.0, 2), rz = z + 120.0 * nRidge.fbm(x / 700.0, z / 700.0 + 47.0, 2);
            // crests along the zero lines of the noise, with real valleys and passes between them
            double ridge = Math.max(0.0, 1.0 - 1.7 * Math.abs(nRidge.fbm(rx / 1250.0, rz / 1250.0, 4)));
            double tall = Math.max(0.35, 0.72 + 0.75 * nRidge.fbm(x / 1700.0 - 88.0, z / 1700.0 + 140.0, 2));
            // spurs and gullies, stronger the higher the flank
            double spur = 26.0 * ridge * nRidge.fbm(x / 210.0 + 613.0, z / 210.0 - 359.0, 3);
            mountains = belt * Math.max(0.0, 14.0 + 138.0 * ridge * ridge * tall + spur);
        }

        // plateaus: broad tablelands a ride up from the plain, with long flanks and a level top; never among the ranges
        double table = nPlateau.fbm(x / 1500.0, z / 1500.0, 2);
        double plateau = Noise.smoothstep(0.10, 0.30, table) * Noise.smoothstep(0.05, 0.16, e) * (1.0 - Noise.smoothstep(0.0, 0.25, belt));
        c.plateau = plateau;
        double lift = plateau * (24.0 + 10.0 * nPlateau.fbm(x / 4100.0 + 71.0, z / 4100.0 - 13.0, 1));
        hills *= 1.0 - 0.6 * plateau;

        double h = floor + coast * (hills + mountains + lift);
        // a little unevenness, a block or so, so long gentle slopes do not read as perfect stairs
        h += 1.1 * nDetail.fbm(x / 19.0 + 301.0, z / 19.0 - 77.0, 2) * Noise.smoothstep(0.004, 0.03, e);
        h = Math.max(h, SEA_TOP + 0.05);
        return h <= PEAK_KNEE ? h : PEAK_KNEE + (PEAK_LIMIT - PEAK_KNEE) * (1.0 - Math.exp(-(h - PEAK_KNEE) / (PEAK_LIMIT - PEAK_KNEE)));
    }

    /** True where an arrival can be raised: dry, inland, out of the high ranges, with land well beyond it on every side. */
    public boolean habitable(int x, int z, OblivionColumn scratch) {
        sample(x, z, scratch);
        return !scratch.sea && scratch.elevation >= 0.06 && scratch.belt < 0.3
                && landAround(x, z, 200) && landAround(x, z, 400);
    }

    private boolean landAround(int x, int z, int r) {
        int d = r * 7 / 10;
        return elevation(x + r, z) > 0 && elevation(x - r, z) > 0 && elevation(x, z + r) > 0 && elevation(x, z - r) > 0
                && elevation(x + d, z + d) > 0 && elevation(x - d, z - d) > 0 && elevation(x + d, z - d) > 0 && elevation(x - d, z + d) > 0;
    }
}
