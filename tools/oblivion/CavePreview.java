import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveShape;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveSystem;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionCaves;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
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
 * Offline audit of the Oblivion's depths: networks and ways in over 10 thousand blocks, floors, levels, cuts and views of
 * the great network nearest the origin, and caves.txt. Compiled like {@code Preview}.
 *
 * <pre>java -Djava.awt.headless=true -cp OUT CavePreview OUT_DIR [SEED...]</pre>
 */
public final class CavePreview {
    private static final long[] DEFAULT_SEEDS = {1L, 42L, 20261123L, -7745112233L, 8675309L};
    private static final int WIDE = 10240, REGION = 2400, PAD = 14, HEAD = 34;
    /** The world's lowest block: {@code -Dbottom=-64} draws the deeper world. */
    private static final int BOTTOM = Integer.getInteger("bottom", 0);
    private static final int[] LEVELS = BOTTOM < 0 ? new int[] {-40, -15, 15, 45, 75, 105} : new int[] {18, 35, 55, 75, 95, 120};
    private static final String[] KIND = {"encosta", "falésia costeira", "rampa", "desabamento", "poço"};
    private static final int[] KIND_RGB = {0x5fe08a, 0x48b8ff, 0xffe34d, 0xff5ad0, 0xffffff};

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        long[] seeds = a.length > 1 ? Arrays.stream(a).skip(1).mapToLong(Long::parseLong).toArray() : DEFAULT_SEEDS;
        int n = seeds.length;
        BufferedImage[] nets = new BufferedImage[n], plans = new BufferedImage[n], biomes = new BufferedImage[n];
        try (PrintWriter report = new PrintWriter(new File(out, "caves.txt"), "UTF-8")) {
            for (int i = 0; i < n; i++) {
                OblivionWorld world = new OblivionWorld(seeds[i]);
                OblivionCaves caves = new OblivionCaves(world, BOTTOM);
                StringBuilder text = new StringBuilder(String.format("=== seed %d ===%n", seeds[i]));
                speed(text, seeds[i]);
                nets[i] = networks(world, caves, text);
                biomes[i] = biomes(world, caves);
                CaveSystem mega = nearest(caves);
                int[] at = middle(caves, mega);
                Region r = new Region(world, caves, at[0] - REGION / 2, at[1] - REGION / 2, REGION);
                plans[i] = plan(r);
                r.audit(text);
                crossing(world, caves, text);
                String tag = "_seed" + seeds[i];
                ImageIO.write(levels(r, seeds[i]), "png", new File(out, "C4_levels" + tag + ".png"));
                ImageIO.write(cuts(r, at, seeds[i]), "png", new File(out, "C5_cuts" + tag + ".png"));
                ImageIO.write(new View(r).sheet(caves, mega, seeds[i]), "png", new File(out, "C6_views" + tag + ".png"));
                System.out.println(text);
                report.println(text);
            }
        }
        String[][] netKey = new String[KIND.length + 3][];
        for (int i = 0; i < KIND.length; i++) {
            netKey[i] = new String[] {Integer.toString(KIND_RGB[i]), "entrada: " + KIND[i]};
        }
        netKey[5] = new String[] {"" + 0xd08040, "mega-rede (uma cor para cada)"};
        netKey[6] = new String[] {"" + 0x7c8fa8, "rede grande"};
        netKey[7] = new String[] {"" + 0xb9b4a6, "rede pequena"};
        sheet(new File(out, "C1_networks_10k.png"), nets, seeds, WIDE, netKey);
        List<String[]> floors = new ArrayList<>();
        for (int y : BOTTOM < 0 ? new int[] {-50, -25, 0, 30, 70, 120} : new int[] {10, 30, 50, 70, 95, 125}) {
            floors.add(new String[] {"" + floorColour(y, 1), "piso em Y " + y});
        }
        floors.add(new String[] {"" + 0xff7a1c, "lago de lava"});
        floors.add(new String[] {"" + 0x35e0e8, "Soul Lava"});
        floors.add(new String[] {"" + 0x1c1b1f, "rocha e pilares"});
        floors.add(new String[] {"" + 0xffffff, "aberto para o céu"});
        sheet(new File(out, "C3_mega_plan.png"), plans, seeds, REGION, floors.toArray(String[][]::new));
        sheet(new File(out, "C2_deep_biomes_10k.png"), biomes, seeds, WIDE, new String[][] {{"" + 0x8f4a3e, "Nether Wastes"}, {"" + 0x9a7a52, "Soul Sand Valley"},
                {"" + 0x4d4a68, "Basalt Deltas"}, {"" + 0xd86f9a, "Carnal Heap"}, {"" + 0x222126, "sem caverna (tom escuro)"}});
    }

    // ------------------------------------------------------------------------------------------------------------ maps

    private static CaveSystem nearest(OblivionCaves caves) {
        CaveSystem best = null;
        double near = Double.MAX_VALUE;
        double[] p = new double[2];
        for (int j = -3; j < 3; j++) {
            for (int i = -3; i < 3; i++) {
                CaveSystem s = caves.system(CaveSystem.MEGA, i, j);
                if (s.exists() && s.rooms.size() > 15) {
                    caves.unwarp(s.rooms.get(0).x, s.rooms.get(0).z, p);
                    double d = Math.hypot(p[0], p[1]);
                    if (d < near) {
                        near = d;
                        best = s;
                    }
                }
            }
        }
        return best;
    }

    private static int[] middle(OblivionCaves caves, CaveSystem s) {
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
        for (CaveShape.Room r : s.rooms) {
            x0 = Math.min(x0, r.x - r.a);
            x1 = Math.max(x1, r.x + r.a);
            z0 = Math.min(z0, r.z - r.a);
            z1 = Math.max(z1, r.z + r.a);
        }
        double[] p = new double[2];
        caves.unwarp((x0 + x1) / 2, (z0 + z1) / 2, p);
        return new int[] {(int) p[0], (int) p[1]};
    }

    /** Every great network of the wide map, one by one: how much of its floor can be walked and ridden to from the surface. */
    private static void crossing(OblivionWorld world, OblivionCaves caves, StringBuilder text) {
        for (int j = -2; j < 2; j++) {
            for (int i = -2; i < 2; i++) {
                CaveSystem s = caves.system(CaveSystem.MEGA, i, j);
                if (!s.exists()) {
                    continue;
                }
                int[] at = middle(caves, s);
                Region r = new Region(world, caves, at[0] - 1400, at[1] - 1400, 2800);
                double[] p = new double[2];
                caves.unwarp(s.rooms.get(0).x, s.rooms.get(0).z, p);
                int home = -1, part[] = new int[r.lo.length];
                for (int y = 4; y < 40 && home < 0; y++) {
                    home = r.at(((int) p[1] - r.z0) * r.n + (int) p[0] - r.x0, (int) s.rooms.get(0).floor + y);
                }
                List<long[]> bodies = r.bodies(part, r.columns());
                if (home < 0) {
                    home = r.lo.length == 0 ? -1 : (int) IntStream.range(0, part.length).filter(m -> part[m] == bodies.get(0)[0]).findFirst().orElse(0);
                }
                int id = part[home];
                long[] leaks = r.leaks();
                double[] got = r.reached(part, id);
                long[] body = bodies.stream().filter(b -> b[0] == id).findFirst().orElse(new long[9]);
                StringBuilder ways = new StringBuilder();
                for (CaveSystem.Mouth m : s.mouths) {
                    ways.append(' ').append(m.kind().name().toLowerCase(Locale.ROOT)).append(" (").append(m.x()).append(", ").append(m.z()).append(')');
                }
                line(text, "  mega at (%d, %d): %d x %d across, Y %d to %d, %.1f million blocks, %d chambers, %d lakes; air %.0f%%, on foot %.0f%%, mounted %.0f%%; leaks %d and %d;%s", at[0], at[1], body[2] - body[1], body[4] - body[3], body[5], body[6], body[8] / 1e6, s.rooms.size(), s.lakes.size(), got[0],
                        got[1], got[2], leaks[0], leaks[1], ways);
                if (Boolean.getBoolean("debug")) {
                    for (CaveShape.Passage w : s.passages) {
                        StringBuilder run = new StringBuilder();
                        for (int q = 0; q < w.x.length; q++) {
                            caves.unwarp(w.x[q], w.z[q], p);
                            if (Math.floor(p[0]) <= r.x0 || Math.floor(p[1]) <= r.z0 || p[0] >= r.x0 + r.n || p[1] >= r.z0 + r.n) {
                                continue;
                            }
                            int k = ((int) Math.floor(p[1]) - r.z0) * r.n + (int) Math.floor(p[0]) - r.x0, m = -1;
                            for (int y = -6; y < 12 && m < 0; y++) {
                                m = r.at(k, (int) w.floor[q] + y);
                            }
                            run.append(m < 0 ? '#' : r.walked[m] ? r.ridden[m] ? 'H' : 'f' : r.fluid[m] != 0 ? '~' : '.');
                        }
                        line(text, "      %s %s floor %.0f to %.0f, radius %.0f", w.mouth > 0 ? "WAY IN" : "inner ", run, w.floor[0], w.floor[w.x.length - 1], w.radius[w.x.length / 2]);
                    }
                }
            }
        }
    }

    private static int rgb(double r, double g, double b) {
        return (int) Math.max(0, Math.min(255, r)) << 16 | (int) Math.max(0, Math.min(255, g)) << 8 | (int) Math.max(0, Math.min(255, b));
    }

    private static int shade(int c, double f) {
        return rgb((c >> 16 & 255) * f, (c >> 8 & 255) * f, (c & 255) * f);
    }

    private static int mix(int a, int b, double t) {
        return rgb((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t, (a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t, (a & 255) * (1 - t) + (b & 255) * t);
    }

    /** Which networks lie under each place, and their ways in, over the land above. */
    private static BufferedImage networks(OblivionWorld world, OblivionCaves caves, StringBuilder text) {
        int n = 1280, px = WIDE / n;
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        long[][] sums = IntStream.range(0, n).parallel().mapToObj(j -> {
            OblivionColumn c = new OblivionColumn();
            CaveColumn h = new CaveColumn();
            double[] p = new double[2];
            long[] sum = new long[12 + 320];
            for (int i = 0; i < n; i++) {
                int x = -WIDE / 2 + i * px, z = -WIDE / 2 + j * px;
                world.sample(x, z, c);
                caves.sample(x, z, c, h);
                boolean sea = c.lava == OblivionColumn.LAVA_OCEAN;
                int colour = sea ? 0x2c0906 : rgb(34 + (c.top - 127) * 0.28, 33 + (c.top - 127) * 0.28, 37 + (c.top - 127) * 0.28);
                sum[sea ? 1 : 0]++;
                if (h.count > 0) {
                    sum[sea ? 3 : 2]++;
                    sum[4] += h.open ? 1 : 0;
                    sum[5] += h.count > 1 ? 1 : 0;
                    for (int k = 0; k < h.count; k++) {
                        int tall = h.ceiling[k] - h.floor[k];
                        sum[6] += tall;
                        sum[7] += h.fluid[k] != 0 ? 1 : 0;
                        sum[8]++;
                        sum[12 + Math.min(319, tall)]++;
                    }
                    caves.warp(x, z, p);
                    colour = 0xb9b4a6;
                    for (int s = CaveSystem.LARGE; s >= 0; s--) {
                        int size = CaveSystem.CELL[s], cx = (int) Math.floor(p[0] / size), cz = (int) Math.floor(p[1] / size);
                        if (inside(caves.system(s, cx, cz), p)) {
                            colour = s == CaveSystem.LARGE ? 0x7c8fa8 : Color.HSBtoRGB((float) ((cx * 0.381 + cz * 0.618) % 1.0), 0.62f, 0.86f) & 0xffffff;
                        }
                    }
                    colour = shade(colour, sea ? 0.62 : 0.95);
                }
                if (!sea) {
                    sum[9] += c.top - 5 - BOTTOM;
                }
                if (c.lava >= OblivionColumn.LAVA_RIVER) {
                    colour = h.count > 0 ? mix(colour, 0xff5a10, 0.5) : 0x8a3210;
                }
                img.setRGB(i, j, colour);
            }
            return sum;
        }).toArray(long[][]::new);
        long[] t = new long[332];
        for (long[] s : sums) {
            for (int i = 0; i < t.length; i++) {
                t[i] += s[i];
            }
        }
        double km2 = WIDE / 1000.0 * WIDE / 1000.0;
        line(text, "over 10,240 x 10,240 (land %.0f%%): hollow under %.1f%% of land and %.1f%% of ocean; two or more levels under %.1f%% of those places",
                100.0 * t[0] / (t[0] + t[1]), 100.0 * t[2] / t[0], 100.0 * t[3] / t[1], 100.0 * t[5] / (t[2] + t[3]));
        line(text, "dug out: %.1f million blocks per km2 of land, %.1f%% of the rock under it; surface opened on %.3f%% of land; lava on %.1f%% of cave floor",
                t[6] / (double) t[0], 100.0 * t[6] / t[9], 100.0 * t[4] / t[0], 100.0 * t[7] / t[8]);
        line(text, "height of the hollows, by floor area: p10 %d, p25 %d, median %d, p75 %d, p90 %d, p99 %d, highest %d", quantile(t, 12, t[8], 0.1),
                quantile(t, 12, t[8], 0.25), quantile(t, 12, t[8], 0.5), quantile(t, 12, t[8], 0.75), quantile(t, 12, t[8], 0.9), quantile(t, 12, t[8], 0.99),
                quantile(t, 12, t[8], 1.0));

        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        List<CaveSystem.Mouth> mouths = new ArrayList<>();
        int[] kinds = new int[KIND.length], found = new int[3], cells = new int[3];
        int lakes = 0, souls = 0;
        for (int s = 0; s < CaveSystem.SCALES; s++) {
            int half = WIDE / 2 / CaveSystem.CELL[s] + 2;
            for (int j = -half; j < half; j++) {
                for (int i = -half; i < half; i++) {
                    CaveSystem sys = caves.system(s, i, j);
                    boolean here = false;
                    for (CaveSystem.Mouth m : sys.mouths) {
                        if (Math.abs(m.x()) < WIDE / 2 && Math.abs(m.z()) < WIDE / 2) {
                            mouths.add(m);
                            kinds[m.kind().ordinal()]++;
                            here = true;
                            double size = s == 0 ? 11 : s == 1 ? 8 : 5, x = (m.x() + WIDE / 2.0) / px, y = (m.z() + WIDE / 2.0) / px;
                            g.setColor(Color.BLACK);
                            g.fill(new Ellipse2D.Double(x - size / 2 - 1, y - size / 2 - 1, size + 2, size + 2));
                            g.setColor(new Color(KIND_RGB[m.kind().ordinal()]));
                            g.fill(new Ellipse2D.Double(x - size / 2, y - size / 2, size, size));
                        }
                    }
                    if (here) {
                        found[s]++;
                        lakes += sys.lakes.size();
                        souls += (int) sys.lakes.stream().filter(CaveSystem.Lake::soul).count();
                    }
                }
            }
        }
        g.dispose();
        StringBuilder mix = new StringBuilder();
        for (int i = 0; i < kinds.length; i++) {
            mix.append(i == 0 ? "" : ", ").append(CaveSystem.Entrance.values()[i].name().toLowerCase(Locale.ROOT)).append(' ').append(kinds[i]);
        }
        line(text, "networks: %d mega, %d large, %d small; %d lava lakes and %d of soul lava", found[0], found[1], found[2], lakes - souls, souls);
        double[] near = new double[mouths.size()];
        for (int i = 0; i < near.length; i++) {
            near[i] = Double.MAX_VALUE;
            for (int j = 0; j < near.length; j++) {
                if (i != j) {
                    near[i] = Math.min(near[i], Math.hypot(mouths.get(i).x() - mouths.get(j).x(), mouths.get(i).z() - mouths.get(j).z()));
                }
            }
        }
        Arrays.sort(near);
        SplittableRandom random = new SplittableRandom(7);
        OblivionColumn c = new OblivionColumn();
        double[] walk = new double[2000];
        for (int i = 0; i < walk.length;) {
            int x = random.nextInt(-WIDE / 2 + 1000, WIDE / 2 - 1000), z = random.nextInt(-WIDE / 2 + 1000, WIDE / 2 - 1000);
            world.sample(x, z, c);
            if (c.lava == OblivionColumn.LAVA_NONE) {
                walk[i++] = mouths.stream().mapToDouble(m -> Math.hypot(m.x() - x, m.z() - z)).min().orElse(1e9);
            }
        }
        Arrays.sort(walk);
        line(text, "ways in: %d, %.1f per km2 of land (%s); to the next one median %.0f blocks, p90 %.0f; from any land to the nearest median %.0f, p90 %.0f",
                mouths.size(), mouths.size() / (km2 * t[0] / (t[0] + t[1])), mix, near[near.length / 2], near[near.length * 9 / 10], walk[1000], walk[1800]);
        return img;
    }

    private static int quantile(long[] t, int from, long total, double q) {
        long run = 0;
        for (int i = from; i < t.length; i++) {
            run += t[i];
            if (run >= total * q) {
                return i - from;
            }
        }
        return t.length - from;
    }

    private static boolean inside(CaveSystem s, double[] p) {
        CaveShape.Hit hit = new CaveShape.Hit();
        return s.exists() && (s.rooms.stream().anyMatch(r -> r.at(p[0], p[1], hit)) || s.passages.stream().anyMatch(w -> w.at(p[0], p[1], hit))
                || s.shafts.stream().anyMatch(w -> w.at(p[0], p[1], hit)));
    }

    private static BufferedImage biomes(OblivionWorld world, OblivionCaves caves) {
        int n = 1280, px = WIDE / n;
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        int[] tones = {0, 0, 0, 0x8f4a3e, 0x9a7a52, 0x4d4a68, 0, 0xd86f9a};
        IntStream.range(0, n).parallel().forEach(j -> {
            OblivionColumn c = new OblivionColumn();
            CaveColumn h = new CaveColumn();
            for (int i = 0; i < n; i++) {
                int x = -WIDE / 2 + i * px, z = -WIDE / 2 + j * px;
                world.sample(x, z, c);
                caves.sample(x, z, c, h);
                int tone = tones[caves.biome(x, h.count > 0 ? h.floor[0] : 50 + BOTTOM / 2, z).ordinal()];
                img.setRGB(i, j, shade(tone, h.count > 0 ? 1.15 : c.lava == OblivionColumn.LAVA_OCEAN ? 0.2 : 0.42));
            }
        });
        return img;
    }

    private static int floorColour(double y, double f) {
        y = BOTTOM < 0 ? 6 + (y + 58) * 0.66 : y;
        double[][] stops = {{6, 36, 30, 74}, {30, 52, 78, 132}, {50, 56, 128, 138}, {70, 106, 160, 108}, {95, 196, 176, 96}, {125, 224, 150, 92}, {180, 240, 214, 190}};
        for (int i = 1; i < stops.length; i++) {
            if (y <= stops[i][0] || i == stops.length - 1) {
                double[] p = stops[i - 1], q = stops[i];
                double t = Math.max(0, Math.min(1, (y - p[0]) / (q[0] - p[0])));
                return rgb((p[1] + t * (q[1] - p[1])) * f, (p[2] + t * (q[2] - p[2])) * f, (p[3] + t * (q[3] - p[3])) * f);
            }
        }
        return 0;
    }

    // ---------------------------------------------------------------------------------------------------------- region

    /** Every hollow of a square, block by block. */
    static final class Region {
        final int x0, z0, n;
        final short[] top, bed;
        final byte[] lava;
        final boolean[] open;
        /** First hollow of each column; its hollows run up to the next column's first. */
        final int[] first;
        final short[] lo, hi, level;
        final byte[] fluid;

        Region(OblivionWorld world, OblivionCaves caves, int x0, int z0, int n) {
            this.x0 = x0;
            this.z0 = z0;
            this.n = n;
            top = new short[n * n];
            bed = new short[n * n];
            lava = new byte[n * n];
            open = new boolean[n * n];
            first = new int[n * n + 1];
            short[][] rows = new short[n][];
            IntStream.range(0, n).parallel().forEach(j -> {
                OblivionColumn c = new OblivionColumn();
                CaveColumn h = new CaveColumn();
                short[] row = new short[n * 2];
                int at = 0;
                for (int i = 0; i < n; i++) {
                    int k = j * n + i;
                    world.sample(x0 + i, z0 + j, c);
                    caves.sample(x0 + i, z0 + j, c, h);
                    bed[k] = (short) c.top;
                    top[k] = (short) Math.max(c.top, c.fluidTop);
                    lava[k] = (byte) c.lava;
                    open[k] = h.open;
                    first[k + 1] = h.count;
                    for (int m = 0; m < h.count; m++) {
                        if (at + 4 > row.length) {
                            row = Arrays.copyOf(row, row.length * 2);
                        }
                        row[at++] = (short) h.floor[m];
                        row[at++] = (short) h.ceiling[m];
                        row[at++] = (short) h.fluidTop[m];
                        row[at++] = (short) h.fluid[m];
                    }
                }
                rows[j] = Arrays.copyOf(row, at);
            });
            for (int k = 0; k < n * n; k++) {
                first[k + 1] += first[k];
            }
            int all = first[n * n], at = 0;
            lo = new short[all];
            hi = new short[all];
            level = new short[all];
            fluid = new byte[all];
            for (short[] row : rows) {
                for (int i = 0; i < row.length; i += 4, at++) {
                    lo[at] = row[i];
                    hi[at] = row[i + 1];
                    level[at] = row[i + 2];
                    fluid[at] = (byte) row[i + 3];
                }
            }
        }

        /** The hollow of column {@code k} that holds {@code y}, or -1. */
        int at(int k, int y) {
            for (int m = first[k]; m < first[k + 1]; m++) {
                if (y > lo[m] && y <= hi[m]) {
                    return m;
                }
            }
            return -1;
        }

        /** Ground to stand on: the top of the lava where there is some. */
        int ground(int m) {
            return fluid[m] != 0 ? level[m] : lo[m];
        }

        /** Open sides of cave lava, and of surface lava, over the whole region. */
        long[] leaks() {
            return IntStream.range(1, n - 1).parallel().mapToObj(j -> {
                long[] bad = new long[2];
                for (int i = 1; i < n - 1; i++) {
                    int k = j * n + i;
                    for (int d : new int[] {1, -1, n, -n}) {
                        for (int m = first[k]; m < first[k + 1]; m++) {
                            for (int y = lo[m] + 1; fluid[m] != 0 && y <= level[m]; y++) {
                                int o = at(k + d, y);
                                bad[0] += o >= 0 && (fluid[o] != fluid[m] || level[o] != level[m]) ? 1 : 0;
                            }
                        }
                        for (int y = bed[k] + 1; lava[k] != 0 && y <= top[k]; y++) {
                            bad[1] += at(k + d, y) >= 0 ? 1 : 0;
                        }
                    }
                }
                return bad;
            }).reduce(new long[2], (p, q) -> new long[] {p[0] + q[0], p[1] + q[1]});
        }

        void audit(StringBuilder text) {
            int[] side = {1, -1, n, -n};
            long leaks = 0, lavaTops = 0, thinRock = Long.MAX_VALUE, thinLava = Long.MAX_VALUE, roofLeaks = 0, floors = 0, steps = 0, pairs = 0;
            for (int j = 1; j < n - 1; j++) {
                for (int i = 1; i < n - 1; i++) {
                    int k = j * n + i;
                    for (int m = first[k]; m < first[k + 1]; m++) {
                        floors++;
                        boolean last = open[k] && m == first[k + 1] - 1;
                        if (!last) {
                            if (lava[k] != 0) {
                                thinLava = Math.min(thinLava, bed[k] - hi[m]);
                            } else {
                                thinRock = Math.min(thinRock, bed[k] - hi[m]);
                            }
                        }
                        if (fluid[m] != 0) {
                            lavaTops++;
                            for (int d : side) {
                                for (int y = lo[m] + 1; y <= level[m]; y++) {
                                    int o = at(k + d, y);
                                    if (o >= 0 && (fluid[o] == 0 || level[o] != level[m] || fluid[o] != fluid[m])) {
                                        leaks++;
                                        break;
                                    }
                                }
                            }
                        } else {
                            int o = at(k + 1, lo[m] + 2);
                            if (o >= 0 && fluid[o] == 0) {
                                pairs++;
                                steps += Math.abs(lo[o] - lo[m]) > 1 ? 1 : 0;
                            }
                        }
                    }
                    if (lava[k] != 0) {
                        for (int d : side) {
                            for (int y = bed[k] + 1; y <= top[k]; y++) {
                                if (at(k + d, y) >= 0) {
                                    roofLeaks++;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            line(text, "great network region, %d x %d around (%d, %d), every block: %d cave-lava columns, %d open sides; surface lava let in at %d places",
                    n, n, x0 + n / 2, z0 + n / 2, lavaTops, leaks, roofLeaks);
            line(text, "thinnest rock over a hollow: %d under lava, %d under dry land, beside the ways in", thinLava, thinRock);
            line(text, "cave floor: steps over 1 block on %.1f%% of neighbouring floor", 100.0 * steps / pairs);

            int[] column = columns();
            double[] got = reached(new int[lo.length], 0);
            line(text, "reached from the surface in that region: %.1f%% of the hollows through the air, %.1f%% of dry floor on foot, %.1f%% of the Hyde-wide floor mounted (that is %.0f%% of all floor)",
                    got[0], got[1], got[2], got[3]);
            List<long[]> bodies = bodies(new int[lo.length], column);
            for (int b = 0; b < Math.min(4, bodies.size()); b++) {
                long[] w = bodies.get(b);
                line(text, "  body %d: %d x %d blocks across, Y %d to %d, floor %.0f thousand m2, %.1f million blocks", b + 1, w[2] - w[1], w[4] - w[3], w[5], w[6], w[7] / 1e3,
                        w[8] / 1e6);
            }
            widths(text, column);
        }

        private int[] columns() {
            int[] column = new int[lo.length];
            for (int k = 0; k < n * n; k++) {
                for (int m = first[k]; m < first[k + 1]; m++) {
                    column[m] = k;
                }
            }
            return column;
        }

        boolean[] walked, ridden;

        /** Shares, in hundredths, of what can be reached from the sky: as air, on foot, and on a Hyde. */
        double[] reached(int[] part, int id) {
            int all = lo.length;
            int[] column = columns();
            boolean[] wide = new boolean[all];
            IntStream.range(1, n - 1).parallel().forEach(j -> {
                for (int i = 1; i < n - 1; i++) {
                    int k = j * n + i;
                    for (int m = first[k]; m < first[k + 1]; m++) {
                        int g = ground(m);
                        boolean ok = hi[m] - g >= 4;
                        for (int dz = -1; ok && dz <= 1; dz++) {
                            for (int dx = -1; ok && dx <= 1; dx++) {
                                int o = at(k + dz * n + dx, g + 3);
                                ok = o >= 0 && hi[o] - g >= 4 && ground(o) <= g + 1;
                            }
                        }
                        wide[m] = ok;
                    }
                }
            });
            walked = new boolean[all];
            ridden = new boolean[all];
            boolean[] aired = new boolean[all];
            int air = reach(column, aired, (from, to) -> Math.min(hi[from], hi[to]) - Math.max(lo[from], lo[to]) >= 2, false);
            int foot = reach(column, walked, (from, to) -> fluid[to] == 0 && lo[to] - lo[from] <= 1 && lo[from] - lo[to] <= 3
                    && Math.min(hi[from], hi[to]) - Math.max(lo[from], lo[to]) >= 2, true);
            int hyde = reach(column, ridden, (from, to) -> wide[from] && wide[to] && Math.abs(ground(to) - ground(from)) <= 1, true);
            int wideAll = 0, dry = 0, total = 0;
            air = foot = hyde = 0;
            for (int m = 0; m < all; m++) {
                if (part[m] != id) {
                    continue;
                }
                total++;
                wideAll += wide[m] ? 1 : 0;
                dry += fluid[m] == 0 ? 1 : 0;
                air += aired[m] ? 1 : 0;
                foot += walked[m] ? 1 : 0;
                hyde += ridden[m] ? 1 : 0;
            }
            return new double[] {100.0 * air / total, 100.0 * foot / dry, 100.0 * hyde / Math.max(1, wideAll), 100.0 * hyde / total};
        }

        private interface Step {
            boolean can(int from, int to);
        }

        private int reach(int[] column, boolean[] seen, Step step, boolean floorOnly) {
            int[] queue = new int[lo.length];
            int head = 0, tail = 0;
            for (int k = 0; k < n * n; k++) {
                // a way in is where an opened column meets the untouched ground beside it
                if (!open[k] || k % n == 0 || k % n == n - 1 || k < n || k >= n * (n - 1)) {
                    continue;
                }
                int m = first[k + 1] - 1;
                boolean lip = !floorOnly;
                for (int d : new int[] {1, -1, n, -n}) {
                    lip |= !open[k + d] && Math.abs(bed[k + d] - lo[m]) <= 1;
                    lip |= bed[k] - lo[m] <= 6;
                }
                if (lip) {
                    seen[m] = true;
                    queue[tail++] = m;
                }
            }
            while (head < tail) {
                int m = queue[head++], k = column[m], x = k % n, z = k / n;
                for (int d = 0; d < 4; d++) {
                    int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                    if (nx < 0 || nz < 0 || nx >= n || nz >= n) {
                        continue;
                    }
                    int o = nz * n + nx;
                    for (int t = first[o]; t < first[o + 1]; t++) {
                        if (!seen[t] && step.can(m, t)) {
                            seen[t] = true;
                            queue[tail++] = t;
                        }
                    }
                }
            }
            return tail;
        }

        /** Connected bodies of air: {id, x0, x1, z0, z1, lowest, highest, floor, volume}, the greatest first. */
        private List<long[]> bodies(int[] part, int[] column) {
            List<long[]> out = new ArrayList<>();
            int[] queue = new int[lo.length];
            for (int s = 0; s < lo.length; s++) {
                if (part[s] != 0) {
                    continue;
                }
                long[] b = {out.size() + 1, n, 0, n, 0, 999, 0, 0, 0};
                int head = 0, tail = 0;
                queue[tail++] = s;
                part[s] = out.size() + 1;
                while (head < tail) {
                    int m = queue[head++], k = column[m], x = k % n, z = k / n;
                    b[1] = Math.min(b[1], x);
                    b[2] = Math.max(b[2], x);
                    b[3] = Math.min(b[3], z);
                    b[4] = Math.max(b[4], z);
                    b[5] = Math.min(b[5], lo[m]);
                    b[6] = Math.max(b[6], hi[m]);
                    b[7]++;
                    b[8] += hi[m] - lo[m];
                    for (int d = 0; d < 4; d++) {
                        int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                        if (nx < 0 || nz < 0 || nx >= n || nz >= n) {
                            continue;
                        }
                        int o = nz * n + nx;
                        for (int t = first[o]; t < first[o + 1]; t++) {
                            if (part[t] == 0 && Math.min(hi[m], hi[t]) - Math.max(lo[m], lo[t]) >= 2) {
                                part[t] = part[s];
                                queue[tail++] = t;
                            }
                        }
                    }
                }
                out.add(b);
            }
            out.sort((p, q) -> Long.compare(q[8], p[8]));
            return out;
        }

        /** The narrowest of four lines across a place, three blocks over its floor: how wide the cave feels there. */
        private void widths(StringBuilder text, int[] column) {
            SplittableRandom random = new SplittableRandom(11);
            int[][] lines = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
            double[] narrow = new double[6000], longest = new double[6000];
            for (int i = 0; i < narrow.length; i++) {
                int m = random.nextInt(lo.length), k = column[m], y = Math.min(hi[m], ground(m) + 3);
                narrow[i] = Double.MAX_VALUE;
                for (int[] l : lines) {
                    double run = 1;
                    for (int way = -1; way <= 1; way += 2) {
                        int x = k % n + way * l[0], z = k / n + way * l[1];
                        while (x >= 0 && z >= 0 && x < n && z < n && at(z * n + x, y) >= 0) {
                            x += way * l[0];
                            z += way * l[1];
                            run++;
                        }
                    }
                    run *= Math.hypot(l[0], l[1]);
                    narrow[i] = Math.min(narrow[i], run);
                    longest[i] = Math.max(longest[i], run);
                }
            }
            Arrays.sort(narrow);
            Arrays.sort(longest);
            line(text, "width across, by floor area: p10 %.0f, p25 %.0f, median %.0f, p75 %.0f, p90 %.0f, widest %.0f; longest line of sight median %.0f, p90 %.0f",
                    narrow[600], narrow[1500], narrow[3000], narrow[4500], narrow[5400], narrow[5999], longest[3000], longest[5400]);
        }
    }

    /** Floors seen from above, the highest hollow of each column on top of the rest. */
    private static BufferedImage plan(Region r) {
        int n = r.n / 2;
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        for (int j = 0; j < n - 1; j++) {
            for (int i = 0; i < n - 1; i++) {
                int k = j * 2 * r.n + i * 2, m = r.first[k + 1] - 1;
                int colour = r.lava[k] == OblivionColumn.LAVA_OCEAN ? 0x260a08 : 0x1c1b1f;
                if (m >= r.first[k]) {
                    int right = r.at(k + 2, r.lo[m] + 3), down = r.at(k + 2 * r.n, r.lo[m] + 3);
                    double slope = (right >= 0 ? r.lo[right] - r.lo[m] : 3) + (down >= 0 ? r.lo[down] - r.lo[m] : 3);
                    colour = r.fluid[m] == CaveColumn.SOUL_LAVA ? 0x35e0e8 : r.fluid[m] != 0 ? 0xff7a1c
                            : floorColour(r.lo[m], Math.max(0.5, Math.min(1.5, 1 + slope * 0.11)));
                    if (r.open[k]) {
                        colour = mix(colour, 0xffffff, 0.75);
                    }
                }
                img.setRGB(i, j, colour);
            }
        }
        return img;
    }

    /** The region cut level at six heights. */
    private static BufferedImage levels(Region r, long seed) {
        int v = 800, cols = 3;
        BufferedImage img = new BufferedImage(cols * (v + PAD) + PAD, 2 * (v + HEAD) + PAD, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper(img);
        for (int l = 0; l < LEVELS.length; l++) {
            int ox = PAD + l % cols * (v + PAD), oy = HEAD + l / cols * (v + HEAD), y = LEVELS[l];
            g.setColor(Color.WHITE);
            g.drawString(String.format(Locale.GERMANY, "seed %d, plano em Y %d, %,d blocos de lado", seed, y, r.n), ox, oy - 10);
            for (int j = 0; j < v; j++) {
                for (int i = 0; i < v; i++) {
                    int k = (j * r.n / v) * r.n + i * r.n / v, m = r.at(k, y);
                    int colour;
                    if (m >= 0) {
                        colour = r.fluid[m] != 0 && y <= r.level[m] ? r.fluid[m] == CaveColumn.SOUL_LAVA ? 0x35e0e8 : 0xff7a1c
                                : mix(0xd9d2c4, 0x6b7f9c, Math.min(1, (y - r.lo[m]) / 60.0));
                    } else {
                        colour = y > r.bed[k] ? y <= r.top[k] ? 0x8a2408 : 0x86898f : 0x232126;
                        for (int o = r.first[k]; o < r.first[k + 1]; o++) {
                            colour = r.lo[o] < y ? 0x353039 : colour; // a hollow lies below this level
                        }
                    }
                    img.setRGB(ox + i, oy + j, colour);
                }
            }
        }
        return img;
    }

    // ------------------------------------------------------------------------------------------------------------ cuts

    private static BufferedImage cuts(Region r, int[] at, long seed) {
        int w = 2000, h = 270 - BOTTOM, count = 6;
        BufferedImage img = new BufferedImage(w + 2 * PAD, count * (h + HEAD) + PAD, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper(img);
        String[] names = {"oeste a leste", "norte a sul", "noroeste a sudeste", "oeste a leste, 350 blocos ao norte", "norte a sul, 350 blocos a leste",
                "sudoeste a nordeste"};
        double q = Math.sqrt(0.5);
        double[][] lines = {{0, 0, 1, 0}, {0, 0, 0, 1}, {0, 0, q, q}, {0, -350, 1, 0}, {350, 0, 0, 1}, {0, 0, q, -q}};
        for (int c = 0; c < count; c++) {
            int oy = HEAD + c * (h + HEAD);
            g.setColor(Color.WHITE);
            g.drawString(String.format(Locale.GERMANY, "seed %d, %s: %,d blocos em proporção real, Y %d a 270", seed, names[c], w, BOTTOM), PAD, oy - 10);
            for (int i = 0; i < w; i++) {
                int x = (int) (r.n / 2 + lines[c][0] + (i - w / 2) * lines[c][2]), z = (int) (r.n / 2 + lines[c][1] + (i - w / 2) * lines[c][3]);
                if (x < 0 || z < 0 || x >= r.n || z >= r.n) {
                    continue;
                }
                int k = z * r.n + x;
                for (int y = BOTTOM; y < 270; y++) {
                    int m = r.at(k, y);
                    int colour = y > r.top[k] ? 0xc9c6c8 : y > r.bed[k] ? 0xd8480f : r.bed[k] - y < 3 ? 0x8f8a90 : y < BOTTOM + 5 ? 0x17161a : 0x4a464d;
                    if (m >= 0) {
                        colour = r.fluid[m] != 0 && y <= r.level[m] ? r.fluid[m] == CaveColumn.SOUL_LAVA ? 0x35e0e8 : 0xff7a1c : 0x14131a;
                        if (r.open[k] && m == r.first[k + 1] - 1) {
                            colour = 0xa5a3ad;
                        }
                    }
                    img.setRGB(PAD + i, oy + 269 - y, colour);
                }
            }
            // a rider on a Hyde is about three blocks tall: the mark is ten
            g.setColor(new Color(0x35d07f));
            g.fillRect(PAD + 8, oy + h - 18, 100, 3);
            g.drawString("100 blocos", PAD + 116, oy + h - 10);
        }
        return img;
    }

    // ------------------------------------------------------------------------------------------------------------ views

    /** Perspective, by walking rays through the block columns. */
    private static final class View {
        private final Region r;
        /** With the roofs off: how high the rock is left standing at each column. */
        private short[] left;

        View(Region r) {
            this.r = r;
        }

        /** Rock a little over the nearest floor, so that every chamber shows as a basin with a rim. */
        private void unroof() {
            int n = r.n, head = 0, tail = 0;
            left = new short[n * n];
            int[] queue = new int[n * n];
            boolean[] seen = new boolean[n * n];
            for (int k = 0; k < n * n; k++) {
                if (r.first[k + 1] > r.first[k]) {
                    left[k] = r.lo[r.first[k]];
                    seen[k] = true;
                    queue[tail++] = k;
                }
            }
            int caves = tail;
            while (head < tail) {
                int k = queue[head], rim = head < caves ? 12 : 0, x = k % n, z = k / n;
                head++;
                for (int d = 0; d < 4; d++) {
                    int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0), o = nz * n + nx;
                    if (nx >= 0 && nz >= 0 && nx < n && nz < n && !seen[o]) {
                        seen[o] = true;
                        left[o] = (short) (left[k] + rim);
                        queue[tail++] = o;
                    }
                }
            }
        }

        private boolean solid(int x, int y, int z) {
            if (x < 0 || z < 0 || x >= r.n || z >= r.n || y < BOTTOM) {
                return true;
            }
            int k = z * r.n + x;
            return left != null ? y <= left[k] : y <= r.bed[k] && r.at(k, y) < 0;
        }

        private int lava(int x, int y, int z) {
            int k = z * r.n + x, m = r.at(k, y);
            if (left != null && (m < 0 || m != r.first[k])) {
                return 0;
            }
            return m >= 0 && r.fluid[m] != 0 && y <= r.level[m] ? r.fluid[m] : m < 0 && y > r.bed[k] && y <= r.top[k] ? CaveColumn.LAVA : 0;
        }

        /** What a ray meets: lit by a lamp at the eye, the glow of lava, and the sky. {@code cut} hides all above a height. */
        private int trace(double ox, double oy, double oz, double dx, double dy, double dz, double far, int cut) {
            int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz);
            int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
            double tx = (dx > 0 ? x + 1 - ox : ox - x) / Math.abs(dx), ty = (dy > 0 ? y + 1 - oy : oy - y) / Math.abs(dy), tz = (dz > 0 ? z + 1 - oz : oz - z) / Math.abs(dz);
            double t = 0;
            int face = 1;
            boolean entered = false;
            while (t < far) {
                if (tx < ty && tx < tz) {
                    t = tx;
                    tx += 1 / Math.abs(dx);
                    x += sx;
                    face = 0;
                } else if (ty < tz) {
                    t = ty;
                    ty += 1 / Math.abs(dy);
                    y += sy;
                    face = 1;
                } else {
                    t = tz;
                    tz += 1 / Math.abs(dz);
                    z += sz;
                    face = 2;
                }
                if (y < BOTTOM) {
                    break;
                }
                if (x < 0 || z < 0 || x >= r.n || z >= r.n) {
                    if (entered) {
                        break;
                    }
                    continue;
                }
                entered |= y <= cut;
                if (y > cut) {
                    continue;
                }
                if (cut == Integer.MAX_VALUE && y > 300) {
                    return 0xd4d3d8;
                }
                int fluid = lava(x, y, z);
                boolean top = face == 1 && sy < 0;
                if (fluid != 0) {
                    return fog(fluid == CaveColumn.SOUL_LAVA ? 0x46e6ee : top ? 0xff8a26 : 0xe0601a, t, far, cut);
                }
                if (solid(x, y, z)) {
                    int k = z * r.n + x;
                    int colour;
                    if (left != null && r.first[k + 1] == r.first[k]) {
                        colour = top ? shade(0x3a373f, 0.55 + (y - BOTTOM) / 260.0) : 0x18171b;
                    } else if (y >= r.bed[k] - 2 && !r.open[k]) {
                        colour = top ? 0xb4afb4 : 0x8d888c;
                    } else if (top) {
                        colour = cut != Integer.MAX_VALUE ? floorColour(y, 1.15) : 0x8a6a5e;
                    } else {
                        colour = cut != Integer.MAX_VALUE ? shade(floorColour(y, 1), face == 0 ? 0.62 : 0.48) : face == 1 ? 0x4b4048 : face == 0 ? 0x6b5651 : 0x5c4b49;
                    }
                    int hash = (x * 73428767 ^ y * 912931 ^ z * 42317861) >>> 7 & 15;
                    colour = shade(colour, 0.93 + hash * 0.009);
                    return fog(mix(colour, 0xff6a1a, glow(x, y, z)), t, far, cut);
                }
            }
            return cut == Integer.MAX_VALUE ? 0x3a2f33 : 0x141316;
        }

        /** Nearness of lava, felt out along a few lines. */
        private double glow(int x, int y, int z) {
            double best = 0;
            for (int i = 0; i < 8; i++) {
                for (int d = 5; d <= 45; d += 8) {
                    int nx = x + (int) (Math.cos(i * Math.PI / 4) * d), nz = z + (int) (Math.sin(i * Math.PI / 4) * d);
                    if (nx < 0 || nz < 0 || nx >= r.n || nz >= r.n) {
                        break;
                    }
                    for (int m = r.first[nz * r.n + nx]; m < r.first[nz * r.n + nx + 1]; m++) {
                        if (r.fluid[m] == CaveColumn.LAVA && Math.abs(r.level[m] - y) < 40) {
                            best = Math.max(best, 0.55 * (1 - d / 50.0) * (1 - Math.abs(r.level[m] - y) / 40.0));
                        }
                    }
                }
            }
            return best;
        }

        private static int fog(int colour, double t, double far, int cut) {
            return cut != Integer.MAX_VALUE ? colour : mix(colour, 0x3a2f33, 1 - Math.exp(-t * 2.1 / far));
        }

        private BufferedImage eye(double x, double y, double z, double yaw, double pitch, int w, int h, double fov, double far, int cut) {
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            double f = w / 2.0 / Math.tan(fov / 2), cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
            IntStream.range(0, h).parallel().forEach(j -> {
                for (int i = 0; i < w; i++) {
                    double u = (i + 0.5 - w / 2.0) / f, v = (h / 2.0 - j - 0.5) / f;
                    double fx = cp - v * sp, dy = sp + v * cp, dx = fx * cy - u * sy, dz = fx * sy + u * cy, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    img.setRGB(i, j, trace(x, y, z, dx / len + 1e-9, dy / len + 1e-9, dz / len + 1e-9, far, cut));
                }
            });
            return img;
        }

        /** A view with the roof taken off, then four from the floor, where a rider's eyes would be. */
        BufferedImage sheet(OblivionCaves caves, CaveSystem mega, long seed) {
            int w = 1900, big = 1000, half = (w - PAD) / 2, small = 560;
            BufferedImage img = new BufferedImage(w + 2 * PAD, HEAD + big + 2 * (small + HEAD) + PAD, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = paper(img);
            g.setColor(Color.WHITE);
            g.drawString(String.format(Locale.GERMANY, "seed %d: a mega-rede sem o teto, vista do sul; cores por altura do piso, escuro é rocha", seed), PAD, HEAD - 10);
            unroof();
            g.drawImage(eye(r.n / 2.0, 1250, r.n * 0.5 + 1280, -Math.PI / 2, -0.82, w, big, 1.1, 6000, 200), PAD, HEAD, null);
            left = null;
            List<CaveShape.Room> rooms = new ArrayList<>(mega.rooms);
            rooms.sort((p, q) -> Double.compare(q.radius() * q.height, p.radius() * p.height));
            double[] p = new double[2];
            int made = 0;
            for (CaveShape.Room room : rooms) {
                if (made == 4) {
                    break;
                }
                // stand well off the middle, and look the longest way
                double bestRun = 0, bx = 0, by = 0, bz = 0, byaw = 0;
                for (int a = 0; a < 12; a++) {
                    caves.unwarp(room.x + Math.cos(a * Math.PI / 6) * room.b * 0.55, room.z + Math.sin(a * Math.PI / 6) * room.b * 0.55, p);
                    int x = (int) p[0] - r.x0, z = (int) p[1] - r.z0;
                    if (x < 2 || z < 2 || x >= r.n - 2 || z >= r.n - 2) {
                        continue;
                    }
                    int m = r.at(z * r.n + x, (int) (room.floor + 0.4 * room.height));
                    if (m < 0 || r.fluid[m] != 0 || r.hi[m] - r.lo[m] < 12) {
                        continue;
                    }
                    for (int yawStep = 0; yawStep < 24; yawStep++) {
                        double yaw = yawStep * Math.PI / 12, run = 0;
                        while (run < 500 && !blocked(x + Math.cos(yaw) * run, r.lo[m] + 7, z + Math.sin(yaw) * run)) {
                            run += 2;
                        }
                        if (run > bestRun) {
                            bestRun = run;
                            bx = x + 0.5;
                            by = r.lo[m] + 5.5;
                            bz = z + 0.5;
                            byaw = yaw;
                        }
                    }
                }
                if (bestRun < 60) {
                    continue;
                }
                int ox = PAD + made % 2 * (half + PAD), oy = 2 * HEAD + big + made / 2 * (small + HEAD);
                g.drawImage(eye(bx, by, bz, byaw, 0.07, half, small, 1.3, 650, Integer.MAX_VALUE), ox, oy, null);
                g.setColor(Color.WHITE);
                g.drawString(String.format(Locale.GERMANY, "do chão, em (%d, %.0f, %d): câmara de cerca de %.0f x %.0f, %.0f de altura", (int) bx + r.x0, by, (int) bz + r.z0,
                        2 * room.a, 2 * room.b, room.height), ox, oy - 10);
                made++;
            }
            return img;
        }

        private boolean blocked(double x, double y, double z) {
            return solid((int) x, (int) y, (int) z);
        }
    }

    // ----------------------------------------------------------------------------------------------------------- speed

    private static void speed(StringBuilder text, long seed) {
        OblivionWorld world = new OblivionWorld(seed);
        OblivionCaves caves = new OblivionCaves(world, BOTTOM);
        OblivionColumn c = new OblivionColumn();
        CaveColumn h = new CaveColumn();
        int cells = 24, chunks = 0;
        double worst = 0;
        long start = System.nanoTime();
        double[] ms = new double[cells * cells];
        for (int cz = 0; cz < cells; cz++) {
            for (int cx = 0; cx < cells; cx++) {
                long t = System.nanoTime();
                for (int i = 0; i < 256; i++) {
                    int x = cx * 16 + (i & 15), z = cz * 16 + (i >> 4);
                    world.sample(x, z, c);
                    caves.sample(x, z, c, h);
                }
                ms[chunks++] = (System.nanoTime() - t) / 1e6;
            }
        }
        double total = (System.nanoTime() - start) / 1e6;
        Arrays.sort(ms);
        worst = ms[ms.length - 1];
        start = System.nanoTime();
        for (int i = 0; i < cells * 16 * cells * 16; i++) {
            world.sample(i % (cells * 16), i / (cells * 16), c);
        }
        double surface = (System.nanoTime() - start) / 1e6;
        start = System.nanoTime();
        int[] built = new int[3];
        double[] each = new double[3];
        for (int s = 0; s < 3; s++) {
            long t = System.nanoTime();
            for (int i = 0; i < 12; i++) {
                built[s] += caves.system(s, 40 + i % 4, 40 + i / 4).exists() ? 1 : 0;
            }
            each[s] = (System.nanoTime() - t) / 12e6;
        }
        line(text, "speed: %d new chunks in one go, surface and depths: mean %.2f ms a chunk, median %.2f, worst %.0f; surface alone, warm, %.2f; building a network: mega %.0f ms, large %.0f, small %.1f",
                chunks, total / chunks, ms[ms.length / 2], worst, surface / chunks, each[0], each[1], each[2]);
    }

    // ----------------------------------------------------------------------------------------------------------- paper

    private static void line(StringBuilder out, String format, Object... args) {
        out.append(String.format(Locale.ROOT, format, args)).append(System.lineSeparator());
    }

    private static Graphics2D paper(BufferedImage sheet) {
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x141316));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setFont(new Font("Segoe UI", Font.PLAIN, 18));
        g.setStroke(new BasicStroke(1f));
        return g;
    }

    private static void sheet(File file, BufferedImage[] views, long[] seeds, int span, String[][] keys) throws Exception {
        int cols = 3, v = 800, rows = (views.length + 1 + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * (v + PAD) + PAD, rows * (v + HEAD) + PAD, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper(sheet);
        for (int i = 0; i < views.length; i++) {
            int x = PAD + i % cols * (v + PAD), y = HEAD + i / cols * (v + HEAD);
            g.setColor(Color.WHITE);
            g.drawString("seed " + seeds[i], x, y - 10);
            g.drawImage(views[i], x, y, v, v, null);
        }
        int x = PAD + views.length % cols * (v + PAD) + 20, y = HEAD + views.length / cols * (v + HEAD) + 40;
        g.setColor(Color.WHITE);
        g.drawString(String.format(Locale.GERMANY, "%,d x %,d blocos; a barra mede %,d", span, span, span / 4), x, y);
        g.fillRect(x, y + 14, v / 4, 4);
        y += 50;
        for (String[] key : keys) {
            g.setColor(new Color(Integer.parseInt(key[0])));
            g.fillRect(x, y, 44, 24);
            g.setColor(Color.WHITE);
            g.drawString(key[1], x + 58, y + 19);
            y += 32;
        }
        ImageIO.write(sheet, "png", file);
    }
}
