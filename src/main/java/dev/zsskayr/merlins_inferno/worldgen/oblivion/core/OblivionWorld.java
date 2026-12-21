package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.concurrent.ConcurrentHashMap;

import dev.zsskayr.merlins_inferno.worldgen.GridCaches;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Oblivion's geography, as a pure function of the world seed and a block column: continents parted by oceans of lava,
 * mountain belts, plateaus, hills and plains, rivers of lava ({@link LavaRivers}), volcanoes and the biome on top. Derived from the Evergarden's core, but a world of its own: nothing here
 * feeds back into that dimension, and only its {@link Noise} is shared. No Minecraft types, so the same code can shape
 * chunks and draws the audit maps offline ({@code tools/oblivion/Preview.java}).
 *
 * <p>The surface is one height per column. Relief is only ever added on top of a valley floor that rises smoothly inland,
 * so the ground is continuous; anything three-dimensional belongs underground. Every biome shapes its own ground, through
 * weights that fade in and out, so no border is a step.
 *
 * <p>Everything under the surface is {@link OblivionCaves}. Thread-safe.
 */
public final class OblivionWorld {
    /** The lava ocean's {@code sea_level}; its highest lava block is {@link #SEA_TOP}. */
    public static final int SEA_LEVEL = 128, SEA_TOP = SEA_LEVEL - 1;
    public static final int MIN_Y = 0, WORLD_TOP = 320;
    /** Peaks bend toward this height instead of being cut off at it. */
    public static final double PEAK_LIMIT = 280.0;
    private static final double PEAK_KNEE = 225.0;
    /** The bed of the ocean's shelf never lies deeper than this. */
    public static final int BED_MIN = 82;
    /**
     * Past the shelf the bed falls away into the trench, down to this at the lowest; from {@link #SOUL_TOP} down what fills
     * it is Soul Lava. Rivers wider than {@link #GREAT_RIVER} are the great ones, with a biome of their own.
     */
    public static final int TRENCH_MIN = -50, SOUL_TOP = 78;
    public static final double GREAT_RIVER = 22.0;

    /** Width of a continent's noise, and how much of the field is land. The bias is what parts the continents. */
    public static final double CONTINENT_SCALE = 4200.0, LAND_BIAS = -0.08;

    public static final int VOLCANO_CELL = 2400;
    private static final int HEAP_CELL = 2700;

    private final long seed;
    private final Noise nCont, nWarp, nBelt, nRidge, nHill, nEro, nIsle, nPlateau, nDetail, nClimate, nGround;
    private final LavaRivers rivers;
    private final ConcurrentHashMap<Long, Volcano> volcanoes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, double[]> heaps = new ConcurrentHashMap<>();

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
        nClimate = new Noise(seed ^ 0x4F424C434C494DL);
        nGround = new Noise(seed ^ 0x4F424C47524E44L);
        rivers = new LavaRivers(seed, new LavaRivers.Ground() {
            @Override
            public double elevation(double x, double z) {
                return OblivionWorld.this.elevation(x, z);
            }

            @Override
            public double lowest(double x, double z) {
                // relief only ever adds to the valley floor: what can take from it is the small unevenness
                return floorY(OblivionWorld.this.elevation(x, z)) - 0.9;
            }

            @Override
            public double uplift(double x, double z) {
                double wx = warpX(x, z), wz = warpZ(x, z), belt = belt(wx, wz);
                if (belt <= 0) {
                    return 0;
                }
                double mainland = mainland(wx, wz), e = OblivionWorld.this.elevation(x, z, wx, wz, belt, mainland);
                return e <= 0 ? 0 : coast(e, cliff(x, z)) * mountains(x, z, belt * Noise.smoothstep(-0.02, 0.16, mainland) * Noise.smoothstep(0.02, 0.3, e));
            }

            @Override
            public boolean holdsLake(double x, double z, double radius, int level) {
                for (int i = 0; i < 24; i++) {
                    double r = radius * (i < 8 ? 0.5 : i < 16 ? 1.0 : 1.45), a = i * Math.PI / 4;
                    double px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r, e = OblivionWorld.this.elevation(px, pz), floor = floorY(e);
                    if (e < 0.03 || floor < level - 3 || floor > level + 12 || belt(warpX(px, pz), warpZ(px, pz)) > 0.1) {
                        return false;
                    }
                }
                return true;
            }
        });
    }

    public long seed() {
        return seed;
    }

    public LavaRivers rivers() {
        return rivers;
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

    /** Up to 1 along the middle of a trunk valley. */
    private double trunk(double wx, double wz) {
        return 1.0 - Math.abs(nBelt.fbm(wx / 3100.0 - 517.0, wz / 3100.0 + 263.0, 2));
    }

    private double elevation(double x, double z, double wx, double wz, double belt, double c) {
        double e = c + 0.30 * belt * Noise.smoothstep(-0.02, 0.2, c);
        // trunk valleys: long shallow troughs, where the rivers of a region will gather
        e -= 0.10 * Noise.smoothstep(0.78, 1.0, trunk(wx, wz)) * Noise.smoothstep(0.04, 0.22, c);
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

    // --------------------------------------------------------------------------------------------------------- sample

    private static final ThreadLocal<LavaRivers.RiverHit> HIT = ThreadLocal.withInitial(LavaRivers.RiverHit::new);

    /** Fills {@code c} for one block column. */
    public void sample(int x, int z, OblivionColumn c) {
        double wx = warpX(x, z), wz = warpZ(x, z);
        double belt = belt(wx, wz);
        double mainland = mainland(wx, wz);
        double e = elevation(x, z, wx, wz, belt, mainland);
        double floor = floorY(e);
        c.elevation = e;
        c.belt = 0;
        c.trench = 0;
        c.seabed = OblivionColumn.BED_PLAIN;
        c.bedRise = 0;
        c.plateau = 0;
        c.flat = 0;
        c.volcano = 0;
        c.activeVolcano = false;
        c.lava = OblivionColumn.LAVA_NONE;
        c.fluidTop = OblivionColumn.NO_FLUID;
        c.riverWidth = 0;
        c.cliff = cliff(x, z);
        c.humidity = nClimate.fbm(x / 3100.0 + 733.0, z / 3100.0 + 119.0, 2) * 1.5;
        c.heat = nClimate.fbm(x / 4300.0 - 211.0, z / 4300.0 + 407.0, 2) * 1.5;
        double volcanism = nClimate.fbm(x / 3000.0 + 1301.0, z / 3000.0 - 877.0, 2) * 1.5;
        LavaRivers.RiverHit hit = HIT.get();
        rivers.river(x, z, hit);
        double soul = 0, heap = 0, reef = 0;
        double shore = shore(x, z, e, c.cliff, volcanism, belt);
        double h;
        if (e < 0) {
            // off the beaches the shelf goes on sinking, to thirty or forty blocks, in banks with channels wandering between them
            double d = -e, out = Noise.smoothstep(0.05, 0.22, d);
            double banks = nDetail.fbm(x / 95.0, z / 95.0, 2);
            h = floor - 20.0 * out + (0.5 + 2.0 * Noise.smoothstep(0.0, 0.08, d) + 3.0 * out) * banks;
            h -= 5.0 * out * Noise.smoothstep(0.86, 0.97, 1.0 - Math.abs(nGround.fbm(x / 240.0 + 311.0, z / 240.0 - 97.0, 2)));
            h = Math.min(SEA_TOP - 0.4, h);
            if (out > 0.2 && 1.0 - Math.abs(nDetail.noise(x / 170.0 + 801.0, z / 170.0 - 455.0)) > 0.982 && nGround.fbm(x / 420.0 + 13.0, z / 420.0 + 91.0, 2) > 0.02) {
                // a crack in the bed, long and narrow, with magma in it
                h -= 1.5;
                c.seabed = OblivionColumn.BED_FISSURE;
            } else {
                // grave sand runs out from the beaches with its sandstone under and past it; the same stone caps the highest banks
                double ragged = 0.2 * nDetail.fbm(x / 29.0 - 140.0, z / 29.0 + 66.0, 2), sand = d < 0.16 ? seaSand(x, z, e, c.cliff, volcanism, belt) : 0;
                if (sand > 0.77 + 0.5 * ragged) {
                    c.seabed = OblivionColumn.BED_SAND;
                } else if (sand > 0.15 + ragged || out > 0.6 && banks + 0.4 * ragged > 0.4) {
                    c.seabed = OblivionColumn.BED_SANDSTONE;
                }
            }
            if (hit.edge < 0) {
                // a mouth keeps its channel a little way out, with the river's own cross-section
                h = Math.min(h, SEA_TOP - 1.0 - channel(hit));
            }
            c.trench = trench(x, z, e);
            if (c.trench > 0) {
                // the shelf ends in a wall, and the floor under it lies some hundred and fifty blocks below the lava
                // abyssal hills, with ridges of the deep rock standing out of them and canyons cut between
                double hills = nDetail.fbm(x / 170.0 - 63.0, z / 170.0 + 229.0, 3);
                double ridge = Noise.smoothstep(0.82, 0.97, 1.0 - Math.abs(nGround.fbm(x / 380.0 + 59.0, z / 380.0 - 733.0, 2)));
                double canyon = Noise.smoothstep(0.9, 0.975, 1.0 - Math.abs(nGround.fbm(x / 520.0 - 207.0, z / 520.0 + 415.0, 2))) * (1.0 - ridge);
                double deep = -12.0 - 12.0 * Noise.smoothstep(0.5, 0.85, d) + 9.0 * hills + 17.0 * ridge - 24.0 * canyon;
                h = Noise.lerp(h, deep, c.trench);
                if (c.trench < 1) {
                    // the wall goes down in terraces: wide treads and short, steep risers
                    double t = h / TERRACE, tread = Math.floor(t);
                    double stepped = (tread + Noise.smoothstep(0.7, 1.0, t - tread)) * TERRACE;
                    h = Noise.lerp(h, stepped, Noise.smoothstep(0.0, 0.15, c.trench) * (1.0 - Noise.smoothstep(0.85, 1.0, c.trench)));
                    c.seabed = OblivionColumn.BED_TERRACE;
                } else {
                    c.seabed = ridge > 0.72 ? OblivionColumn.BED_CARMITE : hills < -0.28 && canyon < 0.3 ? OblivionColumn.BED_SOUL : OblivionColumn.BED_PLAIN;
                    if (ridge < 0.5 && 1.0 - Math.abs(nDetail.noise(x / 150.0 - 317.0, z / 150.0 + 644.0)) > 0.978 && nGround.fbm(x / 380.0 - 91.0, z / 380.0 + 27.0, 2) > -0.1) {
                        // the cracks of the shelf run down here too, wider, and what glows in them is Soul Magma
                        h -= 1.5;
                        c.seabed = OblivionColumn.BED_SOUL_FISSURE;
                    }
                    h = fumarole(x, z, h, c);
                    h = carcass(x, z, h, c);
                }
            }
            reef = reef(x, z, e);
            if (reef > 0) {
                h = Math.max(h, Noise.lerp(h, SEA_TOP - 3.5 - 2.0 * nDetail.fbm(x / 23.0 + 57.0, z / 23.0 - 91.0, 2), reef));
                if (reef < 0.3) {
                    h = column(x, z, h, reef, c);
                }
            }
            h = Math.max(h, c.trench > 0 ? TRENCH_MIN : BED_MIN);
            c.lava = OblivionColumn.LAVA_OCEAN;
            c.fluidTop = SEA_TOP;
        } else {
            soul = Noise.smoothstep(0.83, 0.92, trunk(wx, wz)) * (1.0 - Noise.smoothstep(-0.05, 0.25, c.humidity))
                    * Noise.smoothstep(0.02, 0.07, e) * (1.0 - Noise.smoothstep(0.05, 0.3, belt));
            heap = e > 0.05 ? heap(x, z) : 0;
            h = land(x, z, e, floor, belt * Noise.smoothstep(-0.02, 0.16, mainland), volcanism, soul, heap, shore, hit, c);
        }
        h = volcano(x, z, h, c);
        c.height = h;
        c.top = (int) Math.floor(h);
        if (c.fluidTop <= c.top) {
            c.fluidTop = OblivionColumn.NO_FLUID;
            c.lava = OblivionColumn.LAVA_NONE;
            c.riverWidth = 0;
            c.trench = 0;
            c.seabed = OblivionColumn.BED_PLAIN;
            c.bedRise = 0;
        }
        c.biome = reef > 0.3 ? OblivionBiome.BASALT_DELTAS : biome(x, z, c, volcanism, soul, heap, shore, hit);
        if (c.lava == OblivionColumn.LAVA_OCEAN && reef <= 0.3) {
            // the ocean is its own country: the land's biomes reach out over it only along the coast
            boolean coast = c.biome == OblivionBiome.ASHEN_SHORE && e > -0.04 || c.biome == OblivionBiome.BASALT_DELTAS && e > -0.08;
            c.biome = c.trench > 0.5 ? OblivionBiome.SCALDING_DEEP : coast ? c.biome : OblivionBiome.MOLTEN_SEA;
        } else if (c.lava == OblivionColumn.LAVA_RIVER && c.riverWidth > GREAT_RIVER) {
            c.biome = OblivionBiome.PHLEGETHON;
        }
    }

    private static final double TERRACE = 10.0;
    private static final int COLUMN_CELL = 9, FUMAROLE_CELL = 96, CARCASS_CELL = 448;

    /** Sand of the Ashen Shores carried out under the lava: 0..1, to some ninety blocks off the widest beaches. */
    private double seaSand(int x, int z, double e, double cliff, double volcanism, double belt) {
        double where = Noise.smoothstep(-0.7, -0.5, nGround.fbm(x / 1500.0 - 811.0, z / 1500.0 + 367.0, 2))
                * (1.0 - Noise.smoothstep(0.25, 0.5, cliff)) * (1.0 - Noise.smoothstep(0.03, 0.11, volcanism)) * (1.0 - Noise.smoothstep(0.0, 0.15, belt));
        if (where <= 0) {
            return 0;
        }
        double dx = elevation(x + 6, z) - elevation(x - 6, z), dz = elevation(x, z + 6) - elevation(x, z - 6);
        double far = -e * 12.0 / Math.max(1.0e-5, Math.sqrt(dx * dx + dz * dz));
        double reach = 130.0 * where * (0.75 + 0.25 * nGround.fbm(x / 210.0 - 33.0, z / 210.0 + 705.0, 2));
        return 1.0 - Noise.smoothstep(0.2 * reach, reach, far);
    }

    /** Columns of basalt that stand up from the bed beside a reef, to a few blocks under the lava. */
    private double column(int x, int z, double h, double reef, OblivionColumn c) {
        int cx = Math.floorDiv(x, COLUMN_CELL), cz = Math.floorDiv(z, COLUMN_CELL);
        long hash = Noise.hash(seed, cx, cz, 601);
        if (Noise.unit(hash) >= 0.6 * Noise.smoothstep(0.03, 0.2, reef)) {
            return h;
        }
        double r = 1.3 + 1.2 * Noise.unit(Noise.hash(seed, cx, cz, 602));
        double px = cx * COLUMN_CELL + 2.5 + 4.0 * Noise.unit(Noise.hash(seed, cx, cz, 603)), pz = cz * COLUMN_CELL + 2.5 + 4.0 * Noise.unit(Noise.hash(seed, cx, cz, 604));
        double dist = Math.hypot(x + 0.5 - px, z + 0.5 - pz), top = SEA_TOP - 2.0 - 9.0 * Noise.unit(Noise.hash(seed, cx, cz, 605)) - 2.5 * dist;
        if (dist >= r || top <= h) {
            return h;
        }
        c.seabed = OblivionColumn.BED_COLUMN;
        c.bedRise = (int) Math.min(64.0, top - h) + 1;
        return top;
    }

    /** A vent on the trench's floor: a cone of basalt some twenty to forty blocks high with magma at its mouth. */
    private double fumarole(int x, int z, double h, OblivionColumn c) {
        int cx = Math.floorDiv(x, FUMAROLE_CELL), cz = Math.floorDiv(z, FUMAROLE_CELL);
        if (Noise.unit(Noise.hash(seed, cx, cz, 611)) >= 0.55) {
            return h;
        }
        double u = Noise.unit(Noise.hash(seed, cx, cz, 612)), r = 4.0 + 3.0 * u;
        double px = cx * FUMAROLE_CELL + 10.0 + 76.0 * Noise.unit(Noise.hash(seed, cx, cz, 613)), pz = cz * FUMAROLE_CELL + 10.0 + 76.0 * Noise.unit(Noise.hash(seed, cx, cz, 614));
        double dist = Math.hypot(x + 0.5 - px, z + 0.5 - pz);
        if (dist >= r) {
            return h;
        }
        double rise = (16.0 + 26.0 * Noise.unit(Noise.hash(seed, cx, cz, 615))) * Math.pow(1.0 - dist / r, 1.6);
        c.seabed = dist < 1.6 ? OblivionColumn.BED_VENT : OblivionColumn.BED_FUMAROLE;
        c.bedRise = (int) rise + 1;
        return h + rise;
    }

    /**
     * The bones of something vast on the trench's floor, rarely: a spine lying along the bed, a skull at one end of it, and
     * ribs standing up in pairs on either side, taller toward the middle.
     */
    private double carcass(int x, int z, double h, OblivionColumn c) {
        int cx = Math.floorDiv(x, CARCASS_CELL), cz = Math.floorDiv(z, CARCASS_CELL);
        if (Noise.unit(Noise.hash(seed, cx, cz, 621)) >= 0.4) {
            return h;
        }
        double px = cx * CARCASS_CELL + 64.0 + (CARCASS_CELL - 128.0) * Noise.unit(Noise.hash(seed, cx, cz, 622));
        double pz = cz * CARCASS_CELL + 64.0 + (CARCASS_CELL - 128.0) * Noise.unit(Noise.hash(seed, cx, cz, 623));
        double dx = x + 0.5 - px, dz = z + 0.5 - pz;
        if (Math.abs(dx) > 56 || Math.abs(dz) > 56) {
            return h;
        }
        double angle = 2 * Math.PI * Noise.unit(Noise.hash(seed, cx, cz, 624)), length = 44.0 + 44.0 * Noise.unit(Noise.hash(seed, cx, cz, 625));
        double a = dx * Math.cos(angle) + dz * Math.sin(angle), b = Math.abs(dz * Math.cos(angle) - dx * Math.sin(angle)), half = length / 2;
        if (Math.abs(a) > half + 6) {
            return h;
        }
        double belly = Math.sin(Math.PI * Math.max(0.0, Math.min(1.0, (a + half) / length))), rise = 0;
        if (a > half - 1 && Math.hypot(a - half - 2, b) < 4.2) {
            rise = 3.0 + 3.0 * (1.0 - Math.hypot(a - half - 2, b) / 4.2); // the skull
        } else if (Math.abs(a) <= half && b < 1.3) {
            rise = 2.0; // the spine
        } else if (Math.abs(a) < half - 5 && Math.abs(a - 6.0 * Math.round(a / 6.0)) < 1.0) {
            double reach = 4.0 + 6.0 * belly;
            rise = b > reach - 1.0 && b < reach + 1.0 ? 5.0 + 11.0 * belly : b < reach ? 1.0 : 0.0; // a rib: along the bed, then up
        }
        if (rise <= 0) {
            return h;
        }
        c.seabed = OblivionColumn.BED_BONE;
        c.bedRise = (int) rise + 1;
        return h + rise;
    }

    /** 0..1: where the ocean's shelf gives way to the trench, far out: only the heart of a wide ocean has one. */
    private double trench(int x, int z, double e) {
        return Noise.smoothstep(0.42, 0.56, -e + 0.035 * nGround.fbm(x / 210.0 + 77.0, z / 210.0 - 415.0, 2));
    }

    /**
     * 0..1: the reefs, veins of basalt that cross the open ocean here and there. The bed rises along them to a few blocks
     * under the lava, shallow enough for the columns of the Basalt Deltas to stand out of it; it never comes out itself.
     */
    private double reef(int x, int z, double e) {
        double off = Noise.smoothstep(0.05, 0.12, -e);
        if (off <= 0) {
            return 0;
        }
        double where = Noise.smoothstep(0.12, 0.3, nGround.fbm(x / 1900.0 + 907.0, z / 1900.0 - 613.0, 2));
        if (where <= 0) {
            return 0;
        }
        double vein = 1.0 - Math.abs(nGround.fbm(x / 640.0 - 271.0, z / 640.0 + 149.0, 3));
        // broken along its length into shoals with lava to sail through between them
        double broken = 0.5 + 0.5 * nGround.fbm(x / 130.0 + 33.0, z / 130.0 + 407.0, 2);
        return off * where * Noise.smoothstep(0.9, 0.98, vein + 0.1 * (broken - 0.5)) * Noise.smoothstep(0.25, 0.5, broken);
    }

    /** The continental field past which no Ashen Shore is looked for, and the blocks of sand of the narrowest and the widest. */
    private static final double SHORE_REACH = 0.05;
    private static final double SHORE_NARROW = 15.0, SHORE_WIDE = 60.0;

    /**
     * 0..1: the Ashen Shores, beaches of grave sand along some stretches of the gentle coasts and a little way out under the
     * lava. Never under a cliff, on a volcanic coast or at the foot of a range; long stretches of coast have none.
     */
    private double shore(int x, int z, double e, double cliff, double volcanism, double belt) {
        if (e > SHORE_REACH || e < -0.02) {
            return 0;
        }
        double where = Noise.smoothstep(-0.7, -0.5, nGround.fbm(x / 1500.0 - 811.0, z / 1500.0 + 367.0, 2))
                * (1.0 - Noise.smoothstep(0.25, 0.5, cliff)) * (1.0 - Noise.smoothstep(0.03, 0.11, volcanism)) * (1.0 - Noise.smoothstep(0.0, 0.15, belt));
        if (where <= 0) {
            return 0;
        }
        // blocks to the lava, from how fast the field climbs here
        double dx = elevation(x + 6, z) - elevation(x - 6, z), dz = elevation(x, z + 6) - elevation(x, z - 6);
        double far = e * 12.0 / Math.max(1.0e-5, Math.sqrt(dx * dx + dz * dz));
        // a beach thins out to nothing toward its ends
        double out = 14.0 * where;
        if (far < 0) {
            return 1.0 - Noise.smoothstep(0.4 * out, out, -far);
        }
        // narrow in places and wide in the bays, with a ragged inland edge
        double wide = Noise.smoothstep(-0.35, 0.35, nGround.fbm(x / 330.0 + 149.0, z / 330.0 - 523.0, 2));
        double reach = where * Noise.lerp(SHORE_NARROW, SHORE_WIDE, wide) * (1.0 + 0.18 * nDetail.fbm(x / 41.0 + 615.0, z / 41.0 - 88.0, 2));
        return (1.0 - Noise.smoothstep(0.75 * reach, reach, far)) * (1.0 - Noise.smoothstep(0.7 * SHORE_REACH, SHORE_REACH, e));
    }

    /** Depth of a channel below its lip: a rounded bed, deeper the wider the river. */
    private static double channel(LavaRivers.RiverHit hit) {
        double in = Math.min(1.0, -hit.edge / (hit.width * 0.5));
        return Math.min(9.0, 0.8 + hit.width * 0.08) * in * (2.0 - in);
    }

    private double cliff(double x, double z) {
        return Noise.smoothstep(0.3, 0.5, nEro.fbm(x / 1500.0 - 301.0, z / 1500.0 + 77.0, 2));
    }

    /** 0..1: how far the relief has grown in behind the shore. */
    private static double coast(double e, double cliff) {
        return Noise.smoothstep(0.0, Noise.lerp(0.12, 0.025, cliff), e);
    }

    /** Blocks of range over the valley floor, for a belt of this strength. */
    private double mountains(double x, double z, double belt) {
        if (belt <= 0) {
            return 0;
        }
        double rx = x + 120.0 * nRidge.fbm(x / 700.0 + 31.0, z / 700.0, 2), rz = z + 120.0 * nRidge.fbm(x / 700.0, z / 700.0 + 47.0, 2);
        // crests along the zero lines of the noise, with real valleys and passes between them
        double ridge = Math.max(0.0, 1.0 - 1.7 * Math.abs(nRidge.fbm(rx / 1250.0, rz / 1250.0, 4)));
        double tall = Math.max(0.35, 0.72 + 0.75 * nRidge.fbm(x / 1700.0 - 88.0, z / 1700.0 + 140.0, 2));
        // spurs and gullies, stronger the higher the flank
        double spur = 26.0 * ridge * nRidge.fbm(x / 210.0 + 613.0, z / 210.0 - 359.0, 3);
        return belt * Math.max(0.0, 14.0 + 138.0 * ridge * ridge * tall + spur);
    }

    private double land(int x, int z, double e, double floor, double belt, double volcanism, double soul, double heap, double shore,
            LavaRivers.RiverHit hit, OblivionColumn c) {
        // relief grows in over a wide strip behind the shore; only the rarer cliff coasts keep it close
        double coast = coast(e, c.cliff);
        double flat = Noise.smoothstep(-0.15, 0.3, nEro.fbm(x / 2300.0, z / 2300.0, 2));
        c.flat = flat;
        double roll = nHill.fbm(x / 460.0, z / 460.0, 3) * 0.5 + 0.5;
        double swell = nHill.fbm(x / 1100.0 + 400.0, z / 1100.0 - 250.0, 2) * 0.5 + 0.5;
        double hills = Noise.lerp(38.0, 3.0, flat) * roll * roll + Noise.lerp(18.0, 2.0, flat) * swell;

        // ranges rise well back from the ocean: a shore is never the foot of a mountain wall
        belt *= Noise.smoothstep(0.02, 0.3, e);
        c.belt = belt;
        double mountains = mountains(x, z, belt);

        // plateaus: broad tablelands a ride up from the plain, with long flanks and a level top; never among the ranges
        double table = nPlateau.fbm(x / 1500.0, z / 1500.0, 2);
        double plateau = Noise.smoothstep(0.10, 0.30, table) * Noise.smoothstep(0.05, 0.16, e) * (1.0 - Noise.smoothstep(0.0, 0.25, belt))
                * (1.0 - soul);
        c.plateau = plateau;
        double lift = plateau * (24.0 + 10.0 * nPlateau.fbm(x / 4100.0 + 71.0, z / 4100.0 - 13.0, 1));
        // a soul valley lies sunk between the hills around it
        hills *= (1.0 - 0.6 * plateau) * (1.0 - 0.7 * soul);
        hills += biomeRelief(x, z, e, belt, volcanism, soul, heap, c);

        double h = floor + coast * (hills * (0.3 + 0.7 * hit.open) + mountains * hit.open + lift);
        // a little unevenness, a block or so, so long gentle slopes do not read as perfect stairs
        h += 1.1 * nDetail.fbm(x / 19.0 + 301.0, z / 19.0 - 77.0, 2) * Noise.smoothstep(0.004, 0.03, e);
        if (shore > 0) {
            // a beach: the sand climbs a few blocks from the lava in low ripples that lie along the shore
            double ripple = 1.0 - Math.abs(nGround.fbm(x / 26.0 + 77.0, z / 26.0 - 431.0, 2));
            double beach = SEA_TOP + 0.3 + 2.7 * Noise.smoothstep(0.0, 0.036, e) + 2.2 * Noise.smoothstep(0.0, 0.012, e) + 0.9 * ripple * ripple;
            h = Noise.lerp(h, Math.min(h, beach), Noise.smoothstep(0.0, 0.5, shore));
        }
        h = Math.max(h, SEA_TOP + 0.05);
        if (h > PEAK_KNEE) {
            h = PEAK_KNEE + (PEAK_LIMIT - PEAK_KNEE) * (1.0 - Math.exp(-(h - PEAK_KNEE) / (PEAK_LIMIT - PEAK_KNEE)));
        }

        if (hit.edge >= 0) {
            h = rivers.valleyGround(x, z, h, e, hit);
        } else {
            // toward the coast a river comes down to the ocean in single steps
            int level = Math.min(hit.level, SEA_TOP + (int) (e * 400.0));
            h = level - 0.6 - channel(hit);
            c.lava = OblivionColumn.LAVA_RIVER;
            c.riverWidth = hit.width;
            c.fluidTop = level;
        }
        return rivers.lake(x, z, e, floor, h, hit.hold, c);
    }

    /** What each biome's country adds to the hills, in blocks and never below 0. The weights fade, so the borders do not show. */
    private double biomeRelief(int x, int z, double e, double belt, double volcanism, double soul, double heap, OblivionColumn c) {
        double low = 1.0 - Noise.smoothstep(0.05, 0.4, belt);
        double wet = Noise.smoothstep(0.04, 0.32, c.humidity) * low * (1.0 - soul);
        double hot = Noise.smoothstep(0.03, 0.29, c.heat);
        double basalt = basalt(e, volcanism);
        double dry = low * (1.0 - wet) * (1.0 - soul) * (1.0 - basalt);
        double relief = 0;
        if (dry > 0) {
            // Blighthollow: long, low drifts of ash, all lying the same way across the plain
            double drift = 1.0 - Math.abs(nGround.fbm((x + 0.35 * z) / 85.0, (z - 0.35 * x) / 270.0, 2));
            relief += dry * 3.2 * drift * drift;
            // Nether Wastes: dry knolls
            relief += dry * hot * 7.0 * Math.max(0.0, nGround.fbm(x / 150.0 + 91.0, z / 150.0 - 33.0, 3) + 0.15);
        }
        if (wet > 0) {
            // Haunted Forest: knolls and hollows under the trees
            relief += wet * (1.0 - hot) * 9.0 * Math.max(0.0, 0.5 + 0.5 * nGround.fbm(x / 120.0 - 57.0, z / 120.0 + 203.0, 3));
            // Crimson Forest: low tables with broad flanks
            relief += wet * hot * 17.0 * Noise.smoothstep(-0.05, 0.22, nGround.fbm(x / 520.0 + 17.0, z / 520.0 + 61.0, 3));
        }
        if (soul > 0) {
            // Soul Sand Valley: dunes on the valley floor
            double dune = 1.0 - Math.abs(nGround.fbm((x - 0.5 * z) / 60.0 + 401.0, (z + 0.5 * x) / 150.0, 2));
            relief += soul * 4.0 * dune * dune;
        }
        if (basalt > 0) {
            // Basalt Deltas: broken shelves, three blocks to the step
            double rock = 11.0 * Math.max(0.0, nGround.fbm(x / 75.0 + 511.0, z / 75.0 - 129.0, 3) + 0.2) / 3.0;
            double step = Math.floor(rock);
            relief += basalt * 3.0 * (step + Noise.smoothstep(0.55, 1.0, rock - step));
        }
        if (belt > 0) {
            // Dreadspire Hills: worn ribs of rock across the slopes
            double rib = 1.0 - Math.abs(nGround.fbm(x / 95.0 - 301.0, z / 95.0 + 77.0, 3));
            relief += Noise.smoothstep(0.05, 0.4, belt) * 11.0 * rib * rib * rib;
        }
        if (heap > 0) {
            // Carnal Heap: swollen, rounded mounds
            double lump = Noise.smoothstep(-0.35, 0.45, nGround.fbm(x / 48.0 + 777.0, z / 48.0 - 222.0, 1));
            relief += Noise.smoothstep(0.0, 0.35, heap) * 10.0 * lump;
        }
        return relief;
    }

    /** 0..1: the volcanic coast, where Basalt Deltas lie. */
    private static double basalt(double e, double volcanism) {
        return Noise.smoothstep(0.0, 0.22, volcanism) * (1.0 - Noise.smoothstep(0.05, 0.12, e)) * Noise.smoothstep(0.0, 0.01, e);
    }

    // --------------------------------------------------------------------------------------------------------- biomes

    private OblivionBiome biome(int x, int z, OblivionColumn c, double volcanism, double soul, double heap, double shore, LavaRivers.RiverHit hit) {
        // the borders are ragged: the same fields that shape the ground, shaken a little
        double ragged = nDetail.fbm(x / 47.0 - 377.0, z / 47.0 + 812.0, 3);
        double humidity = c.humidity + 0.07 * ragged, heat = c.heat + 0.07 * ragged;
        if (heap > 0.02) {
            return OblivionBiome.CARNAL_HEAP;
        }
        if (c.volcano > 0.12 + 0.1 * ragged) {
            return OblivionBiome.BASALT_DELTAS;
        }
        if (c.belt + 0.08 * ragged > 0.34) {
            return OblivionBiome.DREADSPIRE_HILLS;
        }
        // the volcanic coasts, out over the ocean beside them, and the mouths of the great rivers
        double e = c.elevation;
        if (volcanism + 0.1 * ragged > 0.11 && e < 0.085 + 0.02 * ragged
                || hit.width > 22.0 && hit.edge < 150.0 + 60.0 * ragged && Math.abs(e) < 0.05 && volcanism > -0.3) {
            return OblivionBiome.BASALT_DELTAS;
        }
        if (shore > 0.5 && c.volcano <= 0) {
            return OblivionBiome.ASHEN_SHORE;
        }
        if (soul + 0.2 * ragged > 0.5) {
            return OblivionBiome.SOUL_SAND_VALLEY;
        }
        if (humidity > 0.16) {
            if (c.volcano > 0) {
                // no wood on a volcano's skirt, where it would ring the basalt like a beach: a beach by the ocean, basalt inland
                return e < SHORE_REACH && c.height < SEA_TOP + 6.5 ? OblivionBiome.ASHEN_SHORE : OblivionBiome.BASALT_DELTAS;
            }
            return heat > 0.15 ? OblivionBiome.CRIMSON_FOREST : OblivionBiome.HAUNTED_FOREST;
        }
        return heat > 0.2 && humidity < -0.02 ? OblivionBiome.NETHER_WASTES : OblivionBiome.BLIGHTHOLLOW;
    }

    private static final double[] NO_HEAP = new double[0];

    /** 0..1: how deep inside a Carnal Heap this column is. Heaps are rare pockets, one to a cell at most, well inland. */
    private double heap(int x, int z) {
        int hx = Math.floorDiv(x, HEAP_CELL), hz = Math.floorDiv(z, HEAP_CELL);
        double best = 0;
        for (int j = hz - 1; j <= hz + 1; j++) {
            for (int i = hx - 1; i <= hx + 1; i++) {
                double[] p = heapCell(i, j);
                if (p.length == 0 || Math.abs(x - p[0]) > p[2] * 1.4 || Math.abs(z - p[1]) > p[2] * 1.4) {
                    continue;
                }
                double ragged = 1.0 + 0.28 * nDetail.fbm(x / 130.0 - 37.0, z / 130.0 + 81.0, 2);
                best = Math.max(best, 1.0 - Math.hypot(x - p[0], z - p[1]) * ragged / p[2]);
            }
        }
        return best;
    }

    private double[] heapCell(int hx, int hz) {
        long k = GridCaches.key(hx, hz);
        double[] p = heaps.get(k);
        if (p == null) {
            GridCaches.trim(heaps, 4096, k);
            p = heaps.computeIfAbsent(k, kk -> {
                if (Noise.unit(Noise.hash(seed, hx, hz, 31)) > 0.6) {
                    return NO_HEAP;
                }
                double x = (hx + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, hx, hz, 32))) * HEAP_CELL;
                double z = (hz + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, hx, hz, 33))) * HEAP_CELL;
                if (elevation(x, z) < 0.14 || belt(warpX(x, z), warpZ(x, z)) > 0.1) {
                    return NO_HEAP;
                }
                return new double[] {x, z, 230.0 + 190.0 * Noise.unit(Noise.hash(seed, hx, hz, 34))};
            });
        }
        return p;
    }

    // ------------------------------------------------------------------------------------------------------ volcanoes

    /** A cone: its centre, reach, foot and rim heights, crater radius, and whether lava stands in the crater. */
    public record Volcano(double x, double z, double radius, double base, double peak, double crater, boolean active) {
    }

    /** Volcanoes alone stand over the ranges ({@link #PEAK_LIMIT}): their rims come this close to the top of the world. */
    public static final double VOLCANO_LIMIT = WORLD_TOP - 8.0;

    private static final Volcano NO_VOLCANO = new Volcano(0, 0, 0, 0, 0, 0, false);

    /** The volcano of a {@link #VOLCANO_CELL}-block cell, or null. */
    public Volcano volcanoOf(int vx, int vz) {
        long k = GridCaches.key(vx, vz);
        Volcano v = volcanoes.get(k);
        if (v == null) {
            GridCaches.trim(volcanoes, 4096, k);
            v = volcanoes.computeIfAbsent(k, kk -> buildVolcano(vx, vz));
        }
        return v == NO_VOLCANO ? null : v;
    }

    private Volcano buildVolcano(int vx, int vz) {
        if (Noise.unit(Noise.hash(seed, vx, vz, 2)) > 0.55) {
            return NO_VOLCANO;
        }
        // wider and taller than the Evergarden's (200 to 390 across the flank, 85 to 195 high)
        double radius = 300.0 + 220.0 * Noise.unit(Noise.hash(seed, vx, vz, 5));
        LavaRivers.RiverHit hit = new LavaRivers.RiverHit();
        // land first; only when a cell offers none, and then rarely, an island on the ocean's shelf
        boolean island = Noise.unit(Noise.hash(seed, vx, vz, 9)) < 0.3;
        for (int attempt = 0; attempt < 20; attempt++) {
            double x = (vx + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, vx * 20L + attempt, vz, 3))) * VOLCANO_CELL;
            double z = (vz + 0.2 + 0.6 * Noise.unit(Noise.hash(seed, vx, vz * 20L + attempt, 4))) * VOLCANO_CELL;
            double e = elevation(x, z);
            // lone cones that can be told from afar, never lost among the ranges
            boolean ocean = attempt >= 14;
            if (ocean ? !island || e < -0.4 || e > -0.05 : e < 0.03 || e > 0.45 || belt(warpX(x, z), warpZ(x, z)) > 0.2) {
                continue;
            }
            rivers.river(x, z, hit);
            if (hit.edge < radius + 25.0) {
                continue; // rivers keep their valleys
            }
            double base = e < 0 ? floorY(e) : floorY(e) + 2.0;
            double peak = Math.min(VOLCANO_LIMIT, Math.max(base, SEA_TOP + 1.0) + 140.0 + 60.0 * Noise.unit(Noise.hash(seed, vx, vz, 6)));
            double crater = radius * (0.11 + 0.06 * Noise.unit(Noise.hash(seed, vx, vz, 7)));
            return new Volcano(x, z, radius, base, peak, crater, Noise.unit(Noise.hash(seed, vx, vz, 8)) < 0.5);
        }
        return NO_VOLCANO;
    }

    private double volcano(int x, int z, double h, OblivionColumn c) {
        int vx = Math.floorDiv(x, VOLCANO_CELL), vz = Math.floorDiv(z, VOLCANO_CELL);
        for (int j = vz - 1; j <= vz + 1; j++) {
            for (int i = vx - 1; i <= vx + 1; i++) {
                Volcano v = volcanoOf(i, j);
                if (v == null || Math.abs(x - v.x) > v.radius * 1.2 || Math.abs(z - v.z) > v.radius * 1.2) {
                    continue;
                }
                double d = Math.hypot(x - v.x, z - v.z) * (1.0 + 0.16 * nDetail.fbm(x / 130.0 + 71.0, z / 130.0 - 19.0, 2));
                if (d >= v.radius) {
                    continue;
                }
                double rim = 1.0 - v.crater / v.radius, t = 1.0 - d / v.radius, up = Math.min(t, rim) / rim;
                // a foot that already climbs, then a flank that steepens to some 45 degrees under the rim
                double cone = v.base + (v.peak - v.base) * (0.35 * up + 0.65 * up * up * up);
                // gullies down the flanks, none at the rim or the foot
                cone -= 20.0 * up * (1.0 - up) * Math.max(0.0, nDetail.fbm(x / 60.0 + 19.0, z / 60.0 - 43.0, 2));
                boolean crater = d < v.crater;
                if (crater) {
                    double in = 1.0 - d / v.crater;
                    cone -= Math.min(34.0, v.crater * 0.7) * in * (2.0 - in);
                }
                if (cone <= h && !crater) {
                    continue;
                }
                h = Math.max(h, cone);
                c.volcano = Math.max(c.volcano, Math.min(1.0, t * 1.6));
                c.activeVolcano |= v.active;
                if (crater && v.active) {
                    int level = (int) Math.floor(v.peak) - 9;
                    if (Math.floor(h) < level) {
                        c.fluidTop = level;
                        c.lava = OblivionColumn.LAVA_CRATER;
                        c.riverWidth = 0;
                    }
                }
            }
        }
        return h;
    }

    // ------------------------------------------------------------------------------------------------------- arrivals

    /** True where an arrival can be raised: dry, inland, out of the high ranges, with land well beyond it on every side. */
    public boolean habitable(int x, int z, OblivionColumn scratch) {
        sample(x, z, scratch);
        return scratch.lava == OblivionColumn.LAVA_NONE && scratch.elevation >= 0.06 && scratch.belt < 0.3 && scratch.volcano == 0
                && landAround(x, z, 200) && landAround(x, z, 400);
    }

    private boolean landAround(int x, int z, int r) {
        int d = r * 7 / 10;
        return elevation(x + r, z) > 0 && elevation(x - r, z) > 0 && elevation(x, z + r) > 0 && elevation(x, z - r) > 0
                && elevation(x + d, z + d) > 0 && elevation(x - d, z - d) > 0 && elevation(x + d, z - d) > 0 && elevation(x - d, z + d) > 0;
    }
}
