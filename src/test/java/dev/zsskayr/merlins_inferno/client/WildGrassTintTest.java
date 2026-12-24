package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Wild Grass on moss goes half the way to its colour, and the colour fades over the blocks beside it. */
class WildGrassTintTest {
    /** Grass colour of Blackbriar Forest, with the dark forest's modifier. */
    private static final int BLACKBRIAR = 0x334F22;

    @Test
    void aPlantOnMossIsHalfWayToIt() {
        assertEquals(1, WildGrassTint.mossShare((x, y, z) -> x == 0 && y == 0 && z == 0));
        assertEquals(0x68843B, WildGrassTint.towardsMoss(BLACKBRIAR, WildGrassTint.TO_MOSS));
        assertEquals(WildGrassTint.MOSS, WildGrassTint.towardsMoss(BLACKBRIAR, 1));
        assertEquals(0xFF68843B, WildGrassTint.towardsMoss(0xFF000000 | BLACKBRIAR, .5F));
    }

    @Test
    void awayFromMossNothingChanges() {
        assertEquals(0, WildGrassTint.mossShare((x, y, z) -> false));
        assertEquals(BLACKBRIAR, WildGrassTint.towardsMoss(BLACKBRIAR, 0));
    }

    @Test
    void theColourFadesOverTheEdge() {
        // moss from so many blocks to the east on
        float next = WildGrassTint.mossShare((x, y, z) -> y == 0 && x >= 1), second = WildGrassTint.mossShare((x, y, z) -> y == 0 && x >= 2);
        assertEquals(.4F, next, 1e-6);
        assertEquals(.2F, second, 1e-6);
        assertEquals(0, WildGrassTint.mossShare((x, y, z) -> y == 0 && x >= 3));
        // a step up counts once, whatever lies under it
        assertEquals(.4F, WildGrassTint.mossShare((x, y, z) -> x >= 1), 1e-6);
    }

    @Test
    void itNeverLooksWhereASodiumChunkEnds() {
        // the upper half stands one block above the root, and its section may end there: 2 blocks down from it is the soil
        WildGrassTint.mossShare((x, y, z) -> {
            assertTrue(Math.abs(x) <= 2 && Math.abs(z) <= 2 && y >= 0 && y <= 1);
            return false;
        });
    }

    @Test
    void theFullTintIsCloseToTheMossBlock() throws IOException {
        double[] moss = mean("/assets/minecraft/textures/block/moss_block.png");
        for (String plant : new String[] {"wild_grass", "tall_wild_grass"}) {
            double[] grass = mean("/assets/merlins_inferno/textures/block/" + plant + ".png");
            for (int i = 0; i < 3; i++) assertEquals(moss[i], grass[i] * (WildGrassTint.MOSS >> 16 - 8 * i & 255) / 255, 10, plant + " channel " + i);
        }
    }

    private static double[] mean(String path) throws IOException {
        try (var in = WildGrassTintTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            BufferedImage image = ImageIO.read(in);
            double[] sum = new double[3];
            int n = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int c = image.getRGB(x, y);
                    if (c >>> 24 == 0) continue;
                    n++;
                    for (int i = 0; i < 3; i++) sum[i] += c >> 16 - 8 * i & 255;
                }
            }
            for (int i = 0; i < 3; i++) sum[i] /= n;
            return sum;
        }
    }
}
