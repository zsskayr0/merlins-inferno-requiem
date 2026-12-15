package dev.zsskayr.merlins_inferno.client.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class RiderStanceTest {
    /** Where a point of the bent arm ends up, for a shoulder where the player model has it. */
    private static Vector3f drawn(RiderStance.Arm arm, int side, Vector3f local, float lean) {
        Vector3f at = new Quaternionf().rotationZYX(arm.zRot(), arm.yRot(), arm.xRot()).transform(new Vector3f(local))
                .add(-5 * side, 2, 0);
        // and the figure's lean about the hips
        return at.sub(0, RiderStance.HIPS, 0).rotateX(lean).add(0, RiderStance.HIPS, 0);
    }

    private static Vector3f hand(RiderStance.Arm arm, int side) {
        return new Vector3f(-side, 4 + 6 * (float) Math.cos(arm.bend()), 6 * (float) Math.sin(arm.bend()));
    }

    @Test
    void theHandsStayOnTheirGripAtEverySpeed() {
        for (float fold : new float[] {0, .25F, .5F, .75F, 1}) {
            for (int side : new int[] {1, -1}) {
                RiderStance.Arm arm = RiderStance.arm(fold, side, -5 * side, 2, 0);
                Vector3f at = drawn(arm, side, hand(arm, side), RiderStance.lean(fold));
                float x = -side * (RiderStance.TALL_X + (RiderStance.FLAT_X - RiderStance.TALL_X) * fold);
                float y = RiderStance.TALL_Y + (RiderStance.FLAT_Y - RiderStance.TALL_Y) * fold;
                float z = RiderStance.TALL_Z + (RiderStance.FLAT_Z - RiderStance.TALL_Z) * fold;
                assertEquals(0, at.distance(x, y, z), .6F, "fold " + fold + " side " + side + " hand " + at);
            }
        }
    }

    @Test
    void theElbowsPointBackAndOut() {
        for (float fold : new float[] {0, 1}) {
            for (int side : new int[] {1, -1}) {
                RiderStance.Arm arm = RiderStance.arm(fold, side, -5 * side, 2, 0);
                Vector3f elbow = drawn(arm, side, new Vector3f(-side, 4, 0), RiderStance.lean(fold));
                Vector3f hand = drawn(arm, side, hand(arm, side), RiderStance.lean(fold));
                assertTrue(elbow.z > hand.z, "elbow ahead of the hand at fold " + fold);
                assertTrue(Math.abs(elbow.x) > Math.abs(hand.x), "elbow inside the hand at fold " + fold);
                assertTrue(arm.bend() < -.2F, "a locked arm at fold " + fold);
            }
        }
    }

    @Test
    void aTurnedHeadStaysUprightOnALeaningBody() {
        for (float lean : new float[] {RiderStance.lean(0), RiderStance.lean(1)}) {
            for (float yaw : new float[] {-1.4F, -.8F, 0, .5F, 1.2F}) {
                for (float pitch : new float[] {-.9F, 0, .6F}) {
                    Vector3f angles = RiderStance.turnedBack(pitch, yaw, 0, lean);
                    Quaternionf drawn = new Quaternionf().rotationX(lean)
                            .mul(new Quaternionf().rotationZYX(angles.z, angles.y, angles.x));
                    Quaternionf upright = new Quaternionf().rotationZYX(0, yaw, pitch);
                    for (Vector3f point : new Vector3f[] {new Vector3f(0, -8, 0), new Vector3f(4, -4, -4)}) {
                        Vector3f at = drawn.transform(new Vector3f(point));
                        assertEquals(0, at.distance(upright.transform(new Vector3f(point))), .01F,
                                "lean " + lean + " yaw " + yaw + " pitch " + pitch);
                    }
                }
            }
        }
    }

    @Test
    void theRiderFoldsOnlyWithSpeed() {
        assertEquals(0, RiderStance.fold(0));
        assertEquals(0, RiderStance.fold(.3F));
        assertTrue(RiderStance.fold(.75F) > .2F && RiderStance.fold(.75F) < .8F);
        assertEquals(1, RiderStance.fold(1.2F));
    }
}
