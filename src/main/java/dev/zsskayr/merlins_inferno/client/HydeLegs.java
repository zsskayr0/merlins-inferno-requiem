package dev.zsskayr.merlins_inferno.client;

import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Bends a leg of the drawn Hyde so that its paw ends up higher or lower than the clip left it: two joints solved in the
 * plane the leg swings in, over whatever is playing. Places are the model's own units, nose towards -Z, +X its right.
 */
final class HydeLegs {
    private HydeLegs() {}

    /** Where a bone's joint is, as posed. */
    static Vector3f joint(GeoBone bone) {
        return frame(bone).transformPosition(pivot(bone));
    }

    private static Vector3f pivot(GeoBone b) {
        return new Vector3f(b.getPivotX(), b.getPivotY(), b.getPivotZ());
    }

    /** A bone's own step from its parent's frame: moved, then turned about its joint, as GeckoLib draws it. */
    private static Matrix4f local(GeoBone b) {
        return new Matrix4f().translate(-b.getPosX(), b.getPosY(), b.getPosZ())
                .translate(b.getPivotX(), b.getPivotY(), b.getPivotZ())
                .rotateZ(b.getRotZ()).rotateY(b.getRotY()).rotateX(b.getRotX())
                .scale(b.getScaleX(), b.getScaleY(), b.getScaleZ())
                .translate(-b.getPivotX(), -b.getPivotY(), -b.getPivotZ());
    }

    private static Matrix4f frame(GeoBone bone) {
        Matrix4f m = local(bone);
        for (GeoBone up = bone.getParent(); up != null; up = up.getParent()) m = local(up).mul(m);
        return m;
    }

    /**
     * Turns {@code hip} and {@code knee} so the joint of {@code paw} moves {@code rise} model units up, and keeps the paw
     * turned as it was. A leg only reaches so far: past that it goes as near as it can.
     */
    static void reach(GeoBone hip, GeoBone knee, GeoBone paw, float rise) {
        if (Math.abs(rise) < .05F) return;
        Matrix4f above = hip.getParent() == null ? new Matrix4f() : frame(hip.getParent());
        Vector3f target = above.invert(new Matrix4f()).transformPosition(joint(paw).add(0, rise, 0));
        float turned = 0;
        for (int pass = 0; pass < 3; pass++) {
            Vector3f a = local(hip).transformPosition(pivot(hip));
            Vector3f b = local(hip).transformPosition(local(knee).transformPosition(pivot(knee)));
            Vector3f c = local(hip).mul(local(knee)).transformPosition(local(paw).transformPosition(pivot(paw)));
            float upper = flat(a, b), lower = flat(b, c), now = flat(a, c);
            // never quite straight, so the knee does not snap over
            float want = Mth.clamp(flat(a, target), Math.abs(upper - lower) + .5F, Math.max(now, (upper + lower) * .985F));
            float bend = Mth.wrapDegrees((angle(b, c) - angle(a, b)) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            float fold = (float)Math.acos(Mth.clamp((want * want - upper * upper - lower * lower) / (2 * upper * lower), -1, 1));
            float turnKnee = -(Math.copySign(fold, bend) - bend);
            knee.setRotX(knee.getRotX() + turnKnee);
            Vector3f reached = local(hip).mul(local(knee)).transformPosition(local(paw).transformPosition(pivot(paw)));
            float turnHip = -Mth.wrapDegrees((angle(a, target) - angle(a, reached)) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            hip.setRotX(hip.getRotX() + turnHip);
            turned += turnKnee + turnHip;
        }
        paw.setRotX(paw.getRotX() - turned);
    }

    /** A length and a direction in the plane the leg swings in: up against back. */
    private static float flat(Vector3f a, Vector3f b) {
        return (float)Math.hypot(b.y - a.y, b.z - a.z);
    }

    private static float angle(Vector3f a, Vector3f b) {
        return (float)Math.atan2(b.y - a.y, b.z - a.z);
    }
}
