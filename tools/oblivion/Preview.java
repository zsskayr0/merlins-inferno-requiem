import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.HauntedTrees;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.LavaRivers;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionArrival;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionBiome;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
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
 * scale with every seed side by side (relief, biomes, rivers), a sheet of vertical cuts, and metrics.txt. The close views are centred where a player
 * coming in at the world's origin would arrive.
 *
 * <pre>
 * javac -d OUT src/main/java/dev/zsskayr/merlins_inferno/worldgen/evergarden/core/Noise.java \
 *     src/main/java/dev/zsskayr/merlins_inferno/worldgen/GridCaches.java \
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
            OblivionArrival.Place p = new OblivionArrival(worlds[i]).find(0, 0, 6000, true);
            arrivals[i] = new int[] {p.x(), p.z(), p.distance(), p.walk()};
        }
        int[] spans = {WIDE, 10240, 4096, 1024, WIDE, 10240, 4096, 10240};
        String[] names = {"1_relief_40k", "2_relief_10k", "3_relief_4k", "4_local_1k", "6_biomes_40k", "7_biomes_10k", "8_biomes_4k_trees", "9_rivers_10k"};
        Mode[] modes = {Mode.RELIEF, Mode.RELIEF, Mode.RELIEF, Mode.LOCAL, Mode.BIOMES, Mode.BIOMES, Mode.BIOMES, Mode.RIVERS};
        for (int s = 0; s < spans.length; s++) {
            BufferedImage[] views = new BufferedImage[seeds.length];
            String[] titles = new String[seeds.length];
            for (int i = 0; i < seeds.length; i++) {
                int cx = spans[s] == WIDE ? 0 : arrivals[i][0], cz = spans[s] == WIDE ? 0 : arrivals[i][1];
                views[i] = map(worlds[i], cx, cz, spans[s], arrivals[i], modes[s]);
                titles[i] = String.format("seed %d   (%d, %d)", seeds[i], cx, cz);
            }
            sheet(new File(out, names[s] + ".png"), views, titles, spans[s], modes[s]);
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

    private enum Mode {
        RELIEF, LOCAL, BIOMES, RIVERS
    }

    private static final int[] BIOME_RGB = {0x8b878f, 0x4a6f8f, 0xa3202e, 0x8f4a3e, 0x9a7a52, 0x3d3b52, 0xd9d4c8, 0xd86f9a, 0xf2e08a};
    private static final String[] BIOME_NAME = {"Ashen Fields", "Haunted Forest", "Crimson Forest", "Nether Wastes", "Soul Sand Valley", "Basalt Deltas",
            "Withered Hills", "Carnal Heap", "Ashen Shore"};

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

    /** A shaded map. The local one marks every step a rider would have to jump: yellow over 1 block, cyan over 3. */
    private static BufferedImage map(OblivionWorld world, int cx, int cz, int span, int[] arrival, Mode mode) {
        int n = mode == Mode.LOCAL ? span : VIEW;
        double px = span / (double) n;
        double[] h = new double[(n + 1) * (n + 1)];
        int[] top = new int[h.length];
        int[] lava = new int[h.length];
        byte[] biome = new byte[h.length];
        IntStream.rangeClosed(0, n).parallel().forEach(j -> {
            OblivionColumn c = new OblivionColumn();
            for (int i = 0; i <= n; i++) {
                world.sample((int) Math.floor(cx - span / 2.0 + i * px), (int) Math.floor(cz - span / 2.0 + j * px), c);
                int k = j * (n + 1) + i;
                h[k] = c.height;
                top[k] = c.top;
                lava[k] = c.lava;
                biome[k] = (byte) c.biome.ordinal();
            }
        });
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        double exaggeration = 1.4 + Math.log(px + 1) * 0.5;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int k = j * (n + 1) + i;
                double slope = ((h[k + 1] - h[k]) + (h[k + n + 1] - h[k])) / px;
                double shade = Math.max(0.5, Math.min(1.6, 1.0 + slope * exaggeration));
                boolean sea = lava[k] == OblivionColumn.LAVA_OCEAN;
                int colour = colour(h[k], sea, shade);
                if (mode == Mode.BIOMES) {
                    int b = BIOME_RGB[biome[k]];
                    double f = sea ? 0.28 : 0.75 + 0.25 * shade;
                    colour = rgb((b >> 16) * f + (sea ? 70 : 0), (b >> 8 & 255) * f, (b & 255) * f);
                } else if (mode == Mode.RIVERS) {
                    double g = 40 + Math.max(0, Math.min(90, (h[k] - 127) * 0.75));
                    colour = sea ? 0x4a0f08 : rgb(g * shade, g * shade, g * shade * 1.05);
                }
                if (lava[k] >= OblivionColumn.LAVA_RIVER) {
                    colour = lava[k] == OblivionColumn.LAVA_LAKE ? 0xffc23a : 0xff7a1c;
                } else if (mode == Mode.LOCAL && !sea) {
                    int step = Math.max(lava[k + 1] != 0 ? 0 : Math.abs(top[k + 1] - top[k]), lava[k + n + 1] != 0 ? 0 : Math.abs(top[k + n + 1] - top[k]));
                    colour = step > 3 ? 0x2fd8e8 : step > 1 ? 0xf2e230 : top[k] % 5 == 0 && top[k + 1] % 5 != 0 ? rgb(150, 146, 150) : colour;
                }
                img.setRGB(i, j, colour);
            }
        }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double left = cx - span / 2.0, up = cz - span / 2.0;
        if (span >= 10000) {
            rivers(g, world, left, up, span, px, mode == Mode.RIVERS);
        }
        if (mode != Mode.LOCAL) {
            volcanoes(g, world, left, up, span, px);
        }
        if (span <= 4096 && (mode == Mode.LOCAL || mode == Mode.BIOMES)) {
            HauntedTrees trees = new HauntedTrees(world);
            OblivionColumn c = new OblivionColumn();
            for (int tz = (int) (up / HauntedTrees.CELL); tz <= (up + span) / HauntedTrees.CELL; tz++) {
                for (int tx = (int) (left / HauntedTrees.CELL); tx <= (left + span) / HauntedTrees.CELL; tx++) {
                    int[] tree = trees.tree(tx, tz, c);
                    if (tree != null && (mode == Mode.LOCAL || c.biome != OblivionBiome.HAUNTED_FOREST)) {
                        double size = mode == Mode.LOCAL ? 11 : 5;
                        double x = (tree[0] - left) / px, y = (tree[2] - up) / px;
                        g.setColor(Color.BLACK);
                        g.fill(new Ellipse2D.Double(x - size / 2 - 1, y - size / 2 - 1, size + 2, size + 2));
                        g.setColor(new Color(0x59e0ff));
                        g.fill(new Ellipse2D.Double(x - size / 2, y - size / 2, size, size));
                    }
                }
            }
        }
        double ax = (arrival[0] - left) / px, az = (arrival[1] - up) / px;
        g.setColor(new Color(0x35d07f));
        g.setStroke(new BasicStroke(n / 320f));
        g.draw(new Ellipse2D.Double(ax - n / 100.0, az - n / 100.0, n / 50.0, n / 50.0));
        g.dispose();
        return img;
    }

    /** The drainage itself, drawn from its nodes: at these scales a brook is narrower than a pixel. */
    private static void rivers(Graphics2D g, OblivionWorld world, double left, double up, int span, double px, boolean marks) {
        LavaRivers.Node a = new LavaRivers.Node(), b = new LavaRivers.Node();
        OblivionColumn c = new OblivionColumn();
        int cell = LavaRivers.CELL;
        for (int j = (int) Math.floor(up / cell); j <= (up + span) / cell; j++) {
            for (int i = (int) Math.floor(left / cell); i <= (left + span) / cell; i++) {
                world.rivers().node(i, j, a);
                if (!a.stream() || a.down < 0) {
                    continue;
                }
                double width = LavaRivers.widthOf(a.flow);
                if (px > 40 && width < 16) {
                    continue;
                }
                world.sample((int) a.x, (int) a.z, c);
                if (c.belt > 0.4 && width < 46) {
                    continue; // the ranges swallow the lesser rivers
                }
                world.rivers().node(i + a.stepX(), j + a.stepZ(), b);
                g.setColor(new Color(0xff8a24));
                g.setStroke(new BasicStroke((float) Math.max(px > 40 ? 1.0 : 0.8, width / px), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double((a.x - left) / px, (a.z - up) / px, (b.x - left) / px, (b.z - up) / px));
                if (marks) {
                    if (b.sea) {
                        double x = (a.x + b.x) / 2, z = (a.z + b.z) / 2, s = Math.min(14, 5 + width / 10);
                        g.setColor(new Color(0x48b8ff));
                        g.fill(new Ellipse2D.Double((x - left) / px - s / 2, (z - up) / px - s / 2, s, s));
                    }
                }
            }
        }
        for (int j = (int) Math.floor(up / cell); marks && j <= (up + span) / cell; j++) {
            for (int i = (int) Math.floor(left / cell); i <= (left + span) / cell; i++) {
                for (double[] fall : real(world, i, j, c)) {
                    double s = fall[2] >= 8 ? 8 : 5;
                    g.setColor(new Color(0xffffff));
                    g.fill(new Ellipse2D.Double((fall[0] - left) / px - s / 2, (fall[1] - up) / px - s / 2, s, s));
                }
            }
        }
    }

    /** The falls of a cell, less those on lesser rivers that the ranges swallow. */
    private static List<double[]> real(OblivionWorld world, int cx, int cz, OblivionColumn c) {
        List<double[]> falls = new ArrayList<>();
        for (double[] fall : world.rivers().falls(cx, cz)) {
            world.sample((int) fall[0], (int) fall[1], c);
            if (c.belt < 0.1 && c.elevation > 0) {
                falls.add(fall);
            }
        }
        return falls;
    }

    private static void volcanoes(Graphics2D g, OblivionWorld world, double left, double up, int span, double px) {
        int cell = OblivionWorld.VOLCANO_CELL;
        for (int j = (int) Math.floor(up / cell); j <= (up + span) / cell; j++) {
            for (int i = (int) Math.floor(left / cell); i <= (left + span) / cell; i++) {
                OblivionWorld.Volcano v = world.volcanoOf(i, j);
                if (v != null) {
                    double x = (v.x() - left) / px, y = (v.z() - up) / px, s = px > 40 ? 5 : 8;
                    Path2D mark = new Path2D.Double();
                    mark.moveTo(x, y - s);
                    mark.lineTo(x + s, y + s * 0.7);
                    mark.lineTo(x - s, y + s * 0.7);
                    mark.closePath();
                    g.setColor(new Color(v.active() ? 0xffe34d : 0xffffff));
                    g.fill(mark);
                    g.setColor(Color.BLACK);
                    g.setStroke(new BasicStroke(1f));
                    g.draw(mark);
                }
            }
        }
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

    private static void sheet(File file, BufferedImage[] views, String[] titles, int span, Mode mode) throws Exception {
        int cols = 3, rows = (views.length + 1 + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * (VIEW + PAD) + PAD, rows * (VIEW + HEAD) + PAD, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper(sheet);
        for (int i = 0; i <= views.length; i++) {
            int x = PAD + i % cols * (VIEW + PAD), y = HEAD + i / cols * (VIEW + HEAD);
            if (i == views.length) {
                legend(g, x, y, span, mode);
                break;
            }
            g.setFont(new Font("Segoe UI", Font.PLAIN, 18));
            g.setColor(Color.WHITE);
            g.drawString(titles[i], x, y - 10);
            g.drawImage(views[i], x, y, VIEW, VIEW, null);
        }
        ImageIO.write(sheet, "png", file);
    }

    private static void legend(Graphics2D g, int x, int y, int span, Mode mode) {
        g.setFont(new Font("Segoe UI", Font.PLAIN, 20));
        g.setColor(Color.WHITE);
        g.drawString(String.format(Locale.GERMANY, "%,d x %,d blocos", span, span), x + 20, y + 40);
        g.fillRect(x + 20, y + 62, VIEW / 4, 4);
        g.drawString(String.format(Locale.GERMANY, "%,d blocos", span / 4), x + 30 + VIEW / 4, y + 72);
        int at = y + 110;
        if (mode == Mode.BIOMES) {
            for (int i = 0; i < BIOME_RGB.length; i++) {
                at = key(g, x, at, BIOME_RGB[i], BIOME_NAME[i]);
            }
            at = key(g, x, at, 0x5a1510, "oceano de lava, no tom do bioma vizinho");
        } else if (mode != Mode.RIVERS) {
            for (int level : new int[] {110, 124, 130, 145, 160, 180, 215, 270}) {
                boolean sea = level < OblivionWorld.SEA_TOP;
                at = key(g, x, at, colour(level, sea, 1.0), sea ? "oceano, leito em Y " + level : "Y " + level);
            }
        }
        at = key(g, x, at, 0xff7a1c, "rio de lava ou cratera com lava");
        at = key(g, x, at, 0xffc23a, "lago de lava");
        if (mode == Mode.RIVERS) {
            at = key(g, x, at, 0x48b8ff, "desembocadura");
            at = key(g, x, at, 0xffffff, "cachoeira, queda de 3 blocos ou mais");
        }
        if (mode != Mode.LOCAL) {
            at = key(g, x, at, 0xffe34d, "triângulo: vulcão ativo (branco: extinto)");
        }
        if (mode == Mode.LOCAL || mode == Mode.BIOMES && span <= 4096) {
            at = key(g, x, at, 0x59e0ff, mode == Mode.LOCAL ? "Haunted Tree" : "Haunted Tree isolada, fora da floresta");
        }
        if (mode == Mode.LOCAL) {
            at = key(g, x, at, 0xf2e230, "degrau maior que 1 bloco");
            at = key(g, x, at, 0x2fd8e8, "degrau maior que 3 blocos");
        }
        key(g, x, at, 0x35d07f, "círculo: chegada pela origem do mundo");
    }

    private static int key(Graphics2D g, int x, int y, int rgb, String text) {
        g.setColor(new Color(rgb));
        g.fillRect(x + 20, y, 44, 24);
        g.setColor(Color.WHITE);
        g.drawString(text, x + 78, y + 19);
        return y + 32;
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
                int colour = y <= c.top ? (c.top - y < 3 ? 0x8f8a90 : 0x3a373c) : y <= c.fluidTop ? 0xd8480f : 0xc9c6c8;
                sheet.setRGB(x0 + i, y0 + j, colour);
            }
        }
    }

    // ----------------------------------------------------------------------------------------------------------- metrics

    private static String metrics(OblivionWorld world, int[] arrival) {
        int n = WIDE / WIDE_STEP;
        double cell = WIDE_STEP * (double) WIDE_STEP;
        boolean[] sea = new boolean[n * n];
        byte[] kinds = new byte[n * n], biomes = new byte[n * n];
        float[] belt = new float[n * n], plateau = new float[n * n], height = new float[n * n], flat = new float[n * n], cliff = new float[n * n];
        IntStream.range(0, n).parallel().forEach(j -> {
            OblivionColumn c = new OblivionColumn();
            for (int i = 0; i < n; i++) {
                world.sample(-WIDE / 2 + i * WIDE_STEP, -WIDE / 2 + j * WIDE_STEP, c);
                int k = j * n + i;
                sea[k] = c.lava == OblivionColumn.LAVA_OCEAN;
                kinds[k] = (byte) c.lava;
                biomes[k] = (byte) c.biome.ordinal();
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
        long[] share = new long[BIOME_RGB.length];
        long lakes = 0, river = 0;
        for (int k = 0; k < n * n; k++) {
            if (!sea[k]) {
                share[biomes[k]]++;
                lakes += kinds[k] == OblivionColumn.LAVA_LAKE ? 1 : 0;
                river += kinds[k] == OblivionColumn.LAVA_RIVER ? 1 : 0;
            }
        }
        StringBuilder mix = new StringBuilder();
        for (int b = 0; b < share.length; b++) {
            mix.append(String.format(Locale.ROOT, "%s %s %.1f%%", b == 0 ? "" : ",", BIOME_NAME[b], 100.0 * share[b] / land));
        }
        line(out, "biomes, share of land:%s", mix);
        hydrology(out, world, 100.0 * river / land, 100.0 * lakes / land);
        cones(out, world);
        lone(out, world);
        rides(out, world);
        leaks(out, world);
        reliefs(out, world);
        arrivals(out, world, arrival);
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

    /** Rivers as a network, over the whole map. */
    private static void hydrology(StringBuilder out, OblivionWorld world, double river, double lake) {
        int half = WIDE / 2 / LavaRivers.CELL, mouths = 0, wideMouths = 0, joins = 0, falls = 0, tallest = 0, basins = 0, streams = 0, widest = 0;
        LavaRivers.Node a = new LavaRivers.Node(), b = new LavaRivers.Node();
        java.util.Map<Long, Integer> fed = new java.util.HashMap<>();
        java.util.Map<Long, Integer> length = new java.util.HashMap<>();
        for (int j = -half; j < half; j++) {
            for (int i = -half; i < half; i++) {
                world.rivers().node(i, j, a);
                if (!a.stream()) {
                    continue;
                }
                streams++;
                basins += a.basin ? 1 : 0;
                widest = Math.max(widest, (int) LavaRivers.widthOf(a.flow));
                if (a.down < 0) {
                    continue;
                }
                int bi = i + a.stepX(), bj = j + a.stepZ();
                world.rivers().node(bi, bj, b);
                if (b.sea) {
                    mouths++;
                    wideMouths += LavaRivers.widthOf(a.flow) >= 20 ? 1 : 0;
                } else if (fed.merge((long) bi << 32 ^ bj & 0xFFFFFFFFL, 1, Integer::sum) == 2) {
                    joins++;
                }
            }
        }
        OblivionColumn c = new OblivionColumn();
        int tarns = 0, square = LavaRivers.tarnSize();
        for (int j = -half; j < half; j++) {
            for (int i = -half; i < half; i++) {
                for (double[] fall : real(world, i, j, c)) {
                    falls++;
                    tallest = Math.max(tallest, (int) Math.round(fall[2]));
                }
            }
        }
        for (int j = -WIDE / 2 / square; j < WIDE / 2 / square; j++) {
            for (int i = -WIDE / 2 / square; i < WIDE / 2 / square; i++) {
                tarns += world.rivers().tarn(i, j).length > 0 ? 1 : 0;
            }
        }
        // the longest course: follow every spring down
        double longest = 0;
        for (int j = -half; j < half; j++) {
            for (int i = -half; i < half; i++) {
                world.rivers().node(i, j, a);
                if (!a.stream() || a.flow > 3) {
                    continue;
                }
                double run = 0;
                int ci = i, cj = j;
                for (int hop = 0; hop < 200 && !a.sea && a.down >= 0; hop++) {
                    double ax = a.x, az = a.z;
                    ci += a.stepX();
                    cj += a.stepZ();
                    world.rivers().node(ci, cj, a);
                    run += Math.hypot(a.x - ax, a.z - az);
                }
                longest = Math.max(longest, run);
            }
        }
        line(out, "rivers: %.1f%% of land, lakes %.1f%%; %d mouths (%d of them 20+ wide), %d confluences, %d lakes on rivers, %d closed basins, %d lavafalls of 3+ (tallest %d), widest %d, longest course %.0f blocks",
                river, lake, mouths, wideMouths, joins, tarns, basins, falls, tallest, widest, longest);
    }

    private static void cones(StringBuilder out, OblivionWorld world) {
        int half = WIDE / 2 / OblivionWorld.VOLCANO_CELL, count = 0, active = 0, islands = 0;
        double low = 1e9, high = 0;
        for (int j = -half; j < half; j++) {
            for (int i = -half; i < half; i++) {
                OblivionWorld.Volcano v = world.volcanoOf(i, j);
                if (v != null) {
                    count++;
                    active += v.active() ? 1 : 0;
                    islands += v.base() < OblivionWorld.SEA_TOP ? 1 : 0;
                    low = Math.min(low, v.peak());
                    high = Math.max(high, v.peak());
                }
            }
        }
        line(out, "volcanoes: %d (%d active, %d rising from the ocean), rims from Y %.0f to %.0f", count, active, islands, low, high);
    }

    /** Lone Haunted Trees: how many, per biome, over 8192 x 8192. */
    private static void lone(StringBuilder out, OblivionWorld world) {
        int half = 4096 / HauntedTrees.CELL;
        HauntedTrees trees = new HauntedTrees(world);
        long[][] t = IntStream.range(-half, half).parallel().mapToObj(j -> {
            long[][] row = new long[2][BIOME_RGB.length];
            OblivionColumn c = new OblivionColumn();
            for (int i = -half; i < half; i++) {
                world.sample(i * HauntedTrees.CELL + 20, j * HauntedTrees.CELL + 20, c);
                if (c.lava == 0) {
                    row[0][c.biome.ordinal()]++;
                }
                if (trees.tree(i, j, c) != null) {
                    row[1][c.biome.ordinal()]++;
                }
            }
            return row;
        }).reduce(new long[2][BIOME_RGB.length], (p, q) -> {
            long[][] sum = new long[2][BIOME_RGB.length];
            for (int k = 0; k < BIOME_RGB.length; k++) {
                sum[0][k] = p[0][k] + q[0][k];
                sum[1][k] = p[1][k] + q[1][k];
            }
            return sum;
        });
        StringBuilder text = new StringBuilder();
        for (int b = 0; b < BIOME_RGB.length; b++) {
            double km2 = t[0][b] * HauntedTrees.CELL * HauntedTrees.CELL / 1e6;
            text.append(String.format(Locale.ROOT, "%s %s %s", b == 0 ? "" : ",", BIOME_NAME[b], km2 < 0.2 ? "-" : String.format(Locale.ROOT, "%.0f", t[1][b] / km2)));
        }
        line(out, "Haunted Trees placed by the core, per km2:%s", text);
    }

    /** Straight rides of 2000 blocks: how often the ground steps, by biome, and how often lava lies across the way. */
    private static void rides(StringBuilder out, OblivionWorld world) {
        int kinds = BIOME_RGB.length;
        long[] t = IntStream.range(0, 800).parallel().mapToObj(ride -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 31 + ride);
            double x = random.nextInt(-18000, 18000), z = random.nextInt(-18000, 18000), a = random.nextDouble() * Math.PI * 2;
            OblivionColumn c = new OblivionColumn();
            long[] r = new long[kinds * 4 + 4];
            int prev = Integer.MIN_VALUE, channel = 0;
            for (int i = 0; i < 2000; i++) {
                world.sample((int) Math.floor(x + Math.cos(a) * i), (int) Math.floor(z + Math.sin(a) * i), c);
                boolean in = c.lava == OblivionColumn.LAVA_RIVER;
                if (c.lava != OblivionColumn.LAVA_OCEAN) {
                    r[kinds * 4]++;
                }
                if (in) {
                    channel++;
                } else if (channel > 0) {
                    r[kinds * 4 + 1]++;
                    r[kinds * 4 + 2] += channel >= 20 ? 1 : 0;
                    channel = 0;
                }
                if (c.lava != 0) {
                    prev = Integer.MIN_VALUE;
                    continue;
                }
                if (prev != Integer.MIN_VALUE) {
                    int step = Math.abs(c.top - prev), at = c.biome.ordinal() * 4;
                    r[at]++;
                    r[at + 1] += step > 1 ? 1 : 0;
                    r[at + 2] += step > 3 ? 1 : 0;
                    r[at + 3] += step > 8 ? 1 : 0;
                }
                prev = c.top;
            }
            return r;
        }).reduce(new long[kinds * 4 + 4], (p, q) -> {
            long[] sum = new long[p.length];
            for (int i = 0; i < sum.length; i++) {
                sum[i] = p[i] + q[i];
            }
            return sum;
        });
        StringBuilder text = new StringBuilder();
        long all = 0, one = 0, three = 0, eight = 0;
        for (int b = 0; b < kinds; b++) {
            text.append(String.format(Locale.ROOT, "%s %s %.2f%%", b == 0 ? "" : ",", BIOME_NAME[b], 100.0 * t[b * 4 + 1] / Math.max(1, t[b * 4])));
            all += t[b * 4];
            one += t[b * 4 + 1];
            three += t[b * 4 + 2];
            eight += t[b * 4 + 3];
        }
        line(out, "steps over 1 block: %.2f%% of all land ridden, over 3 %.3f%%, over 8 %.4f%%; over 1 by biome:%s", 100.0 * one / all, 100.0 * three / all, 100.0 * eight / all, text);
        line(out, "river crossings per 1000 blocks of land: %.2f, 20+ wide %.2f", 1000.0 * t[kinds * 4 + 1] / t[kinds * 4], 1000.0 * t[kinds * 4 + 2] / t[kinds * 4]);
    }

    /** Lava with an open side: every raised column must have ground or more lava beside it. Windows around the rivers. */
    private static void leaks(StringBuilder out, OblivionWorld world) {
        int size = 320;
        long[] t = IntStream.range(0, 160).parallel().mapToObj(w -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 101 + w);
            OblivionColumn c = new OblivionColumn();
            int ox = 0, oz = 0;
            for (int tries = 0; tries < 4000; tries++) {
                ox = random.nextInt(-18000, 18000);
                oz = random.nextInt(-18000, 18000);
                world.sample(ox, oz, c);
                if (c.lava >= OblivionColumn.LAVA_RIVER) {
                    break;
                }
            }
            int[] top = new int[size * size], fluid = new int[size * size];
            for (int k = 0; k < top.length; k++) {
                world.sample(ox - size / 2 + k % size, oz - size / 2 + k / size, c);
                top[k] = c.top;
                fluid[k] = c.fluidTop;
            }
            long[] r = new long[3];
            for (int j = 1; j < size - 1; j++) {
                for (int i = 1; i < size - 1; i++) {
                    int k = j * size + i;
                    if (fluid[k] == OblivionColumn.NO_FLUID) {
                        continue;
                    }
                    r[0]++;
                    for (int d : new int[] {1, -1, size, -size}) {
                        if (fluid[k + d] == OblivionColumn.NO_FLUID && top[k + d] < fluid[k]) {
                            r[1]++;
                            if (LEAK.length() < 600) {
                                synchronized (LEAK) {
                                    LEAK.append(String.format(Locale.ROOT, " (%d,%d lava %d beside %d)", ox - size / 2 + i, oz - size / 2 + j, fluid[k], top[k + d]));
                                }
                            }
                        }
                    }
                }
            }
            return r;
        }).reduce(new long[3], (p, q) -> new long[] {p[0] + q[0], p[1] + q[1], 0});
        line(out, "leaks: %d open sides in %d lava columns%s", t[1], t[0], t[1] > 0 ? LEAK : "");
        LEAK.setLength(0);
    }

    private static final StringBuffer LEAK = new StringBuffer();

    /** Height range within 64 x 64 windows, the measure taken of the old terrain (median 91 to 97). */
    private static void reliefs(StringBuilder out, OblivionWorld world) {
        double[] r = IntStream.range(0, 3000).parallel().mapToDouble(i -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 17 + i);
            int x = random.nextInt(-18000, 18000), z = random.nextInt(-18000, 18000);
            OblivionColumn c = new OblivionColumn();
            double[] h = new double[256];
            for (int k = 0; k < 256; k++) {
                world.sample(x + (k & 15) * 4, z + (k >> 4) * 4, c);
                if (c.lava != 0) {
                    return -1;
                }
                h[k] = c.height;
            }
            Arrays.sort(h);
            return h[243] - h[12];
        }).filter(v -> v >= 0).sorted().toArray();
        line(out, "relief within 64 x 64: median %.0f, p90 %.0f", r[r.length / 2], r[(int) (r.length * 0.9)]);
    }

    /** Where portals opened anywhere would lead, taking the nearest land as it is and then insisting on wood within a walk. */
    private static void arrivals(StringBuilder out, OblivionWorld world, int[] origin) {
        int tries = 400;
        OblivionArrival arrival = new OblivionArrival(world);
        double[][] found = IntStream.range(0, tries).parallel().mapToObj(i -> {
            SplittableRandom random = new SplittableRandom(world.seed() * 13 + i);
            int x = random.nextInt(-14000, 14000), z = random.nextInt(-14000, 14000);
            OblivionArrival.Place plain = arrival.find(x, z, 6000, false), sure = arrival.find(x, z, 6000, true);
            int walk = arrival.walk(plain.x(), plain.z(), OblivionArrival.MAX_WALK, OblivionArrival.TREES);
            return new double[] {plain.distance(), walk, sure == null ? -1 : sure.distance(), sure == null ? -1 : sure.walk()};
        }).toArray(double[][]::new);
        double[] plain = Arrays.stream(found).mapToDouble(f -> f[0]).sorted().toArray();
        long natural = Arrays.stream(found).filter(f -> f[1] >= 0).count(), ok = Arrays.stream(found).filter(f -> f[2] >= 0).count();
        double[] extra = Arrays.stream(found).filter(f -> f[2] >= 0).mapToDouble(f -> f[2] - f[0]).sorted().toArray();
        double[] walk = Arrays.stream(found).filter(f -> f[3] >= 0).mapToDouble(f -> f[3]).sorted().toArray();
        line(out, "arrivals from %d random places, nearest settled land: median %.0f, p95 %.0f, farthest %.0f blocks away", tries,
                plain[tries / 2], plain[(int) (tries * 0.95)], plain[tries - 1]);
        line(out, "wood on foot (%d trees within %d blocks walked): %.1f%% without asking for it; %.1f%% once the arrival insists, moving it by median %.0f, p95 %.0f, at most %.0f blocks; walk median %.0f, p95 %.0f, longest %.0f",
                OblivionArrival.TREES, OblivionArrival.MAX_WALK, 100.0 * natural / tries, 100.0 * ok / tries,
                extra[extra.length / 2], extra[(int) (extra.length * 0.95)], extra[extra.length - 1],
                walk[walk.length / 2], walk[(int) (walk.length * 0.95)], walk[walk.length - 1]);
        line(out, "arrival from the origin: (%d, %d), %d blocks away, wood %d blocks on foot", origin[0], origin[1], origin[2], origin[3]);
    }

    private static void line(StringBuilder out, String format, Object... args) {
        out.append(String.format(Locale.ROOT, format, args)).append('\n');
    }
}
