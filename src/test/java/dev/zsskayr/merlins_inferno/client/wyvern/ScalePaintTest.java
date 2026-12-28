package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The scales in the game are those of the approved preview. The colours below are written by its to_mod.py. */
class ScalePaintTest {
    private static void same(WyvernSpecies species, ScaleColours colours, String preview) {
        int[] painted = ScalePaint.paint(species, colours);
        String[] wanted = preview.split(" ");
        assertEquals(wanted.length, painted.length);
        for (int i = 0; i < wanted.length; i++) for (int shift = 0; shift < 24; shift += 8)
            assertEquals(Integer.parseInt(wanted[i], 16) >> shift & 255, painted[i] >> shift & 255, 4, species + " " + colours + ", patch " + i);
    }
    @Test void asInThePreview() {
        same(WyvernSpecies.SOLSTICE, new ScaleColours(0x8E3D22, 0x7C1D1B), "2a0000 150000 280000 270000 440700 74270c 420000 570500 92391b 681400 d54317 ad4e2e 210000 1f0000 290000 470000 740004 f28823 f3c45c 430000 6f0000 a72a10 f8c85e 620000 a02306 f68a23 dc652a");
        same(WyvernSpecies.SOLSTICE, new ScaleColours(0xF3F2EE, 0x232127), "353533 151514 323230 2a2926 565552 9c9a97 4c4b48 686763 c5c4c0 757470 d74f29 deddd8 040405 040404 060408 131117 2a272e ea8a2e e9c663 100e13 27242b 4e4b50 eeca66 232125 49474b ee8d32 7c787b");
        same(WyvernSpecies.TEMPEST, new ScaleColours(0x8E3D22, 0x7C1D1B), "280000 7fe0ff 2f8cf0 ffffff 0d0000 470800 75270a 330000 9b4021 450100 b95737 530b00 1f0000 090000 490000 1e0000 750003 340000 aa2a0f 4e0000 e1682c");
        same(WyvernSpecies.TEMPEST, new ScaleColours(0x3C516D, 0x245559), "020917 7fe0ff 2f8cf0 ffffff 000106 0b1a2d 253953 030f21 3b5271 0a1a2f 516a8b 13243b 0e2627 00090a 2a5356 001c1f 4b858a 003236 70adb3 134348 ace2e7");
        same(WyvernSpecies.VERDANT, new ScaleColours(0x58602F, 0x58602F), "151902 47611f ffe9b8 b4cc5c 7d9c38 41481d 58602f 6c7440 2c2f1a 515832 7b844f 9ba56c c7d19e");
        same(WyvernSpecies.BOREAL, new ScaleColours(0x673A98, 0xB3B7BB), "1d0435 f2fbfd b9e2f0 7fbcd8 300e4f 4f2778 673a98 7c4db2 454748 7b7e81 b7bbbf d7dbe0 f2f6fa");
        same(WyvernSpecies.SOLSTICE, null, "080609 020102 070508 050305 110d11 29252b 100c11 1a161b 38343a 231f25 cd4620 4a454c 29070c 27050a 310001 551216 93211c f58a26 f6c75f 560000 8d1a17 c63d23 fbca60 750000 be351b f98c25 ff8832");
        same(WyvernSpecies.TEMPEST, null, "140305 7fe0ff 2f8cf0 ffffff 040000 2a0805 5a1f0f 250000 7d3019 360000 9d4626 460500 3d1306 170000 8d4918 3d0d00 c86f2d 591b00 f19e4e 6b3200 ffe397");
        same(WyvernSpecies.VERDANT, null, "0b1614 47611f ffe9b8 b4cc5c 7d9c38 213c33 2d4f41 3d6350 32161c 653638 8b4d4b ab6c66 d9a294");
        same(WyvernSpecies.BOREAL, null, "0c1220 f2fbfd b9e2f0 7fbcd8 141d33 26344f 34476a 465d82 28405a 5d86a3 8fb4c8 bcd6e0 eef7f8");
    }
    @Test void everyPatchOfTheModelHasAColour() throws Exception {
        for (WyvernSpecies species : WyvernSpecies.values()) try (var in = new InputStreamReader(
                getClass().getResourceAsStream("/assets/merlins_inferno/models/item/" + species.id() + "_scale.json"), StandardCharsets.UTF_8)) {
            int last = -1;
            for (var element : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("elements"))
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) last = Math.max(last, face.getValue().getAsJsonObject().get("tintindex").getAsInt());
            assertEquals(ScalePaint.paint(species, null).length - 1, last);
        }
    }
}
