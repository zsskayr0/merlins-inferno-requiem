package dev.zsskayr.merlins_inferno.client.cain;

import dev.zsskayr.merlins_inferno.entity.cain.CainMotion;
import org.joml.Matrix4f;

/** Evaluates a fresh pose for each render. The renderer and rig are shared by all Cains. */
final class CainPose {
    private final CainRig rig;
    private final int head, socket, root;
    private final float[] lowered;

    /** Center the grip at pixel (6,30) of the 36px sprite, align the tip with -Z,
     * then roll the cutting edge half a turn around the blade, not around the wrist. */
    static Matrix4f darkCovenTransform() {
        return new Matrix4f()
                .rotateZ((float)Math.PI)
                .rotateY((float)(Math.PI / 2))
                .rotateZ((float)(-Math.PI / 4))
                .scale(1.5F, 1.5F, 2F / 3)
                .translate(1F / 3, 1F / 3, 0);
    }

    CainPose(CainRig rig) {
        this.rig = rig;
        head = rig.index("head") * 6;
        socket = rig.index("weapon_socket_R") * 6;
        root = rig.index("root") * 6;
        lowered = new float[rig.pose.length];
        rig.sample("combat_enter", 0, lowered);
    }

    private void rest(float seconds, boolean armed) {
        // Both variations start and end at idle frame zero.
        float cycle = seconds % 40.3f;
        if (cycle < 16.8f) rig.sample("idle", cycle, rig.pose);
        else if (cycle < 20.3f) rig.sample("idle_watch", cycle - 16.8f, rig.pose);
        else if (cycle < 37.1f) rig.sample("idle", cycle - 20.3f, rig.pose);
        else rig.sample("idle_brooch", cycle - 37.1f, rig.pose);
        if (armed) System.arraycopy(lowered, socket, rig.pose, socket, 3);
        else if (cycle < 4) rig.blend("wait", cycle, Math.min(1, Math.min(cycle, 4 - cycle) * 2));
    }

    void evaluate(CainMotion state, CainMotion.Action action, float seconds, float partial,
                  boolean armed, boolean floating, float yaw, float pitch) {
        float movement = state.movement(partial);
        if (floating) {
            rig.sample("float_water", seconds, rig.pose);
            movement = 1;
        } else {
            if (state.pact()) rig.sample("pact_active", state.pactSeconds(partial), rig.pose);
            else if (state.engaged()) rig.sample("combat_idle", seconds, rig.pose);
            else rest(seconds, armed);

            if (movement > 0) {
                float phase = state.phase(partial);
                float run = state.running(partial) * movement;
                if (run < 1) rig.stride(armed ? "walk_armed" : "walk", phase, (movement - run) / (1 - run));
                rig.stride(state.pact() ? "run_pact" : armed ? "run_armed" : "run", phase, run);
            }
        }

        float look = 1;
        if (action != null) {
            String name = action.clip();
            float weight = action.weight();
            switch (name) {
                case "death", "attack" -> {
                    rig.blend(name, action.seconds(), weight);
                    look -= weight;
                }
                case "turn_left", "turn_right" -> {
                    rig.blend(name, action.seconds(), weight * (1 - movement));
                    // Minecraft already turned the renderer in world space.
                    rig.pose[root + 1] = 0;
                    if (armed) System.arraycopy(lowered, socket, rig.pose, socket, 3);
                }
                case "combat_enter", "combat_exit" ->
                        rig.blend(name, action.seconds(), weight * (1 - movement));
                default -> rig.gesture(name, action.seconds(), weight, movement);
            }
        }
        rig.pose[head] -= Math.clamp(pitch, -28, 28) * look;
        rig.pose[head+1] -= Math.clamp(yaw, -48, 48) * look;
        rig.updateMatrices();
    }
}
