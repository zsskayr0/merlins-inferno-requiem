package dev.zsskayr.merlins_inferno.client.ages;

import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/** One age and sex of an animal as GeckoLib draws it, and whatever it wears, fitted to it. */
public final class Aged {
    final ResourceLocation model;
    final BakedGeoModel baked;
    final AgeBody body;
    final GeoBone[] bones;
    private final AgeHide hide;
    /** Its faces with the place on the texture that is theirs alone. */
    private final Map<GeoQuad, GeoQuad> skins = new IdentityHashMap<>();
    /** How high the middle of an eye is, which is where it closes, and whether it is its right one. */
    record Eye(float middle, boolean right) {}
    final Map<GeoCube, Eye> eyes = new IdentityHashMap<>();
    private final Map<GeoCube, GeoCube> cubes = new IdentityHashMap<>();
    private final Map<BakedGeoModel, BakedGeoModel> gear = new IdentityHashMap<>();

    Aged(AgeHide hide, AgeBody body, BakedGeoModel source, ResourceLocation model) {
        this.hide = hide;
        this.body = body;
        this.model = model;
        bones = new GeoBone[body.rig.count];
        int[] next = firsts(body.rig);
        List<GeoBone> top = new ArrayList<>();
        for (GeoBone bone : source.topLevelBones()) top.add(grow(bone, null, next));
        for (int i = 0; i < bones.length; i++) if (bones[i] == null) throw new IllegalStateException("no bone " + body.rig.names[i]);
        baked = new BakedGeoModel(top, source.properties());
    }

    /** The first cube of each bone. */
    private static int[] firsts(AgeRig rig) {
        int[] next = new int[rig.count];
        for (int c = rig.cubes.length - 1; c >= 0; c--) next[rig.cubes[c].bone()] = c;
        return next;
    }
    /** Those of the model itself; none where it is not the one its ages were made for. */
    static Map<GeoCube, Eye> eyes(AgeRig rig, BakedGeoModel model) {
        Map<GeoCube, Eye> out = new IdentityHashMap<>();
        int[] next = firsts(rig);
        java.util.ArrayDeque<GeoBone> all = new java.util.ArrayDeque<>(model.topLevelBones());
        while (!all.isEmpty()) {
            GeoBone bone = all.poll();
            all.addAll(bone.getChildBones());
            int b = rig.bone(bone.getName());
            if (b < 0) return Map.of();
            for (GeoCube cube : bone.getCubes()) {
                int c = next[b]++;
                if (c >= rig.cubes.length || rig.cubes[c].bone() != b) return Map.of();
                double[] mid = rig.cubes[c].mid();
                if (rig.cubes[c].eye()) out.put(cube, new Eye((float) mid[1] / 16, mid[0] > 0));
            }
        }
        return out;
    }

    /** Which face of the rig every face of a model is; none where it is not the one its ages were made for. */
    static Map<GeoQuad, Integer> faces(AgeRig rig, BakedGeoModel model) {
        Map<GeoQuad, Integer> out = new IdentityHashMap<>();
        int[] next = firsts(rig);
        java.util.ArrayDeque<GeoBone> all = new java.util.ArrayDeque<>(model.topLevelBones());
        while (!all.isEmpty()) {
            GeoBone bone = all.poll();
            all.addAll(bone.getChildBones());
            int b = rig.bone(bone.getName());
            if (b < 0) return Map.of();
            for (GeoCube cube : bone.getCubes()) {
                int c = next[b]++;
                if (c >= rig.cubes.length || rig.cubes[c].bone() != b) return Map.of();
                for (GeoQuad quad : cube.quads()) if (quad != null) {
                    int face = rig.face(c, quad.direction().getName());
                    if (face < 0) return Map.of();
                    out.put(quad, face);
                }
            }
        }
        return out;
    }

    private GeoBone grow(GeoBone from, GeoBone parent, int[] next) {
        int b = body.rig.bone(from.getName());
        if (b < 0) throw new IllegalStateException("not in its ages: " + from.getName());
        GeoBone bone = bones[b] = like(from, parent, b);
        for (GeoCube cube : from.getCubes()) {
            int c = next[b]++;
            if (c >= body.rig.cubes.length || body.rig.cubes[c].bone() != b) throw new IllegalStateException("more cubes than its ages know: " + from.getName());
            GeoCube grown = grow(cube, p -> body.corner(c, p));
            bone.getCubes().add(grown);
            if (body.rig.cubes[c].eye()) eyes.put(grown, new Eye(middle(grown), body.rig.cubes[c].mid()[0] > 0));
            for (GeoQuad quad : grown.quads()) if (quad != null) {
                int face = body.rig.face(c, quad.direction().getName());
                if (face < 0) throw new IllegalStateException("a face its ages do not know: " + from.getName() + " " + quad.direction());
                float[] uv = hide.place(face);
                if (uv == null) continue;
                GeoVertex[] v = quad.vertices().clone();
                for (int i = 0; i < 4; i++) v[i] = v[i].withUVs(v[i].texU() * uv[0] + uv[1], v[i].texV() * uv[2] + uv[3]);
                skins.put(quad, new GeoQuad(v, quad.normal(), quad.direction()));
            }
        }
        for (GeoBone child : from.getChildBones()) bone.getChildBones().add(grow(child, bone, next));
        return bone;
    }
    /** The same bone, at rest, with its joint where it is on this body. */
    private GeoBone like(GeoBone from, GeoBone parent, int b) {
        GeoBone bone = new GeoBone(parent, from.getName(), from.getMirror(), from.getInflate(), from.shouldNeverRender(), from.getReset());
        var rest = from.getInitialSnapshot();
        if (rest == null) bone.updateRotation(from.getRotX(), from.getRotY(), from.getRotZ());
        else bone.updateRotation(rest.getRotX(), rest.getRotY(), rest.getRotZ());
        double[] p = b < 0 ? new double[]{from.getPivotX(), from.getPivotY(), from.getPivotZ()} : body.pivot[b];
        bone.updatePivot((float) p[0], (float) p[1], (float) p[2]);
        return bone;
    }
    private static float middle(GeoCube cube) {
        float y = 0;
        int n = 0;
        for (GeoQuad quad : cube.quads()) if (quad != null) for (GeoVertex v : quad.vertices()) { y += v.position().y; n++; }
        return n == 0 ? 0 : y / n;
    }

    private interface Growing { double[] at(double[] point); }
    /** A cube with its corners where they come to be: it is turned as it was, but in its corners now. What it is known by stays. */
    private static GeoCube grow(GeoCube cube, Growing to) {
        Vec3 r = cube.rotation(), p = cube.pivot();
        Matrix4f turn = new Matrix4f().translate((float) p.x / 16, (float) p.y / 16, (float) p.z / 16).rotateZ((float) r.z).rotateY((float) r.y).rotateX((float) r.x)
                .translate((float) -p.x / 16, (float) -p.y / 16, (float) -p.z / 16);
        Matrix3f lean = new Matrix3f(turn);
        GeoQuad[] quads = new GeoQuad[cube.quads().length];
        for (int q = 0; q < quads.length; q++) {
            GeoQuad was = cube.quads()[q];
            if (was == null) continue;
            GeoVertex[] v = new GeoVertex[was.vertices().length];
            for (int i = 0; i < v.length; i++) {
                Vector3f at = turn.transformPosition(new Vector3f(was.vertices()[i].position())).mul(16);
                double[] now = to.at(new double[]{at.x, at.y, at.z});
                v[i] = new GeoVertex(new Vector3f((float) now[0] / 16, (float) now[1] / 16, (float) now[2] / 16), was.vertices()[i].texU(), was.vertices()[i].texV());
            }
            Vector3f faced = lean.transform(new Vector3f(was.normal())), normal = new Vector3f(v[2].position()).sub(v[0].position()).cross(new Vector3f(v[3].position()).sub(v[1].position()));
            if (normal.lengthSquared() < 1e-12F) normal.set(faced);
            else if (normal.normalize().dot(faced) < 0) normal.negate();
            quads[q] = new GeoQuad(v, normal, was.direction());
        }
        return new GeoCube(quads, p, Vec3.ZERO, cube.size(), cube.inflate(), cube.mirror());
    }

    /** A piece made for the adult that lies on one of its bones, fitted to this body. */
    public GeoCube worn(GeoCube piece, String bone) {
        int b = body.rig.bone(bone);
        return b < 0 ? piece : cubes.computeIfAbsent(piece, k -> grow(piece, p -> body.worn(b, p)));
    }
    /** And a whole model of such, whose bones have the names of its own. */
    public BakedGeoModel worn(BakedGeoModel model) {
        return gear.computeIfAbsent(model, k -> new BakedGeoModel(new ArrayList<>(model.topLevelBones().stream().map(b -> worn(b, null)).toList()), model.properties()));
    }
    private GeoBone worn(GeoBone from, GeoBone parent) {
        int b = body.rig.bone(from.getName());
        GeoBone bone = like(from, parent, b);
        for (GeoCube cube : from.getCubes()) bone.getCubes().add(b < 0 ? cube : grow(cube, p -> body.worn(b, p)));
        for (GeoBone child : from.getChildBones()) bone.getChildBones().add(worn(child, bone));
        return bone;
    }
    /** Where a point that is on a bone of the adult is on this body, both in the model's lengths. */
    public Vector3f on(String bone, float x, float y, float z) {
        double[] p = body.worn(body.rig.bone(bone), new double[]{x, y, z});
        return new Vector3f((float) p[0], (float) p[1], (float) p[2]);
    }

    /** Whether its colours are not simply those of its coat. */
    boolean painted() { return body.dark > .001 || body.pale > .001 || body.worn > .001; }
    /** Its coat as it is at this age: {@code coat} is any texture there is of the animal. */
    public ResourceLocation skin(ResourceLocation coat, Pigment pigment) { return painted() ? AgePaint.of(hide, coat, body, pigment) : coat; }
    GeoQuad skin(GeoQuad quad) { return skins.getOrDefault(quad, quad); }
}
