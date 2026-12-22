package dev.zsskayr.merlins_inferno.client.gevriel;

import dev.zsskayr.merlins_inferno.client.animation.BlockbenchRig;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion;

/** Scratch space shared by the renderer. Each evaluation rebuilds the pose from one entity's clock. */
final class GevrielPose {
    private final BlockbenchRig rig;
    private final int root, head;
    private final float[] airPose, orbit, rest, gesture;

    GevrielPose(BlockbenchRig rig) {
        this.rig = rig;
        root = rig.index("Gevriel") * 6;
        head = rig.index("Head") * 6;
        airPose = new float[rig.pose.length];
        orbit = new float[rig.pose.length];
        rest = new float[rig.pose.length];
        gesture = new float[rig.pose.length];
        rig.sample("ground_idle", 0, rest);
    }

    void evaluate(GevrielMotion state, GevrielMotion.Action action, float age, float partial, float yaw, float pitch) {
        float seconds = age / 20;
        float walk = state.walk(partial), run = state.run(partial), air = state.air(partial);
        float phase = state.phase(partial);
        rig.sample("ground_idle", seconds, rig.pose);
        if (walk > 0) {
            float sprint = walk * run;
            if (sprint < 1) rig.blend("ground_walk", phase * 1.4f, (walk - sprint) / (1 - sprint));
            rig.blend("ground_run", phase * .8f, sprint);
        }
        if (air > 0) {
            System.arraycopy(rig.pose, 0, airPose, 0, rig.pose.length);
            float idle = seconds % 16.8f;
            if (idle < 12) rig.sample("floating_idle", idle, rig.pose);
            else rig.sample("wing_idle", idle - 12, rig.pose);
            rig.blend("floating_movement", seconds, walk);
            rig.blend("flight", seconds, run * walk);
            for (int i = 0; i < rig.pose.length; i++) rig.pose[i] = airPose[i] + (rig.pose[i] - airPose[i]) * air;
        }
        var move = state.locomotion(age);
        if (move != null) {
            rig.blend(move.clip(), move.seconds(), move.weight());
            // The renderer already follows body yaw in world space.
            rig.pose[root + 1] = 0;
        }
        float look = 1;
        if (action != null) {
            String clip = action.clip();
            float weight = action.weight();
            if (clip.equals("melee_attack") && air > 0) {
                // Use the authored strike relative to rest so the open wing stays aloft during melee.
                rig.sample(clip, action.seconds(), gesture);
                for (int i = 0; i < rig.pose.length; i++) {
                    float target = gesture[i] + air * (rig.pose[i] - rest[i]);
                    rig.pose[i] += weight * (target - rig.pose[i]);
                }
            } else {
                rig.blend(clip, action.seconds(), weight);
            }
            // Authored travel is for the studio camera. Only server movement changes world position.
            switch (clip) {
                case "aerial_attack", "aerial_dash", "wing_assisted_dash" -> rig.pose[root + 5] = 0;
                case "evade_left", "evade_right" -> rig.pose[root + 3] = 0;
            }
            look -= weight;
        }
        rig.pose[head] -= Math.clamp(pitch, -20, 21) * look;
        rig.pose[head + 1] -= Math.clamp(yaw, -39, 39) * look;
        rig.sample("halo_orbit", seconds, orbit);
        for (int i = 0; i < rig.pose.length; i++) rig.pose[i] += orbit[i];
        rig.updateMatrices();
    }
}
