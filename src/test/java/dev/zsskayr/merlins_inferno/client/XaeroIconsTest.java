package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye;
import dev.zsskayr.merlins_inferno.entity.courser.CourserKind;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Xaero's radar knows a creature's coat by its texture: each has a face of its own there. */
class XaeroIconsTest {
    private static final String ICONS = "/assets/xaerominimap/entity/icon/";

    @Test void everyCoatHasItsFace() throws Exception {
        for (var species : WyvernSpecies.values()) wyverns(species.id());
        faces("hyde", Stream.concat(Stream.of(HydePhenotype.values()).map(HydePhenotype::id), Stream.of("albino", "melanistic")).toList());
        faces("krandal", Stream.concat(Stream.of(KrandalVariant.values()).map(KrandalVariant::id), Stream.concat(KrandalDye.of(KrandalDye.Part.HIDE).stream().map(KrandalDye::id), Stream.of("albino", "melanistic"))).toList());
        faces("courser", Stream.concat(Stream.of(CourserKind.values()).map(CourserKind::id), Stream.concat(CourserDye.of(CourserDye.Part.COAT).stream().map(CourserDye::id), Stream.of("albino", "melanistic"))).toList());
    }

    /** Theirs are painted as they are met, but for the coats from before the regions. */
    private static void wyverns(String species) throws Exception {
        JsonObject all;
        try (var in = new InputStreamReader(XaeroIconsTest.class.getResourceAsStream(ICONS + "definition/merlins_inferno/" + species + "_wyvern.json"), StandardCharsets.UTF_8)) {
            all = JsonParser.parseReader(in).getAsJsonObject();
        }
        String[] method = all.get("variantMethod").getAsString().split("\\.(?=[^.]+$)");
        assertEquals(Object.class, Class.forName(method[0]).getDeclaredMethod(method[1], net.minecraft.resources.ResourceLocation.class,
                net.minecraft.client.renderer.entity.EntityRenderer.class, net.minecraft.world.entity.Entity.class).getReturnType());
        var variants = all.getAsJsonObject("variants");
        for (String sex : List.of("male", "female")) {
            assertEquals("normal_sprite:merlins_inferno/" + species + "_" + sex + ".png", variants.get(sex).getAsString());
            for (var dye : dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.values())
                if (dye.old != null && dye.old.startsWith(species + "/")) assertTrue(variants.has(sex + "_" + dye.old.substring(species.length() + 1)), dye.old);
        }
        for (var form : variants.entrySet()) assertNotNull(XaeroIconsTest.class.getResource(ICONS + "sprite/" + form.getValue().getAsString().split(":")[1]), form.getKey());
    }

    private static void faces(String creature, List<String> coats) throws Exception {
        JsonObject all;
        try (var in = new InputStreamReader(XaeroIconsTest.class.getResourceAsStream(ICONS + "definition/merlins_inferno/" + creature + ".json"), StandardCharsets.UTF_8)) {
            all = JsonParser.parseReader(in).getAsJsonObject();
        }
        String[] method = all.get("variantMethod").getAsString().split("\\.(?=[^.]+$)");
        assertEquals(Object.class, Class.forName(method[0]).getDeclaredMethod(method[1], net.minecraft.resources.ResourceLocation.class,
                net.minecraft.client.renderer.entity.EntityRenderer.class, net.minecraft.world.entity.Entity.class).getReturnType());
        JsonObject variants = all.getAsJsonObject("variants");
        assertTrue(variants.has("default"));
        assertEquals(coats.size() + 1, variants.size());
        Set<String> seen = new HashSet<>();
        for (String coat : coats) {
            assertTrue(variants.has(coat), coat);
            assertTrue(seen.add(variants.get(coat).getAsString()), coat);
        }
        for (Map.Entry<String, com.google.gson.JsonElement> entry : variants.entrySet()) {
            String[] form = entry.getValue().getAsString().split(":");
            assertEquals("normal_sprite", form[0]);
            try (var in = XaeroIconsTest.class.getResourceAsStream(ICONS + "sprite/" + form[1])) {
                assertNotNull(in, form[1]);
                var image = ImageIO.read(in);
                assertEquals(64, image.getWidth());
                assertEquals(64, image.getHeight());
            }
        }
    }
}
