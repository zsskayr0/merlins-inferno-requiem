package dev.zsskayr.merlins_inferno.client.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/** Prebaked, oriented quads for one texture slot of a Blockbench rig. */
public final class RigMesh {
    private final BlockbenchRig rig;
    private final Quad[][] mesh;

    public RigMesh(BlockbenchRig rig, int texture) {
        this.rig = rig;
        mesh = new Quad[rig.bones.length][];
        for (int i = 0; i < mesh.length; i++) {
            if (rig.bones[i].texture() != texture) continue;
            float[][] faces = rig.bones[i].faces();
            mesh[i] = new Quad[faces.length];
            for (int j = 0; j < faces.length; j++) mesh[i][j] = new Quad(faces[j]);
        }
    }

    public static void modelSpace(PoseStack stack) {
        // Undo LivingEntityRenderer's top-down player frame and convert model pixels to blocks.
        stack.translate(0, 1.501F, 0);
        stack.scale(-1/16f, -1/16f, 1/16f);
    }

    public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        stack.pushPose();
        modelSpace(stack);
        for (int i = 0; i < mesh.length; i++) {
            if (mesh[i] == null || mesh[i].length == 0) continue;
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
