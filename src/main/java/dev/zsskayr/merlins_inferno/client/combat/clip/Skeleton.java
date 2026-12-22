package dev.zsskayr.merlins_inferno.client.combat.clip;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The bones of a GeckoLib geometry file, and where each one is under a pose. It follows GeckoLib's own conventions to
 * the letter (pivot X and the X and Y angles are mirrored, a bone turns Z, then Y, then X about its pivot), so a point
 * measured here is the point the renderer draws: effects are placed with it and tests measure a clip's reach with it.
 * <p>
 * A pose is six numbers a bone, exactly as an animation file writes them: the three angles in degrees, then the offset
 * in pixels.
 */
public final class Skeleton {
    public static final int CHANNELS = 6;
    private static final float RAD = (float) (Math.PI / 180), PIXEL = 1 / 16f;

    private record Bone(String name, int parent, float pivotX, float pivotY, float pivotZ, float rotX, float rotY, float rotZ) {
    }

    private final Bone[] bones;
    private final Map<String, Integer> index = new HashMap<>();
    private final Matrix4f[] matrices;

    private Skeleton(List<Bone> ordered) {
        this.bones = ordered.toArray(Bone[]::new);
        this.matrices = new Matrix4f[this.bones.length];
        for (int i = 0; i < this.bones.length; i++) {
            this.index.put(this.bones[i].name, i);
            this.matrices[i] = new Matrix4f();
        }
    }

    public static Skeleton read(Reader geometry) {
        JsonObject root = JsonParser.parseReader(geometry).getAsJsonObject();
        JsonArray list = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        Map<String, JsonObject> byName = new HashMap<>();
        List<String> names = new ArrayList<>();
        for (JsonElement element : list) {
            JsonObject bone = element.getAsJsonObject();
            String name = bone.get("name").getAsString();
            byName.put(name, bone);
            names.add(name);
        }
        // Parents first, whatever order the file lists them in.
        List<Bone> ordered = new ArrayList<>();
        Map<String, Integer> placed = new HashMap<>();
        for (String name : names) place(name, byName, placed, ordered);
        return new Skeleton(ordered);
    }

    private static int place(String name, Map<String, JsonObject> byName, Map<String, Integer> placed, List<Bone> ordered) {
        Integer done = placed.get(name);
        if (done != null) return done;
        JsonObject bone = byName.get(name);
        int parent = -1;
        if (bone.has("parent")) {
            String parentName = bone.get("parent").getAsString();
            if (!byName.containsKey(parentName)) throw new IllegalArgumentException("Bone " + name + " hangs from unknown " + parentName);
            parent = place(parentName, byName, placed, ordered);
        }
        float[] pivot = triple(bone, "pivot"), rotation = triple(bone, "rotation");
        placed.put(name, ordered.size());
        ordered.add(new Bone(name, parent, -pivot[0], pivot[1], pivot[2], rotation[0], rotation[1], rotation[2]));
        return ordered.size() - 1;
    }

    private static float[] triple(JsonObject bone, String key) {
        float[] out = new float[3];
        if (bone.has(key)) {
            JsonArray array = bone.getAsJsonArray(key);
            for (int i = 0; i < 3; i++) out[i] = array.get(i).getAsFloat();
        }
        return out;
    }

    public int size() {
        return this.bones.length;
    }

    public String name(int bone) {
        return this.bones[bone].name;
    }

    /** The bone's index, or -1 when the model has no such bone. */
    public int index(String name) {
        return this.index.getOrDefault(name, -1);
    }

    public float[] newPose() {
        return new float[this.bones.length * CHANNELS];
    }

    /** Places every bone under {@code pose}; {@link #point} then answers for it. */
    public void pose(float[] pose) {
        for (int i = 0; i < this.bones.length; i++) {
            Bone bone = this.bones[i];
            Matrix4f m = this.matrices[i];
            if (bone.parent < 0) m.identity();
            else m.set(this.matrices[bone.parent]);
            int at = i * CHANNELS;
            m.translate(bone.pivotX - pose[at + 3], bone.pivotY + pose[at + 4], bone.pivotZ + pose[at + 5])
                    .rotateZ((bone.rotZ + pose[at + 2]) * RAD)
                    .rotateY(-(bone.rotY + pose[at + 1]) * RAD)
                    .rotateX(-(bone.rotX + pose[at]) * RAD)
                    .translate(-bone.pivotX, -bone.pivotY, -bone.pivotZ);
        }
    }

    /**
     * Where the bone's pivot is under the last {@link #pose}, in the body's own frame and in blocks: to its right, up
     * from its feet, ahead of it.
     */
    public Vector3f point(int bone) {
        Bone b = this.bones[bone];
        Vector3f p = this.matrices[bone].transformPosition(new Vector3f(b.pivotX, b.pivotY, b.pivotZ));
        return p.set(p.x * PIXEL, p.y * PIXEL, -p.z * PIXEL);
    }

    /** Where the bone's own forward (the model's front) points under the last {@link #pose}, in the body's frame. */
    public Vector3f forward(int bone) {
        Vector3f d = this.matrices[bone].transformDirection(new Vector3f(0, 0, -1));
        return d.set(d.x, d.y, -d.z);
    }
}
