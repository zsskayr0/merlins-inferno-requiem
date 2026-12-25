package dev.zsskayr.merlins_inferno.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.block.flora.FloraSpecies;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.neoforge.client.model.obj.ObjMaterialLibrary;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import net.neoforged.neoforge.client.model.obj.ObjTokenizer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WildFloraModelTest {
    private static final Path ROOT = Path.of("src/main/resources"), ASSETS = ROOT.resolve("assets/merlins_inferno");
    /** Faces the heaviest plant may cost, both sides counted, over all its blocks. */
    private static final int BUDGET = 110;
    /** What grows thick has to stay light; only the foxglove, which stands alone, may cost the whole budget. */
    private static final Map<String, Integer> LIGHT = Map.of("wild_fern", 31, "reeds", 49, "wildflowers", 73, "wild_shrub", 60);
    private static final Map<String, EnumProperty<FloraSpecies>> BLOCKS = Map.of("wildflowers", FloraSpecies.WILDFLOWERS,
            "tall_wildflowers", FloraSpecies.TALL_WILDFLOWERS, "wild_fern", FloraSpecies.WILD_FERN, "reeds", FloraSpecies.REEDS,
            "wild_shrub", FloraSpecies.WILD_SHRUB);
    private static final List<String> TALL = List.of("tall_wildflowers", "reeds");

    private static String item(String block) {
        return block.replace("tall_", "");
    }

    private static String half(String half, String species) {
        return "half=" + half + (species.isEmpty() ? "" : "," + species);
    }

    @Test
    void everyPlantHasItsShapes() throws IOException {
        for (var block : BLOCKS.entrySet()) {
            JsonObject variants = json(ASSETS.resolve("blockstates/" + block.getKey() + ".json")).getAsJsonObject("variants");
            boolean tall = TALL.contains(block.getKey());
            assertEquals(block.getValue().getPossibleValues().size() * (tall ? 2 : 1), variants.size());
            for (FloraSpecies species : block.getValue().getPossibleValues()) {
                // A block of a single plant has no such state, and no need for one.
                String key = block.getValue().getPossibleValues().size() > 1 ? "species=" + species.getSerializedName() : "";
                JsonArray low = variants.getAsJsonArray(tall ? half("lower", key) : key);
                int faces = faces(low);
                if (tall) {
                    JsonArray up = variants.getAsJsonArray(half("upper", key));
                    assertEquals(low.toString(), up.toString().replace("_upper\"", "_lower\""), "the halves must turn together");
                    faces += faces(up);
                }
                assertTrue(faces <= LIGHT.getOrDefault(block.getKey(), BUDGET), key + " " + faces);
            }
        }
    }

    @Test
    void theItemShowsEveryPlantOfItsFamilyInOrder() throws IOException {
        for (String item : List.of("wildflowers", "wild_fern", "reeds", "wild_shrub")) {
            JsonObject model = json(ASSETS.resolve("models/item/" + item + ".json"));
            faces(model);
            var family = new TreeSet<FloraSpecies>();
            BLOCKS.forEach((block, property) -> {
                if (item(block).equals(item)) family.addAll(property.getPossibleValues());
            });
            JsonArray overrides = model.getAsJsonArray("overrides");
            assertEquals(family.size(), overrides.size());
            int i = 0;
            for (FloraSpecies species : family) {
                JsonObject override = overrides.get(i++).getAsJsonObject();
                assertEquals(i / 8F, override.getAsJsonObject("predicate").get("merlins_inferno:species").getAsFloat());
                String id = override.get("model").getAsString();
                assertEquals("merlins_inferno:item/wild_flora/" + item + "/" + species.getSerializedName(), id);
                faces(json(ASSETS.resolve("models/" + ResourceLocation.parse(id).getPath() + ".json")));
            }
        }
    }

    @Test
    void aPickedPlantKeepsItsSpeciesAndEveryPlantHasAName() throws IOException {
        JsonObject en = json(ASSETS.resolve("lang/en_us.json")), pt = json(ASSETS.resolve("lang/pt_br.json"));
        for (var block : BLOCKS.entrySet()) {
            JsonObject loot = json(ROOT.resolve("data/merlins_inferno/loot_table/blocks/" + block.getKey() + ".json"));
            JsonObject entry = loot.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
            assertEquals("merlins_inferno:" + item(block.getKey()), entry.get("name").getAsString());
            JsonObject copy = entry.getAsJsonArray("functions").get(0).getAsJsonObject();
            if (block.getValue().getPossibleValues().size() == 1) {
                assertEquals("minecraft:set_components", copy.get("function").getAsString());
                assertEquals("{\"species\":\"foxglove\"}", copy.getAsJsonObject("components").getAsJsonObject("minecraft:block_state").toString());
            } else {
                assertEquals("minecraft:copy_state", copy.get("function").getAsString());
                assertEquals("merlins_inferno:" + block.getKey(), copy.get("block").getAsString());
                assertEquals("[\"" + block.getValue().getName() + "\"]", copy.getAsJsonArray("properties").toString());
            }
            for (String name : Stream.concat(Stream.of(""), block.getValue().getPossibleValues().stream().map(s -> "." + s.getSerializedName())).toList()) {
                String key = "block.merlins_inferno." + (name.isEmpty() ? block.getKey() : item(block.getKey())) + name;
                assertTrue(en.has(key) && pt.has(key), key);
            }
        }
    }

    /** A side that does not divide by 16 would lower the mip levels of every block in the game. */
    @Test
    void sheetsKeepTheMipLevelsOfTheAtlas() throws IOException {
        for (String sheet : List.of("leaves", "colours")) {
            var image = ImageIO.read(ASSETS.resolve("textures/block/wild_flora_" + sheet + ".png").toFile());
            assertEquals(0, image.getWidth() % 16 + image.getHeight() % 16);
        }
    }

    private static int faces(JsonArray turns) throws IOException {
        assertEquals(4, turns.size());
        String id = turns.get(0).getAsJsonObject().get("model").getAsString();
        for (JsonElement turn : turns) assertEquals(id, turn.getAsJsonObject().get("model").getAsString());
        return faces(json(ASSETS.resolve("models/" + ResourceLocation.parse(id).getPath() + ".json")));
    }

    private static int faces(JsonObject model) throws IOException {
        assertEquals("neoforge:obj", model.get("loader").getAsString());
        assertEquals("minecraft:cutout", model.get("render_type").getAsString());
        ResourceLocation obj = ResourceLocation.parse(model.get("model").getAsString());
        Path file = ROOT.resolve("assets/" + obj.getNamespace() + "/" + obj.getPath());
        List<String> lines = Files.readAllLines(file);
        ObjMaterialLibrary materials;
        try (var in = new ObjTokenizer(Files.newInputStream(file.resolveSibling(lines.getFirst().substring("mtllib ".length()))))) {
            materials = new ObjMaterialLibrary(in);
        }
        for (String line : lines) {
            if (!line.startsWith("usemtl ")) continue;
            var material = materials.getMaterial(line.substring("usemtl ".length()));
            assertEquals(line.endsWith(" leaves") ? 0 : -1, material.diffuseTintIndex, "only the leaves take the colour of the biome");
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
