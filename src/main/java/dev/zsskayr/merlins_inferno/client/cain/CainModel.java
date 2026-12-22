package dev.zsskayr.merlins_inferno.client.cain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.animation.RigMesh;
import dev.zsskayr.merlins_inferno.entity.CainEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Uses the original per-face UVs, including fractional UVs across articulated cloth seams. */
public final class CainModel extends EntityModel<CainEntity> {
    private static final Matrix4f DARK_COVEN = CainPose.darkCovenTransform();
    private final CainRig rig;
    private final CainPose animator;
    private final RigMesh mesh;
    private final int right, left;

    public CainModel(ResourceManager resources) {
        try (var geometry = resources.openAsReader(asset("rig"));
             var animation = resources.openAsReader(asset("motion"))) {
            rig = new CainRig(geometry, animation);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load Cain", e);
        }
        animator = new CainPose(rig);
        right = rig.index("weapon_socket_R");
        left = rig.index("weapon_socket_L");
        mesh = new RigMesh(rig, 0);
    }

    private static ResourceLocation asset(String filename) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "cain/" + filename + ".json");
    }

    @Override
    public void setupAnim(CainEntity cain, float swing, float amount, float age, float yaw, float pitch) {
        float partial = Math.clamp(age - cain.tickCount, 0, 1);
        var motion = cain.motion();
        var action = motion.action(age, partial, cain.hurtTime, cain.deathTime, cain.isDeadOrDying());
        boolean floating = cain.isInLava()
                || (cain.isInWater() && cain.getFluidTypeHeight(NeoForgeMod.WATER_TYPE.value()) > cain.getFluidJumpThreshold())
                || cain.isInFluidType((type, depth) -> cain.canSwimInFluidType(type) && depth > cain.getFluidJumpThreshold());
        animator.evaluate(motion, action, (age + (cain.getId() & 511)) / 20, partial,
                !cain.getMainHandItem().isEmpty(), floating, yaw, pitch);
    }

    public void toSocket(PoseStack stack, boolean offHand, boolean darkCoven) {
        int i = offHand ? left : right;
        RigMesh.modelSpace(stack);
        stack.mulPose(rig.matrices[i]);
        float[] p = rig.bones[i].pivot();
        stack.translate(p[0], p[1], p[2]);
        stack.scale(16, 16, 16);
        if (darkCoven) stack.mulPose(DARK_COVEN);
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        mesh.renderToBuffer(stack, vertices, light, overlay, color);
    }
}
