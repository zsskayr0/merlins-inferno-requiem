package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The scute and its shield are those of the approved preview. The colours below are written by its to_mod.py. */
class ScutePaintTest {
    private static final String ASSETS = "/assets/merlins_inferno/";
    /** Texels of the shield, x and y. */
    private static final int[][] SPOTS = {{113, 49}, {143, 51}, {120, 53}, {119, 55}, {56, 93}, {13, 98}, {54, 100}, {9, 104}, {112, 49}, {137, 56}, {41, 101}, {25, 118}, {18, 156}, {43, 164}, {90, 176}, {168, 191}, {108, 49}, {177, 50}, {149, 52}, {129, 54}, {187, 55}, {41, 93}, {18, 96}, {27, 101}, {67, 93}, {66, 96}, {206, 97}, {213, 99}, {135, 103}, {126, 109}, {140, 121}, {240, 122}, {72, 93}, {137, 101}, {101, 124}, {245, 131}, {133, 199}, {62, 93}, {108, 94}, {86, 96}, {131, 99}, {130, 112}, {126, 122}, {16, 124}, {164, 125}, {180, 10}, {85, 60}};

    private static void same(ScuteColours colours, int[] painted, String preview) {
        String[] wanted = preview.split(" ");
        assertEquals(wanted.length, painted.length);
        for (int i = 0; i < wanted.length; i++) for (int shift = 0; shift < 24; shift += 8)
            assertEquals(Integer.parseInt(wanted[i], 16) >> shift & 255, painted[i] >> shift & 255, 3, colours + ", " + i);
    }
    private static int[][] read(String name) throws Exception {
        try (var in = ScutePaintTest.class.getResourceAsStream(ASSETS + "textures/entity/" + name + ".png")) {
            var image = ImageIO.read(in);
            int[][] out = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < out.length; y++) for (int x = 0; x < out[y].length; x++) out[y][x] = image.getRGB(x, y);
            return out;
        }
    }
    private static void shield(ScuteColours colours, String preview) throws Exception {
        int[][] own = read("krandal_scute_shield"), map = read("krandal_scute_shield_map"), painted = ScutePaint.shield(own, map, colours);
        same(colours, Arrays.stream(SPOTS).mapToInt(at -> painted[at[1]][at[0]]).toArray(), preview);
        for (int y = 0; y < own.length; y++) for (int x = 0; x < own[y].length; x++) {
            assertEquals(own[y][x] >>> 24, painted[y][x] >>> 24);
            if ((map[y][x] >> 16 & 255) == 0) assertEquals(own[y][x], painted[y][x], "the board, its trim and its straps keep their colours");
        }
    }
    @Test void scuteAsInThePreview() {
        same(new ScuteColours(0x2B2C32, 0x1A1B21), ScutePaint.scute(new ScuteColours(0x2B2C32, 0x1A1B21)), "09090e 1a1b21 2a2b32 45474e 64656c 16171c 292a30 3d3e45 5e5f66");
        same(new ScuteColours(0x5E4034, 0x6F3F33), ScutePaint.scute(new ScuteColours(0x5E4034, 0x6F3F33)), "2d0c05 53261b 714135 956255 b58477 220d05 381d12 4c2f24 6e4f43");
        same(new ScuteColours(0x58602F, 0x4A3529), ScutePaint.scute(new ScuteColours(0x58602F, 0x4A3529)), "1d0f07 3a261a 523d31 725b4e 927c6f 232800 3b4210 565e2d 7b8452");
        same(new ScuteColours(0x28519C, 0x1F2B46), ScutePaint.scute(new ScuteColours(0x28519C, 0x1F2B46)), "060d21 17233d 2b3753 475573 677491 001c56 0d357d 28519c 4c77c6");
        same(new ScuteColours(0xD4D0CC, 0xC2BDB9), ScutePaint.scute(new ScuteColours(0xD4D0CC, 0xC2BDB9)), "393533 6c6764 9c9794 c8c3bf ebe7e3 383633 5b5854 807c78 aba7a3");
        same(new ScuteColours(0x131415, 0x0E0E10), ScutePaint.scute(new ScuteColours(0x131415, 0x0E0E10)), "060607 141416 222224 3b3b3e 59595b 121213 222324 333435 525455");
    }
    @Test void shieldAsInThePreview() throws Exception {
        shield(new ScuteColours(0x2B2C32, 0x1A1B21), "303137 2d2e35 26272c 26272c 585a61 2d2e35 3b3c43 26272c 24252c 202127 3c3d45 202127 1e1f24 1e1f24 2a2b32 222329 1a1b21 1a1b21 18191f 1c1d23 18191f 2a2b32 18191f 18191f 24262d 22232b 0b0b0f 0a0b0e 15151b 22232b 1e1f25 08080c 31333a 1c1d22 292a31 0c0d10 2e2f36 33343b 37383f 404148 37383f 45474e 33343b 27282d 2b2c32 090a0d 130407");
        shield(new ScuteColours(0x5E4034, 0x6F3F33), "674639 624337 54392e 54392e a98272 624337 7a5647 54392e 6b4336 623c31 9d6c5d 623c31 5c392e 5c392e 794c3e 674034 6f3f33 6f3f33 6a3c30 744236 6a3c30 9a5f51 6a3c30 6a3c30 8e5446 884f41 3f221a 3e2119 5e352a 884f41 7a4639 361c15 88594a 57352b 774b3d 321c16 815244 6e4b3e 745042 825d4f 745042 8b6657 6e4b3e 563a2f 5f4034 090a0d 130407");
        shield(new ScuteColours(0x58602F, 0x4A3529), "606934 5c6431 4f5629 4f5629 a9b477 5c6431 747e43 4f5629 564e2f 4e472a 827954 4e472a 494227 494227 615836 524a2d 4a3529 4a3529 463227 4e382b 463227 6a5041 463227 463227 604738 5c4335 291c14 271b13 3e2c22 5c4335 523b2e 221710 6f6642 453e25 605735 262212 685f3b 677038 6d773c 7d874c 6d773c 879156 677038 50582a 59612f 090a0d 130407");
        shield(new ScuteColours(0x28519C, 0x1F2B46), "2c59aa 2a55a3 23488c 23488c 6ba0ff 2a55a3 3a6cc6 23488c 264175 223b6a 4767a5 223b6a 203764 203764 2c4a83 243e70 1f2b46 1f2b46 1d2942 212d49 1d2942 324162 1d2942 1d2942 2b3a5a 283757 0e1526 0d1525 19233b 283757 23304d 0b1120 375692 1e345f 2c4982 0d1b36 31508b 305fb5 3465be 4375d0 3465be 4c7fdb 305fb5 244a8f 28529d 090a0d 130407");
        shield(new ScuteColours(0xD4D0CC, 0xC2BDB9), "e6e2dd ddd9d5 bfbcb8 bfbcb8 f2eee9 ddd9d5 f2eee9 bfbcb8 d4cfcb c2bdb9 f3ede9 c2bdb9 b7b3af b7b3af ede8e3 cbc6c2 c2bdb9 c2bdb9 b9b4b0 cac5c1 b9b4b0 f3ede8 b9b4b0 b9b4b0 f3ede8 ede7e2 73706d 706d6b a6a29e ede7e2 d5cfcb 63615e f3ede9 aeaaa6 eae5e1 686664 f3ede9 f2eee9 f2eee9 f2eee9 f2eee9 f2eee9 f2eee9 c3bfbc d5d1cd 090a0d 130407");
        shield(new ScuteColours(0x131415, 0x0E0E10), "18191a 171819 121314 121314 313234 171819 1f2021 121314 171719 141416 28292b 141416 121314 121314 1b1c1d 151617 161618 161618 141416 171719 141416 242426 141416 141416 1f1f22 1d1d20 080809 080809 111113 1d1d20 19191b 060607 202123 111112 1b1b1d 060607 1e1e20 1a1b1c 1c1e1f 222324 1c1e1f 252728 1a1b1c 121314 151617 090a0d 130407");
    }
    @Test void everyPatchOfTheModelHasAColour() throws Exception {
        try (var in = new InputStreamReader(getClass().getResourceAsStream(ASSETS + "models/item/krandal_scute.json"), StandardCharsets.UTF_8)) {
            int last = -1;
            for (var element : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("elements"))
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) last = Math.max(last, face.getValue().getAsJsonObject().get("tintindex").getAsInt());
            assertEquals(ScutePaint.scute(ScuteColours.PLAIN).length - 1, last);
        }
    }
    @Test void theShieldTakesWhatMostScutesHave() {
        ScuteColours mire = ScuteColours.of(KrandalCoat.of(KrandalVariant.MIRE)), clay = ScuteColours.of(KrandalCoat.of(KrandalVariant.TERRACOTTA));
        assertNotNull(mire);
        assertNull(ScuteColours.of(KrandalCoat.of(KrandalVariant.BLIGHT)), "stacks with the scutes of before");
        assertEquals(clay, ScuteColours.most(Arrays.asList(mire, clay, clay, null)));
        assertEquals(mire, ScuteColours.most(Arrays.asList(mire, clay, clay, mire)), "as many of each: the first");
        assertEquals(mire, ScuteColours.most(Arrays.asList(mire, clay, null, ScuteColours.PLAIN.equals(mire) ? null : mire)));
        assertNull(ScuteColours.most(Arrays.asList(null, mire, null, clay)));
        assertNull(ScuteColours.most(Arrays.asList()));
    }
}
