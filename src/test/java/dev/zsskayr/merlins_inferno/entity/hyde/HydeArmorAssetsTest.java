package dev.zsskayr.merlins_inferno.entity.hyde;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The art contract of docs/hyde/armor.md, so final textures can replace the placeholders safely. */
class HydeArmorAssetsTest {
    private static final String ASSETS = "/assets/merlins_inferno/";

    @Test void overlaysMatchTheCoatAtlasAndLetItShow() throws IOException {
        for (String material : new String[]{"demonblood", "ebony"}) {
            var resource = getClass().getResource(ASSETS + "textures/entity/hyde/equipment/armor/" + material + ".png");
            assertNotNull(resource, material);
            var texture = ImageIO.read(resource);
            assertEquals(256, texture.getWidth());
            assertEquals(128, texture.getHeight());
            assertTrue(texture.getColorModel().hasAlpha(), material);
            int clear = 0, solid = 0;
            for (int y = 0; y < 128; y++) for (int x = 0; x < 256; x++) {
                int alpha = texture.getRGB(x, y) >>> 24;
                // Cutout rendering has no half tones.
                assertTrue(alpha == 0 || alpha == 255, material + " soft alpha at " + x + "," + y);
                if (alpha == 0) clear++; else solid++;
            }
            assertTrue(clear > 0 && solid > 0, material);
        }
    }

    @Test void bothItemsHaveAModelAndAnIcon() throws IOException {
        for (String item : new String[]{"demonblood_hyde_armor", "ebony_hyde_armor"}) {
            var model = getClass().getResourceAsStream(ASSETS + "models/item/" + item + ".json");
            assertNotNull(model, item);
            var json = JsonParser.parseReader(new InputStreamReader(model, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("merlins_inferno:item/" + item, json.getAsJsonObject("textures").get("layer0").getAsString());
            assertNotNull(getClass().getResource(ASSETS + "textures/item/" + item + ".png"), item);
        }
    }
}
