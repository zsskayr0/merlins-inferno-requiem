package dev.zsskayr.merlins_inferno.client.nest;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** One arm over an egg that lies at the hip, as over a log, with the hand round its tip. Named in META-INF/enumextensions.json, which adds it to the game's own poses. */
public final class EggPose {
    public static final EnumProxy<HumanoidModel.ArmPose> CARRY = new EnumProxy<>(HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) EggPose::hold);

    private EggPose() {}

    /** Whether an arm has an egg under it, which no reins and no lean of the body move. */
    public static boolean is(HumanoidModel.ArmPose pose) { return pose == CARRY.getValue(); }

    private static void hold(HumanoidModel<?> model, LivingEntity one, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart limb = right ? model.rightArm : model.leftArm;
        limb.xRot = (one.isPassenger() ? -.91F : -.7F) + (float) Math.sin(one.tickCount * .067) * .015F;
        limb.yRot = 0;
        limb.zRot = right ? .57F : -.57F;
    }
}
