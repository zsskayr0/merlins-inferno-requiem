package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Hyde Fur and Hyde Pelt are those of the approved previews. The colours below are printed by its to_mod.py. */
class FurPaintTest {
    private static final String ASSETS = "/assets/merlins_inferno/";

    private static void near(int wanted, int painted, String what) {
        for (int shift = 0; shift < 24; shift += 8) assertEquals(wanted >> shift & 255, painted >> shift & 255, 1, what);
    }
    private static void same(String coat, String preview) {
        String[] c = coat.split(" "), wanted = preview.split(" ");
        int[] hair = new int[4];
        for (int i = 0; i < 4; i++) hair[i] = Integer.parseInt(c[i], 16);
        int[] painted = FurPaint.fur(new FurColours(hair[0], hair[1], hair[2], hair[3], hair[3]));
        assertEquals(wanted.length, painted.length);
        for (int i = 0; i < wanted.length; i++) near(Integer.parseInt(wanted[i], 16), painted[i], coat + ", " + i);
    }

    @Test void asInThePreview() {
        same("16141c 2b2830 48454c 716c6d", "16141c 1b1921 201e26 26232b 2b2830 322f37 39363e 413e45 48454c 524e54 5c585c 666265 716c6d");
        same("3a1c1e 5e2c20 8e4527 c26a38", "3a1c1e 43201f 4c241f 552820 5e2c20 6a3222 763824 823f25 8e4527 9b4e2b a8572f b56134 c26a38");
        same("8e8a88 b8b4b0 d4d0cc e2dfdb", "8e8a88 989492 a39f9c ada9a6 b8b4b0 bfbbb7 c6c2be cdc9c5 d4d0cc d7d4d0 dbd7d3 dedbd7 e2dfdb");
        same("0a0a0b 121213 1b1b1c 2a2b2d", "0a0a0b 0c0c0d 0e0e0f 101011 121213 141415 161617 19191a 1b1b1c 1f1f20 222324 262729 2a2b2d");
    }
    /** One that keeps no colours, painted on its model, is the plain texture texel by texel. */
    @Test void theModelsAreTheDrawings() throws Exception {
        drawn("hyde_fur");
        drawn("hyde_pelt");
    }
    private void drawn(String item) throws Exception {
        int[] painted = FurPaint.fur(FurColours.PLAIN);
        Map<Integer, Integer> drawn = new HashMap<>();
        try (var in = new InputStreamReader(getClass().getResourceAsStream(ASSETS + "models/item/" + item + ".json"), StandardCharsets.UTF_8)) {
            for (var each : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("elements")) {
                var element = each.getAsJsonObject();
                var front = element.getAsJsonObject("faces").getAsJsonObject("south");
                if (front == null) continue;
                var from = element.getAsJsonArray("from");
                var to = element.getAsJsonArray("to");
                for (int x = from.get(0).getAsInt(); x < to.get(0).getAsInt(); x++) for (int y = from.get(1).getAsInt(); y < to.get(1).getAsInt(); y++)
                    assertNull(drawn.put((15 - y) * 16 + x, painted[front.get("tintindex").getAsInt()]));
            }
        }
        try (var in = getClass().getResourceAsStream(ASSETS + "textures/item/" + item + ".png")) {
            var image = ImageIO.read(in);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                Integer there = drawn.get(y * 16 + x);
                assertEquals(image.getRGB(x, y) >>> 24 != 0, there != null, x + ", " + y);
                if (there != null) near(image.getRGB(x, y), there, x + ", " + y);
            }
        }
    }
}
