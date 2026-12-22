package dev.zsskayr.merlins_inferno.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Reads the actual client resources without bootstrapping Minecraft. */
class AndrasAssetsTest {
    private static final String ROOT = "/assets/merlins_inferno/";

    private static JsonObject read(String path) throws IOException {
        return resource(ROOT + path);
    }

    private static JsonObject resource(String path) throws IOException {
        try (var stream = AndrasAssetsTest.class.getResourceAsStream(path);
             var reader = new InputStreamReader(Objects.requireNonNull(stream, path), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, JsonObject.class);
        }
    }

    private static JsonObject geometry(String name) throws IOException {
        return read("geo/" + name + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
    }

    private static JsonObject bone(JsonObject geometry, String name) {
        for (var node : geometry.getAsJsonArray("bones")) {
            if (name.equals(node.getAsJsonObject().get("name").getAsString())) return node.getAsJsonObject();
        }
        throw new AssertionError(name);
    }

    private static BigDecimal coord(JsonObject node, String key, int axis) {
        return node.getAsJsonArray(key).get(axis).getAsBigDecimal();
    }

    private record Range(BigDecimal low, BigDecimal high) {
        BigDecimal length() { return high.subtract(low); }
    }

    // Local axis-aligned boxes in the unanimated weapon frame, independent of the wielder's pose.
    private static Range bounds(int axis, JsonObject... parts) {
        BigDecimal low = null, high = null;
        for (var part : parts) {
            for (var element : part.getAsJsonArray("cubes")) {
                var cube = element.getAsJsonObject();
                assertFalse(cube.has("rotation"), "Rotated cubes require a transformed bounding box");
                var start = coord(cube, "origin", axis);
                var end = start.add(coord(cube, "size", axis));
                low = low == null ? start : low.min(start);
                high = high == null ? end : high.max(end);
            }
        }
        return new Range(low, high);
    }

    private static void compare(String label, BigDecimal sword, BigDecimal axe) {
        var delta = axe.subtract(sword);
        System.out.printf("%-24s %12s %12s %12s%n", label, sword, axe, delta);
        assertEquals(0, delta.signum(), label);
    }

    @Test
    void sameDimensionsAndExactGripRatioAsElias() throws IOException {
        var andras = geometry("andras");
        var sword = bone(geometry("elias"), "Sword_R");
        var shaft = bone(andras, "handle");
        var head = bone(andras, "head_iron");
        var axis = bounds(2, sword);
        // The straight blade starts at the inner end of cube 23, after the second crossguard.
        var straight = sword.getAsJsonArray("cubes").get(23).getAsJsonObject();
        var split = coord(straight, "origin", 2).add(coord(straight, "size", 2));
        var hilt = axis.high.subtract(split);
        var blade = split.subtract(axis.low);
        var handle = bounds(2, shaft);
        var iron = bounds(2, head);
        System.out.printf("%-24s %12s %12s %12s%n", "Model units", "Elias", "Andras", "Delta");
        compare("Length", axis.length(), bounds(2, shaft, head).length());
        compare("Width", bounds(1, sword).length(), bounds(1, shaft, head).length());
        compare("Thickness", bounds(0, sword).length(), bounds(0, shaft, head).length());
        compare("Handle", hilt, handle.length());
        compare("Blade / head", blade, iron.length());
        compare("Ratio cross product", hilt.multiply(iron.length()), blade.multiply(handle.length()));
        assertEquals(0, handle.low.compareTo(iron.high));
        assertEquals(0, BigDecimal.valueOf(75).compareTo(axis.length()));
        assertEquals(0, BigDecimal.valueOf(38).compareTo(hilt));
        compare("Rear grip offset", axis.high.subtract(coord(sword, "pivot", 2)),
                handle.high.subtract(coord(shaft, "pivot", 2)));
    }

    @Test
    void debtCollectorMatchesTheBossAxeAtTheHandPivot() throws IOException {
        var geo = geometry("andras");
        var pivot = bone(geo, "axe");
        var item = read("models/item/debt_collector_hand.json");
        var hand = item.getAsJsonObject("display").getAsJsonObject("thirdperson_righthand");
        var parts = item.getAsJsonArray("elements").asList().stream()
                .map(node -> node.getAsJsonObject()).filter(part -> !part.has("shade")).toList();
        int index = 0;
        for (var node : geo.getAsJsonArray("bones")) {
            var part = node.getAsJsonObject();
            String name = part.get("name").getAsString();
            if (!name.equals("handle") && !name.equals("head_iron") && !name.startsWith("flame_")) continue;
            for (var cubeNode : part.getAsJsonArray("cubes")) {
                var cube = cubeNode.getAsJsonObject();
                var box = parts.get(index++);
                // The item stands upright. Its axes correspond to Y, -Z, X in the boss geometry.
                for (int i = 0; i < 3; i++) {
                    int axis = (i + 1) % 3;
                    double start = coord(cube, "origin", axis).subtract(coord(pivot, "pivot", axis)).doubleValue();
                    double end = start + coord(cube, "size", axis).doubleValue();
                    double offset = coord(hand, "translation", i).doubleValue();
                    double scale = coord(hand, "scale", i).doubleValue();
                    assertEquals((i == 1 ? -end : start) * 0.56,
                            (coord(box, "from", i).doubleValue() - 8) * scale + offset, 1e-6, name);
                    assertEquals((i == 1 ? -start : end) * 0.56,
                            (coord(box, "to", i).doubleValue() - 8) * scale + offset, 1e-6, name);
                }
            }
        }
        assertEquals(40, index);
        assertEquals(index, parts.size());
    }

    @Test
    void debtCollectorUsesItsInventorySpriteAndHeavyEpicFightProfile() throws IOException {
        var item = read("models/item/debt_collector.json");
        assertEquals("neoforge:separate_transforms", item.get("loader").getAsString());
        assertEquals("merlins_inferno:item/debt_collector_hand", item.getAsJsonObject("base").get("parent").getAsString());
        assertEquals("merlins_inferno:item/debt_collector_icon",
                item.getAsJsonObject("perspectives").getAsJsonObject("gui").get("parent").getAsString());
        var weapon = resource("/data/merlins_inferno/capabilities/weapons/debt_collector.json");
        assertEquals("epicfight:greatsword", weapon.get("type").getAsString());
        var trail = read("item_skins/debt_collector.json").getAsJsonObject("trail");
        assertEquals("epicfight:swing_trail", trail.get("particle_type").getAsString());
        // Epic Fight starts the tool 0.13 blocks forward of the hand.
        var head = bone(geometry("andras"), "head_iron");
        var range = bounds(2, head);
        double origin = coord(bone(geometry("andras"), "axe"), "pivot", 2).doubleValue();
        assertEquals((range.high.doubleValue() - origin) * 0.56 / 16 - 0.13,
                coord(trail, "begin_pos", 2).doubleValue(), 0.04);
        assertEquals((range.low.doubleValue() - origin) * 0.56 / 16 - 0.13,
                coord(trail, "end_pos", 2).doubleValue(), 0.04);
    }

    @Test
    void groundClipsKeepTimingsAndTargetExistingBones() throws IOException {
        var geo = geometry("andras");
        Set<String> names = new HashSet<>();
        for (var element : geo.getAsJsonArray("bones")) {
            var b = element.getAsJsonObject();
            var name = b.get("name").getAsString();
            assertTrue(names.add(name), name);
            assertFalse(name.matches(".*(wing|horn|tail).*"), name);
        }
        assertTrue(names.containsAll(Set.of("trail", "ember_heel", "ember_edge", "ember_tip", "hand_L", "hand_R")));
        var clips = read("animations/andras.animation.json").getAsJsonObject("animations");
        var ticks = Map.of("idle", 60, "walk", 26, "idle_combat", 48, "walk_combat", 22,
                "attack_slash", 23, "cast_spell", 36, "hit", 13, "death", 48);
        assertEquals(ticks.size(), clips.size());
        ticks.forEach((name, time) -> {
            var clip = clips.getAsJsonObject("animation.andras." + name);
            assertEquals(time.intValue(), clip.get("animation_length").getAsBigDecimal()
                    .multiply(BigDecimal.valueOf(20)).intValueExact());
            var tracks = clip.getAsJsonObject("bones");
            assertTrue(names.containsAll(tracks.keySet()), name);
            var trigger = tracks.getAsJsonObject("trail").getAsJsonObject("position");
            assertEquals(name.equals("attack_slash") ? 1 : 0, trigger.getAsJsonArray("0.0").get(1).getAsInt());
            assertEquals(0, trigger.getAsJsonArray(Double.toString(time / 20.0)).get(1).getAsInt());
        });
    }

    @Test
    void texturesUseOnlyCainAndTheApprovedFireOrange() throws IOException {
        var cain = ImageIO.read(Objects.requireNonNull(getClass().getResource(ROOT + "textures/entity/cain/cain.png")));
        var base = ImageIO.read(Objects.requireNonNull(getClass().getResource(ROOT + "textures/entity/andras/andras.png")));
        var glow = ImageIO.read(Objects.requireNonNull(getClass().getResource(ROOT + "textures/entity/andras/andras_glow.png")));
        Set<Integer> palette = new HashSet<>();
        for (int argb : cain.getRGB(0, 0, cain.getWidth(), cain.getHeight(), null, 0, cain.getWidth())) {
            if ((argb >>> 24) == 255) palette.add(argb);
        }
        palette.add(0xFFF17B43);
        assertEquals(256, base.getWidth());
        assertEquals(256, base.getHeight());
        assertEquals(base.getWidth(), glow.getWidth());
        assertEquals(base.getHeight(), glow.getHeight());
        Set<Integer> lit = new HashSet<>();
        for (int y = 0; y < base.getHeight(); y++) {
            for (int x = 0; x < base.getWidth(); x++) {
                int color = base.getRGB(x, y);
                if ((color >>> 24) != 0) assertTrue(palette.contains(color));
                if ((glow.getRGB(x, y) >>> 24) == 0) continue;
                assertEquals(color, glow.getRGB(x, y));
                lit.add(color);
            }
        }
        assertTrue(lit.containsAll(Set.of(0xFFF14349, 0xFFBC626A, 0xFFF17B43)));
    }
}
