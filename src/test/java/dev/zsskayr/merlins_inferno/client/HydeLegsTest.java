package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;

class HydeLegsTest {
    private static GeoBone bone(GeoBone parent, String name, float x, float y, float z) {
        GeoBone bone = new GeoBone(parent, name, false, 0D, false, false);
        bone.setPivotX(x);
        bone.setPivotY(y);
        bone.setPivotZ(z);
        return bone;
    }

    /** The front and hind legs of the grown rig, as baked. */
    private static final float[][] FRONT = {{6.2F, 19.3F, -10.4F}, {7.7F, 10.8F, -7.25F}, {8.14F, 2.6F, -12.1F}};
    private static final float[][] HIND = {{5.03F, 17, 14.52F}, {6.18F, 9.68F, 12.13F}, {6.66F, 2.33F, 16.45F}};

    private static void moves(float[][] pivots, float rise, float bodyPitch) {
        GeoBone body = bone(null, "body", 0, 19, 1);
        body.setRotX(bodyPitch);
        GeoBone hip = bone(body, "hip", pivots[0][0], pivots[0][1], pivots[0][2]);
        GeoBone knee = bone(hip, "knee", pivots[1][0], pivots[1][1], pivots[1][2]);
        GeoBone paw = bone(knee, "paw", pivots[2][0], pivots[2][1], pivots[2][2]);
        Vector3f before = HydeLegs.joint(paw);
        HydeLegs.reach(hip, knee, paw, rise);
        Vector3f after = HydeLegs.joint(paw);
        assertEquals(before.y + rise, after.y, .6F, "height");
        assertEquals(before.z, after.z, 1.5F, "it goes up or down, not along");
        assertEquals(0, hip.getRotX() + knee.getRotX() + paw.getRotX(), .001F, "the paw stays turned as it was");
    }

    @Test void aLegFoldsToPutItsPawHigher() {
        moves(FRONT, 6, 0);
        moves(HIND, 6, 0);
    }

    @Test void aLegStretchesAsFarAsItGoes() {
        moves(FRONT, -1, 0);
        moves(HIND, -1, 0);
    }

    @Test void itHoldsUnderATippedBody() {
        moves(FRONT, 5, .4F);
        moves(HIND, 5, -.4F);
    }
}
