"""Check sampled animated armor intersections using the rendered geometry and membrane alpha."""

from collections import defaultdict
import numpy as np

from author_armor import METAL
from preview_armor import MOTIONS, assets
from preview_saddle import GEOMETRY, cube_faces, equipment_faces, model_faces, panel_poses, pose_at, textures


def triangles(parts, rig):
    for part in parts:
        panels=np.array(part["faces"])[:,:,:3]
        world=panels @ rig[part["bone"]][:3,:3].T + rig[part["bone"]][:3,3]
        yield part["name"], np.concatenate([world[:,[0,1,2]],world[:,[2,3,0]]])


def intersections(tris, origin, tangent, normal):
    """Return the segments where triangles cross a plane, in the plane's 2D coordinates."""
    relative=tris-origin
    distances=relative @ normal
    indices=np.where((distances.min(1)<-1e-5) & (distances.max(1)>1e-5))[0]
    mapping=np.linalg.pinv(tangent)
    for index in indices:
        d=distances[index]
        points=relative[index]
        hits=[]
        for i,j in ((0,1),(1,2),(2,0)):
            if (d[i]<0)!=(d[j]<0):
                hits.append(mapping @ ((points[i]*d[j]-points[j]*d[i])/(d[j]-d[i])))
        if len(hits)==2:
            yield np.array(hits)


def membrane_touches(tris, verts, uv, alpha):
    a,b=verts[1]-verts[0],verts[3]-verts[0]
    n=np.cross(a,b)
    tangent=np.stack((a,b),axis=1)
    for segment in intersections(tris,verts[0],tangent,n):
        points=segment[0]+np.linspace(0,1,17)[:,None]*(segment[1]-segment[0])
        points=points[((points>=0)&(points<=1)).all(1)]
        pixel=(uv[0]+points[:,0,None]*(uv[1]-uv[0])+points[:,1,None]*(uv[3]-uv[0])).astype(int)
        if (alpha[pixel[:,1].clip(0,127),pixel[:,0].clip(0,255)]>=128).any():
            return True
    return False


def shell_touches(tris, shell):
    if (tris.max((0,1))<shell.min((0,1))).any() or (tris.min((0,1))>shell.max((0,1))).any():
        return False
    lower=tris.min(1)
    upper=tris.max(1)
    for face in shell:
        low,high=face.min(0),face.max(0)
        near=tris[((lower<=high)&(upper>=low)).all(1)]
        if len(near)==0:
            continue
        a,b=face[1]-face[0],face[2]-face[0]
        normal=np.cross(a,b)
        if np.linalg.norm(normal)<1e-8:
            continue
        for seg in intersections(near,face[0],np.stack((a,b),axis=1),normal):
            xy=seg[0]+np.linspace(0,1,11)[:,None]*(seg[1]-seg[0])
            if ((xy.min(1)>1e-3)&(xy.sum(1)<1-1e-3)).any():
                return True
    return False


def verify():
    coat = textures("hyde")
    alpha = np.maximum.reduce([textures(name)[...,3] for name in ("hyde","quartz","carmite")])
    membranes=[b for b in GEOMETRY["bones"] if b["name"].startswith("patagium")]
    saddle=np.array([verts[tri] for verts,*_ in equipment_faces(np.eye(4))
                     for tri in ([[0,1,2],[2,3,0]] if len(verts)==4 else [[0,1,2]])])
    hits=defaultdict(set)
    for material in METAL:
        _,_,parts,hardware=assets(material)
        extra = [(clip,5) for clip in ("jump","landing_heavy","drift_left","sit","climb_left","climb_right")]
        for clip,frames in [("deploy",23),("glide",23)]+[(clip,5) for _,clip,_ in MOTIONS if clip!="glide"]+extra:
            for phase in np.linspace(0,1,frames,endpoint=False):
                pose=panel_poses(clip,phase) if clip=="deploy" else pose_at(clip,phase)
                _,rig=model_faces(coat,None,pose)
                wings=[(verts,uv) for bone in membranes for _,verts,uv in cube_faces(bone["cubes"][0],rig[bone["name"]])]
                turned=np.linalg.inv(rig["body"])
                pieces=list(triangles(parts,rig))
                for bone in hardware:
                    for i,cube in enumerate(bone["cubes"]):
                        quads=cube_faces(cube,rig[bone["name"]])
                        mesh=np.array([verts[tri] for _,verts,_ in quads for tri in ([0,1,2],[2,3,0])])
                        pieces.append((f"{bone['name']} backing {i+1}", mesh))
                for name,tris in pieces:
                    if any(membrane_touches(tris,verts,uv,alpha) for verts,uv in wings):
                        hits[(material,"patagium",name)].add(clip)
                    local=tris @ turned[:3,:3].T + turned[:3,3]
                    if shell_touches(local,saddle):
                        hits[(material,"saddle",name)].add(clip)
    for key,clips in sorted(hits.items()):
        print(" / ".join(key)+": "+", ".join(sorted(clips)))
    if hits:
        raise SystemExit(f"{len(hits)} part/contact pairs")
    print("No intersections with the visible membrane or saddle in the sampled clips.")


if __name__=="__main__":
    verify()
