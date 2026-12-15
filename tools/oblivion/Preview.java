import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * Offline audit of the Oblivion core, from the map of a whole ocean down to the ground a rider crosses. Writes one sheet per
 * scale with every seed side by side, a sheet of vertical cuts, and metrics.txt. The close views are centred where a player
 * coming in at the world's origin would arrive.
 *
 * <pre>
 * javac -d OUT src/main/java/dev/zsskayr/merlins_inferno/worldgen/evergarden/core/Noise.java \
 *     src/main/java/dev/zsskayr/merlins_inferno/worldgen/oblivion/core/*.java tools/oblivion/Preview.java
 * java -Djava.awt.headless=true -cp OUT Preview OUT_DIR [SEED...]
 * </pre>
 */
public final class Preview {
    private static final long[] DEFAULT_SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};
    private static final int VIEW = 640, PAD = 14, HEAD = 34;
    private static final int WIDE = 40960, WIDE_STEP = 32;

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        long[] seeds = a.length > 1 ? Arrays.stream(a).skip(1).mapToLong(Long::parseLong).toArray() : DEFAULT_SEEDS;
        OblivionWorld[] worlds = Arrays.stream(seeds).mapToObj(OblivionWorld::new).toArray(OblivionWorld[]::new);
        int[][] arrivals = new int[seeds.length][];
        for (int i = 0; i < seeds.length; i++) {
            arrivals[i] = arrival(worlds[i], 0, 0);
        }
        int[] spans = {WIDE, 10240, 4096, 1024};
        String[] names = {"1_continental_40k", "2_regional_10k", "3_area_4k", "4_local_1k"};
        for (int s = 0; s < spans.length; s++) {
            BufferedImage[] views = new BufferedImage[seeds.length];
            String[] titles = new String[seeds.length];
            for (int i = 0; i < seeds.length; i++) {
                int cx = s == 0 ? 0 : arrivals[i][0], cz = s == 0 ? 0 : arrivals[i][1];
                views[i] = map(worlds[i], cx, cz, spans[s], arrivals[i], s == 3);
                titles[i] = String.format("seed %d   (%d, %d)", seeds[i], cx, cz);
            }
            sheet(new File(out, names[s] + ".png"), views, titles, spans[s], s == 3);
        }
        cuts(new File(out, "5_cuts.png"), worlds, seeds, arrivals);
        try (PrintWriter report = new PrintWriter(new File(out, "metrics.txt"), "UTF-8")) {
            for (int i = 0; i < seeds.length; i++) {
                String text = metrics(worlds[i], arrivals[i]);
                report.println(text);
                System.out.println(text);
            }
        }
    }

    /** The nearest land worth arriving on: {x, z, distance}. */
    private static int[] arrival(OblivionWorld world, int x, int z) {
        OblivionColumn c = new OblivionColumn();
        for (int ring = 0; ring < 400; ring++) {
            int r = ring * 32, points = Math.max(1, ring * 6);
            for (int i = 0; i < points; i++) {
                double angle = i * 2.0 * Math.PI / points;
                int px = x + (int) Math.round(r * Math.cos(angle)), pz = z + (int) Math.round(r * Math.sin(angle));
                if (world.habitable(px, pz, c)) {
                    return new int[] {px, pz, r};
                }
            }
        }
        return new int[] {x, z, -1};
    }

    // ---------------------------------------------------------------------------------------------------------- pictures

    private static int colour(double h, boolean sea, double shade) {
        if (sea) {
            double t = Math.max(0, Math.min(1, (h - 106) / 20.0));
            return rgb(120 + 95 * t, 22 + 50 * t * t, 8 + 8 * t);
        }
        double[][] stops = {{127, 44, 42, 46}, {140, 66, 64, 70}, {155, 98, 95, 100}, {175, 134, 128, 130}, {215, 178, 172, 172}, {280, 246, 244, 244}};
        for (int i = 1; i < stops.length; i++) {
            if (h <= stops[i][0] || i == stops.length - 1) {
                double t = Math.max(0, Math.min(1, (h - stops[i - 1][0]) / (stops[i][0] - stops[i - 1][0])));
                double[] p = stops[i - 1], q = stops[i];
                return rgb((p[1] + t * (q[1] - p[1])) * shade, (p[2] + t * (q[2] - p[2])) * shade, (p[3] + t * (q[3] - p[3])) * shade);
            }
        }
        return 0;
    }

    private static int rgb(double r, double g, double b) {
        return clamp(r) << 16 | clamp(g) << 8 | clamp(b);
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, v));
    }

    /** A shaded height map. The local one marks every step a rider would have to jump: yellow over 1 block, cyan over 3. */
    private static BufferedImage map(OblivionWorld world, int cx, int cz, int span, int[] arrival, boolean steps) {
        int n = steps ? span : VIEW;
        double px = span / (double) n;
        double[] h = new double[(n + 1) * (n + 1)];
        int[] top = new int[h.length];
        boolean[] sea = new boolean[h.length];
        IntStream.rangeClosed(0, n).parallel().forEach(j -> {
            OblivionColumn c = new OblivionColumn();
            for (int i = 0; i <= n; i++) {
                world.sample((int) Math.floor(cx - span / 2.0 + i * px), (int) Math.floor(cz - span / 2.0 + j * px), c);
                int k = j * (n + 1) + i;
                h[k] = c.height;
                top[k] = c.top;
                sea[k] = c.sea;
            }
        });
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        double exaggeration = 1.4 + Math.log(px + 1) * 0.5;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int k = j * (n + 1) + i;
                double slope = ((h[k + 1] - h[k]) + (h[k + n + 1] - h[k])) / px;
                int colour = colour(h[k], sea[k], Math.max(0.5, Math.min(1.6, 1.0 + slope * exaggeration)));
                if (steps && !sea[k]) {
                    int step = Math.max(sea[k + 1] ? 0 : Math.abs(top[k + 1] - top[k]), sea[k + n + 1] ? 0 : Math.abs(top[k + n + 1] - top[k]));
                    colour = step > 3 ? 0x2fd8e8 : step > 1 ? 0xf2c230 : top[k] % 5 == 0 && top[k + 1] % 5 != 0 ? rgb(150, 146, 150) : colour;
                }
                img.setRGB(i, j, colour);
            }
        }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int ax = (int) ((arrival[0] - cx + span / 2.0) / px), az = (int) ((arrival[1] - cz + span / 2.0) / px);
        g.setColor(new Color(0x35d07f));
        g.setStroke(new BasicStroke(n / 320f));
        g.drawOval(ax - n / 100, az - n / 100, n / 50, n / 50);
        g.dispose();
        return img;
    }

    private static Graphics2D paper(BufferedImage sheet) {
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x141316));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        return g;
    }

    private static void sheet(File file, BufferedImage[] views, String[] titles, int span, boolean steps) throws Exception {
        int cols = 3, rows = (views.length + 1 + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * (VIEW + PAD) + PAD, rows * (VIEW + HEAD) + PAD, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper(sheet);
        for (int i = 0; i <= views.length; i++) {
            int x = PAD + i % cols * (VIEW + PAD), y = HEAD + i / cols * (VIEW + HEAD);
            if (i == views.length) {
                legend(g, x, y, span, steps);
                break;
            }
            g.setFont(new Font("Segoe UI", Font.PLAIN, 18));
            g.setColor(Color.WHITE);
            g.drawString(titles[i], x, y - 10);
            g.drawImage(views[i], x, y, VIEW, VIEW, null);
        }
        ImageIO.write(sheet, "png", file);
    }

    private static void legend(Graphics2D g, int x, int y, int span, boolean steps) {
        g.setFont(new Font("Segoe UI", Font.PLAIN, 20));
        g.setColor(Color.WHITE);
        g.drawString(String.format(Locale.GERMANY, "%,d x %,d blocos", span, span), x + 20, y + 40);
        int bar = span / 4;
        g.fillRect(x + 20, y + 62, VIEW / 4, 4);
        g.drawString(String.format(Locale.GERMANY, "%,d blocos", bar), x + 30 + VIEW / 4, y + 72);
        int[] levels = {110, 124, 130, 145, 160, 180, 215, 270};
        for (int i = 0; i < levels.length; i++) {
            g.setColor(new Color(colour(levels[i], levels[i] < OblivionWorld.SEA_TOP, 1.0)));
            g.fillRect(x + 20, y + 110 + i * 34, 44, 26);
            g.setColor(Color.WHITE);
            g.drawString(levels[i] < OblivionWorld.SEA_TOP ? "lava, leito em Y " + levels[i] : "Y " + levels[i], x + 78, y + 130 + i * 34);
        }
        int ly = y + 130 + levels.length * 34 + 16;
        g.setColor(new Color(0x35d07f));
        g.drawOval(x + 32, ly - 16, 18, 18);
        g.setColor(Color.WHITE);
        g.drawString("chegada pela origem do mundo", x + 78, ly);
        if (steps) {
            g.setColor(new Color(0xf2c230));
            g.fillRect(x + 20, ly + 18, 44, 26);
            g.setColor(new Color(0x2fd8e8));
            g.fillRect(x + 20, ly + 52, 44, 26);
            g.setColor(Color.WHITE);
            g.drawString("degrau maior que 1 bloco", x + 78, ly + 38);
            g.drawString("degrau maior que 3 blocos", x + 78, ly + 72);
            g.drawString("linhas claras: curvas de nível a cada 5 blocos", x + 20, ly + 112);
        }
    }

    /** West to east cuts through the arrival: a long one, 4 times taller than it is, and a short one at true proportions. */
    private static void cuts(File file, OblivionWorld[] worlds, long[] seeds, int[][] arrivals) throws Exception {
        int w = 1920, longH = 260, shortH = 130, block = longH + shortH + 2 * HEAD;
        BufferedImage sheet = new BufferedImage(w + 2 * PAD, worlds.length * block + PAD, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper(sheet);
        for (int i = 0; i < worlds.length; i++) {
            int y = i * block + HEAD;
            g.setFont(new Font("Segoe UI", Font.PLAIN, 18));
            g.setColor(Color.WHITE);
            g.drawString(String.format(Locale.GERMANY, "seed %d: 7.680 blocos de oeste a leste, altura ampliada 4x (Y 60 a 320)", seeds[i]), PAD, y - 10);
            cut(sheet, worlds[i], arrivals[i], PAD, y, w, longH, 4.0, 60, 1.0);
            y += longH + HEAD;
            g.drawString("1.920 blocos em proporção real, centrados na chegada (Y 90 a 220)", PAD, y - 10);
            cut(sheet, worlds[i], arrivals[i], PAD, y, w, shortH, 1.0, 90, 1.0);
        }
        ImageIO.write(sheet, "png", file);
    }

    private static void cut(BufferedImage sheet, OblivionWorld world, int[] at, int x0, int y0, int w, int h, double blocksPerPx, int baseY, double yPerPx) {
        OblivionColumn c = new OblivionColumn();
        for (int i = 0; i < w; i++) {
            world.sample(at[0] + (int) ((i - w / 2) * blocksPerPx), at[1], c);
            for (int j = 0; j < h; j++) {
                double y = baseY + (h - 1 - j) * yPerPx;
                int colour = y <= c.top ? (c.top - y < 3 ? 0x8f8a90 : 0x3a373c) : y <= OblivionWorld.SEA_TOP && c.sea ? 0xd8480f : 0xc9c6c8;
                sheet.setRGB(x0 + i, y0 + j, colour);
            }
        }
    }

    // ----------------------------------------------------------------------------------------------------------- metrics

    private static String metrics(OblivionWorld world, int[] arrival) {
        int n = WIDE / WIDE_STEP;
        double cell = WIDE_STEP * (double) WIDE_STEP;
        boolean[] sea = new boolean[n * n];
        float[] belt = new float[n * n], plateau = new float[n * n], height = new float[n * n], flat = new float[n * n], cliff = new float[n * n];
        IntStream.range(0, n).parallel().forEach(j -> {
            OblivionColumn c = new OblivionColumn();
            for (int i = 0; i < n; i++) {
                world.sample(-WIDE / 2 + i * WIDE_STEP, -WIDE / 2 + j * WIDE_STEP, c);
                int k = j * n + i;
                sea[k] = c.sea;
                belt[k] = (float) c.belt;
                plateau[k] = (float) c.plateau;
                height[k] = (float) c.height;
                flat[k] = (float) c.flat;
                cliff[k] = (float) c.cliff;
            }
        });
        // landmasses
        int[] id = new int[n * n], queue = new int[n * n];
        List<int[]> masses = new ArrayList<>(); // {id, cells}
        long land = 0, beltCells = 0, plateauCells = 0, plains = 0, shore = 0, cliffs = 0;
        for (int s = 0; s < n * n; s++) {
            if (sea[s]) {
                continue;
            }
            land++;
            beltCells += belt[s] > 0.3 ? 1 : 0;
            plateauCells += plateau[s] > 0.5 ? 1 : 0;
            plains += belt[s] < 0.05 && flat[s] > 0.6 && plateau[s] < 0.1 ? 1 : 0;
            int x = s % n, z = s / n;
            if (x > 0 && sea[s - 1] || x < n - 1 && sea[s + 1] || z > 0 && sea[s - n] || z < n - 1 && sea[s + n]) {
                shore++;
                cliffs += cliff[s] > 0.5 ? 1 : 0;
            }
            if (id[s] != 0) {
                continue;
            }
            int mass = masses.size() + 1, head = 0, tail = 0;
            queue[tail++] = s;
            id[s] = mass;
            while (head < tail) {
                int k = queue[head++];
                for (int m : around(k, n)) {
                    if (m >= 0 && !sea[m] && id[m] == 0) {
                        id[m] = mass;
                        queue[tail++] = m;
                    }
                }
            }
            masses.add(new int[] {mass, tail});
        }
        List<int[]> bySize = new ArrayList<>(masses);
        bySize.sort((p, q) -> q[1] - p[1]);

        StringBuilder out = new StringBuilder();
        line(out, "=== seed %d ===", world.seed());
        line(out, "land %.1f%% of 40,960 x 40,960; of the land: ranges %.1f%%, plateaus %.1f%%, great plains %.1f%%; cliff shore %.0f%%",
                100.0 * land / (n * n), 100.0 * beltCells / land, 100.0 * plateauCells / land, 100.0 * plains / land, 100.0 * cliffs / Math.max(1, shore));
        StringBuilder largest = new StringBuilder();
        int continents = 0, islands = 0;
        for (int[] m : bySize) {
            double diameter = 2 * Math.sqrt(m[1] * cell / Math.PI);
            if (diameter >= 3000) {
                continents++;
                if (continents <= 6) {
                    largest.append(String.format(Locale.ROOT, " %.0f (%.0f%%)", diameter, 100.0 * m[1] / land));
                }
            } else {
                islands++;
            }
        }
        line(out, "landmasses 3000+ across: %d; smaller islands: %d; largest, equivalent diameter (share of land):%s", continents, islands, largest);
        line(out, "narrowest strait from each of the 8 largest to another landmass 3000+ across: %s", straits(id, n, bySize));
        float[] dry = new float[(int) land];
        int d = 0;
        for (int k = 0; k < n * n; k++) {
            if (!sea[k]) {
                dry[d++] = height[k];
            }
        }
        Arrays.sort(dry);
        line(out, "land height p5 %.0f, median %.0f, p95 %.0f, highest %.0f", dry[(int) (land * 0.05)], dry[(int) (land / 2)], dry[(int) (land * 0.95)], dry[(int) land - 1]);
        rides(out, world);
        reliefs(out, world);
        arrivals(out, world, arrival, id, n, masses, cell);
        return out.toString();
    }

    private static int[] around(int k, int n) {
        int x = k % n, z = k / n;
        return new int[] {x > 0 ? k - 1 : -1, x < n - 1 ? k + 1 : -1, z > 0 ? k - n : -1, z < n - 1 ? k + n : -1};
    }

    /** Lava to cross from each of the largest landmasses to the nearest other continent. */
    private static String straits(int[] id, int n, List<int[]> bySize) {
        boolean[] big = new boolean[bySize.size() + 1];
        for (int[] m : bySize) {
            big[m[0]] = 2 * Math.sqrt(m[1] * (double) WIDE_STEP * WIDE_STEP / Math.PI) >= 3000;
        }
        List<String> widths = new ArrayList<>();
        for (int c = 0; c < Math.min(8, bySize.size()) && big[bySize.get(c)[0]]; c++) {
            int from = bySize.get(c)[0], count = 0;
            int[] xs = new int[id.length], zs = new int[id.length];
            for (int k = 0; k < id.length; k++) {
                if (id[k] == from && Arrays.stream(around(k, n)).anyMatch(m -> m >= 0 && id[m] != from)) {
                    xs[count] = k % n;
                    zs[count++] = k / n;
                }
            }
            int shores = count;
            double best = IntStream.range(0, id.length).parallel().filter(k -> id[k] != 0 && id[k] != from && big[id[k]]
                    && Arrays.stream(around(k, n)).anyMatch(m -> m >= 0 && id[m] == 0)).mapToDouble(k -> {
                        int x = k % n, z = k / n;
                        long near = Long.MAX_VALUE;
                        for (int i = 0; i < shores; i++) {
                            long dx = xs[i] - x, dz = zs[i] - z;
                            near = Math.min(near, dx * dx + dz * dz);
                        }
                        return Math.sqrt(near);
                    }).min().orElse(Double.NaN);
            widths.add(String.format(Locale.ROOT, "%.0f", best * WIDE_STEP));
        }
        return String.join(", ", widths);
    }

    /** Straight rides of 2000 blocks: how often the ground steps, in open country and in the ranges, and how far land runs. */
    private static void rides(StringBuilder out, OblivionWorld world) {
        long[] t = IntStream.range(0, 600).parallel().mapToObj(ride -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 31 + ride);
            double x = random.nextInt(-18000, 18000), z = random.nextInt(-18000, 18000), a = random.nextDouble() * Math.PI * 2;
            OblivionColumn c = new OblivionColumn();
            long[] r = new long[8];
            int prev = Integer.MIN_VALUE;
            for (int i = 0; i < 2000; i++) {
                world.sample((int) Math.floor(x + Math.cos(a) * i), (int) Math.floor(z + Math.sin(a) * i), c);
                if (c.sea) {
                    prev = Integer.MIN_VALUE;
                    continue;
                }
                if (prev != Integer.MIN_VALUE) {
                    int step = Math.abs(c.top - prev), at = c.belt > 0.05 ? 4 : 0;
                    r[at]++;
                    r[at + 1] += step > 1 ? 1 : 0;
                    r[at + 2] += step > 3 ? 1 : 0;
                    r[at + 3] += step > 8 ? 1 : 0;
                }
                prev = c.top;
            }
            return r;
        }).reduce(new long[8], (p, q) -> {
            long[] sum = new long[8];
            for (int i = 0; i < 8; i++) {
                sum[i] = p[i] + q[i];
            }
            return sum;
        });
        for (int at = 0; at < 8; at += 4) {
            line(out, "%s: steps over 1 block %.2f%%, over 3 %.3f%%, over 8 %.4f%% of %d blocks ridden", at == 0 ? "open country" : "ranges",
                    100.0 * t[at + 1] / t[at], 100.0 * t[at + 2] / t[at], 100.0 * t[at + 3] / t[at], t[at]);
        }
    }

    /** Height range within 64 x 64 windows, the measure taken of the old terrain (median 91 to 97). */
    private static void reliefs(StringBuilder out, OblivionWorld world) {
        double[] r = IntStream.range(0, 3000).parallel().mapToDouble(i -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 17 + i);
            int x = random.nextInt(-18000, 18000), z = random.nextInt(-18000, 18000);
            OblivionColumn c = new OblivionColumn();
            double[] h = new double[256];
            for (int k = 0; k < 256; k++) {
                world.sample(x + (k & 15) * 4, z + (k >> 4) * 4, c);
                if (c.sea) {
                    return -1;
                }
                h[k] = c.height;
            }
            Arrays.sort(h);
            return h[243] - h[12];
        }).filter(v -> v >= 0).sorted().toArray();
        line(out, "relief within 64 x 64: median %.0f, p90 %.0f", r[r.length / 2], r[(int) (r.length * 0.9)]);
    }

    /** Where portals opened anywhere would lead: how far land is, and how much of it there is to live on. */
    private static void arrivals(StringBuilder out, OblivionWorld world, int[] origin, int[] id, int n, List<int[]> masses, double cell) {
        int tries = 400;
        double[][] found = IntStream.range(0, tries).parallel().mapToObj(i -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 13 + i);
            int[] at = arrival(world, random.nextInt(-14000, 14000), random.nextInt(-14000, 14000));
            int gx = Math.floorDiv(at[0] + WIDE / 2, WIDE_STEP), gz = Math.floorDiv(at[1] + WIDE / 2, WIDE_STEP);
            int mass = gx < 0 || gz < 0 || gx >= n || gz >= n ? 0 : id[gz * n + gx];
            return new double[] {at[2], mass == 0 ? 0 : masses.get(mass - 1)[1] * cell};
        }).toArray(double[][]::new);
        double[] distance = Arrays.stream(found).mapToDouble(f -> f[0]).sorted().toArray(), area = Arrays.stream(found).mapToDouble(f -> f[1]).sorted().toArray();
        line(out, "arrivals from %d random places: land at median %.0f, p95 %.0f, farthest %.0f blocks; landmass p5 %.1f km2, smallest %.1f km2", tries,
                distance[tries / 2], distance[(int) (tries * 0.95)], distance[tries - 1], area[(int) (tries * 0.05)] / 1e6, area[0] / 1e6);
        line(out, "arrival from the origin: (%d, %d), %d blocks away", origin[0], origin[1], origin[2]);
    }

    private static void line(StringBuilder out, String format, Object... args) {
        out.append(String.format(Locale.ROOT, format, args)).append('\n');
    }
}
