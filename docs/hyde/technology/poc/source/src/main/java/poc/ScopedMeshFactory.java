package poc;

import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.loading.json.raw.*;
import software.bernie.geckolib.loading.object.*;

/** Temporary alternative using GeckoLib's public namespace factory API; no mixins.
 * Input coordinate arrays are flattened before export for GeckoLib 4's native reader.
 * Rigid per-bone meshes only. This does not implement vertex-weighted skinning.
 */
final class ScopedMeshFactory implements BakedModelFactory {
    @Override public BakedGeoModel constructGeoModel(GeometryTree tree) {
        BakedGeoModel model=DEFAULT_FACTORY.constructGeoModel(tree);
        for (var raw:tree.topLevelBones().values()) attach(raw,model.getBone(raw.self().name()).orElseThrow());
        return model;
    }
    @Override public GeoBone constructBone(BoneStructure raw,ModelProperties props,GeoBone parent) {
        GeoBone bone=DEFAULT_FACTORY.constructBone(raw,props,parent);attach(raw,bone);return bone;
    }
    @Override public GeoCube constructCube(Cube raw,ModelProperties props,GeoBone bone) { return DEFAULT_FACTORY.constructCube(raw,props,bone); }
    private void attach(BoneStructure raw,GeoBone baked) {
        PolyMesh mesh=raw.self().polyMesh();
        if(mesh!=null) baked.getCubes().add(convert(mesh));
        for(var child:raw.children().values()) {
            GeoBone target=baked.getChildBones().stream().filter(b->b.getName().equals(child.self().name())).findFirst().orElseThrow();
            attach(child,target);
        }
    }
    private GeoCube convert(PolyMesh mesh) {
        if(mesh.positions().length%3!=0 || mesh.uvs().length%2!=0) throw new IllegalArgumentException("Malformed coordinate stride");
        List<GeoQuad> quads=new ArrayList<>();
        for(double[][] face:mesh.polysUnion().union()) {
            if(face.length<3) throw new IllegalArgumentException("Face needs at least three corners");
            // Explicit fan triangulation also handles n-gons instead of silently dropping corners.
            for(int t=1;t<face.length-1;t++) {
                double[][] corners={face[0],face[t],face[t+1],face[0]};
                GeoVertex[] vertices=new GeoVertex[4];
                for(int k=0;k<4;k++) {
                    int p=(int)corners[k][0], u=(int)corners[k][2];
                    if(p<0 || p*3+2>=mesh.positions().length || u<0 || u*2+1>=mesh.uvs().length) throw new IllegalArgumentException("Mesh index out of bounds");
                    vertices[3-k]=new GeoVertex(-mesh.positions()[p*3]/16,mesh.positions()[p*3+1]/16,mesh.positions()[p*3+2]/16)
                        .withUVs((float)mesh.uvs()[u*2],1-(float)mesh.uvs()[u*2+1]);
                }
                Vector3f a=new Vector3f(vertices[1].position()).sub(vertices[0].position());
                Vector3f b=new Vector3f(vertices[2].position()).sub(vertices[0].position());
                Vector3f normal=new Vector3f(b).cross(a);
                if(normal.lengthSquared()<1e-12) throw new IllegalArgumentException("Degenerate mesh face");
                normal.normalize();
                Direction direction=Direction.getNearest(normal.x,normal.y,normal.z);
                quads.add(new GeoQuad(vertices,normal,direction));
            }
        }
        return new GeoCube(quads.toArray(GeoQuad[]::new),Vec3.ZERO,Vec3.ZERO,new Vec3(1,1,1),0,false);
    }
}
