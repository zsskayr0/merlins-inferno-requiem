"""Inspect the final armor, on the original rig, with independently equipped saddle."""

from functools import cache
import json

import numpy as np
from PIL import Image

from author_armor import EQUIPMENT, METAL, SOURCE
from preview_saddle import (
    ASSETS, BACKGROUND, COATS, GEOMETRY, PHENOTYPES, cube_faces, equipment_faces,
    matrix_rotation, model_faces, pose_at, print_text, render, textures,
)


@cache
def assets(material):
    atlas = np.asarray(Image.open(EQUIPMENT/f"{material}_geometry.png").convert("RGBA"))
    overlay = np.asarray(Image.open(EQUIPMENT/f"{material}.png").convert("RGBA"))
    components = json.loads((ASSETS/f"geometry/hyde_armor/{material}.json").read_bytes())["parts"]
    hardware = json.loads((ASSETS/f"geo/hyde_armor/{material}.geo.json").read_bytes())["minecraft:geometry"][0]["bones"]
    return atlas,overlay,components,hardware


def plate_faces(material, matrices):
    atlas,_,parts,hardware = assets(material)
    for part in parts:
        matrix = matrices[part["bone"]]
        for face in part["faces"]:
            packed=np.array(face)
            xyz = (np.column_stack((packed[:,:3],np.ones(4))) @ matrix.T)[:,:3]
            for tri in ([0,1,2],[2,3,0]):
                yield xyz[tri],packed[tri,3:],atlas,"armor"
    for bone in hardware:
        for cube in bone["cubes"]:
            for _,xyz,uv in cube_faces(cube,matrices[bone["name"]]):
                yield xyz,uv,atlas,"armor"


def scene(coat, material=None, saddle=False, pose=None, wall=False):
    girth = np.asarray(Image.open(COATS/"equipment/saddle_girth.png").convert("RGBA")) if saddle else None
    faces,matrices = model_faces(textures(coat),girth,pose or {},wall)
    if saddle:
        faces.extend(equipment_faces(matrices["body"]))
    if material:
        _,overlay,_,_ = assets(material)
        for bone in GEOMETRY["bones"]:
            if bone["name"] != "body":
                continue
            for index in (0,3):
                for side,xyz,uv in cube_faces(bone["cubes"][index],matrices["body"]):
                    if side in ("west","east") and index==0 or side=="north" and index==3:
                        faces.append((xyz,uv,overlay,"armor"))
        faces.extend(plate_faces(material,matrices))
    return faces,matrices


def art_preview():
    for material in METAL:
        cases=[(coat, saddle) for coat in PHENOTYPES.values() for saddle in (False, True)]
        sheet=Image.new("RGB",(1530,719),BACKGROUND)
        for i,(coat,saddle) in enumerate(cases):
            x=(i//2)*510+5
            y=(i%2)*343+25
            print_text(sheet,(x+11,y+2),f"{list(PHENOTYPES)[i//2]} · {'com sela' if saddle else 'sem sela'}",16,bold=True)
            faces,_=scene(coat,material,saddle,pose_at("idle",.11))
            sheet.paste(render(faces,(127,26),(500,299)),(x,y+27))
        sheet.save(SOURCE/f"{material}_phenotypes.png")
        view=(129,23)
        faces,_=scene("hyde",material,True,pose_at("idle",.11))
        camera=matrix_rotation((view[1],0,0))@matrix_rotation((0,view[0],0))
        focus=np.array((0,17,-2)) @ camera.T
        limits=np.array([focus-[30,17,1],focus+[30,17,1]])
        render(faces,view,(840,470),zoom=1,bounds=limits).save(SOURCE/f"{material}_detail.png")

    sheet=Image.new("RGB",(1450,622),BACKGROUND)
    for i,(label,material,saddle) in enumerate((
            ("Hyde",None,False),("Sela",None,True),("Demonblood","demonblood",False),
            ("Demonblood + sela","demonblood",True),("Ebony","ebony",False),("Ebony + sela","ebony",True))):
        x,y=(i%3)*480+4,(i//3)*303+7
        print_text(sheet,(x+9,y),label,16,bold=True)
        faces,_=scene("hyde",material,saddle,pose_at("idle",.11))
        sheet.paste(render(faces,(129,25),(473,270)),(x,y+25))
    sheet.save(SOURCE/"equipment_combinations.png")


def orthographic_views():
    sheet=Image.new("RGB",(1388,616),BACKGROUND)
    for i,material in enumerate(METAL):
        for j,(name,view) in enumerate((("Frente",(180,1)),("Lateral",(90,1)),("Topo",(180,90)))):
            x,y=j*460+6,i*305+5
            print_text(sheet,(x+9,y),f"{material.title()} · {name}",17,bold=True)
            faces,_=scene("hyde",material)
            sheet.paste(render(faces,view,(450,270)),(x,y+26))
    sheet.save(SOURCE/"armor_orthographic.png")


MOTIONS = [
    ("Idle","idle",.12),("Walk","walk",.28),("Trot","trot",.32),("Sprint","sprint",.33),
    ("Drift","drift_right",.5),("Charge","charge",.36),("Jump","jump_run",.31),("Landing","landing",.4),
    ("Climb","climb",.32),("Glide","glide",.32),("Combat","bite",.31),("Rest","lie",.25),
]


def movement_previews():
    for material,coat in (("demonblood","carmite"),("ebony","quartz")):
        sheet=Image.new("RGB",(1480,832),BACKGROUND)
        for i,(label,clip,sample) in enumerate(MOTIONS):
            wall=clip=="climb"
            view=(104,10) if wall else ((135,38) if clip=="glide" else (124,25))
            x,y=i%4*368+5,i//4*275+7
            faces,_=scene(coat,material,True,pose_at(clip,sample),wall)
            sheet.paste(render(faces,view,(362,244)),(x,y+24))
            print_text(sheet,(x+8,y),label,16,bold=True)
        sheet.save(SOURCE/f"{material}_motion.png")


if __name__ == "__main__":
    art_preview()
    orthographic_views()
    movement_previews()
