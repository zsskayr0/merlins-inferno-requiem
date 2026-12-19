package dev.zsskayr.merlins_inferno.client.cain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.CainEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Uses the original per-face UVs, including fractional UVs across articulated cloth seams. */
public final class CainModel extends EntityModel<CainEntity> {
    private static final Matrix4f DARK_COVEN = CainPose.darkCovenTransform();
    private final CainRig rig;
    private final CainPose animator;
    private final Quad[][] mesh;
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
        mesh = new Quad[rig.bones.length][];
        for (int i = 0; i < mesh.length; i++) {
            float[][] faces = rig.bones[i].faces();
            mesh[i] = new Quad[faces.length];
            for (int j = 0; j < faces.length; j++) mesh[i][j] = new Quad(faces[j]);
        }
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

    private static void modelSpace(PoseStack stack) {
        // Undo LivingEntityRenderer's top-down player frame and convert model pixels to blocks.
        stack.translate(0, 1.501F, 0);
        stack.scale(-1/16f, -1/16f, 1/16f);
    }

    public void toSocket(PoseStack stack, boolean offHand, boolean darkCoven) {
        int i = offHand ? left : right;
        modelSpace(stack);
        stack.mulPose(rig.matrices[i]);
        float[] p = rig.bones[i].pivot();
        stack.translate(p[0], p[1], p[2]);
        stack.scale(16, 16, 16);
        if (darkCoven) stack.mulPose(DARK_COVEN);
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        stack.pushPose();
        modelSpace(stack);
        for (int i = 0; i < mesh.length; i++) {
            if (mesh[i].length == 0) continue;
            stack.pushPose();
            stack.mulPose(rig.matrices[i]);
            for (Quad face : mesh[i]) face.draw(stack.last(), vertices, light, overlay, color);
            stack.popPose();
        }
        stack.popPose();
    }

    private static final class Quad {
        final Vector3f a, b, c, d, normal;
        final float u, v, endU, endV;

        Quad(float[] f) {
            a = new Vector3f(f[0], f[1], f[2]);
            b = new Vector3f(f[6], f[7], f[8]);
            d = new Vector3f(f[3], f[4], f[5]);
            c = new Vector3f(b).add(d).sub(a);
            normal = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a)).normalize();
            u = f[9]; v = f[10]; endU = f[11]; endV = f[12];
        }

        void draw(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
            vertex(pose, out, a, u, v, light, overlay, color);
            vertex(pose, out, b, u, endV, light, overlay, color);
            vertex(pose, out, c, endU, endV, light, overlay, color);
            vertex(pose, out, d, endU, v, light, overlay, color);
        }

        void vertex(PoseStack.Pose pose, VertexConsumer out, Vector3f p, float s, float t, int light, int overlay, int color) {
            out.addVertex(pose, p).setColor(color).setUv(s, t).setOverlay(overlay).setLight(light)
                    .setNormal(pose, normal.x, normal.y, normal.z);
        }
    }
}
