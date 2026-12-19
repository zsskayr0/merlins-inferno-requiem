import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.*;

/** Offline cuts and figures of the Oblivion's geology: {@code java StrataPreview <out> <seed>...}. */
public final class StrataPreview {
    private static final int BOTTOM = -64, HEIGHT = OblivionWorld.WORLD_TOP - BOTTOM, NEAR = 24;
    private static final Map<OblivionRock, Integer> COLOUR = new EnumMap<>(OblivionRock.class);

    static {
        int[] c = {0x1B1A1E, 0xE8641B, 0x2FB7C4, 0x0A0A0A, 0x47454B, 0xA03A2C, 0x6B2B2B, 0x8A8794, 0xB0202C, 0x7A0608, 0x5A4335, 0x4A382D, 0x837E7C, 0x5C5D63, 0x494A50,
                0x2C272E, 0xB05A1C, 0xC07068, 0xA85850, 0xCFC9A8, 0x9A9478};
        for (OblivionRock r : OblivionRock.ALL) {
            COLOUR.put(r, c[r.ordinal()]);
        }
    }

    private record World(OblivionWorld world, OblivionCaves caves, OblivionStrata strata) {
        static World of(long seed) {
            OblivionWorld w = new OblivionWorld(seed);
            OblivionCaves k = new OblivionCaves(w, BOTTOM);
            return new World(w, k, new OblivionStrata(w, k, BOTTOM));
        }
    }

    private static final class Pen {
        final OblivionColumn c = new OblivionColumn();
        final CaveColumn h = new CaveColumn();
        final boolean[] solid = new boolean[HEIGHT];
        final OblivionRock[] rock = new OblivionRock[HEIGHT];

        void at(World w, int x, int z) {
            w.world.sample(x, z, c);
            w.caves.sample(x, z, c, h);
            w.strata.carve(c, h, solid);
            w.strata.fill(x, z, c, h, solid, rock);
        }
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        StringBuilder text = new StringBuilder();
        for (int i = 1; i < a.length; i++) {
            long seed = Long.parseLong(a[i]);
            World w = World.of(seed);
            List<int[]> places = new ArrayList<>();
            for (int s = 0; s < 2; s++) {
                for (boolean red : new boolean[] {true, false}) {
                    int[] p = network(w, s, red);
                    if (p != null) {
                        places.add(new int[] {p[0], p[1], s, red ? 1 : 0});
                    }
                }
            }
            places.add(new int[] {0, 0, 9, 0});
            BufferedImage sheet = new BufferedImage(1800, places.size() * (HEIGHT + 30), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setFont(new Font("SansSerif", Font.PLAIN, 16));
            for (int k = 0; k < places.size(); k++) {
                int[] p = places.get(k);
                g.setColor(Color.WHITE);
                g.drawString(String.format("seed %d  z=%d  x=%d..%d  %s", seed, p[1], p[0] - 900, p[0] + 900,
                        p[2] == 9 ? "origem" : (p[2] == 0 ? "megacaverna" : "rede grande") + (p[3] == 1 ? " de Carmite" : " comum")), 8, k * (HEIGHT + 30) + 20);
                g.drawImage(cut(w, p[0] - 900, p[1], 1800), 0, k * (HEIGHT + 30) + 28, null);
            }
            ImageIO.write(sheet, "png", new File(out, "cortes_" + seed + ".png"));
        }
        figures(a, text);
        System.out.print(text);
        java.nio.file.Files.writeString(new File(out, "geologia.txt").toPath(), text.toString());
    }

    /** The middle of the greatest chamber of the network of a kind nearest to the origin. */
    private static int[] network(World w, int scale, boolean red) {
        for (int ring = 0; ring < 5; ring++) {
            for (int cz = -ring; cz <= ring; cz++) {
                for (int cx = -ring; cx <= ring; cx++) {
                    CaveSystem s = w.caves.system(scale, cx, cz);
                    if (Math.max(Math.abs(cx), Math.abs(cz)) == ring && s.exists() && s.red() == red) {
                        CaveShape.Room best = s.rooms.get(0);
                        for (CaveShape.Room r : s.rooms) {
                            best = r.radius() > best.radius() ? r : best;
                        }
                        double[] p = new double[2];
                        w.caves.unwarp(best.x, best.z, p);
                        return new int[] {(int) p[0], (int) p[1]};
                    }
                }
            }
        }
        return null;
    }

    private static BufferedImage cut(World w, int x0, int z, int width) {
        BufferedImage image = new BufferedImage(width, HEIGHT, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, width).parallel().forEach(i -> {
            Pen p = new Pen();
            p.at(w, x0 + i, z);
            for (int y = 0; y < HEIGHT; y++) {
                boolean sky = p.rock[y] == OblivionRock.AIR && y + BOTTOM > p.c.top;
                image.setRGB(i, HEIGHT - 1 - y, sky ? 0xB9B6B6 : COLOUR.get(p.rock[y]));
            }
        });
        return image;
    }

    private static void figures(String[] a, StringBuilder text) {
        int bins = HEIGHT / 16;
        double[][] rock = new double[bins][OblivionRock.ALL.length], bare = new double[bins][3];
        double[][] seen = new double[2][OblivionRock.ALL.length];
        double[] floors = new double[4];
        for (int i = 1; i < a.length; i++) {
            World w = World.of(Long.parseLong(a[i]));
            IntStream.range(-90, 90).parallel().forEach(gx -> {
                Pen p = new Pen();
                double[][] r1 = new double[bins][OblivionRock.ALL.length], s1 = new double[2][OblivionRock.ALL.length], b1 = new double[bins][3];
                double[] f1 = new double[4];
                for (int gz = -90; gz < 90; gz++) {
                    int x = gx * 48 + 7, z = gz * 48 + 3;
                    p.at(w, x, z);
                    if (p.c.elevation < 0) {
                        continue;
                    }
                    for (int y = 1; y < HEIGHT - 1; y++) {
                        OblivionRock k = p.rock[y];
                        if (k.solid()) {
                            r1[y / 16][k.ordinal()]++;
                        } else if (y + BOTTOM <= p.c.top && k == OblivionRock.AIR) {
                            b1[y / 16][0]++;
                            if (p.rock[y + 1].solid()) {
                                s1[0][p.rock[y + 1].ordinal()]++;
                                b1[y / 16][1]++;
                                b1[y / 16][2] += p.rock[y + 1] == OblivionRock.CARMITE ? 1 : 0;
                            }
                            if (p.rock[y - 1].solid()) {
                                s1[1][p.rock[y - 1].ordinal()]++;
                                f1[0]++;
                                f1[1] += p.rock[y - 1] == OblivionRock.CARMITE ? 1 : 0;
                            }
                        }
                    }
                    for (int y = p.c.top - BOTTOM; y > p.c.top - BOTTOM - NEAR && y > 0; y--) {
                        f1[2]++;
                        f1[3] += p.rock[y] == OblivionRock.CARMITE ? 1 : 0;
                    }
                }
                synchronized (rock) {
                    for (int b = 0; b < bins; b++) {
                        for (int k = 0; k < rock[b].length; k++) {
                            rock[b][k] += r1[b][k];
                        }
                        for (int k = 0; k < 3; k++) {
                            bare[b][k] += b1[b][k];
                        }
                    }
                    for (int k = 0; k < seen[0].length; k++) {
                        seen[0][k] += s1[0][k];
                        seen[1][k] += s1[1][k];
                    }
                    for (int k = 0; k < 4; k++) {
                        floors[k] += f1[k];
                    }
                }
            });
        }
        text.append("rock by height: Carmite, Blightstone, netherrack, the rest; and the share of cave vaults that are Carmite\n");
        for (int b = 0; b < bins; b++) {
            double all = 0;
            for (double v : rock[b]) {
                all += v;
            }
            if (all == 0) {
                continue;
            }
            double car = rock[b][OblivionRock.CARMITE.ordinal()], bl = rock[b][OblivionRock.BLIGHTSTONE.ordinal()], ne = rock[b][OblivionRock.NETHERRACK.ordinal()];
            text.append(String.format(Locale.ROOT, "%4d..%4d  %5.1f  %5.1f  %5.1f  %5.1f   vaults %5.1f%n", b * 16 + BOTTOM, b * 16 + BOTTOM + 15, 100 * car / all,
                    100 * bl / all, 100 * ne / all, 100 * (all - car - bl - ne) / all, bare[b][1] == 0 ? 0 : 100 * bare[b][2] / bare[b][1]));
        }
        for (int s = 0; s < 2; s++) {
            text.append(s == 0 ? "cave vaults:" : "cave floors:");
            double all = 0;
            for (double v : seen[s]) {
                all += v;
            }
            for (OblivionRock r : OblivionRock.ALL) {
                if (seen[s][r.ordinal()] > 0) {
                    text.append(String.format(Locale.ROOT, "  %s %.1f%%", r, 100 * seen[s][r.ordinal()] / all));
                }
            }
            text.append('\n');
        }
        text.append(String.format(Locale.ROOT, "Carmite within %d blocks of the surface: %.3f%%%n", NEAR, 100 * floors[3] / floors[2]));
    }
}
