package dev.zsskayr.merlins_inferno.client.pose;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * The numbers of a Hyde rider's seat. Sitting tall with the hands low by the withers at a stand or a trot, folding down over
 * the neck as it sprints. The hands are aimed at a point on the Hyde and the arm is solved to reach it, so they stay on the fur
 * at every speed.
 *
 * <p>Points are in the player model's own pixels, sitting upright: x from the middle outwards, y down from the neck (the hips
 * are at 12), z negative forwards.
 */
public final class RiderStance {
    /** The joints, in pixels below the shoulder and the hip. */
    public static final float ELBOW = 4, KNEE = 6;
    /** The hips' height in the model, which the body leans about. */
    public static final float HIPS = 12;

    /** Forward lean in radians. */
    static final float TALL_LEAN = 0.28F, FLAT_LEAN = 0.92F;
    /** Where each hand holds: this far from the middle, at this height and this far ahead. */
    static final float TALL_X = 3.4F, TALL_Y = 10.5F, TALL_Z = -8F;
    static final float FLAT_X = 3.6F, FLAT_Y = 8F, FLAT_Z = -13.4F;
    /** How far the elbows stick out. */
    static final float TALL_FLARE = 0.25F, FLAT_FLARE = 0.55F;
    /** Thighs astride, shins hanging. */
    public static final float LEG_PITCH = -1.25F, LEG_TURN = 0.45F, LEG_OUT = 0.06F, KNEE_BEND = 1.15F;
    /** Blocks a tick: upright up to the first, fully folded from the second. A trot is .30, a run .75, a sprint about 1.2. */
    private static final float SLOW = 0.4F, FAST = 1.1F;

    private RiderStance() {}

    public record Arm(float xRot, float yRot, float zRot, float bend) {}

    /** 0 sitting tall, 1 folded over the neck. */
    public static float fold(float speed) {
        float t = Math.clamp((speed - SLOW) / (FAST - SLOW), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float lean(float fold) {
        return mix(TALL_LEAN, FLAT_LEAN, fold);
    }

    /**
     * A part's angles (x, y, z) with the figure's lean taken out. It goes through a matrix because the quaternion's
     * {@code getEulerAnglesZYX}, in the JOML the game ships, tips over anything that is turned to a side.
     */
    public static Vector3f turnedBack(float xRot, float yRot, float zRot, float lean) {
        return new Matrix3f().rotationX(-lean).mul(new Matrix3f().rotationZYX(zRot, yRot, xRot)).getEulerAnglesZYX(new Vector3f());
    }

    /**
     * The arm that puts its hand on the grip.
     *
     * @param side 1 for the right arm, -1 for the left
     * @param x    the shoulder's pivot, as the model has it
     */
    public static Arm arm(float fold, int side, float x, float y, float z) {
        // the grip as the leaning body sees it
        float lean = lean(fold);
        Vector3f grip = new Vector3f(-side * mix(TALL_X, FLAT_X, fold), mix(TALL_Y, FLAT_Y, fold) - HIPS,
                mix(TALL_Z, FLAT_Z, fold)).rotateX(-lean).add(0, HIPS, 0);
        return reach(grip.sub(x, y, z), side, mix(TALL_FLARE, FLAT_FLARE, fold));
    }
    /** The arm whose hand is this far from its shoulder, as the leaning body sees it. */
    static Arm reach(Vector3f to, int side, float flare) {
        // the arm's centre line runs a pixel outside its pivot; upper arm 4 long, forearm 6
        float cos = Math.clamp((to.lengthSquared() - 1 - 52) / 48, -0.5F, 1);
        float bend = -(float) Math.acos(cos);
        Vector3f hand = new Vector3f(-side, ELBOW + 6 * cos, 6 * (float) Math.sin(bend)).normalize();
        Vector3f aim = to.normalize();

        Vector3f hinge = across(hand);
        Vector3f wanted = across(aim).rotateAxis(-side * flare, aim.x, aim.y, aim.z);
        Matrix3f from = new Matrix3f(hand, hinge, new Vector3f(hand).cross(hinge));
        Matrix3f onto = new Matrix3f(aim, wanted, new Vector3f(aim).cross(wanted));
        Vector3f angles = onto.mul(from.transpose()).getEulerAnglesZYX(new Vector3f());
        return new Arm(angles.x, angles.y, angles.z, bend);
    }

    /** The model's x axis, squared up against {@code along}: the elbow's hinge. */
    private static Vector3f across(Vector3f along) {
        return new Vector3f(1, 0, 0).sub(new Vector3f(along).mul(along.x)).normalize();
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
