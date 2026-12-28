package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WyvernShapeTest {
    private static final double[] AGES = {0, 5, 15, 30, 120, 300, 600, 1200};
    private static final String[] CLIPS = {"idle", "walk", "sleep", "sleep_chin", "sleep_wing", "lie", "roar", "hatch_idle", "hatch_walk", "hatch_sleep"};

    private static java.io.InputStream open(String name) { return Objects.requireNonNull(WyvernShapeTest.class.getResourceAsStream("/assets/merlins_inferno/" + name), name); }
    private static WyvernModel model(WyvernSpecies kind, String sex) throws Exception {
        try (var in = new InputStreamReader(open("wyvern/" + kind.id() + "_" + sex + ".json"), StandardCharsets.UTF_8)) { return new WyvernModel(in); }
    }
    private static int[][] picture(WyvernSpecies kind, String name) throws Exception {
        try (var in = open("textures/entity/" + kind.id() + "/" + name + ".png")) {
            var image = ImageIO.read(in);
            int[][] out = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < out.length; y++) for (int x = 0; x < out[y].length; x++) out[y][x] = image.getRGB(x, y);
            return out;
        }
    }
    private static double lowest(WyvernModel m, double[][] placed) {
        double low = 1e9;
        for (int q = 0; q < m.owner.length; q++) if (!m.thin[q]) for (int i = q * 12; i < q * 12 + 12; i += 3)
            low = Math.min(low, WyvernModel.at(placed[m.owner[q]], m.points[i], m.points[i + 1], m.points[i + 2])[1]);
        return low;
    }

    /** At every age it lies, stands and walks on the ground, neither in it nor over it. */
    @ParameterizedTest @CsvSource({"SOLSTICE,male", "SOLSTICE,female", "TEMPEST,male", "TEMPEST,female", "BOREAL,male", "BOREAL,female", "VERDANT,male", "VERDANT,female"})
    void standsOnTheGroundAtEveryAge(WyvernSpecies kind, String sex) throws Exception {
        WyvernModel adult = model(kind, sex);
        for (double days : AGES) {
            WyvernModel m = new WyvernModel(adult, new WyvernShape(kind, days));
            double blocks = kind.size(sex.equals("female")) * WyvernAge.size(days) / 16;
            for (String clip : CLIPS) for (double t = 0; t < 1 && (days < 30 || !clip.startsWith("hatch")); t += .25) {
                double low = lowest(m, m.place(m.fit(adult.clip(clip, t * kind.library.clip(clip).seconds()), 1))) * blocks;
                assertEquals(0, low, .15, kind + " " + sex + " of " + days + " days, " + clip + " at " + t);
            }
        }
    }
    /** An adult is drawn as it always was, and a day more or less changes next to nothing. */
    @ParameterizedTest @CsvSource({"SOLSTICE", "TEMPEST", "BOREAL", "VERDANT"})
    void growsOutOfTheAdultWithoutAStep(WyvernSpecies kind) throws Exception {
        WyvernModel adult = model(kind, "male");
        double[][] pose = adult.clip("idle", 0);
        assertSame(pose, adult.fit(pose, 1));
        for (double days : new double[]{49, 51}) {
            WyvernModel m = new WyvernModel(adult, new WyvernShape(kind, days));
            double[][] a = adult.place(adult.clip("idle", 0)), b = m.place(m.fit(adult.clip("idle", 0), 1));
            for (int bone = 0; bone < a.length; bone++) {
                double[] p = WyvernModel.at(a[bone], adult.pivot[bone][0], adult.pivot[bone][1], adult.pivot[bone][2]), q = WyvernModel.at(b[bone], m.pivot[bone][0], m.pivot[bone][1], m.pivot[bone][2]);
                for (int i = 0; i < 3; i++) assertEquals(p[i], q[i], 1.2, kind + " " + adult.names[bone] + " at " + days);
            }
        }
    }
    /** Dark when born and pale when old, but never darker than it was grown, and its eyes stay as they are. */
    @ParameterizedTest @CsvSource({"SOLSTICE", "TEMPEST", "BOREAL", "VERDANT"})
    void itsColoursComeAndFade(WyvernSpecies kind) throws Exception {
        int[][] map = picture(kind, "male_map");
        WyvernHide hide = new WyvernHide(model(kind, "male"), map, picture(kind, "male_wear"));
        WyvernCoat coat = WyvernCoat.of(kind);
        double[][] colours = WyvernPaint.colours(coat, false);
        int[][] grown = WyvernPaint.paint(map, coat, false), born = hide.paint(coat, colours, 0), own = hide.paint(coat, colours, 50), old = hide.paint(coat, colours, 1200);
        int wide = map[0].length;
        double[] light = new double[3];
        int torn = 0, eyes = 0;
        for (int y = 0; y < map.length; y++) for (int x = 0; x < 2 * wide; x++) {
            int m = map[y][x % wide];
            if (m >>> 24 == 0) continue;
            assertEquals(grown[y][x % wide], own[y][x]);
            if (WyvernPaint.region(m) == 5) {
                assertEquals(grown[y][x % wide], born[y][x]);
                eyes++;
            }
            if (old[y][x] == 0) torn++;
            else {
                light[0] += bright(born[y][x]);
                light[1] += bright(own[y][x]);
                light[2] += bright(old[y][x]);
            }
        }
        assertTrue(eyes > 0);
        assertTrue(torn > 40, "torn " + torn);
        assertTrue(light[0] < light[1] * .75, "born " + light[0] / light[1]);
        assertTrue(light[2] > light[1] * .97, "old " + light[2] / light[1]);
    }
    /** White or black from the first day to the last. */
    @ParameterizedTest @CsvSource({"SOLSTICE", "TEMPEST", "BOREAL", "VERDANT"})
    void whatHasNoColoursKeepsItsOwnAtEveryAge(WyvernSpecies kind) throws Exception {
        for (String sex : new String[]{"male", "female"}) {
            int[][] map = picture(kind, sex + "_map");
            WyvernHide hide = new WyvernHide(model(kind, sex), map, picture(kind, sex + "_wear"));
            for (var melanin : java.util.List.of(dev.zsskayr.merlins_inferno.entity.creature.Melanin.ALBINO, dev.zsskayr.merlins_inferno.entity.creature.Melanin.MELANISTIC)) {
                WyvernCoat coat = WyvernCoat.of(kind).with(melanin);
                double[][] colours = WyvernPaint.colours(coat, sex.equals("female"));
                boolean white = melanin.white() == 2;
                double grown = light(hide.paint(coat, colours, 50));
                assertTrue(white ? grown > 140 : grown < 25, kind + " " + sex + " " + melanin + ": " + grown);
                for (double days : new double[]{0, 10, 400, 1200}) {
                    double light = light(hide.paint(coat, colours, days));
                    assertTrue(white ? light > grown * .95 : light < 25, kind + " " + sex + " " + melanin + " at " + days + " days: " + light);
                }
            }
        }
    }
    private static double light(int[][] skin) {
        double light = 0;
        int all = 0;
        for (int[] row : skin) for (int c : row) if (c != 0) {
            light += bright(c);
            all++;
        }
        return light / all;
    }
    private static double bright(int c) { return (c >> 16 & 255) * .3 + (c >> 8 & 255) * .59 + (c & 255) * .11; }
}
