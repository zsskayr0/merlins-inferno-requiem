package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** What a wyvern's textures are painted from, and that each part takes its own colour. */
class WyvernPaintTest {
    static int[][] image(String path) throws IOException {
        try (var in = WyvernPaintTest.class.getResourceAsStream("/assets/" + path + ".png")) {
            assertNotNull(in, path);
            var image = ImageIO.read(in);
            int[][] pixels = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < pixels.length; y++) for (int x = 0; x < pixels[y].length; x++) pixels[y][x] = image.getRGB(x, y);
            return pixels;
        }
    }
    @Test void eachPartTakesItsOwnColour() throws IOException {
        for (WyvernSpecies species : WyvernSpecies.values()) for (String sex : new String[]{"male", "female"}) {
            int[][] map = image("merlins_inferno/textures/entity/" + species.id() + "/" + sex + "_map");
            boolean boreal = species == WyvernSpecies.BOREAL, verdant = species == WyvernSpecies.VERDANT;
            assertEquals(boreal && sex.equals("male") ? 320 : verdant ? 128 : 256, map.length);
            assertEquals(boreal || verdant ? 512 : 256, map[0].length);
            WyvernCoat coat = WyvernCoat.of(species);
            boolean female = sex.equals("female");
            int[][] before = WyvernPaint.paint(map, coat, female);
            for (Part part : WyvernCoat.parts(species)) {
                int[][] after = WyvernPaint.paint(map, coat.with(part, part == Part.EYES ? boreal ? WyvernDye.AMBER_EYES : WyvernDye.BLUE_EYES : WyvernDye.EMERALD), female);
                int changed = 0;
                for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
                    if (after[y][x] == before[y][x]) continue;
                    int region = WyvernPaint.region(map[y][x]);
                    assertTrue(region == part.region || part == Part.HORN && region >= 9 && boreal || part == Part.BODY && region == 4 && female && species == WyvernSpecies.SOLSTICE, part + " in " + region);
                    changed++;
                }
                assertTrue(changed > 20, species.id() + " " + sex + " " + part + " " + changed);
            }
            int lit = 0;
            for (int[] row : WyvernPaint.glow(map, coat)) for (int c : row) if (c != 0) lit++;
            assertTrue(boreal ? lit > 20 : lit == 27, species.id() + " " + lit);
            lit = 0;
            for (int[] row : WyvernPaint.storm(map, coat.neon())) for (int c : row) if (c != 0) lit++;
            assertEquals(species == WyvernSpecies.TEMPEST || boreal, lit > 500);
        }
    }
    @Test void theClothIsDyedAndItsThreadIsNot() throws IOException {
        int[][] cloth = image("merlins_inferno/textures/gui/mount_hud/banner/small/wyvern");
        for (WyvernDye dye : WyvernDye.of(Part.BODY)) {
            int[][] dyed = WyvernCloth.dyed(cloth, dye.colour(Part.BODY));
            assertTrue(light(dyed[2][13]) - light(dyed[20][13]) > 70, dye.id());
            int grey = dyed[20][40], r = grey >> 16 & 255, g = grey >> 8 & 255, b = grey & 255;
            assertTrue(Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 26, dye.id());
        }
        for (String what : new String[]{"banner", "banner/small", "ribbon"}) {
            int[][] plain = image("merlins_inferno/textures/gui/mount_hud/" + what + "/wyvern"), other = image("merlins_inferno/textures/gui/mount_hud/" + what + "/solstice/sand");
            assertEquals(other.length, plain.length);
            for (int y = 0; y < plain.length; y++) for (int x = 0; x < plain[y].length; x++) assertEquals(other[y][x] >>> 24, plain[y][x] >>> 24);
        }
    }
    private static double light(int c) { return (c >> 16 & 255) * .299 + (c >> 8 & 255) * .587 + (c & 255) * .114; }
}
