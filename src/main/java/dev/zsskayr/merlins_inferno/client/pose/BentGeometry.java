package dev.zsskayr.merlins_inferno.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/** Draws a bent limb: the player's skin and vanilla armour from model parts, GeckoLib armour from its bones. */
public final class BentGeometry {
    private BentGeometry() {}

    /** A model part's cubes, in the pose the part has already been moved to. */
    public static void cubes(List<ModelPart.Cube> cubes, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay,
            int color, float bend, float joint) {
        for (ModelPart.Cube cube : cubes) {
            for (ModelPart.Polygon polygon : cube.polygons) {
                if (polygon == null) continue;
                float[][] quad = new float[polygon.vertices.length][];
                for (int i = 0; i < quad.length; i++) {
                    ModelPart.Vertex vertex = polygon.vertices[i];
                    quad[i] = new float[] {vertex.pos.x, vertex.pos.y, vertex.pos.z, vertex.u, vertex.v};
                }
                quad(quad, new Vector3f(polygon.normal), pose.pose(), pose.normal(), 1 / 16F, joint, bend, 1,
                        buffer, light, overlay, color);
            }
        }
    }

    /**
     * A GeckoLib limb bone and everything hanging from it. The pose must already be the limb bone's; the cut is made in model
     * space, so tilted cubes and child bones are cut at the same joint as the limb they sit on.
     *
     * @param joint the joint's height in model blocks
     */
    public static void bone(PoseStack pose, GeoBone limb, VertexConsumer buffer, int light, int overlay, int color,
            float bend, float joint) {
        bone(pose.last(), new PoseStack(), limb, buffer, light, overlay, color, bend, joint);
    }

    private static void bone(PoseStack.Pose outer, PoseStack inner, GeoBone bone, VertexConsumer buffer, int light, int overlay,
            int color, float bend, float joint) {
        if (!bone.isHidden()) {
            for (GeoCube cube : bone.getCubes()) {
                inner.pushPose();
                RenderUtil.translateToPivotPoint(inner, cube);
                RenderUtil.rotateMatrixAroundCube(inner, cube);
                RenderUtil.translateAwayFromPivotPoint(inner, cube);
                for (GeoQuad face : cube.quads()) {
                    if (face == null) continue;
                    float[][] quad = new float[face.vertices().length][];
                    for (int i = 0; i < quad.length; i++) {
                        GeoVertex vertex = face.vertices()[i];
                        Vector3f at = inner.last().pose().transformPosition(new Vector3f(vertex.position()));
                        quad[i] = new float[] {at.x, at.y, at.z, vertex.texU(), vertex.texV()};
                    }
                    Vector3f normal = inner.last().normal().transform(new Vector3f(face.normal()));
                    RenderUtil.fixInvertedFlatCube(cube, normal);
                    // GeckoLib's y points up and its turns about x run the other way
                    quad(quad, normal, outer.pose(), outer.normal(), 1, joint, -bend, -1, buffer, light, overlay, color);
                }
                inner.popPose();
            }
        }
        if (bone.isHidingChildren()) return;
        for (GeoBone child : bone.getChildBones()) {
            inner.pushPose();
            RenderUtil.prepMatrixForBone(inner, child);
            bone(outer, inner, child, buffer, light, overlay, color, bend, joint);
            inner.popPose();
        }
    }

    private static void quad(float[][] quad, Vector3f normal, Matrix4f pose, Matrix3f normals, float scale, float joint,
            float bend, float down, VertexConsumer buffer, int light, int overlay, int color) {
        for (int half = 0; half < 2; half++) {
            boolean far = half == 1;
            List<float[]> polygon = LimbBend.half(quad, joint, bend, down, far);
            if (polygon.isEmpty()) continue;
            Vector3f facing = new Vector3f(normal);
            if (far) facing.rotateX(bend);
            normals.transform(facing).normalize();
            LimbBend.quads(polygon, vertex -> {
                Vector3f at = pose.transformPosition(new Vector3f(vertex[0] * scale, vertex[1] * scale, vertex[2] * scale));
                buffer.addVertex(at.x, at.y, at.z, color, vertex[3], vertex[4], overlay, light, facing.x, facing.y, facing.z);
            });
        }
    }
}
