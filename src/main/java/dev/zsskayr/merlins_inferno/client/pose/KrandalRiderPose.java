package dev.zsskayr.merlins_inferno.client.pose;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * A Krandal's rider. Until the two are Friends nobody sits on it: the rider lies along its back, arms out ahead and
 * holding on, legs trailing and kicking as it swims. From Friends on they sit it as a Hyde is sat, folding down over
 * its neck as it gathers speed. The leaning of the whole figure is RiderPose's; this is the limbs and the head.
 */
final class KrandalRiderPose {
    /** How far forward the figure is tipped when it clings: nearly flat. */
    private static final float CLING_LEAN = 1.36F;
    /** Arms up along the body and a little down onto the animal, elbows out; the head lifted to look ahead. */
    private static final float ARM_REACH = -Mth.PI + .42F, ARM_OUT = .3F, ARM_BEND = .55F, HEAD_UP = -1.05F;
    private static final float LEG_TRAIL = .12F, LEG_APART = .09F, KICK = .2F;

    private static final class Seat { float fold; long at = Util.getMillis(); }
    private static final Map<LivingEntity, Seat> SEATS = new WeakHashMap<>();
    private static final float EASE_MS = 220;

    private KrandalRiderPose() {}

    static boolean clinging(KrandalEntity krandal) {
        return krandal.friendship().ordinal() < CreatureBond.Friendship.FRIENDS.ordinal();
    }

    /** Sitting: tall at a patrol, folded at a fast swim. */
    private static float fold(LivingEntity rider, KrandalEntity krandal) {
        Seat seat = SEATS.computeIfAbsent(rider, key -> new Seat());
        long now = Util.getMillis();
        float target = (float) Mth.clamp((krandal.groundSpeed() - KrandalTuning.SWIM_SLOW) / (KrandalTuning.SWIM_FAST - KrandalTuning.SWIM_SLOW), 0, 1);
        seat.fold += (target - seat.fold) * (1 - (float) Math.exp(-(now - seat.at) / EASE_MS));
        seat.at = now;
        return seat.fold;
    }

    static float lean(LivingEntity rider, KrandalEntity krandal) {
        return clinging(krandal) ? CLING_LEAN : RiderStance.lean(fold(rider, krandal));
    }

    static void apply(HumanoidModel<?> model, LivingEntity rider, KrandalEntity krandal) {
        boolean bothBusy = model.rightArmPose.isTwoHanded() || model.leftArmPose.isTwoHanded();
        boolean right = !bothBusy && RiderPose.free(model, rider, HumanoidArm.RIGHT, model.rightArmPose);
        boolean left = !bothBusy && RiderPose.free(model, rider, HumanoidArm.LEFT, model.leftArmPose);
        if (!clinging(krandal)) {
            float fold = fold(rider, krandal), lean = RiderStance.lean(fold);
            RiderPose.leg(model.rightLeg, 1, lean);
            RiderPose.leg(model.leftLeg, -1, lean);
            RiderPose.turnBack(model.head, lean);
            model.hat.copyFrom(model.head);
            if (right) RiderPose.arm(model.rightArm, 1, fold);
            else RiderPose.busy(model.rightArm, model.rightArmPose, lean);
            if (left) RiderPose.arm(model.leftArm, -1, fold);
            else RiderPose.busy(model.leftArm, model.leftArmPose, lean);
            return;
        }
        // Flat along its back. The legs trail and kick with its pace; the faster it goes the harder they work.
        float pace = (float) Mth.clamp(krandal.groundSpeed() / KrandalTuning.SWIM, 0, 1.5);
        float kick = Mth.sin((rider.tickCount + Minecraft_partial()) * (.25F + .2F * pace)) * KICK * (.35F + .65F * Math.min(1, pace));
        leg(model.rightLeg, 1, kick);
        leg(model.leftLeg, -1, -kick);
        // The head comes up off the hide to look where they are going; a glance still turns it.
        model.head.xRot = Mth.clamp(HEAD_UP + model.head.xRot * .35F, -1.35F, -.5F);
        model.hat.copyFrom(model.head);
        if (right) arm(model.rightArm, 1);
        else RiderPose.busy(model.rightArm, model.rightArmPose, CLING_LEAN);
        if (left) arm(model.leftArm, -1);
        else RiderPose.busy(model.leftArm, model.leftArmPose, CLING_LEAN);
    }

    private static float Minecraft_partial() {
        return net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    }

    private static void arm(net.minecraft.client.model.geom.ModelPart arm, int side) {
        arm.xRot = ARM_REACH;
        arm.yRot = 0;
        arm.zRot = -side * ARM_OUT;
        RiderPose.bend(arm, ARM_BEND, RiderStance.ELBOW);
    }

    private static void leg(net.minecraft.client.model.geom.ModelPart leg, int side, float kick) {
        leg.xRot = LEG_TRAIL + kick;
        leg.yRot = 0;
        leg.zRot = side * LEG_APART;
        RiderPose.bend(leg, Math.max(0, -kick) * 1.4F, RiderStance.KNEE);
    }
}
