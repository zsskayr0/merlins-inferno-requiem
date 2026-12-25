package dev.zsskayr.merlins_inferno.client.pose;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * How one sits in a saddle that says where the hips, the hands and the feet go. Those are in blocks in the saddle's own frame: x to
 * the right, y up out of it, z to the tail. The player model has x to the left, y down, z back, in pixels, and the hips at 12.
 */
public final class SaddleStance {
    private static final float PIXEL = .9375F / 16, HIPS = RiderStance.HIPS;
    /** How far a hand reaches from its shoulder, and a foot from its hip with the knee a little bent, in pixels. */
    private static final float REACH = 9.8F, STRIDE = 11.5F;
    private static final float FLARE = .4F;

    private SaddleStance() {}

    private static Vector3f grip(double[] hip, double[] hand, int side) {
        return new Vector3f(-side * (float) (hand[0] - hip[0]), (float) (hip[1] - hand[1]), (float) (hand[2] - hip[2])).div(PIXEL);
    }
    /** From the shoulder to the grip, as a body leaning so has it. */
    private static Vector3f toGrip(double[] hip, double[] hand, int side, float lean, float x, float y, float z) {
        return grip(hip, hand, side).rotateX(-lean).add(0, HIPS, 0).sub(x, y, z);
    }
    /** As far forward as asked, and as much further as it takes for the hands to get there. */
    public static float lean(double[] hip, double[] hand, float asked) {
        float lean = asked;
        for (int i = 0; i < 40 && toGrip(hip, hand, 1, lean, -5, 2, 0).length() > REACH; i++) lean += .01F;
        return lean;
    }
    /** @param side 1 for the right arm, -1 for the left; then its pivot, as the model has it */
    public static RiderStance.Arm arm(double[] hip, double[] hand, int side, float lean, float x, float y, float z) {
        return RiderStance.reach(toGrip(hip, hand, side, lean, x, y, z), side, FLARE);
    }
    /** The leg that goes this way out of the hip, the way the right one does, with its knee out and to the front of the rider. */
    public static RiderStance.Arm leg(double[] way, int side, float lean) {
        Vector3f aim = new Vector3f(-side * (float) way[0], (float) -way[1], (float) way[2]).normalize();
        Vector3f knee = new Vector3f(-side * .4F, (float) Math.sin(lean), (float) -Math.cos(lean));
        float bend = 2 * (float) Math.acos(STRIDE / HIPS);
        Vector3f foot = new Vector3f(0, 1 + (float) Math.cos(bend), (float) Math.sin(bend)).normalize(), hinge = new Vector3f(1, 0, 0);
        Vector3f across = new Vector3f(knee).cross(aim).normalize();
        Matrix3f from = new Matrix3f(foot, hinge, new Vector3f(foot).cross(hinge)), onto = new Matrix3f(aim, across, new Vector3f(aim).cross(across));
        // the figure's lean is not the legs'
        Vector3f angles = new Matrix3f().rotationX(-lean).mul(onto).mul(from.transpose()).getEulerAnglesZYX(new Vector3f());
        return new RiderStance.Arm(angles.x, angles.y, angles.z, bend);
    }
    /** How much of a lean the neck takes back: lying down, a rider looks up from under the brow. */
    public static float neck(float lean) { return lean < .6F ? lean : .6F + (lean - .6F) * .6F; }
}
