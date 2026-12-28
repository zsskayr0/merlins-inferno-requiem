package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PigmentClothTest {
    private static int[][] read(String what) throws Exception {
        BufferedImage in = ImageIO.read(PigmentClothTest.class.getResourceAsStream("/assets/merlins_inferno/textures/gui/mount_hud/" + what + "/wyvern.png"));
        int[][] out = new int[in.getHeight()][in.getWidth()];
        for (int y = 0; y < out.length; y++) for (int x = 0; x < out[y].length; x++) out[y][x] = in.getRGB(x, y);
        return out;
    }
    private static double light(int c) { return ((c >> 16 & 255) * .299 + (c >> 8 & 255) * .587 + (c & 255) * .114) / 255; }

    @Test void aCoatTellsWhetherItIsWhiteOrBlack() {
        String sand = WyvernCoat.byId("sand").with(Melanin.ALBINO).id();
        assertEquals(Pigment.ALBINO, WyvernCloth.pigment(sand));
        assertEquals(Pigment.ALBINO, WyvernCloth.pigment("solstice/" + sand));
        assertEquals(Pigment.MELANISTIC, WyvernCloth.pigment(WyvernCoat.byId("sand").with(Melanin.MELANISTIC).id()));
        assertEquals(Pigment.OWN, WyvernCloth.pigment(WyvernCoat.byId("sand").with(new Melanin(1, 1)).id()));
        assertEquals(Pigment.OWN, WyvernCloth.pigment("hyde/basalt"));
        assertEquals(Pigment.MELANISTIC, WyvernCloth.pigment("krandal/melanistic"));
    }

    @Test void wordsCanBeReadOnBothSheetsOfARibbon() throws Exception {
        for (Pigment pigment : new Pigment[]{Pigment.ALBINO, Pigment.MELANISTIC}) {
            int[][] ribbon = WyvernCloth.pigmented(read("ribbon"), pigment, "ribbon");
            double words = light(WyvernCloth.words("hyde/" + WyvernCloth.word(pigment), 0xecddc0));
            for (int y : new int[]{10, 31}) assertTrue(Math.abs(light(ribbon[y][50]) - words) > .35, pigment + " " + y + " " + light(ribbon[y][50]) + " " + words);
            assertTrue(light(ribbon[31][50]) >= light(ribbon[10][50]));
        }
    }

    @Test void theThreadStandsOutOnTheBanner() throws Exception {
        for (Pigment pigment : new Pigment[]{Pigment.ALBINO, Pigment.MELANISTIC}) for (String what : new String[]{"banner", "banner/small"}) {
            int[][] map = read(what), cloth = WyvernCloth.pigmented(map, pigment, what);
            double thread = 0, plain = 0;
            int threads = 0, plains = 0;
            for (int y = 0; y < map.length; y++) for (int x = 0; x < 27; x++) {
                assertEquals(map[y][x] >>> 24, cloth[y][x] >>> 24);
                if (map[y][x] >>> 24 == 0) continue;
                if ((map[y][x] >> 8 & 255) > 220) { thread += light(cloth[y][x]); threads++; }
                else if ((map[y][x] >> 8 & 255) == 0) { plain += light(cloth[y][x]); plains++; }
            }
            assertTrue(Math.abs(thread / threads - plain / plains) > .25, what + " " + pigment);
            if (System.getProperty("cloths") != null) {
                BufferedImage out = new BufferedImage(cloth[0].length, cloth.length, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < cloth.length; y++) for (int x = 0; x < cloth[y].length; x++) out.setRGB(x, y, cloth[y][x]);
                ImageIO.write(out, "png", new File(System.getProperty("cloths"), what.replace('/', '_') + "_" + WyvernCloth.word(pigment) + ".png"));
            }
        }
    }
}
