package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** What a Hyde does to the ground: how hard it lands, how the marks are coloured and what its dust is drawn with. */
class HydeStrideTest {
    private static final String AT = "/assets/merlins_inferno/";

    /** Falls a leap from its highest point with its own gravity, and says how hard it lands. */
    private static double leap(double high) {
        var jump = high <= 2 ? HydeLocomotion.Jump.SHORT : HydeLocomotion.Jump.LONG;
        double fallen = 0, v = 0;
        while (fallen < high) fallen += v += jump.gravity();
        return HydeStride.hard(high, v * 20);
    }

    @Test void aHigherLeapLandsHarder() {
        assertEquals(.35, leap(2), .03);
        assertEquals(.75, leap(8), .06);
    }
    @Test void aStepIsNoLanding() {
        assertEquals(0, HydeStride.hard(1, 20));
        assertTrue(HydeStride.hard(HydeStride.STEP, 10) > 0);
    }
    @Test void aGlideSetsItDownSoftlyFromAnyHeightAndADiveDoesNot() {
        assertEquals(.3, HydeStride.hard(60, 2.4), 1e-6);
        assertEquals(1, HydeStride.hard(60, HydeLocomotion.DIVE_SINK * 20), 1e-6);
    }

    @Test void aCutIsDarkInEarthAndPaleOnRock() {
        float[] dust = {.74F, .62F, .45F}, earth = HydeStride.cut(dust, false), rock = HydeStride.cut(dust, true);
        for (int i = 0; i < 3; i++) {
            assertTrue(earth[i] < dust[i] * .3F);
            assertTrue(rock[i] > dust[i] && rock[i] < 1);
        }
    }

    @Test void itsPawsAreBonesOfItsModel() throws Exception {
        try (var in = new InputStreamReader(HydeStrideTest.class.getResourceAsStream(AT + "geo/hyde.geo.json"))) {
            Set<Integer> found = new HashSet<>();
            for (var bone : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                int paw = HydeStride.paw(bone.getAsJsonObject().get("name").getAsString());
                if (paw >= 0 && bone.getAsJsonObject().has("cubes")) found.add(paw);
            }
            assertEquals(Set.of(0, 1, 2, 3), found);
        }
    }

    @Test void theDustHasTheShapesOfTheCloudAndNoColourOfItsOwn() throws Exception {
        var dust = ImageIO.read(HydeStrideTest.class.getResource(AT + "textures/particle/hyde_dust.png"));
        var cloud = ImageIO.read(HydeStrideTest.class.getResource(AT + "textures/particle/hyde_charge.png"));
        assertEquals(cloud.getWidth(), dust.getWidth());
        assertEquals(cloud.getHeight(), dust.getHeight());
        for (int y = 0; y < dust.getHeight(); y++) for (int x = 0; x < dust.getWidth(); x++) {
            int d = dust.getRGB(x, y);
            assertEquals(cloud.getRGB(x, y) >>> 24, d >>> 24);
            if (d >>> 24 > 0) assertTrue((d >> 16 & 255) == (d >> 8 & 255) && (d >> 8 & 255) == (d & 255));
        }
    }
}
