package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.jetbrains.annotations.Nullable;

/**
 * Where grass grows in the Evergarden, and which. One field of patches decides it: from the middle of a patch outwards come
 * tall wild grass, wild grass, thin wild grass with vanilla grass, and a low carpet of thin grass that costs next to nothing to
 * draw, with a clearing here and there. Every biome has numbers of its own; where
 * two meet, the numbers blend, and river banks have a rule of their own. Immutable, shared by every thread.
 */
public final class WildGrass {
    public static final byte NONE = 0, SHORT = 1, TALL = 2, FERN = 3, LARGE_FERN = 4, WILD = 5, TALL_WILD = 6, THIN = 7;
    /** How far from the water a river bank reaches, in blocks. */
    static final double BANK = 8;

    /** Terrain is read every second block, this far round the chunk. */
    private static final int STEP = 2, MARGIN = 16, SIDE = (16 + 2 * MARGIN) / STEP + 1;
    /** Of those points, the ones that cover the chunk itself, and how many points to each side they are averaged over. */
    private static final int FIRST = MARGIN / STEP, INNER = 16 / STEP + 1, SPREAD = 4;
    /** The tiles kept are those of a square this many chunks wide, a power of two. */
    private static final int TILES = 64;
    private static final double FAR = Math.exp(-MARGIN / 5.0);

    /** The patch field at every 2.5 % of its range. It reads the same at every patch size, so all biomes without a pull share it. */
    private static final double[] PLAIN = {
            -1.558, -.790, -.672, -.593, -.529, -.477, -.430, -.389, -.351, -.316, -.282, -.250, -.220, -.190,
            -.161, -.133, -.106, -.078, -.052, -.025, .001, .027, .053, .079, .106, .134, .161, .189,
            .219, .250, .283, .317, .353, .392, .434, .482, .536, .600, .681, .800, 1.716};
    // The same for the biomes whose patches are pulled to water or hollows, measured on their own ground
    private static final double[] BY_WATER = {
            -1.390, -.782, -.657, -.568, -.499, -.442, -.395, -.353, -.315, -.280, -.247, -.214, -.184, -.155,
            -.126, -.099, -.072, -.045, -.019, .007, .034, .060, .086, .113, .140, .168, .195, .225,
            .255, .286, .319, .354, .391, .431, .475, .525, .583, .652, .741, .873, 1.874};
    private static final double[] IN_HOLLOWS = {
            -1.655, -.826, -.703, -.617, -.550, -.495, -.445, -.401, -.360, -.323, -.289, -.255, -.224, -.193,
            -.164, -.136, -.110, -.083, -.057, -.030, -.004, .023, .050, .078, .105, .134, .162, .191,
            .220, .252, .285, .320, .357, .396, .439, .486, .540, .606, .692, .815, 1.679};
    private static final double[] ON_BANKS = {
            -1.068, -.311, -.183, -.092, -.021, .042, .094, .141, .183, .223, .259, .294, .327, .358,
            .389, .418, .446, .474, .501, .527, .556, .584, .610, .639, .667, .696, .726, .757,
            .788, .819, .853, .890, .928, .970, 1.015, 1.064, 1.122, 1.190, 1.281, 1.421, 2.114};

    /**
     * @param cover share of the soil that carries a plant, thin grass aside
     * @param peak that share in the middle of a patch
     * @param base that share between the patches
     * @param fill share of the ground between the patches that carries thin grass
     * @param size of a patch, in blocks
     * @param tall share of the plants that are tall wild grass
     * @param vanilla share of the plants that are vanilla ones
     * @param fern share of ferns among the vanilla ones
     * @param water how strongly water draws the patches
     * @param hollow how strongly hollows do
     */
    record Rule(double cover, double peak, double base, double fill, double size, double tall, double vanilla, double fern, double water, double hollow, double[] ranks) {
        Rule(double cover, double peak, double base, double fill, double size, double tall, double vanilla, double fern) {
            this(cover, peak, base, fill, size, tall, vanilla, fern, 0, 0, PLAIN);
        }
    }

    static final Map<EvergardenBiome, Rule> RULES = new EnumMap<>(Map.of(
            EvergardenBiome.EVERSPRING, new Rule(.35, .85, .06, .72, 45, .20, .30, 0),
            EvergardenBiome.EMERALD_GROVE, new Rule(.50, .92, .15, .75, 43, .35, .15, .35),
            EvergardenBiome.DROWNVEIL, new Rule(.45, .85, .10, .72, 50, .50, .15, 0),
            EvergardenBiome.AMBERWOOD, new Rule(.25, .70, .05, .62, 33, .10, .25, .10),
            EvergardenBiome.SPOREBLOOM, new Rule(.20, .60, .05, .42, 30, .05, .30, 0),
            EvergardenBiome.BLACKBRIAR_FOREST, new Rule(.20, .85, .02, .40, 25, .45, .15, 0),
            EvergardenBiome.GLOOMMIRE, new Rule(.15, .75, .02, .32, 25, .30, .30, 0, .9, 0, BY_WATER),
            EvergardenBiome.RUNIC_HIGHLANDS, new Rule(.15, .75, .02, 0, 35, .15, .35, 0, 0, .5, IN_HOLLOWS),
            EvergardenBiome.FROSTPINE_WOODS, new Rule(.08, .50, .01, 0, 23, .10, .40, .60),
            EvergardenBiome.RIVER, new Rule(.30, .90, .04, .65, 25, .35, .25, 0, 1.1, 0, ON_BANKS)));
    private static final Mix[] MIXES = new Mix[EvergardenBiome.values().length];
    static {
        RULES.forEach((biome, rule) -> MIXES[biome.ordinal()] = new Mix(rule));
    }

    private final EvergardenWorld world;
    private final Noise noise;
    private final long seed;
    /** The land already read, by chunk: neighbours overlap, and each would read the same points nine times over. Newer tiles take the place of older ones. */
    private final AtomicReferenceArray<Tile> tiles = new AtomicReferenceArray<>(TILES * TILES);

    public WildGrass(EvergardenWorld world) {
        this.world = world;
        this.seed = world.seed() ^ 0x57494C44L;
        this.noise = new Noise(seed);
    }

    public EvergardenWorld world() {
        return world;
    }

    /** What grows on each column of a chunk, at {@code z * 16 + x}. It knows the land, not the blocks: soil and room are the caller's to check. */
    public byte[] chunk(int chunkX, int chunkZ) {
        return chunk(chunkX, chunkZ, ground(chunkX, chunkZ));
    }

    /** The land of a chunk, for this and for {@link WildFlora}. */
    public Ground ground(int chunkX, int chunkZ) {
        return new Ground(chunkX << 4, chunkZ << 4);
    }

    public byte[] chunk(int chunkX, int chunkZ, Ground ground) {
        byte[] plants = new byte[256];
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        if (!ground.grows) return plants;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) plants[dz * 16 + dx] = plant(ground, x0 + dx, z0 + dz, dx, dz);
        }
        return plants;
    }

    private byte plant(Ground ground, int x, int z, int dx, int dz) {
        double wet = ground.wet(dx, dz), low = ground.low(dx, dz), all = 0, cover = 0, tall = 0, vanilla = 0, fern = 0, fill = 0;
        double bank = ground.share(EvergardenBiome.RIVER.ordinal(), dx, dz) > 0 ? Noise.smoothstep(BANK, BANK * .4, wet) : 0;
        for (int b : ground.biomes) {
            boolean river = b == EvergardenBiome.RIVER.ordinal();
            double share = river ? bank : ground.share(b, dx, dz) * (1 - bank);
            if (share < .004) continue;
            all += share;
            Mix mix = MIXES[b];
            if (mix == null) continue;
            double rank = rank(mix.rule.ranks, score(mix.rule, x, z, wet, low)), deep = mix.deep(rank), here = share * mix.cover(rank);
            cover += here;
            // under the tall grass in the middle of a patch nobody would see it
            fill += share * mix.rule.fill * (1 - Noise.smoothstep(.25, .7, deep));
            tall += here * mix.tall(deep);
            vanilla += here * mix.vanilla(deep);
            fern += here * mix.rule.fern;
        }
        if (cover <= 0 || chance(x, z, 1) >= cover / all) return fill > 0 && chance(x, z, 6) < fill / all * lush(x, z) ? THIN : NONE;
        double kind = chance(x, z, 4);
        if (chance(x, z, 2) < tall / cover) return TALL_WILD;
        if (chance(x, z, 3) >= vanilla / cover) return WILD;
        return chance(x, z, 5) < fern / cover ? kind < .15 ? LARGE_FERN : FERN : kind < .08 ? TALL : SHORT;
    }

    /** 1 on most ground, near 0 in the few small clearings of the thin grass, and 1 to spare round them, so that a share asked for comes out. */
    private double lush(int x, int z) {
        return .1 + 1.03 * Noise.smoothstep(-.62, -.3, noise.noise(x / 9.0 - 83.7, z / 9.0 + 61.2));
    }

    /**
     * How much snow a plant carries, 1 (a few flakes) to 4 (almost white): more on open ground, less by a trunk, and chance on top,
     * so that neighbours differ and a white one may stand anywhere.
     *
     * @param trunk blocks to the nearest trunk; from 5 on it no longer shelters
     */
    public int snow(int x, int z, double trunk) {
        double drift = Math.clamp(.5 + .55 * noise.noise(x / 19.0 + 71.3, z / 19.0 - 44.6), 0, 1);
        double load = .5 * chance(x, z, 41) + .5 * drift - .22 * Math.max(0, 1 - trunk / 5) + (chance(x, z, 43) < .025 ? .5 : 0);
        return load < .4 ? 1 : load < .6 ? 2 : load < .8 ? 3 : 4;
    }

    /** Every second column of one chunk. Immutable once shared, and the same whichever thread reads it. */
    private static final class Tile {
        static final int SIDE = 16 / STEP;
        final int chunkX, chunkZ;
        final byte[] biome = new byte[SIDE * SIDE];
        final short[] top = new short[SIDE * SIDE];
        final boolean[] wet = new boolean[SIDE * SIDE];
        final EvergardenBiome[] stream = new EvergardenBiome[SIDE * SIDE];

        Tile(EvergardenWorld world, int chunkX, int chunkZ) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            Column column = new Column();
            for (int at = 0; at < SIDE * SIDE; at++) {
                world.sample((chunkX << 4) + at % SIDE * STEP, (chunkZ << 4) + at / SIDE * STEP, column);
                biome[at] = (byte) column.biome.ordinal();
                top[at] = (short) column.top;
                wet[at] = column.top < (column.fluidTop != Column.NO_FLUID && !column.lava ? column.fluidTop : EvergardenWorld.SEA_TOP);
                EvergardenBiome land = column.biome == EvergardenBiome.RIVER ? EvergardenWorld.banks(column)
                        : column.biome == EvergardenBiome.GLOOMMIRE && wet[at] ? EvergardenBiome.GLOOMMIRE : null;
                if (land != null && WildFlora.STREAMS.containsKey(land)) stream[at] = land;
            }
        }
    }

    private Tile tile(int chunkX, int chunkZ) {
        int slot = (chunkZ & TILES - 1) * TILES + (chunkX & TILES - 1);
        Tile tile = tiles.get(slot);
        if (tile == null || tile.chunkX != chunkX || tile.chunkZ != chunkZ) {
            tile = new Tile(world, chunkX, chunkZ);
            tiles.set(slot, tile);
        }
        return tile;
    }

    private double chance(int x, int z, long salt) {
        return Noise.unit(Noise.hash(seed, x, z, salt));
    }

    /** Broad shapes, bent so that no edge is a circle, with a ragged rim. */
    double patch(double x, double z, double size) {
        double f = 1 / (size * 1.35), bend = size * .35;
        double a = (x + bend * noise.noise(x * f * 1.9 + 13.7, z * f * 1.9 - 5.3)) * f, b = (z + bend * noise.noise(x * f * 1.9 - 29.1, z * f * 1.9 + 17.9)) * f;
        return noise.noise(a, b) + .42 * noise.noise(a * 2.3 + 41.2, b * 2.3 - 7.7) + .2 * noise.noise(a * 5.1 - 19.6, b * 5.1 + 23.4);
    }

    double score(Rule rule, int x, int z, double wet, double low) {
        return patch(x, z, rule.size) + rule.water * Math.max(0, Math.exp(-wet / 5) - FAR) + rule.hollow * low;
    }

    /** How much of its biome's ground scores less than this, 0 to 1. */
    static double rank(double[] ranks, double score) {
        int at = Arrays.binarySearch(ranks, score);
        if (at >= 0) return at / (ranks.length - 1.0);
        at = -at - 1;
        if (at == 0) return 0;
        if (at == ranks.length) return 1;
        return (at - 1 + (score - ranks[at - 1]) / (ranks[at] - ranks[at - 1])) / (ranks.length - 1);
    }

    /** Turns the shares a rule asks for into what grows at each rank. */
    static final class Mix {
        final Rule rule;
        private final double peak, base, edge, soft, tall, vanilla;

        Mix(Rule rule) {
            this.rule = rule;
            peak = Math.min(.97, Math.max(rule.peak, rule.cover + .12));
            base = Math.min(rule.base, rule.cover * .5);
            edge = 1 - (rule.cover - base) / (peak - base);
            soft = Math.min(.2, Math.min(edge, 1 - edge));
            tall = solve(rule.tall, (k, deep) -> tall(k, deep));
            vanilla = solve(rule.vanilla, (k, deep) -> (1 - tall(tall, deep)) * vanilla(k, deep));
        }

        double cover(double rank) {
            return base + (peak - base) * Noise.smoothstep(-soft, soft, rank - edge);
        }
        /** 0 at the rim of a patch, 1 in its middle. */
        double deep(double rank) {
            return Math.clamp((rank - edge + soft * .5) / (1 - edge + soft * .5), 0, 1);
        }
        double tall(double deep) {
            return tall(tall, deep);
        }
        /** Share of the plants that are not tall wild grass. */
        double vanilla(double deep) {
            return vanilla(vanilla, deep);
        }
        private static double tall(double k, double deep) {
            return Math.min(.92, k * Noise.smoothstep(.2, .75, deep));
        }
        private static double vanilla(double k, double deep) {
            return Math.min(1, k * (1 - .9 * Noise.smoothstep(0, .45, deep)));
        }

        private interface Share {
            double at(double k, double deep);
        }
        /** The strength at which a share comes out as asked over all the plants. */
        private double solve(double wanted, Share share) {
            double low = 0, high = 60;
            for (int i = 0; i < 30; i++) {
                double k = (low + high) / 2, got = 0, plants = 0;
                for (int j = 0; j < 200; j++) {
                    double rank = (j + .5) / 200, here = cover(rank);
                    got += here * share.at(k, deep(rank));
                    plants += here;
                }
                if (got / plants < wanted) low = k; else high = k;
            }
            return (low + high) / 2;
        }
    }

    /** The land round a chunk, smoothed: whose biome each column is, how far the water is and how hollow the ground. */
    public final class Ground {
        /** Ordinals of the biomes in sight. */
        final int[] biomes;
        final boolean grows;
        /** The commonest of them but the river, or -1. */
        final int main;
        private final double[][] shares = new double[MIXES.length][];
        private final double[] wet = new double[SIDE * SIDE], tops = new double[SIDE * SIDE], means;
        /** The land that rivers and lakes cross, and Gloommire's own pools, where {@link WildFlora#STREAMS} has a rule for it. */
        private final EvergardenBiome[] stream = new EvergardenBiome[SIDE * SIDE];
        private final boolean[] river = new boolean[SIDE * SIDE];

        Ground(int x0, int z0) {
            int[] biome = new int[SIDE * SIDE];
            Tile tile = null;
            for (int j = 0; j < SIDE; j++) {
                for (int i = 0; i < SIDE; i++) {
                    int at = j * SIDE + i, x = x0 - MARGIN + i * STEP, z = z0 - MARGIN + j * STEP;
                    if (tile == null || tile.chunkX != x >> 4 || tile.chunkZ != z >> 4) tile = tile(x >> 4, z >> 4);
                    int from = (z & 15) / STEP * Tile.SIDE + (x & 15) / STEP;
                    biome[at] = tile.biome[from];
                    tops[at] = tile.top[from];
                    wet[at] = tile.wet[from] ? 0 : MARGIN;
                    river[at] = biome[at] == EvergardenBiome.RIVER.ordinal();
                    stream[at] = tile.stream[from];
                }
            }
            biomes = Arrays.stream(biome).distinct().toArray();
            int[] seen = new int[MIXES.length];
            for (int b : biome) seen[b]++;
            seen[EvergardenBiome.RIVER.ordinal()] = 0;
            int most = -1;
            for (int b : biomes) if (seen[b] > (most < 0 ? 0 : seen[most])) most = b;
            main = most;
            grows = Arrays.stream(biomes).anyMatch(b -> MIXES[b] != null);
            if (!grows) {
                means = tops;
                return;
            }
            spread(1);
            spread(-1);
            means = smooth(tops);
            for (int b : biomes) shares[b] = smooth(Arrays.stream(biome).mapToDouble(q -> q == b ? 1 : 0).toArray());
        }

        /** Carries the distance to water across the grid; climbing a bank counts as distance too. */
        private void spread(int way) {
            for (int n = 0, at = way > 0 ? 0 : wet.length - 1; n < wet.length; n++, at += way) {
                int x = at % SIDE, z = at / SIDE;
                near(at, x - way, z, STEP);
                near(at, x, z - way, STEP);
                near(at, x - way, z - way, STEP * 1.41);
                near(at, x + way, z - way, STEP * 1.41);
            }
        }
        private void near(int at, int x, int z, double far) {
            if (x < 0 || z < 0 || x >= SIDE || z >= SIDE) return;
            int by = z * SIDE + x;
            wet[at] = Math.min(wet[at], wet[by] + far + Math.max(0, tops[at] - tops[by] - 1) * .8);
        }

        /** The mean of a field of whole numbers round each point: rows first, then columns, which for whole numbers is exact. */
        private double[] smooth(double[] field) {
            double[] rows = new double[SIDE * INNER], out = new double[INNER * INNER];
            for (int j = 0; j < SIDE; j++) {
                for (int i = 0; i < INNER; i++) {
                    double sum = 0;
                    for (int p = -SPREAD; p <= SPREAD; p++) sum += field[j * SIDE + FIRST + i + p];
                    rows[j * INNER + i] = sum;
                }
            }
            for (int j = 0; j < INNER; j++) {
                for (int i = 0; i < INNER; i++) {
                    double sum = 0;
                    for (int q = -SPREAD; q <= SPREAD; q++) sum += rows[(FIRST + j + q) * INNER + i];
                    out[j * INNER + i] = sum / ((2 * SPREAD + 1) * (2 * SPREAD + 1));
                }
            }
            return out;
        }

        double share(int biome, int dx, int dz) {
            return shares[biome] == null ? 0 : between(shares[biome], INNER, 0, dx, dz);
        }
        /** The land whose river, lake or pool a column lies in, or null. It may take in the first dry column by the bank. */
        @Nullable
        EvergardenBiome stream(int dx, int dz) {
            for (int i = 0; i < 4; i++) {
                EvergardenBiome land = stream[near(dx, dz, i)];
                if (land != null) return land;
            }
            return null;
        }
        /** Whether it lies in any river or lake. */
        boolean river(int dx, int dz) {
            return river[near(dx, dz, 0)] || river[near(dx, dz, 1)] || river[near(dx, dz, 2)] || river[near(dx, dz, 3)];
        }
        /** The points of the grid round a column, the same one four times where it lies on it. */
        private static int near(int dx, int dz, int i) {
            return (FIRST + dz / STEP + (i >> 1) * (dz % STEP)) * SIDE + FIRST + dx / STEP + (i & 1) * (dx % STEP);
        }
        double wet(int dx, int dz) {
            return between(wet, SIDE, FIRST, dx, dz);
        }
        /** Height of the topmost block, up to {@link #MARGIN} blocks out of the chunk. */
        public int top(int dx, int dz) {
            return (int) Math.round(tops[((dz + MARGIN) / STEP) * SIDE + (dx + MARGIN) / STEP]);
        }
        /** -1 on a rise, 1 in a hollow three blocks deep. */
        double low(int dx, int dz) {
            return Math.clamp((between(means, INNER, 0, dx, dz) - between(tops, SIDE, FIRST, dx, dz)) / 3, -1, 1);
        }
        private static double between(double[] field, int side, int first, int dx, int dz) {
            int at = (first + dz / STEP) * side + first + dx / STEP;
            double u = dx % STEP / (double) STEP, v = dz % STEP / (double) STEP;
            return Noise.lerp(Noise.lerp(field[at], field[at + 1], u), Noise.lerp(field[at + side], field[at + side + 1], u), v);
        }
    }
}
