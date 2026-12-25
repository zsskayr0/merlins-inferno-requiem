package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The shape a charging Hyde leaves in the air: its burning edge, what is torn off it and where its eyes are. */
class HydeSilhouetteTest {
    private static final String AT = "/assets/merlins_inferno/";

    /** A block's width of cube, 5 blocks before the eye. */
    private static HydeSilhouette cube() {
        HydeSilhouette shape = new HydeSilhouette();
        for (int axis = 0; axis < 3; axis++) for (int way = -1; way <= 1; way += 2) {
            Vector3f normal = new Vector3f(), a = new Vector3f(), b = new Vector3f();
            normal.setComponent(axis, way);
            a.setComponent((axis + 1) % 3, .5F);
            b.setComponent((axis + 2) % 3, .5F);
            Vector3f middle = new Vector3f(0, 0, -5).add(new Vector3f(normal).mul(.5F));
            Vector3f[] corners = new Vector3f[4];
            for (int i = 0; i < 4; i++) corners[i] = new Vector3f(middle).add(new Vector3f(a).mul(i == 0 || i == 3 ? -1 : 1)).add(new Vector3f(b).mul(i < 2 ? -1 : 1));
            shape.add(corners, normal, new float[]{0, 0, 1, 0, 1, 1, 0, 1}, false, false);
        }
        return shape;
    }

    @Test void theEdgeIsOnlyWhatTheBodyHidesGrownAllRound() {
        List<float[]> drawn = new ArrayList<>();
        cube().outline(.1F, (c, uv) -> drawn.add(c.clone()));
        assertEquals(5, drawn.size(), "all but the face that looks at the eye");
        float most = 0, back = 0;
        for (float[] c : drawn) for (int i = 0; i < 12; i += 3) {
            most = Math.max(most, Math.max(Math.abs(c[i]), Math.abs(c[i + 1])));
            back = Math.min(back, c[i + 2]);
        }
        assertEquals(.6F, most, 1e-4);
        assertEquals(-5.6F, back, 1e-4);
    }

    @Test void anEchoKeepsItsOutlineAndStandsBehind() {
        List<float[]> near = new ArrayList<>(), far = new ArrayList<>();
        cube().seen(0, 0, 0, 1, true, (c, uv) -> near.add(c.clone()));
        cube().seen(0, 0, 0, 1.3F, true, (c, uv) -> far.add(c.clone()));
        assertEquals(1, near.size());
        assertEquals(near.size(), far.size());
        for (int i = 0; i < 12; i += 3) {
            assertEquals(near.getFirst()[i] / near.getFirst()[i + 2], far.getFirst()[i] / far.getFirst()[i + 2], 1e-5);
            assertTrue(far.getFirst()[i + 2] < near.getFirst()[i + 2]);
        }
    }

    @Test void cornersAreToldApartByTheWayTheyGoRound() {
        float[] c = {-1, -1, -5, 1, -1, -5, 1, 1, -5, -1, 1, -5}, back = {-1, 1, -5, 1, 1, -5, 1, -1, -5, -1, -1, -5};
        assertTrue(HydeSilhouette.turned(c));
        assertFalse(HydeSilhouette.turned(back));
    }

    @Test void aShapeIsToldFromAnotherPlaceAndLeavesTheFirstAlone() {
        HydeSilhouette shape = cube(), moved = shape.from(0, 0, -5);
        List<float[]> drawn = new ArrayList<>();
        moved.seen(0, 0, -5, 1, true, (c, uv) -> drawn.add(c.clone()));
        shape.seen(0, 0, 0, 1, true, (c, uv) -> assertArrayEquals(c, drawn.getFirst(), 1e-5F));
        shape.clear();
        assertEquals(0, shape.faces());
        assertEquals(6, moved.faces());
    }

    /** Both of its eyes, on the faces of its head that have them, and not on any other bone's. */
    @Test void eachEyeIsOnOneFaceOfTheHead() throws IOException {
        try (var in = new InputStreamReader(HydeSilhouetteTest.class.getResourceAsStream(AT + "geo/hyde.geo.json"))) {
            int eyes = 0;
            for (var bone : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                if (!bone.getAsJsonObject().get("name").getAsString().equals("head")) continue;
                for (var cube : bone.getAsJsonObject().getAsJsonArray("cubes")) for (var face : cube.getAsJsonObject().getAsJsonObject("uv").entrySet()) {
                    var uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
                    var size = face.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                    float u = uv.get(0).getAsFloat() / 256, v = uv.get(1).getAsFloat() / 128, w = size.get(0).getAsFloat() / 256, h = size.get(1).getAsFloat() / 128;
                    Vector3f[] corners = {new Vector3f(0, 0, 0), new Vector3f(1, 0, 0), new Vector3f(1, 1, 0), new Vector3f(0, 1, 0)};
                    if (HydeSilhouette.on(corners, new float[]{u, v, u + w, v, u + w, v + h, u, v + h}, HydeSilhouette.EYE_U, HydeSilhouette.EYE_V) != null) eyes++;
                }
            }
            assertEquals(2, eyes);
        }
    }

    @Test void theSilhouetteFallsApartStageByStageAndTheCloudsSheetFitsItsFrames() throws IOException {
        int before = Integer.MAX_VALUE;
        for (String burns : new String[]{"", "blood_"}) for (int i = 0; i < 8; i++) {
            if (i == 0) before = Integer.MAX_VALUE;
            var image = ImageIO.read(HydeSilhouetteTest.class.getResourceAsStream(AT + "textures/entity/hyde/charge/" + burns + "shade_" + i + ".png"));
            assertEquals(64, image.getWidth());
            assertEquals(64, image.getHeight());
            int left = 0;
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) if (image.getRGB(x, y) >>> 24 > 127) left++;
            assertTrue(left < before, "stage " + i);
            before = left;
        }
        for (String name : new String[]{"hyde_charge", "hyde_charge_blood"}) {
            var sheet = ImageIO.read(HydeSilhouetteTest.class.getResourceAsStream(AT + "textures/particle/" + name + ".png"));
            assertEquals(256, sheet.getWidth());
            assertEquals(160, sheet.getHeight());
        }
    }
    @Test void whatIsPaintedOnItsCoatIsAsLargeAsThat() throws IOException {
        for (String name : new String[]{"gore_0", "gore_15", "crack_0", "crack_7", "blood_crack_0", "blood_crack_7"}) {
            var image = ImageIO.read(HydeSilhouetteTest.class.getResourceAsStream(AT + "textures/entity/hyde/charge/" + name + ".png"));
            assertEquals(256, image.getWidth(), name);
            assertEquals(128, image.getHeight(), name);
        }
        assertNotNull(HydeSilhouetteTest.class.getResource(AT + "textures/entity/hyde/charge/edge.png"));
        assertNotNull(HydeSilhouetteTest.class.getResource(AT + "textures/entity/hyde/charge/blood_edge.png"));
    }
    /** A long low box with a head: fire stands along the top of it and all about the front, and never under its belly. */
    @Test void fireStandsOnItsBackAndAboutItsSkull() {
        var shape = new HydeSilhouette();
        for (float z = -1.5F; z < 1.5F; z += .25F) for (float y : new float[]{.4F, 1.2F})
            shape.add(new Vector3f[]{new Vector3f(-.2F, y, z), new Vector3f(.2F, y, z), new Vector3f(.2F, y, z + .25F), new Vector3f(-.2F, y, z + .25F)}, new Vector3f(0, 1, 0), new float[8], false, false);
        var hearths = shape.hearths(new Vector3f(0, 0, 1), new Vector3f(-1, 0, 0), 1);
        assertTrue(hearths.back().length > 0 && hearths.skull().length > 0);
        for (int i : hearths.back()) assertEquals(1.2F, shape.corner(i).y, 1e-6F);
        for (int i : hearths.skull()) assertTrue(shape.corner(i).z > 1.05F);
    }
    /** Its fur is painted on flat cards with holes in them: of those only the rectangle is known, which would cover all that is behind. */
    @Test void aCardOfFurIsNoPartOfTheOutline() {
        for (float z : new float[]{-1, 1}) {
            var shape = new HydeSilhouette();
            shape.add(new Vector3f[]{new Vector3f(-1, -1, -5), new Vector3f(1, -1, -5), new Vector3f(1, 1, -5), new Vector3f(-1, 1, -5)}, new Vector3f(0, 0, z), new float[]{0, 0, 1, 0, 1, 1, 0, 1}, false, true);
            shape.outline(.1F, (c, uv) -> fail("drawn over what is behind it"));
            shape.seen(0, 0, 0, 1, false, (c, uv) -> fail("drawn where no card is asked for"));
            int[] seen = {0};
            shape.seen(0, 0, 0, 1, true, (c, uv) -> seen[0]++);
            assertEquals(z > 0 ? 1 : 0, seen[0], "only from its own side");
        }
    }
    @Test void whateverHasHolesInItIsACardAndWhatBurnsOnItHasThemToo() throws Exception {
        var coat = ImageIO.read(HydeSilhouetteTest.class.getResourceAsStream(AT + "textures/entity/hyde/hyde.png"));
        int cards = 0;
        try (var in = new InputStreamReader(HydeSilhouetteTest.class.getResourceAsStream(AT + "geo/hyde.geo.json"))) {
            for (var bone : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                if (!bone.getAsJsonObject().has("cubes")) continue;
                for (var one : bone.getAsJsonObject().getAsJsonArray("cubes")) {
                    var cube = one.getAsJsonObject();
                    boolean card = false, holes = false;
                    for (var size : cube.getAsJsonArray("size")) card |= size.getAsDouble() == 0;
                    for (var face : cube.getAsJsonObject("uv").entrySet()) {
                        var uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
                        var size = face.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                        double u = uv.get(0).getAsDouble(), v = uv.get(1).getAsDouble(), w = size.get(0).getAsDouble(), h = size.get(1).getAsDouble();
                        for (int x = (int) Math.min(u, u + w); x < Math.max(u, u + w); x++) for (int y = (int) Math.min(v, v + h); y < Math.max(v, v + h); y++) holes |= coat.getRGB(x, y) >>> 24 < 128;
                    }
                    assertTrue(card || !holes, bone.getAsJsonObject().get("name") + " has holes and is no card");
                    if (card) cards++;
                }
            }
        }
        assertTrue(cards > 40);
        for (String name : new String[]{"crack_3", "blood_crack_3", "gore_5"}) {
            var on = ImageIO.read(HydeSilhouetteTest.class.getResourceAsStream(AT + "textures/entity/hyde/charge/" + name + ".png"));
            for (int y = 0; y < 128; y++) for (int x = 0; x < 256; x++) if (on.getRGB(x, y) >>> 24 > 0) assertTrue(coat.getRGB(x, y) >>> 24 > 127, name + " " + x + " " + y);
        }
    }
}
