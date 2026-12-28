package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.courser.CourserCoat;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye.Part;
import dev.zsskayr.merlins_inferno.entity.courser.CourserKind;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Each of its five regions takes its own colour and no other does. Run with {@code -Dcoats=} and a folder to have a grown male painted there in every coat. */
class CourserPaintTest {
    private static final Map<Part, Set<Integer>> OF = Map.of(Part.COAT, Set.of(0, 4), Part.BELLY, Set.of(1), Part.FEATHERS, Set.of(2, 8, 9, 10), Part.HORNS, Set.of(3), Part.EYES, Set.of(5));

    private static int[][] painted(CourserCoat coat, boolean female, int marks) throws IOException {
        String of = "courser/" + coat.breed.id() + (female ? "_female" : "_male");
        return CourserPaint.paint(CoatPaintTest.image(of), CoatPaintTest.image(of + "_age"), CourserPaint.colours(coat), marks, coat.pigment());
    }

    @Test void aPartChangesOnlyThere() throws IOException {
        for (CourserKind kind : CourserKind.values()) for (boolean female : new boolean[]{false, true}) for (Part part : Part.values()) {
            var coat = CourserCoat.of(kind);
            var dyes = CourserDye.of(part);
            int[][] map = CoatPaintTest.image("courser/" + kind.id() + (female ? "_female" : "_male")), before = painted(coat.with(part, dyes.getFirst()), female, 2), after = painted(coat.with(part, dyes.get(1)), female, 2);
            int changed = 0;
            for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) if (before[y][x] != after[y][x]) {
                assertTrue(OF.get(part).contains((map[y][x] >> 16 & 255) / 20), kind + " " + part);
                changed++;
            }
            // a female has no antlers
            if (part != Part.HORNS || !female) assertTrue(changed > (part == Part.EYES ? 3 : 60), kind + " " + female + " " + part + " " + changed);
        }
    }
    @Test void ageMarksTheYoungAndTheOld() throws IOException {
        for (CourserKind kind : CourserKind.values()) {
            int[][][] all = new int[4][][];
            for (int i = 0; i < 4; i++) all[i] = painted(CourserCoat.of(kind), false, i);
            for (int i : new int[]{0, 1, 3}) {
                int changed = 0;
                for (int y = 0; y < all[2].length; y++) for (int x = 0; x < all[2][y].length; x++) if (all[2][y][x] != all[i][y][x]) changed++;
                assertTrue(changed > 15, kind + " " + i + " " + changed);
            }
        }
    }
    @Test void whiteAndBlackAreNoColourAtAll() throws IOException {
        for (CourserKind kind : CourserKind.values()) {
            int[][] map = CoatPaintTest.image("courser/" + kind.id() + "_male");
            double[] light = new double[2];
            for (int i = 0; i < 2; i++) {
                int[][] out = painted(CourserCoat.byId(kind.id() + (i == 0 ? "+aa" : "+mm")), false, 2);
                int n = 0;
                for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) if (map[y][x] >>> 24 != 0 && (map[y][x] >> 16 & 255) / 20 == 0) {
                    light[i] += (out[y][x] >> 8 & 255) / 255.0;
                    n++;
                }
                light[i] /= n;
            }
            assertTrue(light[0] > light[1] + .4, kind + " " + light[0] + " " + light[1]);
        }
    }
    @Test void everyCoatForWhoeverDrawsItsFace() throws IOException {
        String to = System.getProperty("coats");
        if (to == null) return;
        Map<String, CourserCoat> all = new TreeMap<>();
        for (CourserKind kind : CourserKind.values()) all.put(kind.id(), CourserCoat.of(kind));
        for (CourserDye dye : CourserDye.of(Part.COAT)) all.put(dye.id(), CourserCoat.byId(dye.id()).with(CourserKind.SPRING));
        for (Pigment pigment : new Pigment[]{Pigment.ALBINO, Pigment.MELANISTIC}) all.put(pigment.name().toLowerCase(java.util.Locale.ROOT), CourserCoat.of(CourserKind.SPRING).with(pigment == Pigment.ALBINO ? Melanin.ALBINO : Melanin.MELANISTIC));
        for (var one : all.entrySet()) {
            int[][] px = painted(one.getValue(), false, 2);
            var image = new BufferedImage(px[0].length, px.length, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < px.length; y++) for (int x = 0; x < px[y].length; x++) image.setRGB(x, y, px[y][x]);
            Files.createDirectories(Path.of(to));
            ImageIO.write(image, "png", Path.of(to, one.getKey() + ".png").toFile());
        }
    }
}
