package dev.zsskayr.merlins_inferno.client.animation;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.joml.Matrix4f;

import java.io.Reader;
import java.util.Arrays;
import java.util.Map;

/** Blockbench 5 free-model coordinates. All distances here are in pixels, angles in degrees. */
public class BlockbenchRig {
    public record Bone(String name, int parent, float[] pivot, float[] rotation, float[][] faces, int texture) {}
    public record Clip(float seconds, boolean loop, Track[] tracks) {}
    public record Track(int offset, float[] keys) {
        // Packed [seconds, x, y, z] points, including both endpoints.
        void sample(float time, float[] pose) {
            int lo = 0, hi = keys.length / 4 - 1;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (keys[4 * mid] <= time) lo = mid;
                else hi = mid;
            }
            int a = lo * 4, b = hi * 4;
            float t = (time - keys[a]) / (keys[b] - keys[a]);
            for (int j = 0; j < 3; j++) {
                float start = keys[a + j + 1];
                pose[offset + j] = start + (keys[b + j + 1] - start) * t;
            }
        }
    }

    public final Bone[] bones;
    public final Map<String, Clip> clips;
    public final Matrix4f[] matrices;
    public final float[] pose;
    protected final float[] layer;

    public BlockbenchRig(Reader geometry, Reader animation) {
        Gson gson = new Gson();
        bones = gson.fromJson(geometry, Bone[].class);
        clips = gson.fromJson(animation, new TypeToken<Map<String, Clip>>() {});
        matrices = new Matrix4f[bones.length];
        Arrays.setAll(matrices, i -> new Matrix4f());
        pose = new float[bones.length * 6];
        layer = new float[pose.length];
    }

    public int index(String bone) {
        for (int i = 0; i < bones.length; i++) if (bones[i].name.equals(bone)) return i;
        throw new IllegalArgumentException("Missing rig bone " + bone);
    }

    public void sample(String name, float seconds, float[] result) {
        Clip clip = clips.get(name);
        float time = Math.max(0, seconds);
        time = clip.loop ? time % clip.seconds : Math.min(time, clip.seconds);
        Arrays.fill(result, 0);
        for (Track track : clip.tracks) track.sample(time, result);
    }

    public void blend(String name, float seconds, float weight) {
        if (weight <= 0) return;
        if (weight >= 1) {
            sample(name, seconds, pose);
            return;
        }
        sample(name, seconds, layer);
        for (int i = 0; i < pose.length; i++) pose[i] += (layer[i] - pose[i]) * weight;
    }

    public void updateMatrices() {
        final float rad = (float)(Math.PI / 180);
        for (int i = 0; i < bones.length; i++) {
            Bone bone = bones[i];
            Matrix4f m = matrices[i];
            if (bone.parent < 0) m.identity();
            else m.set(matrices[bone.parent]);
            float[] p = bone.pivot, r = bone.rotation;
            int j = i * 6;
            m.translate(p[0] + pose[j+3], p[1] + pose[j+4], p[2] + pose[j+5])
                    .rotateZYX((r[2] + pose[j+2]) * rad, (r[1] + pose[j+1]) * rad, (r[0] + pose[j]) * rad)
                    .translate(-p[0], -p[1], -p[2]);
        }
    }
}
