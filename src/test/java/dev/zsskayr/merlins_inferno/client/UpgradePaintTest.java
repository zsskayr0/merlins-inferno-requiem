package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeMaterial;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Upgraded armour is as in the approved previews. The colours below are written by armor_upgrades/to_mod/to_mod.py. */
class UpgradePaintTest {
    private static final String ASSETS = "/assets/merlins_inferno/";
    private static final String[] METALS = {"eldren", "ebony", "luminite"};

    private static void same(UpgradeMaterial material, List<Integer> colours, String preview) {
        String[] wanted = preview.split(" ");
        int[] palette = UpgradePaint.palette(material, colours);
        assertEquals(wanted.length, palette.length);
        assertEquals(wanted.length, UpgradePaint.letters(material).length());
        for (int i = 0; i < wanted.length; i++) for (int shift = 0; shift < 24; shift += 8)
            assertEquals(Integer.parseInt(wanted[i], 16) >> shift & 255, palette[i] >> shift & 255, 1, material + ", " + UpgradePaint.letters(material).charAt(i));
    }
    private static int[][] read(String name) throws Exception {
        try (var in = UpgradePaintTest.class.getResourceAsStream(ASSETS + "textures/entity/" + name + ".png")) {
            var image = ImageIO.read(in);
            int[][] out = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < out.length; y++) for (int x = 0; x < out[y].length; x++) out[y][x] = image.getRGB(x, y);
            return out;
        }
    }
    private static JsonObject model(String name) throws Exception {
        try (var in = new InputStreamReader(UpgradePaintTest.class.getResourceAsStream(ASSETS + "geo/" + name + ".geo.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        }
    }

    @Test void palettesAsInThePreviews() {
        same(UpgradeMaterial.SOLSTICE, List.of(0x8E3B24, 0xC9702A), "441a1c 63281f 7e3422 a04428 d45d34 8a4b23 b26227 e17e2f 3d0900 4f1a0b e8641a ffc04a 5f3124 8b594a aa7566 c99282");
        same(UpgradeMaterial.SOLSTICE, List.of(0x35302F, 0xC2481C), "251c26 2e262c 363032 443e3a 5f5449 85301a ac3f1b d9521f 171413 252221 e8641a ffc04a 242121 454242 676463 8c8887");
        same(UpgradeMaterial.SOLSTICE, List.of(0xB9AB98, 0xB0683A), "56494c 7f716b a49688 cfbfa8 fff8d4 79452d 9c5b35 c67540 3b3328 4a4237 e8641a ffc04a 867e74 bcb4a8 cbc2b7 dad1c5");
        same(UpgradeMaterial.SOLSTICE, List.of(0xB07F48, 0x8C3F1E), "53372b 795437 9c7042 c68e50 ffbb66 612a1b 7d371d 9e4821 402400 51330e e8641a ffc04a 7b5f42 ad8f70 c2a484 d7b898");
        same(UpgradeMaterial.BOREAL, List.of(0x56687C, 0x2C4270), "202d3d 354355 47576a 596c80 6d8297 1a2b4d 243760 2d4473 19232f 68737f 87939f 9ea9b6 b1bdcb c4d0de 5d86a3 8fb4c8 bcd6e0 eef7f8 bcd6e0");
        same(UpgradeMaterial.BOREAL, List.of(0x37333B, 0x1E6462), "131722 21212b 2d2b34 39343c 463f45 114144 185455 1f6765 171419 444247 6d6a70 8b888e a5a2a8 bfbcc2 5d86a3 8fb4c8 bcd6e0 eef7f8 bcd6e0");
        same(UpgradeMaterial.BOREAL, List.of(0xB4AC9C, 0x4E6484), "48494b 716f69 969085 bbb2a1 e4d7c0 2f415a 405471 516788 38332a b7b3a9 c9c4bb d6d1c7 e0dbd1 eae5db 5d86a3 8fb4c8 bcd6e0 eef7f8 bcd6e0");
        same(UpgradeMaterial.TEMPEST, List.of(0x7E3022, 0xC4622A), "351212 501d18 6a281d 853223 a43f2a 7b3c1d a55224 cf672c 380702 cd7d55 e5936a ffac82 3c8cf0 9be6ff");
        same(UpgradeMaterial.TEMPEST, List.of(0x505B6B, 0xB9813A), "23232f 333745 444c5b 546070 67788a 744f27 9c6c32 c3883c 192029 c39660 d8a974 efc08a 3c8cf0 9be6ff");
        same(UpgradeMaterial.TEMPEST, List.of(0x2D2B3D, 0x7A44A6), "15101d 1e1a29 262334 2f2d40 39394d 4d296a 67388c 8048af 13121d 8d64b3 a97fd0 c99ef2 3c8cf0 9be6ff");
        same(UpgradeMaterial.VERDANT, List.of(0x2F5A49, 0x9C5450), "122822 1d3b31 284d3f 32604e 3e755e 3f2525 623735 854845 a85a55 ce6d67 062318 3f6a59 56826f 719d8a b78884 d2a29e ebbab5");
        same(UpgradeMaterial.VERDANT, List.of(0x87957A, 0x5E3A66), "374137 556050 738069 92a083 b3c39e 251a2e 3b2643 503258 653e6d 7c4b84 283020 92a084 a0af93 b2c1a4 8a738f ab93b0 c9b0ce");
        same(UpgradeMaterial.VERDANT, List.of(0x245F63, 0x7C2A34), "0d2a2d 163e41 1e5256 27666a 307c80 321419 4e1c23 6a242d 862d37 a43642 002426 356f73 4c868a 67a1a5 a16c6e c38b8d e2a9aa");
        same(UpgradeMaterial.KRANDAL, List.of(0x434F3C, 0x3A4229), "1f2621 303a2f 424e3c 536249 677959 262d20 3a442d 4f5b39 647146 7c8d55 171e12 293422 656f5f 808b7a a0ac9a");
        same(UpgradeMaterial.KRANDAL, List.of(0x5E4034, 0x6F3F33), "2c1f1d 442f29 5c3f34 744f3f 91624d 3b2220 5b342d 7a4539 9a5746 c06c55 28160e 42261b 7d6359 9a7f74 bb9f94");
        same(UpgradeMaterial.KRANDAL, List.of(0x2B2C32, 0x1A1B21), "13161d 1f2027 2a2b32 35363d 42434a 10121b 1a1c24 23252e 2d2e38 383943 131317 191a20 505156 707176 95969c");
        same(UpgradeMaterial.HYDE, List.of(0x16141C, 0x2B2830, 0x48454C, 0x716C6D, 0x716C6D), "201e26 2b2830 38353c 48454c 585459 5a5657 6b6667 767172 1b191e 201d23 333137 242227 3d3b40 5c595f 7b787e 98959b");
        same(UpgradeMaterial.HYDE, List.of(0x150E15, 0x43201D, 0x8C4127, 0xC8743F, 0xA8957C), "2c1719 43201d 632e21 8c4127 a45530 867763 9f8d75 b09c82 3c0e00 520800 6e260a 521b06 753b27 975a45 b67660 d29079");
        same(UpgradeMaterial.HYDE, List.of(0x282431, 0x6D6C7A, 0xC3C5CB, 0xEEEBE6, 0xD8D6DA), "4a4855 6d6c7a 93949e c3c5cb d4d4d5 acabae cdcbcf e2e0e4 383a3d 606167 909297 6c6d71 a9abb0 caccd1 d4d6db dedfe4");
    }
    /** A black Tempest once had yellow edges. */
    @Test void nothingOnABlackAnimalHasAnotherColour() {
        for (UpgradeMaterial material : UpgradeMaterial.values()) {
            int[] palette = UpgradePaint.palette(material, java.util.Collections.nCopies(material.plain.size(), 0x232323));
            for (int i = 0; i < palette.length; i++) {
                char letter = UpgradePaint.letters(material).charAt(i);
                boolean light = "eE".indexOf(letter) >= 0 && material != UpgradeMaterial.HYDE || material == UpgradeMaterial.BOREAL && "acC".indexOf(letter) >= 0;
                int r = palette[i] >> 16 & 255, g = palette[i] >> 8 & 255, b = palette[i] & 255;
                if (!light) assertTrue(Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 20, material + ", " + letter);
            }
        }
    }
    @Test void metalShowsWhereNothingIsPainted() throws Exception {
        for (String metal : METALS) for (UpgradeMaterial material : UpgradeMaterial.values()) {
            int[][] own = read(metal + "_armour"), map = read("armor_upgrade/" + metal + "_" + material.id());
            int[] palette = UpgradePaint.palette(material, material.plain);
            int[][] painted = UpgradePaint.paint(own, map, palette);
            int above = 0, below = 0;
            for (int y = 0; y < 256; y++) for (int x = 0; x < 128; x++) {
                int at = map[y][x] & 255;
                assertTrue(at <= palette.length);
                if (y < 128) assertEquals(own[y][x] >>> 24, painted[y][x] >>> 24, "the armour keeps its outline");
                if (at == 0) assertEquals(y < 128 ? own[y][x] : 0, painted[y][x]);
                else if (y < 128) above++;
                else below++;
            }
            assertTrue(above > 60 && below > 300, metal + " " + material);
        }
    }
    @Test void onlyEmbersAndSparksShine() throws Exception {
        int[][] light = read("luminite_armour_glowing");
        for (UpgradeMaterial material : UpgradeMaterial.values()) {
            int[] palette = UpgradePaint.palette(material, material.plain);
            int[][] map = read("armor_upgrade/ebony_" + material.id());
            boolean shines = java.util.Arrays.stream(UpgradePaint.glow(null, map, material, palette)[0]).flatMapToInt(java.util.Arrays::stream).anyMatch(c -> c != 0);
            assertEquals(material == UpgradeMaterial.SOLSTICE || material == UpgradeMaterial.TEMPEST, shines, material.id());
            int[][][] frames = UpgradePaint.glow(light, read("armor_upgrade/luminite_" + material.id()), material, palette);
            assertEquals(8, frames.length);
            assertEquals(light[3 * 128 + 5][5], frames[3][5][5]);
        }
    }
    /** Run to_mod.py again when a metal's own model changes. And Epic Fight fails on flat cubes and on sides that are not there. */
    @Test void modelsAreTheMetalsWithMoreOnThem() throws Exception {
        for (String metal : METALS) for (UpgradeMaterial material : UpgradeMaterial.values()) {
            var own = model(metal + "_armour").getAsJsonArray("bones");
            var bones = model("armor_upgrade/" + metal + "_" + material.id()).getAsJsonArray("bones");
            assertTrue(bones.size() > own.size());
            for (int i = 0; i < own.size(); i++) {
                assertEquals(own.get(i), bones.get(i), metal + " " + material);
                assertFalse(UpgradeMaterial.isPart(own.get(i).getAsJsonObject().get("name").getAsString()));
            }
            for (int i = own.size(); i < bones.size(); i++) assertTrue(UpgradeMaterial.isPart(bones.get(i).getAsJsonObject().get("name").getAsString()));
            for (int i = own.size(); i < bones.size(); i++) for (var cube : bones.get(i).getAsJsonObject().getAsJsonArray("cubes")) {
                for (var size : cube.getAsJsonObject().getAsJsonArray("size")) assertTrue(size.getAsDouble() > 0);
                assertEquals(6, cube.getAsJsonObject().getAsJsonObject("uv").size());
            }
        }
    }
}
