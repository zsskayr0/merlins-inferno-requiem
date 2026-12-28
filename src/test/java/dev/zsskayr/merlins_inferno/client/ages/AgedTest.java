package dev.zsskayr.merlins_inferno.client.ages;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

/** The aged bodies as GeckoLib draws them, made from the mod's own models, and the skins on them. */
class AgedTest {
    private static final Map<AgeForm, AgeRig> RIGS = new HashMap<>();
    static String name(AgeForm form) { return form.name().toLowerCase(Locale.ROOT); }
    static AgeRig rig(AgeForm form) { return RIGS.computeIfAbsent(form, f -> AgeRig.read(name(f))); }
    static BakedGeoModel model(String path) throws IOException {
        try (var in = AgedTest.class.getResourceAsStream("/assets/merlins_inferno/geo/" + path + ".geo.json")) {
            return BakedModelFactory.getForNamespace("merlins_inferno").constructGeoModel(GeometryTree.fromModel(
                    KeyFramesAdapter.GEO_GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Model.class)));
        }
    }
    static int[][] texture(String path) throws IOException {
        try (var in = AgedTest.class.getResourceAsStream("/assets/merlins_inferno/textures/entity/" + path + ".png")) {
            BufferedImage image = ImageIO.read(in);
            int[][] p = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < p.length; y++) for (int x = 0; x < p[y].length; x++) p[y][x] = image.getRGB(x, y);
            return p;
        }
    }
    static AgeHide hide(AgeForm form) throws IOException { return new AgeHide(rig(form), texture(name(form) + "/ages_wear"), form == AgeForm.HYDE); }
    static Aged aged(AgeForm form, AgeHide hide, BakedGeoModel model, double day, boolean female) {
        return new Aged(hide, new AgeBody(rig(form), form, day, female), model, ResourceLocation.fromNamespaceAndPath("merlins_inferno", "geo/aged/test"));
    }
    private static List<GeoBone> all(BakedGeoModel model) {
        List<GeoBone> bones = new ArrayList<>(model.topLevelBones());
        for (int i = 0; i < bones.size(); i++) bones.addAll(bones.get(i).getChildBones());
        return bones;
    }
    /** Its corners with its own turn in them, in the model's lengths. */
    private static double[][] corners(GeoCube cube, GeoQuad quad) {
        var p = cube.pivot();
        var r = cube.rotation();
        Matrix4f m = new Matrix4f().translate((float) p.x / 16, (float) p.y / 16, (float) p.z / 16).rotateZ((float) r.z).rotateY((float) r.y).rotateX((float) r.x)
                .translate((float) -p.x / 16, (float) -p.y / 16, (float) -p.z / 16);
        return Arrays.stream(quad.vertices()).map(GeoVertex::position).map(v -> m.transformPosition(new Vector3f(v)).mul(16)).map(v -> new double[]{v.x, v.y, v.z}).toArray(double[][]::new);
    }
    private static double apart(double[] a, double[] b) { return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2)); }

    @ParameterizedTest @EnumSource(AgeForm.class) void aGrownMaleIsTheModelItself(AgeForm form) throws IOException {
        BakedGeoModel model = model(name(form));
        List<GeoBone> was = all(model), now = all(aged(form, hide(form), model, rig(form).grown, false).baked);
        assertEquals(was.size(), now.size());
        for (int b = 0; b < was.size(); b++) {
            assertEquals(was.get(b).getName(), now.get(b).getName());
            assertEquals(was.get(b).getPivotY(), now.get(b).getPivotY(), 1e-3);
            for (int c = 0; c < was.get(b).getCubes().size(); c++) {
                GeoCube a = was.get(b).getCubes().get(c), d = now.get(b).getCubes().get(c);
                for (int q = 0; q < a.quads().length; q++) if (a.quads()[q] != null) {
                    double[][] x = corners(a, a.quads()[q]), y = corners(d, d.quads()[q]);
                    for (int i = 0; i < x.length; i++) assertEquals(0, apart(x[i], y[i]), .004, was.get(b).getName() + " " + c + " " + Arrays.toString(x[i]) + Arrays.toString(y[i]));
                } else assertNull(d.quads()[q]);
            }
        }
    }

    @ParameterizedTest @EnumSource(AgeForm.class) void everyFaceIsWhereItsAgeHasIt(AgeForm form) throws IOException {
        BakedGeoModel model = model(name(form));
        AgeHide hide = hide(form);
        AgeRig rig = rig(form);
        for (double day : new double[]{0, 2, 6, 12, 40, rig.oldest()}) for (boolean female : new boolean[]{false, true}) {
            Aged aged = aged(form, hide, model, day, female);
            int[] next = new int[rig.count];
            Arrays.fill(next, -1);
            for (int c = rig.cubes.length - 1; c >= 0; c--) next[rig.cubes[c].bone()] = c;
            int faces = 0;
            for (GeoBone bone : all(aged.baked)) for (GeoCube cube : bone.getCubes()) {
                int c = next[rig.bone(bone.getName())]++;
                for (GeoQuad quad : cube.quads()) if (quad != null) {
                    int f = rig.face(c, quad.direction().getName());
                    faces++;
                    double[][] v = corners(cube, quad);
                    for (double[] corner : v) {
                        double least = 1e9;
                        for (int i = 0; i < 4; i++) least = Math.min(least, apart(corner, Arrays.copyOfRange(aged.body.points, f * 12 + i * 3, f * 12 + i * 3 + 3)));
                        assertEquals(0, least, .02, form + " " + day + " " + bone.getName() + " " + quad.direction());
                    }
                    assertEquals(1, quad.normal().length(), 1e-3);
                    // its own place on the skin holds what the coat has for it
                    if (hide.place(f) != null) for (GeoVertex corner : aged.skin(quad).vertices()) assertTrue(corner.texU() >= 0 && corner.texU() <= 1 && corner.texV() >= 0 && corner.texV() <= 1);
                }
            }
            assertEquals(rig.cube.length, faces);
        }
    }

    /** The whole way of a frame: GeckoLib's bones to numbers, set down, and back into its bones. */
    @ParameterizedTest @EnumSource(AgeForm.class) void theBonesAreLeftAsApproved(AgeForm form) throws IOException {
        BakedGeoModel model = model(name(form));
        AgeHide hide = hide(form);
        AgeRig rig = rig(form);
        Map<String, Aged> known = new HashMap<>();
        try (var in = AgedTest.class.getResourceAsStream("/ages/" + name(form) + "_ages.json")) {
            for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("poses")) {
                var o = e.getAsJsonObject();
                double day = o.get("day").getAsDouble();
                boolean female = o.get("female").getAsBoolean();
                Aged aged = known.computeIfAbsent(day + " " + female, k -> aged(form, hide, model, day, female));
                for (int i = 0; i < rig.count; i++) {
                    double[] m = doubles(o.getAsJsonArray("in").get(i).getAsJsonArray()), r = Turn.angles(m, 0, 0, 0);
                    aged.bones[i].updateRotation((float) r[0], (float) r[1], (float) r[2]);
                    aged.bones[i].updatePosition((float) -m[9], (float) m[10], (float) m[11]);
                }
                AgedModel.fit(aged, o.get("air").getAsDouble());
                double[][] own = new double[rig.count][12];
                for (int i = 0; i < rig.count; i++) {
                    GeoBone b = aged.bones[i];
                    System.arraycopy(Turn.of(b.getRotX(), b.getRotY(), b.getRotZ()), 0, own[i], 0, 9);
                    own[i][9] = -b.getPosX();
                    own[i][10] = b.getPosY();
                    own[i][11] = b.getPosZ();
                }
                double[][] placed = new double[rig.count][];
                for (int i = 0; i < rig.count; i++) {
                    placed[i] = Turn.own(own[i], aged.body.pivot[i]);
                    if (rig.parent[i] >= 0) placed[i] = Turn.compose(placed[rig.parent[i]], placed[i]);
                    if (o.getAsJsonArray("out").get(i).isJsonNull()) continue;
                    double[] want = doubles(o.getAsJsonArray("out").get(i).getAsJsonArray());
                    String what = form + " " + day + " " + o.get("clip") + " " + rig.names[i];
                    assertEquals(0, apart(Turn.at(placed[i], aged.body.pivot[i]), want), .06, what);
                    assertArrayEquals(Arrays.copyOfRange(want, 3, 12), Turn.turnOf(placed[i]), .012, what);
                }
            }
        }
    }
    private static double[] doubles(JsonArray a) { return a.asList().stream().mapToDouble(e -> e.getAsDouble()).toArray(); }

    /** The saddle and the armor of the adult on the smallest and the largest that wear them: none leaves the body. */
    @ParameterizedTest @EnumSource(AgeForm.class) void whatItWearsGrowsWithIt(AgeForm form) throws IOException {
        if (form != AgeForm.HYDE) return;
        BakedGeoModel model = model("hyde"), saddle = model("hyde_saddle");
        AgeHide hide = hide(form);
        Aged grown = aged(form, hide, model, 25, false);
        GeoCube on = null, was = null;
        for (GeoBone bone : all(saddle)) if (!bone.getCubes().isEmpty()) was = bone.getCubes().getFirst();
        for (GeoBone bone : all(grown.worn(saddle))) if (!bone.getCubes().isEmpty()) on = bone.getCubes().getFirst();
        assertNotNull(was);
        for (int q = 0; q < was.quads().length; q++) if (was.quads()[q] != null) {
            double[][] a = corners(was, was.quads()[q]), b = corners(on, on.quads()[q]);
            for (int i = 0; i < 4; i++) assertEquals(0, apart(a[i], b[i]), .01);
        }
        for (double day : new double[]{8, 15, 60, 90}) for (boolean female : new boolean[]{false, true}) {
            Aged aged = aged(form, hide, model, day, female);
            assertSame(aged.worn(saddle), aged.worn(saddle));
            for (GeoBone bone : all(aged.worn(saddle))) for (GeoCube cube : bone.getCubes()) for (GeoQuad quad : cube.quads()) if (quad != null)
                for (double[] p : corners(cube, quad)) assertTrue(Double.isFinite(p[0]) && p[1] > 0 && p[1] < 40, day + " " + bone.getName() + " " + Arrays.toString(p));
        }
    }

    /** The game and the drawing have the same legs, so that no step slides. */
    @ParameterizedTest @EnumSource(AgeForm.class) void aStrideIsAsLongAsTheLegs(AgeForm form) {
        for (boolean female : new boolean[]{false, true}) for (double day = 0; day <= rig(form).oldest(); day += day < 30 ? 1 : rig(form).oldest() / 40) {
            double stride = form == AgeForm.HYDE ? HydeAge.stride(day, female) : KrandalAge.stride(day, female);
            assertEquals(new AgeBody(rig(form), form, day, female).leg, stride, .03, form + " " + day + " " + female);
        }
    }

    /** White from its first day to its last. */
    @ParameterizedTest @EnumSource(AgeForm.class) void anAlbinoIsNotBornDark(AgeForm form) throws IOException {
        AgeHide hide = hide(form);
        int[] white = new int[hide.rig.wide * hide.rig.high];
        Arrays.fill(white, 0xffe0dcd8);
        double own = Oklab.of(white[0])[0];
        for (int[] skin : new int[][]{AgePaint.paint(hide, white, Pigment.ALBINO, 1, 0, 0), AgePaint.paint(hide, white, Pigment.ALBINO, 0, 1, 0)})
            for (int c : skin) if (c != 0) assertTrue(Oklab.of(c)[0] > own * .93, Integer.toHexString(c));
    }
    @ParameterizedTest @EnumSource(AgeForm.class) void aGrownOnesSkinIsItsCoatAndNoneIsLost(AgeForm form) throws IOException {
        AgeHide hide = hide(form);
        int[][] rows = texture(form == AgeForm.HYDE ? "hyde/quartz" : "krandal/blight");
        int[] coat = Arrays.stream(rows).flatMapToInt(Arrays::stream).toArray();
        int[] same = AgePaint.paint(hide, coat, Pigment.OWN, 0, 0, 0), born = AgePaint.paint(hide, coat, Pigment.OWN, 1, 0, 0), old = AgePaint.paint(hide, coat, Pigment.OWN, 0, 1, 1);
        int shown = 0, torn = 0;
        double was = 0, dark = 0, pale = 0;
        for (int i = 0; i < same.length; i++) {
            if (hide.from[i] < 0 || coat[hide.from[i]] >>> 24 < 128) continue;
            shown++;
            for (int bits = 0; bits < 24; bits += 8) assertEquals(coat[hide.from[i]] >> bits & 255, same[i] >> bits & 255, 1);
            assertEquals(255, born[i] >>> 24);
            if (old[i] == 0) torn++;
            else {
                was += Oklab.of(same[i])[0];
                dark += Oklab.of(born[i])[0];
                pale += Oklab.of(old[i])[0];
            }
        }
        assertTrue(shown > 5000 && torn > 0 && torn < shown / 20, shown + " " + torn);
        assertTrue(dark < was, "born dark");
        assertTrue(pale > was * .85, "old ones fade, and are not darker for it");
    }
    /** A full grown male is drawn by the model itself, and closes one eye or both like any other. */
    @Test void theModelItselfHasEyesToClose() throws IOException {
        var eyes = Aged.eyes(rig(AgeForm.KRANDAL), model("krandal"));
        long all = java.util.Arrays.stream(rig(AgeForm.KRANDAL).cubes).filter(c -> c.eye()).count();
        assertTrue(all > 0);
        assertEquals(all, eyes.size());
        assertEquals(all / 2, eyes.values().stream().filter(Aged.Eye::right).count(), "as many on one side as on the other");
        assertEquals(1, eyes.values().stream().map(Aged.Eye::middle).map(y -> Math.round(y * 100)).distinct().count(), "at one height");
    }
}
