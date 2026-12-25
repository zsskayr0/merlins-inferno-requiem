package dev.zsskayr.merlins_inferno.block;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.block.flora.FloraSpecies;
import dev.zsskayr.merlins_inferno.client.FloraWind;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.BedLook;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.neoforge.client.model.obj.ObjMaterialLibrary;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import net.neoforged.neoforge.client.model.obj.ObjTokenizer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The assets of the river plants and the river bed: every state has a model that loads, every item its plants, every drop its species. */
class RiverFloraModelTest {
    private static final Path ROOT = Path.of("src/main/resources"), ASSETS = ROOT.resolve("assets/merlins_inferno");
    private static final int BUDGET = 34;
    private static final Map<String, EnumProperty<FloraSpecies>> BLOCKS = Map.of("river_weed", FloraSpecies.RIVER_WEED,
            "tall_river_weed", FloraSpecies.TALL_RIVER_WEED, "water_lily", FloraSpecies.WATER_LILY);

    private static JsonObject json(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static int faces(String id, boolean weed) throws IOException {
        JsonObject model = json(ASSETS.resolve("models/" + ResourceLocation.parse(id).getPath() + ".json"));
        Path file = ASSETS.resolve(ResourceLocation.parse(model.get("model").getAsString()).getPath());
        List<String> lines = Files.readAllLines(file);
        assertEquals("mtllib river_flora.mtl", lines.getFirst());
        try (var in = new ObjTokenizer(Files.newInputStream(file.resolveSibling("river_flora.mtl")))) {
            assertEquals("#colours", new ObjMaterialLibrary(in).getMaterial("colours").diffuseColorMap);
        }
        // the materials lie in the game's resources, which are not there
        String shape = String.join("\n", lines.stream().filter(line -> !line.startsWith("mtllib") && !line.startsWith("usemtl")).toList());
        try (var in = new ObjTokenizer(new ByteArrayInputStream(shape.getBytes(StandardCharsets.UTF_8)))) {
            var settings = new ObjModel.ModelSettings(ResourceLocation.parse(model.get("model").getAsString()), false, false, false, false, null);
            assertFalse(ObjModel.parse(in, settings).getRootComponentNames().isEmpty());
        }
        List<Integer> marks = new ArrayList<>();
        int faces = 0;
        for (String line : lines) {
            String[] part = line.split(" ");
            if (part[0].equals("vc")) marks.add((int) (Float.parseFloat(part[4]) * 255));
            if (part[0].equals("vt")) for (int i = 1; i < 3; i++) assertEquals(.5F, Float.parseFloat(part[i]), .5F);
            if (part[0].equals("f")) faces++;
        }
        assertEquals(weed, marks.contains(FloraWind.MOVES), id);
        assertTrue(marks.stream().allMatch(FloraWind::marks));
        return faces;
    }

    @Test
    void everyStateHasItsShape() throws IOException {
        for (var block : BLOCKS.entrySet()) {
            JsonObject variants = json(ASSETS.resolve("blockstates/" + block.getKey() + ".json")).getAsJsonObject("variants");
            Set<String> keys = new TreeSet<>();
            for (FloraSpecies plant : block.getValue().getPossibleValues()) {
                if (block.getKey().startsWith("tall_")) keys.addAll(List.of("half=lower", "half=upper"));
                else keys.add("species=" + plant.getSerializedName());
            }
            assertEquals(keys, variants.keySet());
            int cost = 0;
            for (var variant : variants.entrySet()) {
                assertEquals(4, variant.getValue().getAsJsonArray().size());
                int faces = 0;
                for (JsonElement turn : variant.getValue().getAsJsonArray()) faces = faces(turn.getAsJsonObject().get("model").getAsString(), !block.getKey().equals("water_lily"));
                cost = block.getKey().startsWith("tall_") ? cost + faces : Math.max(cost, faces);
            }
            assertTrue(cost <= BUDGET, block.getKey() + " " + cost);
        }
    }

    @Test
    void itemsShowTheirPlantsInOrderAndDropsKeepTheSpecies() throws IOException {
        JsonObject en = json(ASSETS.resolve("lang/en_us.json")), pt = json(ASSETS.resolve("lang/pt_br.json"));
        for (String item : List.of("river_weed", "water_lily")) {
            var family = new TreeSet<FloraSpecies>();
            BLOCKS.forEach((block, plants) -> {
                if (block.replace("tall_", "").equals(item)) family.addAll(plants.getPossibleValues());
            });
            var overrides = json(ASSETS.resolve("models/item/" + item + ".json")).getAsJsonArray("overrides");
            assertEquals(family.size(), overrides.size());
            int i = 0;
            for (FloraSpecies plant : family) {
                JsonObject override = overrides.get(i++).getAsJsonObject();
                assertEquals(i / 8F, override.getAsJsonObject("predicate").get("merlins_inferno:species").getAsFloat());
                assertTrue(override.get("model").getAsString().endsWith("/" + item + "/" + plant.getSerializedName()));
                faces(override.get("model").getAsString(), false);
                String name = "block.merlins_inferno." + item + "." + plant.getSerializedName();
                assertTrue(en.has(name) && pt.has(name), name);
            }
        }
        for (var block : BLOCKS.entrySet()) {
            String loot = json(ROOT.resolve("data/merlins_inferno/loot_table/blocks/" + block.getKey() + ".json")).toString();
            assertTrue(loot.contains("\"name\":\"merlins_inferno:" + block.getKey().replace("tall_", "") + "\""));
            assertTrue(loot.contains(block.getValue().getPossibleValues().size() > 1 ? "\"properties\":[\"species\"]" : "{\"species\":\"tall_ribbon\"}"), loot);
        }
    }

    @Test
    void everyBedIsOneDrawingWithoutASeam() throws IOException {
        int side = 16 * BedLook.SIDE;
        for (BedLook look : BedLook.values()) {
            BufferedImage sheet = ImageIO.read(ASSETS.resolve("textures/" + look.texture + ".png").toFile());
            assertEquals(side, sheet.getWidth());
            assertEquals(side, sheet.getHeight());
            assertFalse(sheet.getColorModel().hasAlpha());
            Set<Integer> tiles = new HashSet<>();
            double seam = 0, inside = 0;
            for (int i = 0; i < side; i++) {
                seam += apart(sheet, 0, i, side - 1, i) + apart(sheet, i, 0, i, side - 1);
                for (int at = 1; at < side; at++) inside += (apart(sheet, at, i, at - 1, i) + apart(sheet, i, at, i, at - 1)) / (side - 1D);
                if (i < 64) tiles.add(Arrays.hashCode(sheet.getRGB(i % 8 * 16, i / 8 * 16, 16, 16, null, 0, 16)));
            }
            assertTrue(seam < inside * 1.25, look + " shows where it starts anew: " + seam + " against " + inside);
            assertEquals(64, tiles.size(), "no two blocks alike");
        }
        assertFalse(Files.exists(ASSETS.resolve("blockstates/river_pebbles.json")), "the bed is no block of its own");
    }

    private static int apart(BufferedImage sheet, int x, int y, int p, int q) {
        return Math.abs((sheet.getRGB(x, y) >> 8 & 255) - (sheet.getRGB(p, q) >> 8 & 255));
    }
}
