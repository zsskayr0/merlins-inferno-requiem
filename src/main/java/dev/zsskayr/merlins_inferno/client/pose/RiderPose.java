package dev.zsskayr.merlins_inferno.client.pose;

import dev.zsskayr.merlins_inferno.client.nest.EggPose;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;

/**
 * Puts {@link RiderStance} on a player riding a Hyde or a Courser. The renderer leans the whole figure about the hips; here the legs and
 * head are turned back against that lean, and the arms take the reins. An arm that is swinging or using something goes back to
 * what vanilla makes of it.
 */
public final class RiderPose {
    /** Set while the first person hand is drawn, which borrows the same model and must stay straight. */
    public static boolean firstPersonHand;

    private static final class Seat { float fold; long at = Util.getMillis(); }
    private static final Map<LivingEntity, Seat> SEATS = new WeakHashMap<>();
    /** The rider covers most of the way into a new posture in about three of these. */
    private static final float EASE_MS = 220;

    private RiderPose() {}

    /** The rider's posture, eased towards what the Hyde's speed asks for, at any frame rate. */
    private static float fold(LivingEntity rider, HydeEntity hyde) { return fold(rider, RiderStance.fold(hyde.groundSpeed())); }
    /** Over the neck of a Courser at a gallop; the one behind sits up and holds on. */
    private static float fold(LivingEntity rider, CourserEntity courser) { return fold(rider, courser.behind(rider) ? .12F : RiderStance.fold(courser.groundSpeed())); }
    private static float fold(LivingEntity rider, float target) {
        Seat seat = SEATS.computeIfAbsent(rider, key -> new Seat());
        long now = Util.getMillis();
        seat.fold += (target - seat.fold) * (1 - (float) Math.exp(-(now - seat.at) / EASE_MS));
        seat.at = now;
        return seat.fold;
    }

    /** How far the whole figure leans forward, in radians. A wall has its own tilt, which takes over. */
    public static float lean(LivingEntity entity) {
        if (entity.getVehicle() instanceof KrandalEntity krandal) return KrandalRiderPose.lean(entity, krandal);
        if (entity.getVehicle() instanceof WyvernEntity wyvern) return WyvernRiderPose.lean(entity, wyvern);
        if (entity.getVehicle() instanceof CourserEntity courser) return RiderStance.lean(fold(entity, courser));
        if (!(entity.getVehicle() instanceof HydeEntity hyde)) return 0;
        return RiderStance.lean(fold(entity, hyde)) * (1 - hyde.wallAmount(1));
    }

    /** Runs after every humanoid pose, so that it also straightens the parts it bent the frame before. */
    public static void apply(HumanoidModel<?> model, LivingEntity entity) {
        bend(model.rightArm, 0, RiderStance.ELBOW);
        bend(model.leftArm, 0, RiderStance.ELBOW);
        bend(model.rightLeg, 0, RiderStance.KNEE);
        bend(model.leftLeg, 0, RiderStance.KNEE);
        // vanilla sets the head's pitch and yaw every frame but never its roll, so the roll written below would pile up, and
        // stay on whoever the shared model draws next
        model.head.zRot = 0;
        model.hat.zRot = 0;
        // the hand flag is only trusted in first person: if another mod cancels the hand's draw, it would never be cleared
        if (firstPersonHand && net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        if (entity.getVehicle() instanceof KrandalEntity krandal) {
            KrandalRiderPose.apply(model, entity, krandal);
            return;
        }
        if (entity.getVehicle() instanceof WyvernEntity wyvern) {
            WyvernRiderPose.apply(model, entity, wyvern);
            return;
        }
        float fold;
        if (entity.getVehicle() instanceof CourserEntity courser) fold = fold(entity, courser);
        else if (entity.getVehicle() instanceof HydeEntity hyde) fold = fold(entity, hyde) * (1 - hyde.wallAmount(1));
        else return;
        float lean = lean(entity);
        leg(model.rightLeg, 1, lean);
        leg(model.leftLeg, -1, lean);
        turnBack(model.head, lean);
        model.hat.copyFrom(model.head);

        boolean bothBusy = model.rightArmPose.isTwoHanded() || model.leftArmPose.isTwoHanded();
        if (!bothBusy && free(model, entity, HumanoidArm.RIGHT, model.rightArmPose)) arm(model.rightArm, 1, fold);
        else busy(model.rightArm, model.rightArmPose, lean);
        if (!bothBusy && free(model, entity, HumanoidArm.LEFT, model.leftArmPose)) arm(model.leftArm, -1, fold);
        else busy(model.leftArm, model.leftArmPose, lean);
    }

    static boolean free(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm, HumanoidModel.ArmPose pose) {
        if (pose != HumanoidModel.ArmPose.EMPTY && pose != HumanoidModel.ArmPose.ITEM) return false;
        InteractionHand hand = entity.getMainArm() == arm ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (model.attackTime > 0 && entity.swingingArm == hand) return false;
        return !entity.isUsingItem() || entity.getUsedItemHand() != hand;
    }

    /** {@code side} is 1 for the right limb and -1 for its mirror on the left. */
    static void arm(ModelPart arm, int side, float fold) {
        RiderStance.Arm reach = RiderStance.arm(fold, side, arm.x, arm.y, arm.z);
        arm.xRot = reach.xRot();
        arm.yRot = reach.yRot();
        arm.zRot = reach.zRot();
        bend(arm, reach.bend(), RiderStance.ELBOW);
    }

    static void leg(ModelPart leg, int side, float lean) {
        leg.xRot = RiderStance.LEG_PITCH;
        leg.yRot = side * RiderStance.LEG_TURN;
        leg.zRot = side * RiderStance.LEG_OUT;
        turnBack(leg, lean);
        bend(leg, RiderStance.KNEE_BEND, RiderStance.KNEE);
    }

    /** An arm that has something else to do than to hold on. */
    static void busy(ModelPart arm, HumanoidModel.ArmPose pose, float lean) { if (!EggPose.is(pose)) turnBack(arm, lean); }

    /** Takes the figure's lean out of one part, leaving it facing as it would on an upright body. */
    static void turnBack(ModelPart part, float lean) {
        Vector3f angles = RiderStance.turnedBack(part.xRot, part.yRot, part.zRot, lean);
        part.xRot = angles.x;
        part.yRot = angles.y;
        part.zRot = angles.z;
    }

    static void bend(ModelPart part, float radians, float joint) {
        ((Bendable) (Object) part).merlins_inferno$bend(radians, joint);
    }
}
