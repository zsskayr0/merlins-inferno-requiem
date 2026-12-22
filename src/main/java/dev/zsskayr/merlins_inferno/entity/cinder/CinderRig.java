package dev.zsskayr.merlins_inferno.entity.cinder;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import com.google.gson.Gson;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.minecraft.world.phys.Vec3;

/**
 * The Cinder's skeleton, shared by the dedicated server's hurtboxes and the client renderer. Poses are
 * built procedurally by {@link CinderBody}; this class holds the bones and turns a pose into part positions.
 *
 * <p>A pose is six floats per bone: position offset (model pixels) and rotation (degrees, applied Z, Y, X
 * like GeckoLib), relative to the parent.
 */
public final class CinderRig {
    public record Bone(String name, int parent, float[] pivot) {}
    private record File(float scale, Bone[] bones, int[] parts) {}
    private static final File DATA = load();
    /** Parts only reference bones up to this index, so the head's small bones are skipped on the server. */
    private static final int PART_BONES;
    static {
        int last = 0;
        for (int bone : DATA.parts) last = Math.max(last, bone);
        PART_BONES = last + 1;
    }
    private CinderRig() {}
    private static File load() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(CinderRig.class.getResourceAsStream(
                "/assets/merlins_inferno/cinder/cinder.rig.json")), StandardCharsets.UTF_8)) {
            File file = new Gson().fromJson(reader, File.class);
            if (file.parts.length != 32) throw new IllegalStateException("Incomplete Cinder rig");
            for (int i = 0; i < file.bones.length; i++)
                if (file.bones[i].parent >= i) throw new IllegalStateException("Cinder bones must follow their parents");
            return file;
        } catch (Exception e) { throw new IllegalStateException("Cannot load shared Cinder rig", e); }
    }
    public static Bone[] bones() { return DATA.bones; }
    public static float scale() { return DATA.scale; }
    public static int partCount() { return DATA.parts.length; }
    public static int bone(String name) {
        for (int i = 0; i < DATA.bones.length; i++) if (DATA.bones[i].name.equals(name)) return i;
        throw new IllegalArgumentException("No Cinder bone " + name);
    }

    /** Part positions in the model frame (blocks, before the entity's yaw). Part 0 is the snout. */
    public static Vec3[] parts(float[] pose) {
        Matrix4f[] transforms = new Matrix4f[PART_BONES];
        for (int i = 0; i < PART_BONES; i++) {
            Bone bone = DATA.bones[i];
            float[] parentPivot = bone.parent < 0 ? new float[3] : DATA.bones[bone.parent].pivot;
            int k = i * 6;
            Matrix4f matrix = bone.parent < 0 ? new Matrix4f() : new Matrix4f(transforms[bone.parent]);
            matrix.translate(bone.pivot[0] - parentPivot[0] + pose[k],
                    bone.pivot[1] - parentPivot[1] + pose[k + 1], bone.pivot[2] - parentPivot[2] + pose[k + 2]);
            matrix.rotateZYX((float)Math.toRadians(pose[k + 5]), (float)Math.toRadians(pose[k + 4]), (float)Math.toRadians(pose[k + 3]));
            transforms[i] = matrix;
        }
        Vec3[] points = new Vec3[DATA.parts.length];
        for (int i = 0; i < points.length; i++) {
            // Snout rather than skull hinge is the biting point.
            Vector3f v = transforms[DATA.parts[i]].transformPosition(new Vector3f(0, i == 0 ? -1 : 0, i == 0 ? -4 : 0));
            points[i] = new Vec3(v.x, v.y, v.z).scale(DATA.scale / 16.0);
        }
        return points;
    }
}
