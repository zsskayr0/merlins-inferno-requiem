package poc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import java.util.*;

/** A five-vertex, two-anchor CPU deformation probe. Not the Hyde's final membrane.
 * One anchor stays on the flank; the other follows an animated rigid bone.
 * No global hook, dependency, physics or general-purpose skinning engine.
 */
final class MembraneProbe {
    static final float[][] REST={{7,14,-2},{16,14,-8},{18,14,1},{15,14,7},{7,14,6}};
    static final float[] WEIGHTS={0,1,.85F,.4F,0};
    static final int[][] TRIS={{0,1,2},{0,2,3},{0,3,4}};
    static Map<String,Object> last=Map.of();
    static void draw(PoseStack stack,GeoBone joint,VertexConsumer buffer,int light,int overlay) {
        float px=joint.getPivotX()/16,py=joint.getPivotY()/16,pz=joint.getPivotZ()/16;
        Matrix4f transform=new Matrix4f().translation(px,py,pz)
            .rotateZ(joint.getRotZ()).rotateY(joint.getRotY()).rotateX(joint.getRotX()).translate(-px,-py,-pz);
        Vector3f[] deformed=new Vector3f[REST.length];
        for(int i=0;i<REST.length;i++) {
            Vector3f rest=new Vector3f(REST[i][0]/16,REST[i][1]/16,REST[i][2]/16);
            Vector3f moved=transform.transformPosition(new Vector3f(rest));
            deformed[i]=new Vector3f(rest).lerp(moved,WEIGHTS[i]);
        }
        for(int[] tri:TRIS) for(boolean back:new boolean[]{false,true}) {
            int[] order=back?new int[]{tri[2],tri[1],tri[0],tri[2]}:new int[]{tri[0],tri[1],tri[2],tri[0]};
            Vector3f normal=new Vector3f(deformed[order[1]]).sub(deformed[order[0]])
                .cross(new Vector3f(deformed[order[2]]).sub(deformed[order[0]])).normalize();
            for(int index:order) {
                Vector3f v=deformed[index];
                buffer.addVertex(stack.last().pose(),v.x,v.y,v.z).setColor(0xFFFFFFFF).setUv(.2F,.8F)
                    .setOverlay(overlay).setLight(light).setNormal(stack.last(),normal.x,normal.y,normal.z);
            }
        }
        Vector3f expectedTip=transform.transformPosition(new Vector3f(REST[1][0]/16,REST[1][1]/16,REST[1][2]/16));
        Vector3f expectedRoot=new Vector3f(REST[0][0]/16,REST[0][1]/16,REST[0][2]/16);
        last=Map.of("vertices",5,"double_sided_triangles",6,"root_error_blocks",deformed[0].distance(expectedRoot),
            "tip_error_blocks",deformed[1].distance(expectedTip),"moving_tip",List.of(deformed[1].x,deformed[1].y,deformed[1].z),
            "fixed_root",List.of(deformed[0].x,deformed[0].y,deformed[0].z));
    }
}
