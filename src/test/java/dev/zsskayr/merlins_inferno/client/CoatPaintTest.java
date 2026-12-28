package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** What the Hyde's and the Krandal's textures are painted from, and that each part takes its own colour. */
class CoatPaintTest {
    private static final String AT = "/assets/merlins_inferno/textures/entity/";

    static int[][] image(String path) throws IOException {
        try (var in = CoatPaintTest.class.getResourceAsStream(AT + path + ".png")) {
            assertNotNull(in, path);
            var image = ImageIO.read(in);
            int[][] pixels = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < pixels.length; y++) for (int x = 0; x < pixels[y].length; x++) pixels[y][x] = image.getRGB(x, y);
            return pixels;
        }
    }
    static JsonObject ramps() throws IOException {
        try (var in = new InputStreamReader(CoatPaintTest.class.getResourceAsStream(AT + "krandal/ramps.json"))) { return JsonParser.parseReader(in).getAsJsonObject(); }
    }
    static int[][] hyde(HydeCoat coat) throws IOException {
        return HydePaint.paint(image("hyde/" + coat.coat.draw + "_map"), image("hyde/" + (coat.coat.draw.equals("basalt") ? "hyde" : coat.coat.draw)), coat);
    }
    static int[][] krandal(KrandalCoat coat) throws IOException {
        return KrandalPaint.paint(image("krandal/" + coat.markings.id() + "_map"), image("krandal/" + coat.markings.id()), ramps(), coat);
    }

    @Test void aFirstHydeIsPaintedAsItsOwnTexture() throws IOException {
        for (HydePhenotype coat : HydePhenotype.values()) if (coat.isFirst()) {
            int[][] own = image("hyde/" + (coat == HydePhenotype.BASALT ? "hyde" : coat.id())), painted = hyde(HydeCoat.of(coat));
            for (int y = 0; y < own.length; y++) for (int x = 0; x < own[y].length; x++)
                assertEquals(own[y][x] >>> 24 == 0 ? 0 : own[y][x] & 0xffffff, painted[y][x] & 0xffffff, coat + " " + x + " " + y);
        }
    }
    @Test void aPartOfAHydeChangesOnlyThere() throws IOException {
        for (HydePhenotype kind : HydePhenotype.values()) for (var part : HydePhenotype.Part.values()) {
            var coat = HydeCoat.of(kind);
            int[][] map = image("hyde/" + kind.draw + "_map"), before = hyde(coat.with(part, (coat.shown(part) + 1) % 3)), after = hyde(coat.with(part, (coat.shown(part) + 2) % 3));
            Set<Integer> its = switch (part) {
                case BELLY -> Set.of(1);
                case MUZZLE -> Set.of(2);
                case PAWS -> Set.of(3, 4, 5, 6, 7);
            };
            int changed = 0;
            for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) if (before[y][x] != after[y][x]) {
                assertTrue(its.contains((map[y][x] >> 16 & 255) >> 4), kind + " " + part);
                changed++;
            }
            assertTrue(changed > 100, kind + " " + part + " " + changed);
        }
    }
    @Test void theEyesOfAHydeAreLeftOutAndItsLidsCoverThem() throws IOException {
        var coat = HydeCoat.byId("moss.1.2.0.40");
        int[][] glow = image("hyde/hyde_glowmask"), body = HydePaint.without(glow, hyde(coat)), lids = HydePaint.lids(image("hyde/carmite_map"), hyde(coat)), first = image("hyde/carmite_lids");
        for (int y = 0; y < glow.length; y++) for (int x = 0; x < glow[y].length; x++) {
            if (glow[y][x] >>> 24 != 0) assertTrue(body[y][x] == 0 && lids[y][x] >>> 24 == 255);
            assertEquals(first[y][x] >>> 24, lids[y][x] >>> 24, x + " " + y);
        }
    }

    /** White or black all over, whatever its colours would be, with nothing of it missing. */
    @Test void withoutMelaninTheyAreWhiteAndWithNothingElseBlack() throws IOException {
        for (HydePhenotype kind : HydePhenotype.values()) {
            var coat = HydeCoat.of(kind);
            int[][] map = image("hyde/" + kind.draw + "_map"), own = hyde(coat);
            assertSame(own, HydePaint.turned(map, own, Pigment.OWN));
            tones(own, HydePaint.turned(map, own, Pigment.ALBINO), HydePaint.turned(map, own, Pigment.MELANISTIC), kind.id());
        }
        for (var dye : KrandalDye.of(KrandalDye.Part.HIDE)) {
            var coat = KrandalCoat.byId(dye.id());
            int[][] map = image("krandal/" + coat.markings.id() + "_map"), own = krandal(coat);
            tones(own, KrandalPaint.turned(map, own, Pigment.ALBINO), KrandalPaint.turned(map, own, Pigment.MELANISTIC), dye.id());
        }
    }
    private static void tones(int[][] own, int[][] white, int[][] black, String of) {
        double pale = 0, dark = 0, tint = 0;
        int all = 0;
        for (int y = 0; y < own.length; y++) for (int x = 0; x < own[y].length; x++) {
            assertEquals(own[y][x] >>> 24, white[y][x] >>> 24);
            assertEquals(own[y][x] >>> 24, black[y][x] >>> 24);
            if (own[y][x] >>> 24 == 0) continue;
            double[] w = Oklab.of(white[y][x]);
            pale += w[0];
            tint += Math.hypot(w[1], w[2]);
            dark += Oklab.of(black[y][x])[0];
            all++;
        }
        assertTrue(pale / all > .73 && tint / all < .02, of + " white " + pale / all + " " + tint / all);
        assertTrue(dark / all < .30, of + " black " + dark / all);
    }
    /** What glows on an albino is drawn where the others' eyes are. */
    @Test void anAlbinoHydesEyesAreInTheSamePlace() throws IOException {
        int[][] glow = image("hyde/hyde_glowmask"), mask = image("hyde/hyde_albino_glowmask"), eyes = image("hyde/hyde_albino");
        for (int y = 0; y < glow.length; y++) for (int x = 0; x < glow[y].length; x++) {
            assertEquals(glow[y][x] >>> 24, mask[y][x] >>> 24);
            assertEquals(glow[y][x] >>> 24, eyes[y][x] >>> 24);
        }
    }

    @Test void aFirstKrandalPaintedIsAllButItsOwnTexture() throws IOException {
        for (var kind : new KrandalVariant[]{KrandalVariant.MIRE, KrandalVariant.TERRACOTTA}) {
            int[][] own = image("krandal/" + kind.id()), painted = krandal(KrandalCoat.of(kind));
            assertEquals(own.length, painted.length);
            long off = 0, all = 0;
            for (int y = 0; y < own.length; y++) for (int x = 0; x < own[y].length; x++) {
                assertEquals(own[y][x] >>> 24, painted[y][x] >>> 24);
                if (own[y][x] >>> 24 == 0) continue;
                for (int by = 0; by < 24; by += 8) off += Math.abs((own[y][x] >> by & 255) - (painted[y][x] >> by & 255));
                all += 3;
            }
            assertTrue(off / (double) all < .3, kind + " " + off / (double) all);
        }
    }
    @Test void eachPartOfAKrandalTakesItsColour() throws IOException {
        var coat = KrandalCoat.of(KrandalVariant.MIRE);
        int[][] before = krandal(coat);
        for (var part : KrandalDye.Part.values()) {
            int[][] after = krandal(coat.with(part, KrandalDye.of(part).get(part == KrandalDye.Part.EYES ? 4 : 29)));
            int changed = 0;
            for (int y = 0; y < before.length; y++) for (int x = 0; x < before[y].length; x++) if (before[y][x] != after[y][x]) changed++;
            assertTrue(changed > 20 && changed < before.length * before.length / 2, part + " " + changed);
        }
    }
}
