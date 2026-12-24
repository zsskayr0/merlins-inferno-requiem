package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * Where the wild flora of the Evergarden grows. Its plants come in colonies, dense in the middle and thin at a ragged rim, and take
 * the place of the grass there. Immutable, shared by every thread.
 */
public final class WildFlora {
    /** Named as the species of the blocks. */
    public enum Plant {
        WILD_DAISIES, FOXGLOVE, WILD_LAVENDER, MARSH_IRIS, SNOWDROP, BRIAR_ROSE, CROWN, BROAD, UNFURLING, LEANING,
        CATTAIL, PLUME_REED, SOFT_RUSH, ROUND, SPREADING, TWIGGY, BLOSSOMING,
        RIBBON, WATER_FEATHER, TALL_RIBBON, IN_BLOOM, PADS, BUDDING, GLOOM_LILY, GLOOM_PADS, VESTRA_LILY, VESTRA_PADS
    }

    /**
     * Ground a colony takes to: any soil, soil away from trunks, soil near them, the bank, water one block deep by the bank;
     * and in the {@link #STREAMS}, the bed and the surface.
     */
    enum On { SOIL, OPEN, SHADE, SHORE, WATER, BED, SURFACE }

    /**
     * What a chunk grows, at {@code z * 16 + x}. Null where nothing does.
     *
     * @param land on its land
     * @param water in its shallow water
     * @param bed under water, where no reed stands
     * @param surface afloat on shallow water, where no reed stands
     * @param stream the land whose river, lake or pool a column lies in, null outside {@link #STREAMS}
     * @param stand whether it lies in the thick of the reeds there
     * @param seagrass whether vanilla's grows on it: in the rivers that cross no such land
     */
    public record Growth(Plant[] land, Plant[] water, Plant[] bed, Plant[] surface, EvergardenBiome[] stream, boolean[] stand, boolean[] seagrass) {
        private Growth() {
            this(new Plant[256], new Plant[256], new Plant[256], new Plant[256], new EvergardenBiome[256], new boolean[256], new boolean[256]);
        }
    }

    /**
     * @param share of the ground it takes to that carries it
     * @param radius of a colony, in blocks
     * @param dense share of the ground that carries it in the middle of a colony
     * @param band how many times longer than wide a colony is
     * @param trunk how many times likelier it is by a trunk
     * @param woods share of the biome's ground that lies by a trunk
     */
    record Colony(On on, double share, double radius, double dense, double band, double trunk, double woods, Plant... plants) {
        Colony(On on, double share, double radius, double dense, Plant... plants) {
            this(on, share, radius, dense, 1, 1, 0, plants);
        }
        static Colony shrubs(double share, double radius, double dense, double trunk, double woods, Plant plant) {
            return new Colony(On.SOIL, share, radius, dense, 1, trunk, woods, plant);
        }
    }

    // A plant named more than once is so many times commoner.
    static final Map<EvergardenBiome, List<Colony>> RULES = new EnumMap<>(Map.of(
            EvergardenBiome.EVERSPRING, List.of(
                    new Colony(On.OPEN, .04, 7, .62, Plant.WILD_DAISIES),
                    Colony.shrubs(.012, 2.6, .16, 2.2, .13, Plant.BLOSSOMING),
                    new Colony(On.OPEN, .005, 3.5, .60, Plant.WILD_LAVENDER)),
            EvergardenBiome.EMERALD_GROVE, List.of(
                    new Colony(On.SOIL, .16, 11, .74, Plant.CROWN, Plant.CROWN, Plant.BROAD, Plant.BROAD, Plant.LEANING, Plant.UNFURLING),
                    new Colony(On.OPEN, .013, 3, .55, Plant.FOXGLOVE),
                    Colony.shrubs(.012, 2.6, .16, 2.2, .12, Plant.ROUND)),
            EvergardenBiome.BLACKBRIAR_FOREST, List.of(
                    new Colony(On.SOIL, .026, 4, .58, Plant.BRIAR_ROSE),
                    Colony.shrubs(.012, 3, .18, 2.2, .75, Plant.TWIGGY),
                    // its rivers are lined like Drownveil's
                    new Colony(On.WATER, .34, 7, .72, Plant.CATTAIL, Plant.CATTAIL, Plant.CATTAIL, Plant.PLUME_REED, Plant.PLUME_REED),
                    new Colony(On.SHORE, .09, 4, .52, Plant.MARSH_IRIS),
                    new Colony(On.SHORE, .13, 5, .50, Plant.SOFT_RUSH)),
            EvergardenBiome.RUNIC_HIGHLANDS, List.of(
                    new Colony(On.OPEN, .045, 6, .68, 2.6, 1, 0, Plant.WILD_LAVENDER),
                    Colony.shrubs(.01, 3, .16, 1.5, .09, Plant.SPREADING)),
            EvergardenBiome.FROSTPINE_WOODS, List.of(
                    new Colony(On.SOIL, .011, 2.4, .55, Plant.SNOWDROP),
                    new Colony(On.SOIL, .003, 2.4, .14, Plant.TWIGGY)),
            EvergardenBiome.DROWNVEIL, List.of(
                    new Colony(On.WATER, .34, 7, .72, Plant.CATTAIL, Plant.CATTAIL, Plant.CATTAIL, Plant.PLUME_REED, Plant.PLUME_REED),
                    new Colony(On.SHORE, .09, 4, .52, Plant.MARSH_IRIS),
                    new Colony(On.SHORE, .13, 5, .50, Plant.SOFT_RUSH),
                    // its only water is the rivers that cross it
                    new Colony(On.SOIL, .03, 5, .45, Plant.SOFT_RUSH)),
            EvergardenBiome.GLOOMMIRE, List.of(
                    new Colony(On.SHORE, .16, 5, .55, Plant.SOFT_RUSH),
                    new Colony(On.WATER, .08, 4, .45, Plant.CATTAIL),
                    new Colony(On.SOIL, .009, 3, .15, Plant.TWIGGY)),
            EvergardenBiome.AMBERWOOD, List.of(
                    Colony.shrubs(.016, 3.4, .20, 2.2, .8, Plant.ROUND),
                    new Colony(On.SHADE, .008, 2.8, .45, Plant.LEANING)),
            EvergardenBiome.SPOREBLOOM, List.of(
                    new Colony(On.SHADE, .005, 2.4, .40, Plant.UNFURLING)),
            EvergardenBiome.RIVER, List.of(
                    new Colony(On.WATER, .20, 6, .66, Plant.CATTAIL, Plant.CATTAIL, Plant.CATTAIL, Plant.PLUME_REED, Plant.PLUME_REED),
                    new Colony(On.SHORE, .05, 3.5, .46, Plant.MARSH_IRIS),
                    new Colony(On.SHORE, .08, 4, .46, Plant.SOFT_RUSH))));

    /**
     * How the rivers and lakes that cross a land look, and Gloommire's own pools.
     *
     * @param bed of {@link RiverBed}, most of it
     * @param other the rest of it, where a noise from -1 to 1 passes {@code much}
     * @param bank whether the bed close to land is always the other one
     */
    record Stream(byte bed, byte other, double much, boolean bank, List<Colony> plants) {
        Stream(byte bed, byte other, double much, boolean bank, Colony... plants) {
            this(bed, other, much, bank, List.of(plants));
        }
    }

    private static final Stream MILD = new Stream(RiverBed.PEBBLES, RiverBed.MOSSY, .32, true,
            new Colony(On.BED, .27, 5, .62, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.RIBBON, Plant.RIBBON, Plant.WATER_FEATHER),
            new Colony(On.SURFACE, .10, 3.4, .48, Plant.PADS, Plant.PADS, Plant.IN_BLOOM, Plant.BUDDING));
    /** The moor of Drownveil and the forest beside it. */
    private static final Stream WILD = new Stream(RiverBed.PEBBLES, RiverBed.MOSSY, 0, true,
            new Colony(On.BED, .34, 6, .66, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.RIBBON),
            new Colony(On.SURFACE, .14, 4, .50, Plant.PADS, Plant.PADS, Plant.PADS, Plant.PADS, Plant.PADS, Plant.PADS, Plant.PADS, Plant.BUDDING));
    private static final Stream COLD = new Stream(RiverBed.PEBBLES, RiverBed.PEBBLES, 1, false, new Colony(On.BED, .05, 3, .35, Plant.RIBBON));
    static final Map<EvergardenBiome, Stream> STREAMS = new EnumMap<>(Map.of(
            EvergardenBiome.EVERSPRING, MILD, EvergardenBiome.EMERALD_GROVE, MILD, EvergardenBiome.AMBERWOOD, MILD,
            EvergardenBiome.GLOOMMIRE, new Stream(RiverBed.MURKY, RiverBed.MUD, .08, false,
                    new Colony(On.BED, .36, 6, .66, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.RIBBON, Plant.WATER_FEATHER),
                    new Colony(On.SURFACE, .30, 5, .62, Plant.GLOOM_PADS, Plant.GLOOM_PADS, Plant.GLOOM_PADS, Plant.GLOOM_LILY)),
            EvergardenBiome.VESTRA, new Stream(RiverBed.PALE, RiverBed.SAND, .1, false,
                    new Colony(On.BED, .26, 5, .58, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.TALL_RIBBON, Plant.RIBBON),
                    new Colony(On.SURFACE, .15, 4, .50, Plant.VESTRA_PADS, Plant.VESTRA_PADS, Plant.VESTRA_LILY)),
            EvergardenBiome.DROWNVEIL, WILD, EvergardenBiome.BLACKBRIAR_FOREST, WILD,
            EvergardenBiome.SPOREBLOOM, new Stream(RiverBed.PEBBLES, RiverBed.MOSSY, .15, true,
                    new Colony(On.BED, .26, 5, .60, Plant.WATER_FEATHER, Plant.WATER_FEATHER, Plant.WATER_FEATHER, Plant.RIBBON),
                    new Colony(On.SURFACE, .13, 3.6, .50, Plant.PADS, Plant.PADS, Plant.IN_BLOOM, Plant.BUDDING)),
            EvergardenBiome.RUNIC_HIGHLANDS, COLD, EvergardenBiome.FROSTPINE_WOODS, COLD));
    /** The biomes whose rivers follow the river's rule. Drownveil, Blackbriar and Gloommire bring their own, the others leave theirs bare. */
    private static final Set<EvergardenBiome> RIVERSIDE = EnumSet.of(EvergardenBiome.EVERSPRING, EvergardenBiome.EMERALD_GROVE, EvergardenBiome.AMBERWOOD);
    private static final Plant[] FERNS = {Plant.CROWN, Plant.BROAD, Plant.LEANING};
    private static final EvergardenBiome[] BIOMES = EvergardenBiome.values();
    /** How far from a trunk it still counts for shrubs, clearings and shade; and from water, for the bank. */
    private static final double BY_TRUNK = 5, CLEARING = 6, SHADE = 7, BANK = 3.2;
    /** Of a colony's own radius, how far out its last plants can stand. */
    private static final double REACH = 2.1;
    /** How full a colony of reeds is where it counts as the thick of it, and share of the bed that carries vanilla seagrass. */
    private static final double THICK = .15, SEAGRASS = .17;

    private final long seed;
    private final Noise noise;

    public WildFlora(long worldSeed) {
        seed = worldSeed ^ 0x464C4F52L;
        noise = new Noise(seed);
    }

    /**
     * Knows the land, not the blocks: soil, depth of water and room are the caller's to check.
     *
     * @param grass of the same chunk; vanilla ferns in it become wild ones where those grow
     * @param trunks blocks from each column to the nearest trunk, {@link #SHADE} or more if there is none
     */
    public Growth chunk(int chunkX, int chunkZ, WildGrass.Ground ground, byte[] grass, double[] trunks) {
        Growth out = new Growth();
        if (!ground.grows) return out;
        int x0 = chunkX << 4, z0 = chunkZ << 4, grove = EvergardenBiome.EMERALD_GROVE.ordinal();
        for (int i = 0; i < 256; i++) {
            if ((grass[i] == WildGrass.FERN || grass[i] == WildGrass.LARGE_FERN) && ground.share(grove, i & 15, i >> 4) >= .5) {
                out.land[i] = FERNS[(int) (chance(x0 + (i & 15), z0 + (i >> 4), 61) * 3)];
            }
        }
        for (int i = 0; i < 256; i++) {
            int dx = i & 15, dz = i >> 4;
            out.stream[i] = ground.stream(dx, dz);
            out.seagrass[i] = out.stream[i] == null && ground.river(dx, dz) && chance(x0 + dx, z0 + dz, 62) < SEAGRASS;
        }
        for (int b : Arrays.stream(ground.biomes).sorted().toArray()) {
            List<Colony> colonies = RULES.getOrDefault(BIOMES[b], List.of());
            for (int n = 0; n < colonies.size(); n++) {
                Colony colony = colonies.get(n);
                Plant[] into = colony.on == On.WATER ? out.water : out.land;
                long salt = 1000 + 100L * b + 10L * n;
                for (int i = 0; i < 256; i++) {
                    int dx = i & 15, dz = i >> 4;
                    double part = part(ground, b, colony.on, dx, dz) * takes(colony, ground.wet(dx, dz), trunks[i]);
                    if (part < .02) continue;
                    Plant plant = plant(colony, x0 + dx, z0 + dz, salt, part);
                    if (plant != null) into[i] = plant;
                    if (colony.on == On.WATER && out.stream[i] != null) out.stand[i] |= spot(colony, x0 + dx, z0 + dz, salt).full > THICK;
                }
            }
        }
        for (int i = 0; i < 256; i++) {
            if (out.stream[i] == null) continue;
            for (Colony colony : STREAMS.get(out.stream[i]).plants) {
                // one field for every land, so that colonies run on from one into the next
                Plant plant = plant(colony, x0 + (i & 15), z0 + (i >> 4), colony.on == On.BED ? 5000 : 5010, 1);
                if (plant != null) (colony.on == On.BED ? out.bed : out.surface)[i] = plant;
            }
        }
        return out;
    }

    /** How much of a column follows a biome's rule. Rivers have a biome of their own, but the land they cross decides what lines them. */
    private static double part(WildGrass.Ground ground, int biome, On on, int dx, int dz) {
        boolean wet = on == On.WATER || on == On.SHORE;
        int river = EvergardenBiome.RIVER.ordinal();
        if (biome != river) {
            if (!wet) return ground.share(biome, dx, dz);
            double land = 1 - ground.share(river, dx, dz);
            return land > .02 ? ground.share(biome, dx, dz) / land : ground.main == biome ? 1 : 0;
        }
        if (ground.share(river, dx, dz) <= 0) return 0;
        int main = ground.main;
        double most = 0;
        for (int b : ground.biomes) {
            double share = b == river ? 0 : ground.share(b, dx, dz);
            if (share > most) {
                most = share;
                main = b;
            }
        }
        return main >= 0 && RIVERSIDE.contains(BIOMES[main]) ? 1 : 0;
    }

    private static double takes(Colony colony, double wet, double trunk) {
        return switch (colony.on) {
            case BED, SURFACE -> 1;
            case SOIL -> (trunk <= BY_TRUNK ? colony.trunk : 1) / (1 + (colony.trunk - 1) * colony.woods);
            case OPEN -> trunk > CLEARING ? 1 : 0;
            case SHADE -> trunk < SHADE ? 1 : 0;
            case SHORE -> wet <= BANK ? 1 : 0;
            case WATER -> wet < 2 ? 1 : 0;
        };
    }

    /** The plant of a colony that stands on a column, if any. Colonies sit on a loose grid, so every chunk finds the same ones. */
    @Nullable
    private Plant plant(Colony colony, int x, int z, long salt, double part) {
        double luck = chance(x, z, salt) / (colony.dense * part);
        if (luck >= 1) return null;
        Spot spot = spot(colony, x, z, salt);
        if (luck >= spot.full) return null;
        // most of a colony is of one kind
        double kind = chance(x, z, salt + 6) < .6 ? spot.lean : chance(x, z, salt + 7);
        return colony.plants[(int) (kind * colony.plants.length)];
    }

    /** How full the colonies are at a column, 0 to 1, and which kind the fullest leans to. */
    private record Spot(double full, double lean) {
    }

    private Spot spot(Colony colony, int x, int z, long salt) {
        double radius = colony.radius, cell = radius * 2.6 * Math.sqrt(colony.band), best = 0, lean = 0;
        double count = colony.share * cell * cell / (colony.dense * Math.PI * radius * radius * colony.band * .95);
        double ragged = Double.NaN;
        int i = (int) Math.floor(x / cell), j = (int) Math.floor(z / cell);
        for (int q = j - 2; q <= j + 2; q++) {
            for (int p = i - 2; p <= i + 2; p++) {
                int here = (int) count + (chance(p, q, salt + 1) < count % 1 ? 1 : 0);
                for (int k = 0; k < here; k++) {
                    long own = salt + 2 + 100_000L * (k + 1);
                    double u = x - (p + chance(p, q, own)) * cell, v = z - (q + chance(p, q, own + 1)) * cell;
                    if (colony.band > 1) {
                        double turn = Math.PI * (.5 + .55 * noise.noise(x / 60.0 + salt, z / 60.0)), c = Math.cos(turn), s = Math.sin(turn), along = u * c + v * s;
                        v = v * c - u * s;
                        u = along / colony.band;
                    }
                    double far = Math.hypot(u, v) / (radius * (.5 + chance(p, q, own + 2)));
                    if (far > REACH) continue;
                    if (Double.isNaN(ragged)) {
                        ragged = .53 * noise.noise(x / (radius * 1.5) + salt, z / (radius * 1.5) + 31.7) + .2 * noise.noise(x / 3.7 - salt, z / 3.7 + 11.3);
                    }
                    double full = 1 - Noise.smoothstep(.45, 1.3, far + ragged);
                    if (full > best) {
                        best = full;
                        lean = chance(p, q, own + 3);
                    }
                }
            }
        }
        return new Spot(best, lean);
    }

    private double chance(int x, int z, long salt) {
        return Noise.unit(Noise.hash(seed, x, z, salt));
    }
}
