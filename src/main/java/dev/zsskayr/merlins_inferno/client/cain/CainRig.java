package dev.zsskayr.merlins_inferno.client.cain;

import dev.zsskayr.merlins_inferno.client.animation.BlockbenchRig;

import java.io.Reader;

final class CainRig extends BlockbenchRig {
    private final boolean[] followsFeet;

    CainRig(Reader geometry, Reader animation) {
        super(geometry, animation);
        followsFeet = new boolean[bones.length];
        for (int i = 0; i < bones.length; i++) {
            Bone bone = bones[i];
            followsFeet[i] = bone.name().equals("hips") || (bone.parent() >= 0 && followsFeet[bone.parent()]
                    && !bone.name().equals("torso"));
        }
    }

    void stride(String name, float phase, float weight) {
        blend(name, clips.get(name).seconds() * phase, weight);
    }

    void gesture(String name, float seconds, float weight, float movement) {
        sample(name, seconds, layer);
        for (int i = 0; i < pose.length; i++) {
            float amount = followsFeet[i / 6] ? weight * (1 - movement) : weight;
            pose[i] += (layer[i] - pose[i]) * amount;
        }
    }
}
