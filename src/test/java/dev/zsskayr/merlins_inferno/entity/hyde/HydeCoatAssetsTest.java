package dev.zsskayr.merlins_inferno.entity.hyde;

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HydeCoatAssetsTest {
    private static BufferedImage read(String name) throws IOException {
        var resource = HydeCoatAssetsTest.class.getResource("/assets/merlins_inferno/textures/entity/hyde/" + name + ".png");
        assertNotNull(resource, name);
        var texture = ImageIO.read(resource);
        assertEquals(256, texture.getWidth());
        assertEquals(128, texture.getHeight());
        return texture;
    }

    @Test void allCoatsRespectTheSameCutoutsAndEyeMask() throws IOException {
        var original = read("hyde");
        var eyes = read("hyde_glowmask");
        int lit = 0;
        for (int y = 0; y < eyes.getHeight(); y++) {
            for (int x = 0; x < eyes.getWidth(); x++) {
                if (eyes.getRGB(x, y) >>> 24 != 0) lit++;
            }
        }
        assertTrue(lit > 0);
        for (var coat : HydePhenotype.values()) {
            if (!coat.isFirst()) continue; // painted on one of those three
            var stem = coat == HydePhenotype.BASALT ? "hyde" : coat.id();
            var atlas = read(stem);
            var mask = read(stem + "_glowmask");
            for (int y = 0; y < atlas.getHeight(); y++) {
                for (int x = 0; x < atlas.getWidth(); x++) {
                    assertEquals(original.getRGB(x,y) >>> 24, atlas.getRGB(x,y) >>> 24, stem);
                    assertEquals(eyes.getRGB(x,y), mask.getRGB(x,y), stem);
                    if (mask.getRGB(x,y) >>> 24 != 0) {
                        assertEquals(original.getRGB(x,y), atlas.getRGB(x,y), stem);
                    }
                }
            }
        }
    }

    @Test void exposedSkinAndMembranesHaveIndependentPigments() throws IOException {
        var basalt = read("hyde");
        var quartz = read("quartz");
        var carmite = read("carmite");
        // Knuckle, wrist, nose and patagium.
        for (var point : new int[][] {{222,2}, {199,4}, {152,19}, {20,78}}) {
            int x = point[0], y = point[1];
            int b = basalt.getRGB(x,y), q = quartz.getRGB(x,y), c = carmite.getRGB(x,y);
            assertNotEquals(0, b >>> 24);
            assertNotEquals(b,q);
            assertNotEquals(b,c);
            assertTrue(((q >> 16) & 255) > (q & 255));
            assertTrue((c & 255) > ((c >> 16) & 255));
        }
    }
}
