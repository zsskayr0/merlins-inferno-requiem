package dev.zsskayr.merlins_inferno.client.pose;

import dev.zsskayr.merlins_inferno.client.wyvern.WyvernAnimator;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGear;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/** A wyvern's rider, on its bare back or as its saddle has them sit. On its back: tall between the first spines at a stand, flat against the neck at speed, and limp when the pull takes them. */
final class WyvernRiderPose {
    private static final class Seat { float fold, limp; long at = Util.getMillis(); }
    private static final Map<LivingEntity, Seat> SEATS = new WeakHashMap<>();
    /** Blocks a second: upright up to the first, flat from the second. */
    private static final float SLOW = 12, FAST = 46, EASE_MS = 260;

    private WyvernRiderPose() {}

    private static Seat seat(LivingEntity rider, WyvernEntity mob) {
        Seat seat = SEATS.computeIfAbsent(rider, key -> new Seat());
        long now = Util.getMillis();
        float t = Mth.clamp((mob.groundSpeed() * 20 - SLOW) / (FAST - SLOW), 0, 1), ease = 1 - (float) Math.exp(-(now - seat.at) / EASE_MS);
        FlightState s = mob.moment();
        boolean out = s != null && s.has(FlightState.BLACKOUT);
        seat.fold += ((out ? 1 : t * t * (3 - 2 * t)) - seat.fold) * ease;
        seat.limp += ((out ? 1 : 0) - seat.limp) * ease;
        seat.at = now;
        return seat;
    }
    static float lean(LivingEntity rider, WyvernEntity mob) {
        WyvernGear.Seat saddle = saddle(rider, mob);
        return saddle == null ? RiderStance.lean(seat(rider, mob).fold) : lean(rider, mob, saddle);
    }
    private static WyvernGear.Seat saddle(LivingEntity rider, WyvernEntity mob) { return mob.drawing instanceof WyvernAnimator drawn ? drawn.seat(rider) : null; }
    /** How much further forward speed bends whoever sits in it, in radians: one who lies already, or sits on a bench, not at all. */
    private static float stoop(WyvernEntity mob) {
        return switch (mob.kind()) { case SOLSTICE -> .24F; case VERDANT -> .2F; case TEMPEST, BOREAL -> 0; };
    }
    private static float lean(LivingEntity rider, WyvernEntity mob, WyvernGear.Seat saddle) {
        Seat seat = seat(rider, mob);
        float lean = SaddleStance.lean(saddle.hip(), saddle.hand(), (float) Math.toRadians(saddle.lean()) + stoop(mob) * seat.fold);
        return Mth.lerp(seat.limp, lean, Math.max(lean, .8F));
    }
    /** As its saddle has them sit, the hands and the feet where they belong on it. */
    private static void sit(HumanoidModel<?> model, LivingEntity rider, WyvernEntity mob, WyvernGear.Seat saddle) {
        float lean = lean(rider, mob, saddle), limp = seat(rider, mob).limp;
        put(model.rightLeg, SaddleStance.leg(saddle.leg(), 1, lean), RiderStance.KNEE);
        put(model.leftLeg, SaddleStance.leg(saddle.leg(), -1, lean), RiderStance.KNEE);
        RiderPose.turnBack(model.head, SaddleStance.neck(lean) * (1 - limp));
        model.head.zRot += .25F * limp;
        model.hat.copyFrom(model.head);
        boolean busy = model.rightArmPose.isTwoHanded() || model.leftArmPose.isTwoHanded();
        hand(model.rightArm, 1, lean, saddle, !busy && RiderPose.free(model, rider, HumanoidArm.RIGHT, model.rightArmPose), model.rightArmPose);
        hand(model.leftArm, -1, lean, saddle, !busy && RiderPose.free(model, rider, HumanoidArm.LEFT, model.leftArmPose), model.leftArmPose);
    }
    private static void hand(ModelPart arm, int side, float lean, WyvernGear.Seat saddle, boolean holds, HumanoidModel.ArmPose pose) {
        if (holds) put(arm, SaddleStance.arm(saddle.hip(), saddle.hand(), side, lean, arm.x, arm.y, arm.z), RiderStance.ELBOW);
        else RiderPose.busy(arm, pose, lean);
    }
    private static void put(ModelPart part, RiderStance.Arm as, float joint) {
        part.xRot = as.xRot();
        part.yRot = as.yRot();
        part.zRot = as.zRot();
        RiderPose.bend(part, as.bend(), joint);
    }

    static void apply(HumanoidModel<?> model, LivingEntity rider, WyvernEntity mob) {
        WyvernGear.Seat saddle = saddle(rider, mob);
        if (saddle != null) {
            sit(model, rider, mob, saddle);
            return;
        }
        Seat seat = seat(rider, mob);
        float lean = RiderStance.lean(seat.fold);
        RiderPose.leg(model.rightLeg, 1, lean);
        RiderPose.leg(model.leftLeg, -1, lean);
        RiderPose.turnBack(model.head, lean * (1 - seat.limp));
        model.head.zRot += .25F * seat.limp;
        model.hat.copyFrom(model.head);
        boolean busy = model.rightArmPose.isTwoHanded() || model.leftArmPose.isTwoHanded();
        if (!busy && RiderPose.free(model, rider, HumanoidArm.RIGHT, model.rightArmPose)) RiderPose.arm(model.rightArm, 1, seat.fold);
        else RiderPose.busy(model.rightArm, model.rightArmPose, lean);
        if (!busy && RiderPose.free(model, rider, HumanoidArm.LEFT, model.leftArmPose)) RiderPose.arm(model.leftArm, -1, seat.fold);
        else RiderPose.busy(model.leftArm, model.leftArmPose, lean);
    }
}
