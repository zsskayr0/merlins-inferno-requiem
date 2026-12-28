package dev.zsskayr.merlins_inferno.compat.epicfight;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.zsskayr.merlins_inferno.client.nest.EggRenderers;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;
import yesman.epicfight.model.armature.HumanoidArmature;

/**
 * An egg under one arm in Epic Fight's battle mode. Whatever the body is at, that arm alone stays over the egg, and the
 * other does as its weapon has it. Only loaded when Epic Fight is present.
 * <p>
 * The angles come from {@code merlins_inferno_docs/docs/wyvern/egg/carry_v01/source/bake.py}.
 */
public final class EpicFightEggCompat {
    /** The left arm's turns from where it hangs, in degrees; the right one's y and z go the other way. */
    private static final float ARM_X = 27.7F, ARM_Y = 26.3F, ARM_Z = 48.6F, HAND_X = 23.9F;
    /** How far down the arm the elbow is at that bend, in blocks. */
    private static final float ELBOW = .33F;
    /** The egg from the chest joint, in blocks: out to the side, and down. */
    private static final float OUT = .52F, DOWN = .314F;
    private static final Vec3f ELBOW_AXIS = new Vec3f(0, .70710678F, -.70710678F);

    private EpicFightEggCompat() {}

    public static void register() {
        EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(event -> {
            if (event.get(EntityType.PLAYER) instanceof PPlayerRenderer renderer) renderer.addPatchedLayer(EggRenderers.Carried.class, new PatchedEggLayer());
        });
        // after the pose is set and before anything is drawn with it
        EpicFightClientEventHooks.Render.PREPARE_MODEL_TO_RENDER.registerEvent(event -> {
            if (event.getEntityPatch().getOriginal() instanceof AbstractClientPlayer player && !EggRenderers.Carried.of(player).isEmpty()
                    && event.getEntityPatch().getArmature() instanceof HumanoidArmature body) hold(body, EggRenderers.Carried.arm(player) == HumanoidArm.LEFT);
        });
    }

    private static void hold(HumanoidArmature body, boolean left) {
        OpenMatrix4f[] poses = body.getPoseMatrices();
        float side = left ? 1 : -1;
        Joint shoulder = left ? body.shoulderL : body.shoulderR, arm = left ? body.armL : body.armR, hand = left ? body.handL : body.handR;
        OpenMatrix4f at = put(poses, shoulder, poses[body.chest.getId()]);
        at = put(poses, arm, at).rotateDeg(side * ARM_Z, Vec3f.Z_AXIS).rotateDeg(side * ARM_Y, Vec3f.Y_AXIS).rotateDeg(ARM_X, Vec3f.X_AXIS);
        poses[(left ? body.elbowL : body.elbowR).getId()] = new OpenMatrix4f(at).translate(0, ELBOW, 0).rotateDeg(180, ELBOW_AXIS);
        at = put(poses, hand, at).rotateDeg(HAND_X, Vec3f.X_AXIS);
        put(poses, left ? body.toolL : body.toolR, at);
    }
    /** A joint as it hangs from the one before it. */
    private static OpenMatrix4f put(OpenMatrix4f[] poses, Joint joint, OpenMatrix4f from) { return poses[joint.getId()] = OpenMatrix4f.mul(from, joint.getLocalTransform(), null); }

    private static final class PatchedEggLayer extends PatchedLayer<AbstractClientPlayer,
            AbstractClientPlayerPatch<AbstractClientPlayer>, PlayerModel<AbstractClientPlayer>, EggRenderers.Carried> {
        @Override
        protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch, AbstractClientPlayer player,
                                   EggRenderers.Carried layer, PoseStack pose, MultiBufferSource buffer, int light, OpenMatrix4f[] poses,
                                   float ageInTicks, float netHeadYaw, float headPitch, float partialTick) {
            ItemStack egg = EggRenderers.Carried.of(player);
            if (egg.isEmpty() || player.isInvisible() || !(patch.getArmature() instanceof HumanoidArmature body)) return;
            pose.pushPose();
            MathUtils.mulStack(pose, poses[body.chest.getId()]);
            pose.translate(EggRenderers.Carried.arm(player) == HumanoidArm.LEFT ? -OUT : OUT, -DOWN, 0);
            EggRenderers.Carried.lay(egg, pose, buffer, light);
            pose.popPose();
        }
    }
}
