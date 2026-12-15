"""Evidence for art review, using actual local reference assets, without generating Hyde assets.

python scripts/hyde/study_reference_assets.py

Reports go to docs/hyde/reboot/references. Third-party pixels are review evidence only,
never an input to any runtime asset pipeline.
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

import numpy as np
from PIL import Image, ImageDraw

from reference_renderer import render

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "docs/hyde/reboot/references"
BLOODBORNE = Path(r"D:\WorkspaceLocal\Minecraft Mods\src\Models\Bloodborne\mobs")
MOD = ROOT / "src/main/resources/assets/merlins_inferno"
JAR = BLOODBORNE.parent / "BloodborneInMinecraft-Alpha3.0.jar"


def box_uv(offset, size):
    u, v = offset
    x, y, z = size
    return {"east": {"uv": [u, v + z], "uv_size": [z, y]},
            "north": {"uv": [u + z, v + z], "uv_size": [x, y]},
            "west": {"uv": [u + z + x, v + z], "uv_size": [z, y]},
            "south": {"uv": [u + z + x + z, v + z], "uv_size": [x, y]},
            "up": {"uv": [u + z, v], "uv_size": [x, z]},
            "down": {"uv": [u + z + x, v], "uv_size": [x, z]}}


def load_bbmodel(path):
    data = json.loads(path.read_text(encoding="utf-8"))
    groups = {g["uuid"]: g for g in data["groups"]}
    elements = {e["uuid"]: e for e in data["elements"]}
    bones, indices = [], {e["uuid"]: i for i, e in enumerate(data["elements"])}
    observations = []

    def walk(node, parent=None):
        if isinstance(node, str):
            return
        g = groups[node["uuid"]]
        # Keep original names; source models have unique group names in this sample.
        b = {"name": g["name"], "pivot": g.get("origin", [0, 0, 0]), "rotation": g.get("rotation", [0, 0, 0]), "cubes": []}
        if parent:
            b["parent"] = parent
        bones.append(b)
        for child in node.get("children", []):
            if isinstance(child, dict):
                walk(child, b["name"])
                continue
            if child not in elements or "from" not in elements[child]:
                continue
            e = elements[child]
            dims = [z - a for a, z in zip(e["from"], e["to"])]
            c = {"origin": e["from"], "size": dims, "pivot": e.get("origin", [0, 0, 0]), "rotation": e.get("rotation", [0, 0, 0])}
            c["uv"] = box_uv(e.get("uv_offset", [0, 0]), dims) if e.get("box_uv", True) else {face: {"uv": f["uv"][:2], "uv_size": [f["uv"][2] - f["uv"][0], f["uv"][3] - f["uv"][1]]} for face, f in e["faces"].items()}
            b["cubes"].append(c)
            observations.append({"index": indices[child], "name": e["name"], "bone": b["name"], "size": [round(x, 5) for x in dims], "rotation": c["rotation"], "origin": c["origin"], "uv_offset": e.get("uv_offset"), "volume": round(float(np.prod(dims)), 5)})
    for node in data["outliner"]:
        walk(node)
    return {"minecraft:geometry": [{"bones": bones}]}, data, sorted(observations, key=lambda o: o["index"])


def load_geo(path=None, value=None):
    data = value if value is not None else json.loads(path.read_text(encoding="utf-8"))
    observations = []
    for bi, b in enumerate(data["minecraft:geometry"][0]["bones"]):
        for ci, c in enumerate(b.get("cubes", [])):
            if isinstance(c.get("uv"), list):
                c["uv"] = box_uv(c["uv"], c["size"])
            observations.append({"index": f"bones[{bi}].cubes[{ci}]", "name": b["name"], "bone": b["name"], "size": c["size"], "rotation": c.get("rotation", [0, 0, 0]), "origin": c["origin"], "volume": float(np.prod(c["size"]))})
    return data, observations


def gecko_coordinates(geometry, texture_size):
    """Match GeckoLib 4 BakedModelFactory handedness, preserving source pivot hierarchy.

    Its constructBone/constructCube reflect X and invert rotation X/Y. RenderUtil
    composes Z, Y, X rotations. The renderer uses the same order. UV values are
    model texture units, not necessarily PNG pixel units.
    """
    result = json.loads(json.dumps(geometry))
    desc = result["minecraft:geometry"][0]["description"]
    factor = [texture_size[0] / desc["texture_width"], texture_size[1] / desc["texture_height"]]
    for b in result["minecraft:geometry"][0]["bones"]:
        if "pivot" in b:
            b["pivot"][0] *= -1
        if "rotation" in b:
            b["rotation"] = [-b["rotation"][0], -b["rotation"][1], b["rotation"][2]]
        for c in b.get("cubes", []):
            c["origin"][0] = -(c["origin"][0] + c["size"][0])
            if "pivot" in c:
                c["pivot"][0] *= -1
            if "rotation" in c:
                c["rotation"] = [-c["rotation"][0], -c["rotation"][1], c["rotation"][2]]
            for uv in c["uv"].values():
                uv["uv"] = [a * f for a, f in zip(uv["uv"], factor)]
                uv["uv_size"] = [a * f for a, f in zip(uv["uv_size"], factor)]
    return result


def head_only(geometry, roots):
    result = json.loads(json.dumps(geometry))
    descendants = set(roots)
    for b in result["minecraft:geometry"][0]["bones"]:
        if b.get("parent") in descendants:
            descendants.add(b["name"])
        if b["name"] not in descendants:
            b["cubes"] = []
    return result


def clay_geometry(geometry):
    result = json.loads(json.dumps(geometry))
    for b in result["minecraft:geometry"][0]["bones"]:
        # Opaque alpha-plane rectangles would misrepresent the underlying anatomy.
        b["cubes"] = [c for c in b.get("cubes", []) if all(s > 0 for s in c["size"])]
        for c in b.get("cubes", []):
            c["uv"] = {face: {"uv": [0, 0], "uv_size": [1, 1]} for face in ["north", "south", "east", "west", "up", "down"]}
    return result


def opaque_geometry(geometry):
    result = json.loads(json.dumps(geometry))
    for b in result["minecraft:geometry"][0]["bones"]:
        for c in b.get("cubes", []):
            c["uv"] = {face: {"uv": [0, 0], "uv_size": [1, 1]} for face in ["north", "south", "east", "west", "up", "down"]}
    return result


def label(panel, text):
    ImageDraw.Draw(panel).text((15, 15), text, fill=(238, 229, 212))
    return panel


def inspect_one(name, source, image_path, head_roots, anim_path, family):
    if family == "bloodborne":
        _, raw, bb_observations = load_bbmodel(source)
        with ZipFile(JAR) as jar:
            canonical_path = "assets/bloodborne/geo/" + name + ".geo.json"
            canonical_bytes = jar.read(canonical_path)
        geometry, observations = load_geo(value=json.loads(canonical_bytes))
    else:
        geometry, observations = load_geo(source)
        raw = None
    texture = Image.open(image_path).convert("RGBA")
    logical_resolution = [geometry["minecraft:geometry"][0]["description"][k] for k in ["texture_width", "texture_height"]]
    geometry = gecko_coordinates(geometry, texture.size)
    clay = Image.new("RGBA", (2, 2), (179, 172, 157, 255))
    sheet = Image.new("RGB", (1500, 1060), (28, 32, 39))
    gray = clay_geometry(geometry)
    configs = [(gray, clay, -140, 12, "SOLID VOLUMES / alpha planes hidden"),
               (geometry, texture, -140, 12, "TEXTURE + same geometry"),
               (geometry, texture, -90, 0, "PROFILE / source proportions"),
               (head_only(geometry, head_roots), texture, -140, 10, "HEAD / jaw and anatomical transitions"),
               (head_only(gray, head_roots), clay, -140, 10, "HEAD / solid geometry, no alpha planes"),
               (geometry, texture, 180, 0, "FRONT / shoulder-to-neck rhythm")]
    for i, (geo, tex, yaw, pitch, title) in enumerate(configs):
        panel = render(geo, tex, yaw=yaw, pitch=pitch, size=(500, 500))
        label(panel, title)
        sheet.paste(panel, (i % 3 * 500, i // 3 * 520))
    ImageDraw.Draw(sheet).text((15, 1035), family.upper() + " / " + name + " / canonical Geo + Gecko transform; independent crops; bind/rest pose, no game validation", fill=(205, 202, 191))
    sheet.save(OUTPUT / (name + "-study.png"))
    atlas = Image.new("RGB", (850, 850), (28, 32, 39))
    preview = texture.resize((768, 768), Image.Resampling.NEAREST)
    background = Image.new("RGBA", preview.size, (58, 58, 62, 255))
    background.alpha_composite(preview)
    atlas.paste(background.convert("RGB"), (40, 50))
    label(atlas, name + f" / native atlas {texture.width}x{texture.height} / nearest enlargement")
    atlas.save(OUTPUT / (name + "-atlas.png"))
    if name in ["scourge_beast", "cleric_beast", "giant_rat"]:
        alpha = texture.copy()
        alpha.paste((179, 172, 157), (0, 0, texture.width, texture.height))
        alpha.putalpha(texture.getchannel("A"))
        alpha_sheet = Image.new("RGB", (1500, 560), (28, 32, 39))
        panels = [(geometry, texture, "RGB + alpha / source material"),
                  (geometry, alpha, "NEUTRAL RGB / original alpha retained"),
                  (opaque_geometry(geometry), clay, "OPAQUE PLANES / not the animal silhouette")]
        for i, (g, t, title) in enumerate(panels):
            panel = render(g, t, yaw=-140, pitch=12, size=(500, 500))
            label(panel, title)
            alpha_sheet.paste(panel, (i * 500, 0))
        ImageDraw.Draw(alpha_sheet).text((15, 535), name + " / same framing: alpha cuts the planar rectangles into fur; raw opaque rectangles do not represent body mass", fill=(205, 202, 191))
        alpha_sheet.save(OUTPUT / (name + "-alpha-study.png"))

    bones = geometry["minecraft:geometry"][0]["bones"]
    cubes = [c for b in bones for c in b.get("cubes", [])]
    animations = json.loads(anim_path.read_text(encoding="utf-8")).get("animations", {}) if anim_path.exists() else {}
    animation_data = {}
    for an, a in animations.items():
        interesting = {}
        for bn, channels in a.get("bones", {}).items():
            if any(s in bn.lower() for s in ["jaw", "head", "neck", "torso", "body", "forearm", "front_leg", "back_leg"]):
                interesting[bn] = channels
        animation_data[an] = {"length": a.get("animation_length"), "loop": a.get("loop"), "keyframes_for_anatomy": interesting}
    stats = {"name": name, "family": family, "source": str(source), "source_sha256": hashlib.sha256(source.read_bytes()).hexdigest(), "texture": str(image_path), "texture_sha256": hashlib.sha256(image_path.read_bytes()).hexdigest(), "resolution": list(texture.size), "logical_uv_resolution": logical_resolution,
             "bones": len(bones), "cubes": len(cubes), "solid_cubes": sum(all(s > 0 for s in c["size"]) for c in cubes), "planes": sum(any(s == 0 for s in c["size"]) for c in cubes),
             "rotated_cubes": sum(any(c.get("rotation", [])) for c in cubes), "rotated_bones": sum(any(b.get("rotation", [])) for b in bones),
             "hierarchy": [{k: b[k] for k in ["name", "parent", "pivot", "rotation"] if k in b} for b in bones], "elements": observations,
             "animations": animation_data}
    if family == "bloodborne":
        stats["canonical_source"] = str(JAR) + "!/" + canonical_path
        stats["canonical_sha256"] = hashlib.sha256(canonical_bytes).hexdigest()
        stats["bbmodel_elements"] = bb_observations
    (OUTPUT / (name + "-measurements.json")).write_text(json.dumps(stats, indent=2) + "\n", encoding="utf-8")
    print(name, {k: stats[k] for k in ["bones", "cubes", "solid_cubes", "planes", "rotated_cubes", "rotated_bones", "resolution"]})
    return stats


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    stats = []
    for name, roots in [("maneater_boar", ["head"]), ("rabid_dog", ["head2"]), ("giant_rat", ["head_rotation"]), ("scourge_beast", ["head"]), ("cleric_beast", ["head"]), ("brick_troll", ["head"])]:
        folder = BLOODBORNE / name
        stats.append(inspect_one(name, folder / (name + ".bbmodel"), folder / (name + ".png"), roots, folder / (name + ".animation.json"), "bloodborne"))
    for name, roots in [("imp", ["cabeca"]), ("flesh_golem", ["Head"]), ("starved", ["neck"])]:
        stats.append(inspect_one(name, MOD / ("geo/" + name + ".geo.json"), MOD / ("textures/entity/" + name + "/" + name + ".png"), roots, MOD / ("animations/" + name + ".animation.json"), "merlins_inferno"))
    summary = [{k: s[k] for k in ["name", "family", "bones", "cubes", "solid_cubes", "planes", "rotated_cubes", "rotated_bones", "resolution"]} for s in stats]
    (OUTPUT / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
