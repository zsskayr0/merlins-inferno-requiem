package dev.zsskayr.merlins_inferno.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.FloraWind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.neoforged.neoforge.client.model.obj.ObjMaterialLibrary;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import net.neoforged.neoforge.client.model.obj.ObjTokenizer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FaeFloraModelTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");
    private static final Map<String, List<String>> BLOCKS = Map.of("deathbell", List.of("half=lower", "half=upper"),
            "queens_veil", List.of("half=lower", "half=upper"), "witchspore", List.of(""));

    @Test
    void everyStateHasAModelThatLoads() throws IOException {
        for (var block : BLOCKS.entrySet()) {
            JsonObject variants = json("blockstates/" + block.getKey() + ".json").getAsJsonObject("variants");
            assertEquals(block.getValue().size(), variants.size());
            int faces = 0;
            for (String state : block.getValue()) {
                var turns = variants.getAsJsonArray(state);
                assertEquals(4, turns.size());
                JsonObject model = json(path("models/", turns.get(0).getAsJsonObject().get("model").getAsString(), ".json"));
                for (var texture : model.getAsJsonObject("textures").entrySet())
                    assertTrue(Files.exists(ASSETS.resolve(path("textures/", texture.getValue().getAsString(), ".png"))), texture.toString());
                faces += faces(ASSETS.resolve(path("", model.get("model").getAsString(), "")), !block.getKey().equals("witchspore"));
            }
            assertTrue(faces <= 300, block.getKey() + " " + faces);
        }
    }

    /** The marks and the flowers of the ripe Edenweed shine at full light; the younger ages do not. */
    @Test
    void onlyTheRipeEdenweedShines() throws IOException {
        JsonObject variants = json("blockstates/edenweed_bush.json").getAsJsonObject("variants");
        assertEquals(EdenweedBushBlock.MAX_AGE + 1, variants.size());
        for (int age = 0; age <= EdenweedBushBlock.MAX_AGE; age++) {
            var turns = variants.getAsJsonArray("age=" + age);
            assertEquals(4, turns.size());
            JsonObject model = json(path("models/", turns.get(0).getAsJsonObject().get("model").getAsString(), ".json"));
            for (var texture : model.getAsJsonObject("textures").entrySet())
                assertTrue(Files.exists(ASSETS.resolve(path("textures/", texture.getValue().getAsString(), ".png"))), texture.toString());
            Path shape = ASSETS.resolve(path("", model.get("model").getAsString(), ""));
            assertTrue(faces(shape, true) <= 300);
            assertEquals(age == EdenweedBushBlock.MAX_AGE, Files.readString(shape).contains("usemtl glow"));
        }
        try (var in = new ObjTokenizer(Files.newInputStream(ASSETS.resolve("models/block/edenweed/edenweed.mtl")))) {
            var materials = new ObjMaterialLibrary(in);
            assertEquals(1, materials.getMaterial("glow").ambientColor.x());
            assertEquals(0, materials.getMaterial("plant").ambientColor.x());
        }
    }

    @Test
    void everyPartOfTheHangingVineHasAModelThatLoads() throws IOException {
        JsonObject variants = json("blockstates/hanging_verdant_vine.json").getAsJsonObject("variants");
        assertEquals(java.util.Set.of("part=body", "part=ready", "part=picked"), variants.keySet());
        for (var state : variants.entrySet()) for (var turn : state.getValue().getAsJsonArray()) {
            JsonObject model = json(path("models/", turn.getAsJsonObject().get("model").getAsString(), ".json"));
            for (var texture : model.getAsJsonObject("textures").entrySet())
                assertTrue(Files.exists(ASSETS.resolve(path("textures/", texture.getValue().getAsString(), ".png"))), texture.toString());
            assertTrue(faces(ASSETS.resolve(path("", model.get("model").getAsString(), "")), true) <= 200);
        }
        assertTrue(faces(ASSETS.resolve(path("", json("models/item/hanging_verdant_vine.json").get("model").getAsString(), "")), false) > 0);
    }

    @Test
    void theItemsShowThePlants() throws IOException {
        for (String item : BLOCKS.keySet()) {
            JsonObject model = json("models/item/" + item + ".json");
            assertTrue(faces(ASSETS.resolve(path("", model.get("model").getAsString(), "")), false) > 0);
            for (var texture : model.getAsJsonObject("textures").entrySet())
                assertTrue(Files.exists(ASSETS.resolve(path("textures/", texture.getValue().getAsString(), ".png"))), texture.toString());
            assertTrue(model.getAsJsonObject("display").has("gui"));
        }
    }

    /** Both halves are turned by one seed, so the lists of turns must match. */
    @Test
    void theHalvesTurnTogether() throws IOException {
        for (String block : List.of("deathbell", "queens_veil")) {
            JsonObject variants = json("blockstates/" + block + ".json").getAsJsonObject("variants");
            assertEquals(variants.get("half=lower").toString(), variants.get("half=upper").toString().replace("_upper", "_lower"));
        }
    }

    @Test
    void theCapsGlow() throws IOException {
        try (var in = new ObjTokenizer(Files.newInputStream(ASSETS.resolve("models/block/fae_flora/fae_flora.mtl")))) {
            var materials = new ObjMaterialLibrary(in);
            assertEquals(10, (int) (materials.getMaterial("glow").ambientColor.x() * 15 + 1e-3F));
            assertEquals(0, materials.getMaterial("plant").ambientColor.x());
        }
        assertTrue(Files.readString(ASSETS.resolve("models/block/fae_flora/witchspore.obj")).contains("usemtl glow"));
    }

    @Test
    void theSheetsKeepTheMipLevelsOfTheAtlas() throws IOException {
        for (String sheet : List.of("fae_flora", "fae_flora_s", "edenweed", "edenweed_s", "hanging_verdant_vine")) {
            var image = ImageIO.read(ASSETS.resolve("textures/block/" + sheet + ".png").toFile());
            assertEquals(0, image.getWidth() % 16 + image.getHeight() % 16);
        }
    }

    private static int faces(Path file, boolean wind) throws IOException {
        List<String> lines = Files.readAllLines(file);
        for (String line : lines)
            if (line.startsWith("vc ")) assertTrue(FloraWind.marks((int) (Float.parseFloat(line.split(" ")[4]) * 255)));
        assertEquals(wind, lines.stream().anyMatch(line -> line.startsWith("vc ")));
        String shape = lines.stream().filter(line -> !line.startsWith("mtllib") && !line.startsWith("usemtl")).collect(Collectors.joining("\n"));
        try (var in = new ObjTokenizer(new java.io.ByteArrayInputStream(shape.getBytes(java.nio.charset.StandardCharsets.UTF_8)))) {
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("merlins_inferno", "test");
            assertFalse(ObjModel.parse(in, new ObjModel.ModelSettings(id, false, false, false, true, null)).getRootComponentNames().isEmpty());
        }
        return (int) lines.stream().filter(line -> line.startsWith("f ")).count();
    }

    private static String path(String folder, String id, String end) {
        return folder + id.substring(id.indexOf(':') + 1) + end;
    }

    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject();
    }
}
