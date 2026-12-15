"""Read-only Book of Dragons evidence. Creates reference captures, never Hyde geometry.

Reads decoded Fauna records and reconstructed BBModels; reproduces only rest FK,
not Fauna's membrane subdivision, physics, animation controllers or genetic layers.
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from reference_renderer import matrix_rotation, transform

ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(r"D:\WorkspaceLocal\Minecraft Mods\src\Models\book_of_dragons")
OUTPUT = ROOT / "docs/hyde/concept/03a/references"


def faces_in_rest(data, rig):
    bones = rig["rig"]["bones"]
    matrices = []
    for b in bones:
        pivot = [b["pivotX"], b["pivotY"], b["pivotZ"]]
        angles = np.degrees([b["restX"], b["restY"], b["restZ"]])
        local = transform(pivot, angles)
        matrices.append(local if b["parent"] < 0 else matrices[b["parent"]] @ local)
    faces = []
    for index, c in enumerate(data["cubes"]):
        owner = bones[c["bone"]]["name"]
        points = []
        for corner in c["corners"]:
            p = np.array([a * 16 for a in corner["point"]] + [1])
            points.append((matrices[corner["follow"]] @ p)[:3])
        corner_indices = data["model"]["cubeCorner"][index * 8:index * 8 + 8]
        for f in c["faces"]:
            if not f["drawn"]:
                continue
            polygon = np.array([points[corner_indices.index(k)] for k in f["corners"]])
            faces.append((owner, index, polygon))
    return faces


def render(faces, yaw=-140, pitch=15, size=(650, 490)):
    width, height = size
    camera = matrix_rotation((pitch, 0, 0)) @ matrix_rotation((0, yaw, 0))
    projected = [(owner, index, points @ camera.T) for owner, index, points in faces]
    allpoints = np.concatenate([p for _, _, p in projected])
    lo, hi = allpoints.min(axis=0), allpoints.max(axis=0)
    center = (lo + hi) / 2
    scale = min((width - 60) / max(1, hi[0] - lo[0]), (height - 80) / max(1, hi[1] - lo[1]))
    canvas = np.zeros((height, width, 3), dtype=np.uint8)
    canvas[:] = (39, 43, 48)
    depths = np.full((height, width), -1e9)
    for owner, index, verts in projected:
        normal = np.cross(verts[1] - verts[0], verts[2] - verts[0])
        nlen = np.linalg.norm(normal)
        if nlen < 1e-8:
            continue
        normal /= nlen
        shade = .6 + .4 * abs(float(normal @ np.array([-.3, .65, .70])))
        color = np.array([191, 182, 163]) * shade
        if "jaw" in owner.lower():
            color *= .85
        screen = np.empty_like(verts)
        screen[:, 0] = (verts[:, 0] - center[0]) * scale + width / 2
        screen[:, 1] = -(verts[:, 1] - center[1]) * scale + height / 2
        screen[:, 2] = verts[:, 2]
        for indices in [(0, 1, 2), (0, 2, 3)]:
            pts = screen[list(indices)]
            xmin, xmax = max(0, int(pts[:, 0].min())), min(width - 1, math.ceil(pts[:, 0].max()))
            ymin, ymax = max(0, int(pts[:, 1].min())), min(height - 1, math.ceil(pts[:, 1].max()))
            if xmax < xmin or ymax < ymin:
                continue
            yy, xx = np.mgrid[ymin:ymax + 1, xmin:xmax + 1]
            den = (pts[1, 1] - pts[2, 1]) * (pts[0, 0] - pts[2, 0]) + (pts[2, 0] - pts[1, 0]) * (pts[0, 1] - pts[2, 1])
            if abs(den) < 1e-8:
                continue
            a = ((pts[1, 1] - pts[2, 1]) * (xx - pts[2, 0]) + (pts[2, 0] - pts[1, 0]) * (yy - pts[2, 1])) / den
            b = ((pts[2, 1] - pts[0, 1]) * (xx - pts[2, 0]) + (pts[0, 0] - pts[2, 0]) * (yy - pts[2, 1])) / den
            c = 1 - a - b
            depth = a * pts[0, 2] + b * pts[1, 2] + c * pts[2, 2]
            mask = (a >= -.001) & (b >= -.001) & (c >= -.001) & (depth > depths[ymin:ymax + 1, xmin:xmax + 1])
            canvas[ymin:ymax + 1, xmin:xmax + 1][mask] = color.astype(np.uint8)
            depths[ymin:ymax + 1, xmin:xmax + 1][mask] = depth[mask]
    return Image.fromarray(canvas)


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    summary = []
    for name in ["nightfury", "gronckle"]:
        path = SOURCE / "originais/decodificado/dragons"
        data = json.loads((path / (name + ".fmdl.json")).read_text())
        rig = json.loads((path / (name + ".frig.json")).read_text())
        bb = json.loads((SOURCE / "mobs/dragons" / (name + ".bbmodel")).read_text())
        bones = rig["rig"]["bones"]
        allfaces = faces_in_rest(data, rig)
        profile_indices = {p["cube"] for p in data["model"]["profiles"]}
        body = [f for f in allfaces if "wing" not in f[0].lower() and "_tf_" not in f[0].lower() and f[1] not in profile_indices]
        torso = [f for f in body if not f[0].lower().startswith("tail")]
        descendants = {b["index"] for b in bones if b["name"] == "head0"}
        for b in bones:
            if b["parent"] in descendants:
                descendants.add(b["index"])
        head_names = {bones[i]["name"] for i in descendants}
        head = [f for f in allfaces if f[0] in head_names]
        configurations = [(torso, -140, 15, "Body / wings and tail hidden for this crop"),
                          (body, -90, 0, "Profile / source segmented tail retained"),
                          (head, -140, 12, "Head / darker jaw marks articulation"),
                          (allfaces, 180, 75, "Full rest geometry / membrane dynamics NOT simulated")]
        sheet = Image.new("RGB", (1300, 1040), (39, 43, 48))
        for i, (faces, yaw, pitch, label) in enumerate(configurations):
            panel = render(faces, yaw, pitch)
            ImageDraw.Draw(panel).text((15, 15), label, fill=(236, 228, 207))
            sheet.paste(panel, (i % 2 * 650, i // 2 * 510))
        ImageDraw.Draw(sheet).text((15, 1015), name + " / REFERENCE ONLY / rest FK from decoded Fauna corners; opaque neutral material, independent framing", fill=(213, 207, 195))
        sheet.save(OUTPUT / (name + "-construction.png"))
        stats = {"name": name, "fmdl": "originais/core/fauna/dragons/" + name + ".fmdl", "frig": "originais/core/fauna/dragons/" + name + ".frig",
                 "bbmodel": "mobs/dragons/" + name + ".bbmodel", "bones": len(bones), "compiled_pieces": len(data["cubes"]), "bb_meshes": len(bb["elements"]),
                 "texture_units": [data["model"]["textureWidth"], data["model"]["textureHeight"]],
                 "membrane_profiles": len(data["model"]["profiles"]), "multibone_pieces": sum(len({p["follow"] for p in c["corners"]}) > 1 for c in data["cubes"]),
                 "clip_count": len(rig["clips"]), "indefinite_clips": [c["name"] for c in rig["clips"] if c["length"] is None],
                 "hierarchy": [{k: b[k] for k in ["index", "name", "parent", "pivotX", "pivotY", "pivotZ", "restX", "restY", "restZ"]} for b in bones]}
        (OUTPUT / (name + "-structure.json")).write_text(json.dumps(stats, indent=2) + "\n", encoding="utf-8")
        summary.append({k: stats[k] for k in ["name", "bones", "compiled_pieces", "bb_meshes", "membrane_profiles", "multibone_pieces", "clip_count", "texture_units"]})
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
