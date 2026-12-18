"""Export the approved Blockbench free-format rig. Requires Python 3 and Pillow."""
import base64
import io
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "docs/cain/model/motion_01/Cain_Motion_01.bbmodel"
ASSETS = ROOT / "src/main/resources/assets/merlins_inferno"


def rotate(point, cube):
    # Bake only the cube's static transform, leaving group pivots in model space.
    x, y, z = (a - b for a, b in zip(point, cube["origin"]))
    for degrees in cube["rotation"]:
        c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
        x, y, z = y*c - z*s, y*s + z*c, x
    return [round(a + b, 7) for a, b in zip((x, y, z), cube["origin"])]


def faces(cube, atlas):
    x, y, z = cube["from"]
    X, Y, Z = cube["to"]
    # Top left, top right, bottom left in the Blockbench UV frame.
    corners = dict(north=((X,Y,z),(x,Y,z),(X,y,z)), south=((x,Y,Z),(X,Y,Z),(x,y,Z)),
                   east=((X,Y,Z),(X,Y,z),(X,y,Z)), west=((x,Y,z),(x,Y,Z),(x,y,z)),
                   up=((x,Y,z),(X,Y,z),(x,Y,Z)), down=((x,y,Z),(X,y,Z),(x,y,z)))
    for name, face in cube["faces"].items():
        if face["texture"] is None:
            continue
        assert not face.get("rotation")
        u, v, U, V = face["uv"]
        offset = (0, 256)[face["texture"]]
        yield [*[n for point in corners[name] for n in rotate(point, cube)],
               (u+offset)/atlas.width, v/atlas.height, (U+offset)/atlas.width, V/atlas.height]


def main():
    model = json.loads(SOURCE.read_bytes())
    assert model["meta"]["model_format"] == "free"
    images = [Image.open(io.BytesIO(base64.b64decode(t["source"].split(",")[1])))
              for t in model["textures"]]
    assert [image.size for image in images] == [(256, 256), (128, 128)]
    atlas = Image.new("RGBA", (384, 256))
    atlas.paste(images[0], (0, 0))
    atlas.paste(images[1], (256, 0))
    groups = {g["uuid"]: g for g in model["groups"]}
    elements = {e["uuid"]: e for e in model["elements"]}
    bones = []
    indices = {}

    def visit(node, parent):
        bone = groups.pop(node["uuid"])
        index = len(bones)
        indices[node["uuid"]] = index
        quads = []
        bones.append(dict(name=bone["name"], parent=parent, pivot=bone["origin"],
                          rotation=bone["rotation"], faces=quads))
        for child in node["children"]:
            if isinstance(child, str):
                quads.extend(faces(elements.pop(child), atlas))
            else:
                visit(child, index)

    for node in model["outliner"]:
        visit(node, -1)
    assert not groups and not elements
    clips = {}
    for a in model["animations"]:
        name = a["name"].removeprefix("animation.cain.")
        assert name not in clips
        tracks = []
        for group, animator in a["animators"].items():
            for channel in ("rotation", "position"):
                keys = []
                for frame in animator["keyframes"]:
                    assert frame["channel"] in ("rotation", "position") and frame["interpolation"] == "linear"
                    if frame["channel"] == channel:
                        point, = frame["data_points"]
                        keys.extend([frame["time"], *(float(point[k]) for k in "xyz")])
                if keys:
                    tracks.append(dict(offset=indices[group]*6 + (3 if channel == "position" else 0), keys=keys))
        clips[name] = dict(seconds=a["length"], loop=a["loop"] == "loop", tracks=tracks)
    assert next(a for a in model["animations"] if a["name"].endswith(".attack"))["markers"][0]["time"] == .3
    folder = ASSETS / "cain"
    folder.mkdir(exist_ok=True)
    for file, data in (("rig", bones), ("motion", clips)):
        with (folder / (file + ".json")).open("w", encoding="utf8", newline="\n") as out:
            json.dump(data, out, separators=(",", ":"), allow_nan=False)
            out.write("\n")
    atlas.save(ASSETS / "textures/entity/cain/cain.png")
    print(len(bones), "bones,", sum(len(b["faces"]) for b in bones), "quads,", len(clips), "clips")


if __name__ == "__main__":
    main()
