import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * Offline audit of the Evergarden core: per seed, a biome map and a shaded height map of a wide area, a 1:1 detail of
 * the widest river found, and a metrics report (area per biome, river widths, heights, flat land, continuity across
 * chunk and cell borders, water containment, determinism).
 *
 * <pre>
 * javac -d OUT src/main/java/dev/zsskayr/merlins_inferno/worldgen/evergarden/core/*.java tools/evergarden/Preview.java
 * java -Djava.awt.headless=true -cp OUT Preview OUT_DIR [SIZE_BLOCKS] [BLOCKS_PER_PIXEL] [SEED...]
 * </pre>
 */
public final class Preview {
    private static final long[] DEFAULT_SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};
    private static final int[] BIOME_RGB = new int[EvergardenBiome.values().length];

    static {
        BIOME_RGB[EvergardenBiome.OCEAN.ordinal()] = 0x2f5fb0;
        BIOME_RGB[EvergardenBiome.DEEP_OCEAN.ordinal()] = 0x1d3f85;
        BIOME_RGB[EvergardenBiome.LUKEWARM_OCEAN.ordinal()] = 0x2f8fb8;
        BIOME_RGB[EvergardenBiome.DEEP_LUKEWARM_OCEAN.ordinal()] = 0x1f6a94;
        BIOME_RGB[EvergardenBiome.WARM_OCEAN.ordinal()] = 0x35b8c0;
        BIOME_RGB[EvergardenBiome.COLD_OCEAN.ordinal()] = 0x3a5a8c;
        BIOME_RGB[EvergardenBiome.DEEP_COLD_OCEAN.ordinal()] = 0x263f69;
        BIOME_RGB[EvergardenBiome.FROZEN_OCEAN.ordinal()] = 0x9fb8e0;
        BIOME_RGB[EvergardenBiome.DEEP_FROZEN_OCEAN.ordinal()] = 0x7a93c4;
        BIOME_RGB[EvergardenBiome.BEACH.ordinal()] = 0xe6d9a0;
        BIOME_RGB[EvergardenBiome.SNOWY_BEACH.ordinal()] = 0xf2f2f2;
        BIOME_RGB[EvergardenBiome.RIVER.ordinal()] = 0x4fa0ff;
        BIOME_RGB[EvergardenBiome.EVERSPRING.ordinal()] = 0x9ccb5c;
        BIOME_RGB[EvergardenBiome.ELDERWOOD_FOREST.ordinal()] = 0x2f7d3a;
        BIOME_RGB[EvergardenBiome.AMBERWOOD.ordinal()] = 0xd08a2e;
        BIOME_RGB[EvergardenBiome.RUNIC_HIGHLANDS.ordinal()] = 0x9a9482;
        BIOME_RGB[EvergardenBiome.FROSTPINE_WOODS.ordinal()] = 0x7fb8a8;
        BIOME_RGB[EvergardenBiome.GLOOMMIRE.ordinal()] = 0x55603a;
        BIOME_RGB[EvergardenBiome.VESTRA.ordinal()] = 0x2a2a30;
        BIOME_RGB[EvergardenBiome.STONY_SHORE.ordinal()] = 0x8c8c8c;
        BIOME_RGB[EvergardenBiome.BLACKBRIAR_FOREST.ordinal()] = 0x143d24;
        BIOME_RGB[EvergardenBiome.DROWNVEIL.ordinal()] = 0x8a6a8f;
        BIOME_RGB[EvergardenBiome.EMERALD_GROVE.ordinal()] = 0x19c46b;
        BIOME_RGB[EvergardenBiome.WEBBED_NEST.ordinal()] = 0xffffff;
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        int size = a.length > 1 ? Integer.parseInt(a[1]) : 16384;
        int step = a.length > 2 ? Integer.parseInt(a[2]) : 8;
        long[] seeds = DEFAULT_SEEDS;
        if (a.length > 3) {
            seeds = new long[a.length - 3];
            for (int i = 3; i < a.length; i++) {
                seeds[i - 3] = Long.parseLong(a[i]);
            }
        }
        try (PrintWriter report = new PrintWriter(new File(out, "metrics.txt"), "UTF-8")) {
            for (long seed : seeds) {
                String text = audit(seed, size, step, out);
                report.println(text);
                System.out.println(text);
            }
        }
    }

    private static String audit(long seed, int size, int step, File out) throws Exception {
        long t0 = System.nanoTime();
        EvergardenWorld world = new EvergardenWorld(seed);
        int n = size / step;
        float[] height = new float[n * n];
        byte[] biome = new byte[n * n];
        byte[] water = new byte[n * n];
        float[] width = new float[n * n];
        byte[] volcano = new byte[n * n];
        boolean[] nest = new boolean[n * n];
        IntStream.range(0, n).parallel().forEach(j -> {
            Column c = new Column();
            for (int i = 0; i < n; i++) {
                world.sample(-size / 2 + i * step, -size / 2 + j * step, c);
                int k = j * n + i;
                height[k] = (float) c.height;
                biome[k] = (byte) c.biome.ordinal();
                water[k] = (byte) c.water;
                width[k] = (float) c.riverWidth;
                volcano[k] = (byte) (c.volcano > 0 ? (c.activeVolcano ? 2 : 1) : 0);
                nest[k] = c.nest > 0.2;
            }
        });
        double sampleMs = (System.nanoTime() - t0) / 1e6;

        BufferedImage biomeImg = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        BufferedImage heightImg = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        long[] biomeCount = new long[BIOME_RGB.length];
        long land = 0, flat = 0, volcanoCols = 0, activeCols = 0, nestCols = 0;
        long[] riverClass = new long[5]; // stream, river, great, continental, lake
        double maxH = -1e9, minH = 1e9, maxW = 0;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int k = j * n + i;
                double h = height[k];
                maxH = Math.max(maxH, h);
                minH = Math.min(minH, h);
                biomeCount[biome[k]]++;
                boolean dry = water[k] == Column.WATER_NONE;
                double shade = 1.0;
                if (i > 0 && j > 0) {
                    double slope = (h - height[k - 1]) + (h - height[k - n]);
                    shade = Math.max(0.55, Math.min(1.35, 1.0 + slope * 0.06 * 8 / step));
                    if (dry) {
                        land++;
                        if (Math.abs(h - height[k - 1]) <= 0.1 * step && Math.abs(h - height[k - n]) <= 0.1 * step) {
                            flat++;
                        }
                    }
                }
                if (volcano[k] != 0) {
                    volcanoCols++;
                    if (volcano[k] == 2) {
                        activeCols++;
                    }
                }
                if (water[k] == Column.WATER_RIVER) {
                    double w = width[k];
                    maxW = Math.max(maxW, w);
                    riverClass[w < 11 ? 0 : w < 33 ? 1 : w < 85 ? 2 : 3]++;
                } else if (water[k] == Column.WATER_LAKE) {
                    riverClass[4]++;
                }
                int rgb = BIOME_RGB[biome[k]];
                if (nest[k]) {
                    nestCols++;
                    if ((i + j) % 3 == 0) {
                        rgb = 0xf2f2f2; // hatched: a Webbed Nest lies under this ground
                    }
                }
                if (dry && volcano[k] != 0) {
                    rgb = volcano[k] == 2 ? 0x8a2a1a : 0x6b6259;
                }
                if (water[k] == Column.WATER_CRATER) {
                    rgb = volcano[k] == 2 ? 0xff7a1a : 0x4fa0ff;
                }
                biomeImg.setRGB(i, j, shade(rgb, dry ? shade : 1.0));
                heightImg.setRGB(i, j, shade(hypsometric(h, !dry), shade));
            }
        }
        ImageIO.write(biomeImg, "png", new File(out, "biome_" + seed + ".png"));
        ImageIO.write(heightImg, "png", new File(out, "height_" + seed + ".png"));

        // 1:1 detail on the widest river column seen
        int bestK = 0;
        for (int k = 0; k < width.length; k++) {
            if (width[k] > width[bestK]) {
                bestK = k;
            }
        }
        int dcx = -size / 2 + (bestK % n) * step, dcz = -size / 2 + (bestK / n) * step;
        int ds = 1536;
        int[] top = new int[ds * ds], fluid = new int[ds * ds];
        byte[] dWater = new byte[ds * ds];
        BufferedImage detail = new BufferedImage(ds, ds, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, ds).parallel().forEach(j -> {
            Column c = new Column();
            for (int i = 0; i < ds; i++) {
                world.sample(dcx - ds / 2 + i, dcz - ds / 2 + j, c);
                top[j * ds + i] = c.top;
                fluid[j * ds + i] = c.fluidTop;
                dWater[j * ds + i] = (byte) c.water;
                int rgb = c.water == Column.WATER_NONE ? BIOME_RGB[c.biome.ordinal()] : waterRgb(c);
                synchronized (detail) {
                    detail.setRGB(i, j, rgb);
                }
            }
        });
        for (int j = 1; j < ds; j++) {
            for (int i = 1; i < ds; i++) {
                int k = j * ds + i;
                if (dWater[k] == Column.WATER_NONE) {
                    double slope = (top[k] - top[k - 1]) + (top[k] - top[k - ds]);
                    detail.setRGB(i, j, shade(detail.getRGB(i, j) & 0xFFFFFF, Math.max(0.5, Math.min(1.4, 1.0 + slope * 0.12))));
                }
            }
        }
        ImageIO.write(detail, "png", new File(out, "detail_" + seed + ".png"));

        // continuity across chunk (16) and river cell (256) borders, and containment of raised water, on the detail window
        double sumIn = 0, sumChunk = 0, sumCell = 0;
        long nIn = 0, nChunk = 0, nCell = 0, leaks = 0, raised = 0, steps = 0;
        int maxIn = 0, maxChunk = 0, maxCell = 0, maxStep = 0;
        for (int j = 0; j < ds; j++) {
            for (int i = 0; i + 1 < ds; i++) {
                int k = j * ds + i, x = dcx - ds / 2 + i;
                int d = Math.abs(top[k] - top[k + 1]);
                if (Math.floorMod(x + 1, CELL_SIZE) == 0) {
                    sumCell += d;
                    nCell++;
                    maxCell = Math.max(maxCell, d);
                } else if (Math.floorMod(x + 1, 16) == 0) {
                    sumChunk += d;
                    nChunk++;
                    maxChunk = Math.max(maxChunk, d);
                } else {
                    sumIn += d;
                    nIn++;
                    maxIn = Math.max(maxIn, d);
                }
            }
        }
        int[] off = {1, -1, ds, -ds};
        for (int j = 1; j + 1 < ds; j++) {
            for (int i = 1; i + 1 < ds; i++) {
                int k = j * ds + i;
                if (fluid[k] == Column.NO_FLUID) {
                    continue;
                }
                raised++;
                for (int o : off) {
                    int m = k + o;
                    if (fluid[m] != Column.NO_FLUID) {
                        if (fluid[m] < fluid[k]) {
                            steps++;
                            maxStep = Math.max(maxStep, fluid[k] - fluid[m]);
                        }
                    } else if (dWater[m] != Column.WATER_NONE && top[m] < EvergardenWorld.SEA_TOP) {
                        // a fall into water at sea level (a river mouth, the sea): a step, not a leak
                        steps++;
                        maxStep = Math.max(maxStep, fluid[k] - EvergardenWorld.SEA_TOP);
                    } else if (top[m] < fluid[k] && !(top[m] < EvergardenWorld.SEA_TOP && fluid[k] - EvergardenWorld.SEA_TOP <= 1)) {
                        leaks++;
                    }
                }
            }
        }

        // determinism: a fresh world, asked in another order, answers the same
        EvergardenWorld again = new EvergardenWorld(seed);
        SplittableRandom rnd = new SplittableRandom(seed ^ 99);
        int[] px = new int[3000], pz = new int[3000];
        double[] first = new double[3000];
        Column c = new Column();
        for (int i = 0; i < px.length; i++) {
            px[i] = rnd.nextInt(-size / 2, size / 2);
            pz[i] = rnd.nextInt(-size / 2, size / 2);
            world.sample(px[i], pz[i], c);
            first[i] = c.height * 31 + c.fluidTop + c.biome.ordinal() * 7;
        }
        int mismatches = 0;
        for (int i = px.length - 1; i >= 0; i--) {
            again.sample(px[i], pz[i], c);
            if (first[i] != c.height * 31 + c.fluidTop + c.biome.ordinal() * 7) {
                mismatches++;
            }
        }

        long total = (long) n * n;
        StringBuilder s = new StringBuilder();
        s.append(String.format(Locale.ROOT, "=== seed %d  (%d x %d blocks, 1 px = %d blocks, %.0f ns/column) ===%n", seed, size, size, step,
                sampleMs * 1e6 / total));
        long ocean = 0;
        for (EvergardenBiome b : EvergardenBiome.values()) {
            if (b.ocean()) {
                ocean += biomeCount[b.ordinal()];
            }
        }
        s.append(String.format(Locale.ROOT, "ocean %.1f%%  land+inland water %.1f%%  dry land %.1f%%%n", 100.0 * ocean / total,
                100.0 * (total - ocean) / total, 100.0 * land / total));
        for (EvergardenBiome b : EvergardenBiome.values()) {
            s.append(String.format(Locale.ROOT, "  %-22s %6.2f%%%n", b.path, 100.0 * biomeCount[b.ordinal()] / total));
        }
        s.append(String.format(Locale.ROOT, "height min %.0f max %.0f; flat dry land (<=0.1 slope) %.1f%% of dry land%n", minH, maxH,
                100.0 * flat / Math.max(1, land)));
        s.append(String.format(Locale.ROOT, "river area (px): streams<11 %d, rivers 11-33 %d, great 33-85 %d, continental 85+ %d, lakes %d; widest %.0f%n",
                riverClass[0], riverClass[1], riverClass[2], riverClass[3], riverClass[4], maxW));
        s.append(String.format(Locale.ROOT, "volcano area %.2f%% (active %.2f%%); ground over a Webbed Nest %.2f%%%n", 100.0 * volcanoCols / total,
                100.0 * activeCols / total, 100.0 * nestCols / total));
        s.append(String.format(Locale.ROOT, "detail at (%d, %d): mean |dh| inside chunk %.4f (max %d), across chunk border %.4f (max %d), across cell border %.4f (max %d)%n",
                dcx, dcz, sumIn / Math.max(1, nIn), maxIn, sumChunk / Math.max(1, nChunk), maxChunk, sumCell / Math.max(1, nCell), maxCell));
        s.append(String.format(Locale.ROOT, "raised water columns %d, open sides (leaks) %d, level steps %d (tallest %d)%n", raised, leaks, steps, maxStep));
        s.append(String.format(Locale.ROOT, "determinism mismatches %d of %d%n", mismatches, px.length));
        return s.toString();
    }

    private static final int CELL_SIZE = EvergardenWorld.CELL;

    private static int waterRgb(Column c) {
        if (c.water == Column.WATER_CRATER) {
            return c.lava ? 0xff7a1a : 0x66b0ff;
        }
        if (c.water == Column.WATER_OCEAN) {
            return BIOME_RGB[c.biome.ordinal()];
        }
        // raised water gets lighter with its level, so steps show
        int lift = c.fluidTop == Column.NO_FLUID ? 0 : Math.min(90, (c.fluidTop - EvergardenWorld.SEA_TOP) * 3);
        return (0x30 + lift) << 16 | (0x80 + lift / 2) << 8 | 0xff;
    }

    private static int hypsometric(double h, boolean wet) {
        if (wet && h < 63) {
            double t = Math.max(0, Math.min(1, (h - 15) / 48.0));
            return (int) (20 + 50 * t) << 16 | (int) (50 + 110 * t) << 8 | (int) (110 + 130 * t);
        }
        double[][] stops = {{63, 0x6b, 0xa8, 0x5a}, {80, 0x9c, 0xc0, 0x6a}, {105, 0xd8, 0xcf, 0x8a}, {140, 0xb8, 0x93, 0x66},
                {190, 0x8c, 0x6f, 0x5a}, {240, 0xc8, 0xc4, 0xc0}, {300, 0xff, 0xff, 0xff}};
        for (int i = 1; i < stops.length; i++) {
            if (h <= stops[i][0]) {
                double t = Math.max(0, (h - stops[i - 1][0]) / (stops[i][0] - stops[i - 1][0]));
                int r = (int) (stops[i - 1][1] + t * (stops[i][1] - stops[i - 1][1]));
                int g = (int) (stops[i - 1][2] + t * (stops[i][2] - stops[i - 1][2]));
                int b = (int) (stops[i - 1][3] + t * (stops[i][3] - stops[i - 1][3]));
                return wet ? 0x3a90ff : r << 16 | g << 8 | b;
            }
        }
        return 0xffffff;
    }

    private static int shade(int rgb, double f) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * f), g = (int) Math.min(255, ((rgb >> 8) & 255) * f), b = (int) Math.min(255, (rgb & 255) * f);
        return r << 16 | g << 8 | b;
    }
}
