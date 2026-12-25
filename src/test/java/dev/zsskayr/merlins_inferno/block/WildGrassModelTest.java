package dev.zsskayr.merlins_inferno.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.obj.ObjMaterialLibrary;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import net.neoforged.neoforge.client.model.obj.ObjTokenizer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WildGrassModelTest {
    private static final Path ROOT = Path.of("src/main/resources"), ASSETS = ROOT.resolve("assets/merlins_inferno");
    /** Faces a plant may cost, both sides counted, over all its blocks. Vanilla short grass is 4 and tall grass 8. */
    private static final int LOW_BUDGET = 16, TALL_BUDGET = 32, THIN_BUDGET = 4;
    /** The same with snow on it, which only stands where snow covers the ground. */
    private static final int SNOWY_LOW_BUDGET = 39, SNOWY_TALL_BUDGET = 59;

    @Test
    void bothHalvesOfATallPlantListTheSameShapes() throws IOException {
        JsonObject variants = json(ASSETS.resolve("blockstates/tall_wild_grass.json")).getAsJsonObject("variants");
        assertEquals(10, variants.size());
        for (int snow = 0; snow <= 4; snow++) {
            assertEquals(variants.getAsJsonArray("half=lower,snow=" + snow).toString(),
                    variants.getAsJsonArray("half=upper,snow=" + snow).toString().replace("_upper\"", "_lower\""));
        }
    }

    @Test
    void everyShapeLoadsAndStaysInBudget() throws IOException {
        JsonObject low = json(ASSETS.resolve("blockstates/wild_grass.json")).getAsJsonObject("variants");
        JsonObject tall = json(ASSETS.resolve("blockstates/tall_wild_grass.json")).getAsJsonObject("variants");
        assertEquals(7, low.size());
        int thin = 0;
        for (JsonElement variant : low.getAsJsonArray("snow=0,thin=true")) {
            int faces = faces(variant, false);
            assertTrue(faces <= THIN_BUDGET, variant.toString());
            thin += faces;
        }
        assertEquals(20, low.getAsJsonArray("snow=0,thin=true").size());
        assertTrue(thin < 20 * 4, "the carpet is cheaper than vanilla short grass");
        Set<String> plain = new HashSet<>(), moor = new HashSet<>();
        for (JsonElement variant : low.getAsJsonArray("moor=false,snow=0,thin=false")) plain.add(variant.getAsJsonObject().get("model").getAsString());
        for (JsonElement variant : low.getAsJsonArray("moor=true,snow=0,thin=false")) {
            assertTrue(faces(variant, false) <= LOW_BUDGET, variant.toString());
            moor.add(variant.getAsJsonObject().get("model").getAsString());
        }
        assertTrue(plain.size() == 5 && moor.size() == 10 && moor.containsAll(plain), "the moor mixes five shapes more with the common ones: " + moor);
        for (int snow = 0; snow <= 4; snow++) {
            for (JsonElement variant : low.getAsJsonArray(snow == 0 ? "moor=false,snow=0,thin=false" : "snow=" + snow)) {
                assertTrue(faces(variant, snow > 0) <= (snow > 0 ? SNOWY_LOW_BUDGET : LOW_BUDGET), variant.toString());
            }
            JsonArray lower = tall.getAsJsonArray("half=lower,snow=" + snow), upper = tall.getAsJsonArray("half=upper,snow=" + snow);
            for (int i = 0; i < lower.size(); i++) {
                assertTrue(faces(lower.get(i), snow > 0) + faces(upper.get(i), false) <= (snow > 0 ? SNOWY_TALL_BUDGET : TALL_BUDGET), lower.get(i).toString());
            }
        }
    }

    /** @param rooted whether the plant must bring the snow layer of its block */
    private static int faces(JsonElement variant, boolean rooted) throws IOException {
        ResourceLocation id = ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString());
        JsonObject model = json(ASSETS.resolve("models/" + id.getPath() + ".json"));
        assertEquals(rooted ? "neoforge:composite" : "neoforge:obj", model.get("loader").getAsString());
        if (rooted) {
            assertEquals("minecraft:block/snow_height2", model.getAsJsonObject("children").getAsJsonObject("snow").get("parent").getAsString());
            model = model.getAsJsonObject("children").getAsJsonObject("plant");
        }
        assertEquals("minecraft:cutout", model.get("render_type").getAsString());
        ResourceLocation obj = ResourceLocation.parse(model.get("model").getAsString());
        Path file = ROOT.resolve("assets/" + obj.getNamespace() + "/" + obj.getPath());
        List<String> lines = Files.readAllLines(file);
        // ObjLoader needs a running client, so the shape and its materials go through NeoForge's own parsers one by one.
        ObjMaterialLibrary materials;
        try (var in = new ObjTokenizer(Files.newInputStream(file.resolveSibling(lines.getFirst().substring("mtllib ".length()))))) {
            materials = new ObjMaterialLibrary(in);
        }
        for (String line : lines) {
            if (!line.startsWith("usemtl ")) continue;
            var material = materials.getMaterial(line.substring("usemtl ".length()));
            assertEquals(line.endsWith(" grass") || line.endsWith(" plain") ? 0 : -1, material.diffuseTintIndex, "only the leaves take the colour of the biome");
            ResourceLocation texture = ResourceLocation.parse(model.getAsJsonObject("textures").get(material.diffuseColorMap.substring(1)).getAsString());
            assertTrue(Files.exists(ASSETS.resolve("textures/" + texture.getPath() + ".png")), texture.toString());
        }
        String shape = lines.stream().filter(line -> !line.startsWith("mtllib") && !line.startsWith("usemtl")).collect(Collectors.joining("\n"));
        try (var in = new ObjTokenizer(new ByteArrayInputStream(shape.getBytes(StandardCharsets.UTF_8)))) {
            assertFalse(ObjModel.parse(in, new ObjModel.ModelSettings(obj, false, false, false, false, null)).getRootComponentNames().isEmpty());
        }
        return (int) lines.stream().filter(line -> line.startsWith("f ")).count();
    }

    private static JsonObject json(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
