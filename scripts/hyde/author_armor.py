"""Author the two independent armor sets on the live Hyde rig."""

import argparse
import base64
from collections import defaultdict
from functools import cache
from io import BytesIO
import json
from uuid import uuid5, NAMESPACE_URL

import numpy as np
from PIL import Image, ImageDraw

from preview_saddle import (
    ASSETS, ROOT, GEOMETRY, DEG, SHIFT, cube_faces, equipment_faces, model_faces, pose_at, render, textures,
)
from reference_renderer import matrix_rotation, transform

SOURCE = ROOT / "docs/hyde/model/13_armor"
EQUIPMENT = ASSETS / "textures/entity/hyde/equipment/armor"
RIG = {bone["name"]: bone for bone in GEOMETRY["bones"]}
ATLAS_SIZE = (256, 128)
METAL = {
    # Low values from the armor, oxide from the bars, glints from the finished weapon edges.
    "demonblood": ("#21131a", "#361722", "#501d2a", "#702032", "#942e41", "#b04453", "#ce6570"),
    "ebony": ("#16171c", "#21242c", "#30343e", "#444a55", "#575f6b", "#737c88", "#a1a5a9"),
}
LEATHER = {"demonblood": ("#22181a", "#312123", "#4a3235"),
           "ebony": ("#171519", "#25212a", "#3a333d")}


def plate(name, bone, plane, points, raise_by=.32, crown=.28, facet="blade", mirror=False):
    return dict(name=name, bone=bone, plane=plane, points=points, lift=raise_by,
                crown=crown, facet=facet, mirror=mirror)


# u/v are x/z for a dorsal plate, z/y on a flank, x/y on a frontal plate.
DEMONBLOOD = [
    plate("Split brow", "head", "top", [(0,-29.4),(2.1,-27.9),(3.1,-26.65),(3.5,-24.1),
                                      (2.45,-23.1),(0,-24.1),(-2.45,-23.1),(-3.5,-24.1),
                                      (-3.1,-26.65),(-2.1,-27.9)], .27,.35,"ridge"),
    plate("Nasal blade", "head", "top", [(0,-32.45),(1.12,-31.4),(1.38,-28.9),
                                        (.85,-28.1),(-.85,-28.1),(-1.38,-28.9),(-1.12,-31.4)], .29,.32,"ridge"),
    plate("Cut shoulder", "front_L", "wrap", [(-14.7,10.0),(-13.25,13.8),(-10.8,15.2),(-8.0,14.80),(-5.0,12.3),
                                              (-6.9,10.65),(-7.5,7.1),(-10.7,7.6),(-13.95,8.3)], .49,.60,"blade",True),
    plate("Lower shoulder lame", "front_L", "side", [(-11.55,18.05),(-8.4,18.0),(-6.65,16.45),
                                                    (-8.15,14.75),(-10.4,15.35),(-12.35,16.55)], .39,.24,"edge",True),
    plate("Split breast brace", "neck", "breast", [(-10.5,15.85),(-9.0,18.35),(-7.85,18.9),(-5.9,17.7),
                                                  (-6.95,15.8),(-8.9,13.62)], .20,.30,"edge",True),
    plate("Open breastplate", "body", "front", [(-3.7,15.6),(0,16.30),(3.7,15.6),(2.6,12.85),
                                               (0,10.2),(-2.6,12.85)], .42,.40,"ridge"),
    plate("Hip knife", "hind_L", "wrap", [(12.7,10.65),(14.6,13.70),(17.65,13.04),(20.2,11.85),(20.7,9.42),
                                         (18.3,8.79),(16.0,6.65),(13.4,7.10)], .33,.43,"blade",True),
    plate("Forearm splint", "forearm_L", "side", [(-11.8,9.5),(-9.0,10.15),(-7.4,8.85),
                                                (-8.55,6.45),(-10.5,6.3),(-11.9,7.25)], .16,.22,"edge",True),
]

DEMON_STUDY_B = [
    DEMONBLOOD[1],
    plate("Shield brow", "head", "top", [(-1.9,-28.8),(1.9,-28.8),(4.2,-26),(3.85,-23.1),
                                         (0,-22.1),(-3.85,-23.1),(-4.2,-26)], .30,.28,"ridge"),
    plate("High shoulder cap", "front_L", "top", [(5.9,-13.7),(8.4,-15.0),(10.4,-13.8),(11,-10.0),
                                                  (9.6,-6.1),(6.95,-6.25),(5.9,-9.9)], .35,.37,"blade",True),
    plate("Shoulder skirt", "front_L", "side", [(-13.35,22.0),(-10.4,24.1),(-6.05,22.7),(-5.8,19.45),
                                               (-8.7,16.2),(-11.4,17.2)], .31,.32,"blade",True),
    plate("Forked sternum guard", "body", "front", [(-4.6,17.2),(0,16.65),(4.6,17.2),(3.55,14.1),
                                                  (0,12.3),(-3.55,14.1)], .38,.40,"ridge"),
    plate("Narrow upper croup", "pelvis", "top", [(-3.3,13.25),(3.3,13.25),(4.4,15.75),(2.5,17.6),
                                                (0,18.3),(-2.5,17.6),(-4.4,15.75)], .23,.29,"edge"),
    DEMONBLOOD[-1],
]

# Local coordinates are orthonormal, with the third axis facing away from the armature.
PLANES = {name:np.array(basis) for name,basis in {
    "top": ((1,0,0),(0,0,1),(0,1,0)), "side": ((0,0,1),(0,1,0),(1,0,0)),
    "front": ((1,0,0),(0,1,0),(0,0,-1)), "wrap": ((0,0,1),(-.6,.8,0),(.8,.6,0)),
    "breast": ((.8,0,.6),(0,1,0),(.6,0,-.8)),
}.items()}


@cache
def hull(bone_name, plane):
    frame = PLANES[plane]
    triangles = []
    for cube in RIG[bone_name].get("cubes", []):
        # Cranial fins, tuft planes, and the membrane never act as structural mounting surfaces.
        if min(cube["size"]) == 0 and plane not in {"side","wrap"}:
            continue
        for _, xyz, uv in cube_faces(cube, np.eye(4)):
            for indices in ([0,1,2], [0,2,3]):
                p = xyz[indices] @ frame.T
                q = p[:, :2]
                matrix = (q[1:] - q[0]).T
                if abs(np.linalg.det(matrix)) > 1e-7:
                    triangles.append((q[0], np.linalg.inv(matrix), p[:, 2], uv[indices], min(cube["size"]) == 0))
    return triangles


@cache
def fur_mask():
    return np.maximum.reduce([textures(name)[...,3] for name in ("hyde","quartz","carmite")])


def surface_depth(spec, point, fallback=True):
    candidates, nearest = [], []
    for low, inverse, depths, uv, fringe in hull(spec["bone"], spec["plane"]):
        alpha, beta = inverse @ (point-low)
        weights = np.array([1-alpha-beta, alpha, beta])
        error = min(weights)
        depth = weights @ depths
        if not fringe:
            nearest.append((error, depth))
        if error >= -.001:
            u,v = (weights @ uv).astype(int)
            if not fringe or fur_mask()[max(0,min(127,v)),max(0,min(255,u))]:
                candidates.append(depth)
    if not candidates and fallback:
        # A swept tip may overhang the fur, but should sit at the lip of the closest face.
        candidates.append(max(nearest)[1])
    return max(candidates) if candidates else None


def fitted_point(spec, point, height):
    depth = surface_depth(spec,point)
    return np.array([*point,depth+height]) @ PLANES[spec["plane"]]


def lift_rings(spec, coords, inner, rim, face, top):
    """Give each panel enough formed depth to clear high seams of the original coat."""
    normal = PLANES[spec["plane"]][2]
    center = coords.mean(0)
    required = 0
    for i in range(len(coords)):
        j = (i+1)%len(coords)
        samples = (
            (np.array([inner[i],inner[j],center]), np.array([face[i],face[j],top])),
            (np.array([coords[i],coords[j],inner[j]]), np.array([rim[i],rim[j],face[j]])),
            (np.array([inner[j],inner[i],coords[i]]), np.array([face[j],face[i],rim[i]])),
        )
        for uv, xyz in samples:
            for weights in ([.34,.33,.33],[.5,.25,.25],[.18,.47,.35],[.19,.13,.68],[.55,.4,.05]):
                target = surface_depth(spec, np.array(weights) @ uv, fallback=False)
                if target is not None:
                    required = max(required, target+.11-(np.array(weights) @ xyz)@normal)
    # This is a raised exterior bevel, with its underside still meeting the original surface.
    offset = normal*min(1.65,required)
    return [p+offset for p in rim],[p+offset for p in face],top+offset


def flipped_bone(bone):
    return bone[:-1]+"R" if bone.endswith("_L") else bone


def shell(name, bone, sections, width_axis, normal, facet, mirror=False, depth=.6, rounding=.22):
    shape=np.asarray(sections,float)
    centers,widths=shape[:,:3],shape[:,3]
    width_axis=np.asarray(width_axis)
    if normal is None:
        tangent=np.gradient(centers,axis=0)
        normals=np.cross(tangent,width_axis)
        normals*=np.sign(normals[0,1])
    else:
        normals=np.broadcast_to(normal,centers.shape).copy()
    normals=normals/np.linalg.norm(normals,axis=1)[:,None]
    broad=np.ptp(centers @ width_axis)+2*widths.max()
    length=np.linalg.norm(np.diff(centers,axis=0),axis=1).sum()
    return dict(name=name,bone=bone,mirror=mirror,facet=facet,centers=centers,widths=widths,
                width_axis=width_axis,normals=normals,depth=depth,rounding=rounding,
                points=[(0,0),(broad,0),(broad,length),(0,length)])


def anatomical_cuff(name, bone, level, height, facet, depth=.55):
    base=RIG[bone]["cubes"][0]
    size=np.array(base["size"])
    origin=np.array(base["origin"]) * SHIFT - [size[0],0,0]
    placement=transform(np.array(base["pivot"])*SHIFT,np.array(base.get("rotation",[0,0,0]))*DEG)
    cx,_,cz=origin+size/2
    y=origin[1]+size[1]*level
    rx,rz=size[[0,2]]/2+([.11,.18] if facet=="underlay" else [.35,.40])
    # Six faces of a clipped octagonal cuff. The inboard hinge and paws remain free.
    # The membrane attaches behind the forearm along its centerline. End the external
    # return before that line while keeping the front and outside of the greave solid.
    trailing = (.34, .98) if bone.startswith("forearm") else (-.55,1)
    corners=[(-.55,-1),(.55,-1),(1,-.53),(1,.52),(.58,1),trailing]
    rest=np.asarray([[cx+x*rx,y,cz+z*rz,1] for x,z in corners])
    world=(rest @ placement.T)[:,:3]
    lengths=np.array([.72,.92,1.04,1.02,.88,.68])*height/2
    spec=shell(name,bone,[(*p,w) for p,w in zip(world,lengths)],placement[:3,1],
               (0,1,0),facet,True,depth,.15)
    normals=np.array([[x,0,z] for x,z in corners]) @ placement[:3,:3].T
    spec["normals"]=normals/np.linalg.norm(normals,axis=1)[:,None]
    return spec


DEFENCE = {
    "demonblood": [
        shell("Forehead plates", "head", [(0,25.9,-33.0,2.44),(0,26.73,-31.62,3.28),(0,28.03,-29.5,3.68),
              (0,29.69,-27.55,4.34),(0,30.1,-25.45,4.70),(0,29.45,-23.05,3.74)],
              (1,0,0),(0,1,0),"blade",depth=.69,rounding=.38),
        shell("Median brow reinforcement","head",[(0,27.14,-31.77,.39),(0,28.5,-29.41,.71),
              (0,30.5,-26.7,1.04),(0,30.68,-24.72,.57)],(1,0,0),(0,1,0),"ridge",depth=.41),
        shell("Cheek flange","head",[(3.92,24.25,-30.35,.46),(5.13,24.32,-28.6,.88),(6.09,24.4,-26.88,.97),
              (6.72,23.83,-25.15,.60)],(0,1,0),(.97,0,-.24),"edge",True,.42,.15),
        shell("Shoulder anterior return","front_L",[(6.82,25.65,-14.10,1.05),(8.88,25.20,-15.95,1.58),
              (10.26,22.98,-17.35,1.73),(10.91,19.18,-16.77,1.34),(10.59,16.8,-15.6,.59)],
              (.62,0,.784),(.59,.15,-.79),"blade",True,.71,.33),
        shell("Shoulder leading blade","front_L",[(6.15,25.9,-12.15,1.24),(8.36,26.5,-12.1,1.72),
              (10.97,24.75,-12.57,1.9),(12.69,21.61,-13.40,1.62),(12.82,18.34,-13.14,.67)],
              (0,0,1),None,"blade",True,.8,.30),
        shell("Shoulder middle blade","front_L",[(7.65,25.7,-9.0,1.23),(9.73,26.0,-8.86,1.84),
              (12.25,23.78,-9.04,2.05),(13.08,20.2,-9.92,1.62),(12.65,16.7,-11.12,.72)],
              (0,0,1),None,"ridge",True,.86,.35),
        shell("Shoulder trailing blade","front_L",[(8.0,25.2,-6.27,.96),(10.13,25.12,-5.92,1.37),
              (12.0,23.43,-5.92,1.55),(12.54,20.7,-6.72,1.4),(12.22,18.8,-7.18,.60)],
              (0,0,1),None,"edge",True,.61,.24),
        shell("Forged chest crest","body",[(0,16.45,-21.58,3.96),(0,15.22,-21.30,4.04),(0,13.18,-20.4,2.8),
              (0,10.96,-19.15,.97)],(1,0,0),(0,0,-1),"blade",depth=.68,rounding=.45),
        shell("Leading flank lame","body",[(5.7,25.75,-3.10,.65),(7.36,24.65,-2.85,1.04),
              (7.85,22.45,-2.72,1.05),(7.72,20.35,-2.99,.70)],(0,0,1),None,"edge",True,.64),
        shell("Second flank lame","body",[(5.97,24.95,-.94,.64),(7.42,23.90,-.80,.99),
              (7.80,21.98,-.65,1.03),(7.63,20.01,-.89,.66)],(0,0,1),None,"blade",True,.57),
        shell("Trailing flank lame","body",[(5.59,23.40,9.70,.66),(6.67,22.81,9.79,1.07),
              (6.77,21.10,9.99,1.13),(6.67,19.77,10.32,.65)],(0,0,1),None,"edge",True,.54),
        shell("Hip leading blade","hind_L",[(4.65,23.71,18.19,.78),(6.47,24.24,17.98,1.04),
              (8.15,23.47,15.72,1.53),(10.47,20.41,16.0,1.70),(11.0,17.94,17.08,.73)],
              (0,0,1),None,"blade",True,.75,.31),
        shell("Hip rear overlap","hind_L",[(4.26,23.20,16.65,1.10),(6.6,23.11,17.19,1.65),
              (8.80,21.70,18.49,1.79),(10.1,19.33,19.61,1.03)],(0,0,1),None,"edge",True,.60),
        anatomical_cuff("Fore-greave seat","forearm_L",.50,3.99,"underlay",.36),
        anatomical_cuff("Fore-greave crown","forearm_L",.68,2.42,"blade"),
        anatomical_cuff("Fore-greave tail","forearm_L",.35,1.88,"edge",.47),
        anatomical_cuff("Hind-greave seat","shin_L",.49,3.71,"underlay",.34),
        anatomical_cuff("Hind-greave crown","shin_L",.65,2.40,"blade"),
        anatomical_cuff("Hind-greave tail","shin_L",.32,1.77,"edge",.42),
    ],
    "ebony": [
        shell("Lapped cranial shell","head",[(0,26.05,-33.16,2.91),(0,27.15,-31.7,3.65),(0,28.35,-29.85,4.0),
              (0,29.97,-27.8,4.63),(0,30.28,-25.55,4.92),(0,29.6,-22.92,4.15)],
              (1,0,0),(0,1,0),"rail",depth=.76,rounding=.43),
        shell("Brow bridge inset","head",[(0,27.19,-31.44,.68),(0,28.69,-29.46,1.02),(0,30.52,-27.19,1.40),
              (0,31.02,-25.22,1.25),(0,30.60,-23.83,.84)],(1,0,0),(0,1,0),"ridge",depth=.44,rounding=.33),
        shell("Articulated cheek rail","head",[(4.0,24.0,-30.42,.55),(5.16,24.3,-28.42,.94),(6.77,24.12,-26.05,1.18),
              (7.1,23.55,-23.91,.83)],(0,1,0),(.96,0,-.28),"line",True,.58,.20),
        shell("Shoulder anterior return","front_L",[(6.44,26.0,-14.05,1.27),(8.81,25.57,-16.08,1.74),
              (10.56,23.4,-17.57,1.98),(11.09,20.12,-17.05,1.69),(10.71,17.32,-15.56,.94)],
              (.62,0,.784),(.58,.17,-.80),"rail",True,.79,.29),
        shell("Cross-forged pauldron cap","front_L",[(6.05,26,-11.9,1.87),(8.37,26.69,-11.5,2.56),
              (11.15,25.03,-11.85,2.64),(12.89,22.2,-12.85,2.22),(13.06,19.05,-13.0,1.12)],
              (0,0,1),None,"rail",True,1.00,.27),
        shell("Middle articulated pauldron","front_L",[(7.0,25.58,-8.54,1.68),(9.77,25.96,-8.07,2.51),
              (12.45,23.92,-8.6,2.62),(13.31,20.62,-9.04,2.35),(12.69,16.66,-10.19,1.09)],
              (0,0,1),None,"rail",True,.88,.30),
        shell("Rear articulated pauldron","front_L",[(7.61,25.1,-6.60,1.08),(10.34,25.13,-6.24,1.53),
              (12.29,23.36,-6.19,1.68),(12.94,20.50,-6.81,1.60),(12.43,18.72,-7.60,.72)],
              (0,0,1),None,"line",True,.72),
        shell("Raised breast shell","body",[(0,16.85,-21.75,4.55),(0,15.35,-21.5,4.78),
              (0,12.85,-20.35,3.12),(0,10.74,-19.16,1.48)],
              (1,0,0),(0,0,-1),"rail",depth=.83,rounding=.55),
        shell("Breast lower articulation","body",[(0,13.15,-20.70,2.25),(0,11.96,-19.90,2.02),
              (0,10.44,-18.87,1.22)],(1,0,0),(0,0,-1),"ridge",depth=.52),
        shell("Forward rib shell","body",[(5.69,25.89,-3.17,.73),(7.38,24.74,-2.94,1.32),
              (7.95,22.45,-2.88,1.36),(7.78,20.32,-3.07,.85)],(0,0,1),None,"rail",True,.71),
        shell("Following rib lame","body",[(5.89,25.05,-.89,.72),(7.46,24,-.65,1.15),
              (7.92,22.03,-.60,1.18),(7.72,19.94,-.80,.80)],(0,0,1),None,"line",True,.60),
        shell("Aft rib shell","body",[(5.54,23.52,9.75,.87),(6.72,22.90,9.80,1.18),
              (6.9,21.39,10.01,1.21),(6.78,19.72,10.30,.75)],(0,0,1),None,"line",True,.64),
        shell("Twin croup cap","pelvis",[(0,23.74,11.78,4.36),(0,24.23,13.51,5.21),(0,24.26,15.76,5.51),
              (0,23.21,18.3,4.42)],(1,0,0),(0,1,0),"rail",depth=.73,rounding=.62),
        shell("Hip main overlap","hind_L",[(4.94,23.83,18.49,.90),(6.52,24.47,18.18,1.10),
              (8.4,23.56,16.08,1.70),(10.58,20.22,16.08,1.97),(10.94,17.29,17.24,1.10)],
              (0,0,1),None,"rail",True,.83,.27),
        shell("Hip rear overlap","hind_L",[(4.13,23.5,16.77,1.16),(6.46,23.60,17.27,1.76),
              (8.98,22.10,18.22,1.91),(10.46,19.74,19.26,1.46),(10.63,17.98,19.54,.75)],
              (0,0,1),None,"line",True,.71),
        anatomical_cuff("Fore-greave seat","forearm_L",.52,4.5,"underlay",.39),
        anatomical_cuff("Fore-greave crown","forearm_L",.72,2.81,"rail",.66),
        anatomical_cuff("Fore-greave overlapping tail","forearm_L",.35,2.39,"line",.6),
        anatomical_cuff("Hind-greave seat","shin_L",.49,4.12,"underlay",.36),
        anatomical_cuff("Hind-greave crown","shin_L",.68,2.52,"rail",.61),
        anatomical_cuff("Hind-greave overlapping tail","shin_L",.31,1.97,"line",.55),
    ],
}


def plate_shapes(spec):
    coords = np.array(spec["points"])
    center = coords.mean(0)
    inner = center + (coords - center)*.78
    n = len(coords)
    seam = [fitted_point(spec, p, spec["lift"]-.14) for p in coords]
    rim = [fitted_point(spec, p, spec["lift"]+.04) for p in coords]
    face = [fitted_point(spec, p, spec["lift"]+.23) for p in inner]
    top = fitted_point(spec, center, spec["lift"]+.28+spec["crown"])
    rim,face,top = lift_rings(spec,coords,inner,rim,face,top)
    shapes = []
    for i in range(n):
        j = (i+1)%n
        shapes.append(("wall", [seam[i], seam[j], rim[j], rim[i]], [coords[i],coords[j],coords[j],coords[i]]))
        shapes.append(("bevel", [rim[i], rim[j], face[j], face[i]], [coords[i],coords[j],inner[j],inner[i]]))
        shapes.append(("face", [face[i], face[j], top, top], [inner[i],inner[j],center,center]))
    return shapes


def preview_faces(specs, matrices, value=(147,81,84)):
    texture = np.array(Image.new("RGBA",(1,1),(*value,255)))
    for spec in specs:
        for _, points, _ in plate_shapes(spec):
            for bone, sign in [(spec["bone"],1)]+([(flipped_bone(spec["bone"]),-1)] if spec["mirror"] else []):
                xyz = np.array(points)*[sign,1,1]
                world = (np.column_stack((xyz,np.ones(4))) @ matrices[bone].T)[:,:3]
                for tri in ([0,1,2],[2,3,0]):
                    yield world[tri], np.zeros((3,2)), texture, "armor"


def studies():
    SOURCE.mkdir(parents=True, exist_ok=True)
    board = Image.new("RGB",(1452,662),(29,33,35))
    drawing = ImageDraw.Draw(board)
    girth = np.array(Image.open(EQUIPMENT.parent/"saddle_girth.png").convert("RGBA"))
    for i, (name, specs) in enumerate((("A  |  Placas interrompidas",DEMONBLOOD),
                                       ("B  |  Ombro alto e placa dorsal",DEMON_STUDY_B))):
        drawing.text((16+i*726,9),name,fill="white",font_size=20)
        for j, (view, saddle) in enumerate((((127,25),False),((88,14),True))):
            faces, matrices = model_faces(textures("hyde"),girth if saddle else None,pose_at("idle",0))
            if saddle:
                faces.extend(equipment_faces(matrices["body"]))
            faces.extend(preview_faces(specs,matrices))
            board.paste(render(faces,view,(716,305)),(6+i*726,37+j*308))
    board.save(SOURCE/"demonblood_studies.png")


def panel_pixels(size, colors, finish, ordinal):
    """Paint short specular steps, recessed flanges, abrasion and a few flush rivets."""
    w, h = size
    d0,d1,base,mid,lit,shine,speck = colors
    pixels = Image.new("RGBA", size, base)
    art = ImageDraw.Draw(pixels)

    def mapped(points):
        return [(round(x*(w-1)),round(y*(h-1))) for x,y in points]

    def patch(ink, points):
        art.polygon(mapped(points), ink)

    def line(ink, points):
        art.line(mapped(points), ink)

    blade = finish in {"blade","ridge"}
    patch(d1, [(0,0),(0.17,0),(.10,.39),(.22,.65),(.45,.79),(.88,.68),(1,.58),(1,1),(0,1)])
    patch(mid, [(.07,.36),(.24,.14),(.42,.12),(.36,.27),(.53,.31),(.66,.27),
                (.87,.31),(.91,.37),(.80,.54),(.53,.57),(.38,.45),(.31,.48),(.19,.42)])
    if blade:
        patch(lit, [(.25,.21),(.43,.23),(.58,.31),(.70,.32),(.59,.41),
                    (.44,.37),(.33,.34),(.24,.32)])
        line(shine, [(.20,.26),(.33,.19),(.42,.22)])
        line(lit, [(.64,.55),(.76,.48),(.82,.49)])
        line(d0, [(.34,.68),(.41,.71),(.55,.71)])
        line(d1, [(.71,.18),(.79,.18),(.86,.23)])
    else:
        patch(lit, [(.23,.22),(.44,.17),(.70,.24),(.74,.29),(.61,.34),
                    (.43,.28),(.29,.33),(.19,.29)])
        line(shine, [(.24,.22),(.39,.19),(.48,.21)])
        line(mid, [(.32,.56),(.54,.63),(.71,.52)])
        line(base, [(.53,.81),(.66,.8),(.75,.75)])
    if w >= 8 and h >= 7:
        x,y = mapped([(.30 if ordinal%2 else .69,.40 if ordinal%3 else .56)])[0]
        art.point((x,y),fill=shine)
        art.point((x+1,y+1),fill=d0)
        if finish in {"rail","blade"}:
            for u,v in mapped([(.20,.55),(.78,.51)]):
                art.point((u,v+1),fill=d0)
                art.point((u,v),fill=lit)
        for xy in mapped([(.42,.73),(.68,.44),(.86,.37)]):
            art.point(xy,fill=mid)
    if ordinal in (0,2) and w >= 10:
        art.point(mapped([(.36,.22)])[0],fill=speck)
    return pixels


def metal_atlas(specs, colors, leather):
    atlas = Image.new("RGBA", ATLAS_SIZE)
    tiles = []
    x,y,row = 2,2,0
    for i, spec in enumerate(specs):
        span = np.ptp(spec["points"],axis=0)
        w,h = np.maximum(5,np.round(span*2.15).astype(int))
        if x+w+2 >= atlas.width:
            x,y,row = 2,y+row+3,0
        assert y+h < 104, f"Atlas overflow at {spec['name']}"
        palette = (leather[0],leather[0],leather[1],leather[2],leather[2],leather[2],leather[2]) if spec["facet"]=="underlay" else colors
        atlas.paste(panel_pixels((w,h),palette,spec["facet"],i),(x,y))
        tiles.append((x,y,w,h))
        x+=w+3
        row=max(row,h)

    # Banding along the forging: edge glints are interrupted by dark oxide.
    art = ImageDraw.Draw(atlas)
    for i in range(6):
        x = 4+i*20
        art.rectangle((x,109,x+15,116),fill=colors[min(5,1+i)])
        art.line((x,110,x+15,110),fill=colors[min(6,2+i)])
        art.line((x+2,111,x+6,111),fill=colors[min(6,2+i)])
        art.line((x+8,110,x+11,110),fill=colors[min(5,1+i)])
        art.line((x,116,x+15,116),fill=colors[max(0,i-1)])
    art.rectangle((134,109,142,117),fill=leather[0])
    art.rectangle((135,110,141,114),fill=leather[1])
    art.point([(137,110),(139,110),(138,115)],fill=leather[2])
    return atlas,tiles


def outward(spec, role, xyz, axis_sign):
    frame = PLANES[spec["plane"]] * [axis_sign,1,1]
    normal = frame[2]
    if role == "wall":
        center = np.mean(spec["points"],axis=0)
        normal = (xyz.mean(0) @ frame[:2].T - center) @ frame[:2]
    a,b,c = xyz[:3]
    return np.dot(np.cross(b-a,c-a),normal) >= 0


def armor_panels(specs, tiles):
    parts = []
    for i,(spec,tile) in enumerate(zip(specs,tiles,strict=True)):
        coords = np.array(spec["points"])
        lo,span = coords.min(0),np.ptp(coords,axis=0)
        x,y,w,h = tile
        for side in (1,-1) if spec["mirror"] else (1,):
            bone = spec["bone"] if side == 1 else flipped_bone(spec["bone"])
            name = spec["name"]+((" L" if side == 1 else " R") if spec["mirror"] else "")
            faces = []
            shapes = forged_surfaces(spec) if "centers" in spec else plate_shapes(spec)
            for j,(role,points,uvs) in enumerate(shapes):
                xyz = np.asarray(points)*[side,1,1]
                if spec["facet"] == "underlay" and role != "face":
                    uv = np.array([[134.25,117.75],[142.75,117.75],[142.75,109.25],[134.25,109.25]])
                elif role == "face":
                    t = (np.asarray(uvs)-lo)/span
                    if spec.get("plane","top") != "top":
                        t[:,1] = 1-t[:,1]
                    uv = [x+.2,y+.2]+ t*[w-.4,h-.4]
                else:
                    a,b,c,d = points
                    edge = b-a
                    brightness = float(np.cross(edge,c-a) @ np.array([.32,.62,-.44]))
                    group = (3 if brightness > .2 else 2) if role == "bevel" else (0 if j%2 else 1)
                    if spec["facet"] == "rail" and role == "bevel" and j//3 in (1,2):
                        group = min(4,group+1)
                    u = 4+group*20
                    uv = np.array([[u+.25,116.75],[u+15.75,116.75],[u+15.75,109.25],[u+.25,109.25]])
                face = np.column_stack((xyz,uv)).round(4).tolist()
                flip = side < 0 if "centers" in spec else not outward(spec,role,xyz,side)
                if flip:
                    face = [face[1],face[0],face[3],face[2]]
                faces.append(face)
            parts.append(dict(name=name,bone=bone,faces=faces))
    return parts


def forged_surfaces(spec):
    centers,widths,normals = spec["centers"],spec["widths"],spec["normals"]
    width_axis=spec["width_axis"]
    full_width,length=spec["points"][2]
    offsets=(-1,-.72,-.12,.59,1) if spec["facet"]=="blade" else (-1,-.73,0,.73,1)
    speeds=np.r_[0,np.linalg.norm(np.diff(centers,axis=0),axis=1)].cumsum()
    shift=centers @ width_axis
    axis_center=(shift.min()+shift.max())*.5
    rows,bottom,samples=[],[],[]
    for i,(center,half,normal) in enumerate(zip(centers,widths,normals)):
        end = i in (0,len(centers)-1)
        row=[]
        for f in offsets:
            crown=spec["rounding"]*(1-abs(f)**1.6)-(.10 if end else 0)
            row.append(center+width_axis*(f*half)+normal*crown)
        rows.append(row)
        bottom.append([p-normal*spec["depth"] for p in row])
        samples.append([(.5*full_width + shift[i]-axis_center + f*half,speeds[i]) for f in offsets])

    def oriented(role, positions, uv, reference):
        a,b,c=positions[:3]
        if np.dot(np.cross(b-a,c-a),reference)<0:
            positions=[positions[1],positions[0],positions[3],positions[2]]
            uv=[uv[1],uv[0],uv[3],uv[2]]
        return role,positions,uv

    faces=[]
    for i in range(len(rows)-1):
        for j in range(len(offsets)-1):
            role="bevel" if j in (0,len(offsets)-2) else "face"
            faces.append(oriented(role,[rows[i][j],rows[i+1][j],rows[i+1][j+1],rows[i][j+1]],
                                  [samples[i][j],samples[i+1][j],samples[i+1][j+1],samples[i][j+1]],normals[i]+normals[i+1]))
        for j in (0,len(offsets)-1):
            faces.append(oriented("wall",[rows[i][j],rows[i+1][j],bottom[i+1][j],bottom[i][j]],
                                  [(0,0)]*4,width_axis*offsets[j]))
    for i,direction in [(0,centers[0]-centers[1]),(-1,centers[-1]-centers[-2])]:
        for j in range(len(offsets)-1):
            faces.append(oriented("wall",[rows[i][j],rows[i][j+1],bottom[i][j+1],bottom[i][j]],
                                  [(0,0)]*4,direction))
    return faces


def original_overlay(material):
    pixels = Image.new("RGBA",(256,128))
    rear, hide, stitch = LEATHER[material]
    art = ImageDraw.Draw(pixels)
    # Torso cube 0 has a dedicated two-sided band, and the narrow anterior fur plane a dedicated island.
    art.polygon([(27,5),(29,5),(29,7),(28,10),(26,13),(25,13),(26,11),(27,8)],fill=rear)
    art.line((28,6,28,8,27,10,26,12),hide)
    art.point([(28,7),(27,10)],fill=stitch)
    art.line((156,6,157,8,158,10,159,12),rear,2)
    art.line((162,6,161,8,160,11),hide,2)
    art.point([(157,8),(161,9),(159,11)],fill=stitch)
    rgba = np.array(pixels)
    # Keep genuine fur cutouts, even where a fastening crosses a transparent part of the island.
    rgba[fur_mask()==0] = 0
    return Image.fromarray(rgba)


def fastening_cubes(specs):
    result=defaultdict(list)
    for spec in specs:
        if "centers" in spec:
            if not any(word in spec["name"] for word in ("flank","rib","greave crown")):
                continue
            point=spec["centers"][-2]-spec["normals"][-2]*(spec["depth"]-.08)
            scale=[.44,1.08,1.22]
            for side in (1,-1):
                bone=spec["bone"] if side==1 else flipped_bone(spec["bone"])
                origin=point*[side,1,1]-np.array(scale)/2
                offset=[-origin[0]-scale[0],origin[1],origin[2]]
                uv={f:{"uv":[136,110],"uv_size":[4,5]} for f in ("west","east","north","south","up","down")}
                result[bone].append(dict(origin=np.round(offset,4).tolist(),size=scale,uv=uv))
            continue
        if spec["facet"] not in {"blade","rail"} or spec["plane"] not in {"side","wrap"}:
            continue
        poly = np.array(spec["points"])
        anchor = .66*poly.mean(0)+.34*poly[np.argmin(poly[:,1])]
        point = fitted_point(spec,anchor,spec["lift"]-.10)
        for side in (1,-1):
            bone = spec["bone"] if side==1 else flipped_bone(spec["bone"])
            scale = [.25,.90,1.63] if spec["facet"]=="blade" else [.31,1.0,1.78]
            origin = point*[side,1,1]-np.array(scale)/2
            offset = [-origin[0]-scale[0],origin[1],origin[2]]
            uv = {f:{"uv":[136,110],"uv_size":[4,5]} for f in ("west","east","north","south","up","down")}
            result[bone].append(dict(origin=np.round(offset,4).tolist(),size=scale,uv=uv))
    return result


def uid(label):
    return str(uuid5(NAMESPACE_URL,"merlins-inferno/hyde-armor/"+label))


def export_models(material, parts, atlas, hardware):
    skeleton, outliner, elements = [], {}, []
    for bone,data in RIG.items():
        group = {k:data[k] for k in ("name","parent","pivot","rotation") if k in data}
        group["cubes"] = hardware.get(bone,[])
        skeleton.append(group)
        outliner[bone] = dict(name=bone,uuid=uid(bone),origin=(np.array(data["pivot"])*[-1,1,1]).tolist(),
                              rotation=[0,0,0],children=[],export=True,visibility=True)
        parent=data.get("parent")
        if parent:
            outliner[parent]["children"].append(outliner[bone])
        for i,cube in enumerate(group["cubes"]):
            key=f"{bone} inset leather {i+1}"
            dx,dy,dz=cube["size"]
            x,y,z=cube["origin"]
            origin=[-x-dx,y,z]
            faces={name:{"uv":[136,110,140,115],"texture":0} for name in cube["uv"]}
            elements.append({"name":key,"uuid":uid(key),"type":"cube","box_uv":False,"from":origin,
                             "to":[origin[0]+dx,y+dy,z+dz],"faces":faces,"autouv":0})
            outliner[bone]["children"].append(uid(key))
    for part in parts:
        verts, known, faces = {}, {}, {}
        for i, points in enumerate(part["faces"]):
            keys, uv = [], {}
            for x,y,z,u,v in points:
                coordinate=(x,y,z)
                if coordinate not in known:
                    key=f"v{len(verts):03x}"
                    known[coordinate]=key
                    verts[key]=coordinate
                key=known[coordinate]
                if key not in keys:
                    keys.append(key)
                    uv[key]=[u,v]
            if len(keys)>=3:
                faces[f"f{i:03x}"]=dict(vertices=keys,uv=uv,texture=0)
        key=part["name"]
        elements.append(dict(name=key,uuid=uid(key),type="mesh",vertices=verts,faces=faces,
                             origin=[0,0,0],rotation=[0,0,0],color=1))
        outliner[part["bone"]]["children"].append(uid(key))
    width,height=atlas.size
    base=ASSETS/"geo/hyde_armor"
    base.mkdir(parents=True,exist_ok=True)
    geo=dict(format_version="1.12.0")
    geo["minecraft:geometry"]=[dict(description=dict(identifier=f"geometry.hyde_armor_{material}",
           texture_width=width,texture_height=height,visible_bounds_width=8,visible_bounds_height=5,
           visible_bounds_offset=[0,1.5,0]),bones=skeleton)]
    (base/f"{material}.geo.json").write_text(json.dumps(geo,indent=2)+"\n",encoding="utf-8")
    shell=ASSETS/"geometry/hyde_armor"
    shell.mkdir(parents=True,exist_ok=True)
    (shell/f"{material}.json").write_text(json.dumps(dict(texture_size=atlas.size,parts=parts),separators=(",",":"))+"\n",
                                         encoding="utf-8")
    embedded=BytesIO()
    atlas.save(embedded,format="PNG")
    bb=dict(meta=dict(format_version="4.10",model_format="free",box_uv=False),name=f"{material.title()} Hyde Armor",
            resolution=dict(width=width,height=height),elements=elements,
            outliner=[outliner[b] for b in outliner if not RIG[b].get("parent")],textures=[
                dict(name=f"{material}_geometry.png",id="0",uuid=uid(material+"atlas"),mode="bitmap",internal=True,saved=True,
                     width=width,height=height,uv_width=width,uv_height=height,
                     source="data:image/png;base64,"+base64.b64encode(embedded.getvalue()).decode("ascii"))])
    (SOURCE/f"{material}_hyde_armor.bbmodel").write_text(json.dumps(bb,indent=2)+"\n",encoding="utf-8")


def inventory_sprite(material):
    pixels = (
        "................",
        ".....oo.........",
        "...oobbo...oo...",
        "..obhhbbo.obbo..",
        ".odhlhbdoodhbo..",
        ".obhhbddoblhbdo.",
        "..odhboobhbdddo.",
        "...ododhlbbdodo.",
        "...obhlhbddoobo.",
        "..obhbbddo.obdo.",
        "..obddoobooddo..",
        "...oo...oodoo...",
        ".......oobo.....",
        "........oo......",
        "................",
        "................",
    ) if material=="demonblood" else (
        "................",
        "......oo........",
        "...ooobbo..ooo..",
        "..obhhbbboobbo..",
        ".odhlhbbddlhbdo.",
        ".obhhlbdbblhbbo.",
        "..odhhbobhbdddo.",
        "...obhbhlbbdobo.",
        "...obhlhbddobbo.",
        "..obhbbdddoobdo.",
        "..obddodbboodoo.",
        "...oo..obdddoo..",
        ".......obdoo....",
        "........oo......",
        "................",
        "................",
    )
    c=METAL[material]
    inks=dict(o=c[0],d=c[1],b=c[2],h=c[4],l=c[5])
    pic=Image.new("RGBA",(16,16))
    art=ImageDraw.Draw(pic)
    for y,row in enumerate(pixels):
        for x,p in enumerate(row):
            if p in inks:
                art.point((x,y),fill=inks[p])
    return pic


def generate(material, specs):
    SOURCE.mkdir(parents=True,exist_ok=True)
    atlas,tiles=metal_atlas(specs,METAL[material],LEATHER[material])
    parts=armor_panels(specs,tiles)
    export_models(material,parts,atlas,fastening_cubes(specs))
    atlas.save(EQUIPMENT/f"{material}_geometry.png")
    original_overlay(material).save(EQUIPMENT/f"{material}.png")
    inventory_sprite(material).save(ASSETS/f"textures/item/{material}_hyde_armor.png")


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--studies",action="store_true")
    args=parser.parse_args()
    if args.studies:
        studies()
    else:
        for material,specs in DEFENCE.items():
            generate(material,specs)
