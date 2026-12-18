"""The Starved's rig, read from the mod's own geo: forward kinematics, limb IK and an offline preview renderer.

Everything is computed in Blockbench space (x mirrored from the geo file). Values handed to and returned from this
module are always in the animation file's convention: rotation [x, y, z] degrees, position [x, y, z] pixels, as
GeckoLib adds them over the bone's rest rotation. Signs, as seen on the creature: rotation x + pitches a bone's far end
down (nose down for the head), position y + is up, position z + is backwards. The rig's left_ side is the creature's left.
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/merlins_inferno'
GEO = ASSETS / 'geo/starved.geo.json'
TEXTURE = ASSETS / 'textures/entity/starved/starved.png'

_geo = json.loads(GEO.read_text())['minecraft:geometry'][0]
BONES = {b['name']: b for b in _geo['bones']}
ORDER = [b['name'] for b in _geo['bones']]
PARENT = {n: b.get('parent') for n, b in BONES.items()}
PIVOT = {n: np.array(b['pivot'], float) * [-1, 1, 1] for n, b in BONES.items()}
REST = {n: np.array(b.get('rotation', [0, 0, 0]), float) for n, b in BONES.items()}
CHILDREN = {n: [c for c in ORDER if PARENT[c] == n] for n in ORDER}


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def matrix(anim_deg):
    """Rotation matrix (Blockbench space) of an animation-file euler triple, ZYX as GeckoLib applies it."""
    x, y, z = np.radians(anim_deg) * [-1, -1, 1]
    return rz(z) @ ry(y) @ rx(x)


def euler(r):
    """Inverse of matrix(): animation-file degrees."""
    y = math.asin(float(np.clip(-r[2, 0], -1, 1)))
    x = math.atan2(r[2, 1], r[2, 2])
    z = math.atan2(r[1, 0], r[0, 0])
    return np.degrees([-x, -y, z])


def local(name, rot=(0, 0, 0), pos=(0, 0, 0)):
    m = np.eye(4)
    r = matrix(REST[name] + np.asarray(rot, float))
    p = PIVOT[name]
    m[:3, :3] = r
    m[:3, 3] = p + np.asarray(pos, float) * [-1, 1, 1] - r @ p
    return m


def world(pose):
    """pose: {bone: {'rotation': [..], 'position': [..]}} -> {bone: 4x4 world matrix}."""
    out = {}
    for n in ORDER:
        p = pose.get(n, {})
        m = local(n, p.get('rotation', (0, 0, 0)), p.get('position', (0, 0, 0)))
        out[n] = m if PARENT[n] is None else out[PARENT[n]] @ m
    return out


def point(mats, bone, p):
    """A point given in rest (geo, unmirrored) coordinates of `bone`, carried by the pose."""
    q = np.asarray(p, float) * [-1, 1, 1]
    m = mats[bone]
    return (m[:3, :3] @ q + m[:3, 3]) * [-1, 1, 1]


def joint(mats, bone):
    """Where a bone's pivot is, in geo coordinates."""
    return point(mats, bone, PIVOT[bone] * [-1, 1, 1])


def rotation_for(mats, bone, desired_world, pose):
    """Animation rotation that gives `bone` the world rotation `desired_world` (Blockbench-space 3x3)."""
    parent = mats[PARENT[bone]][:3, :3]
    want = parent.T @ desired_world
    total = euler(want)
    return total - REST[bone]


# ------------------------------------------------------------------------------------------- geometry

def cubes():
    """Every cube as (bone, 8 corners in Blockbench space at rest, per-face uv, face list)."""
    out = []
    for n in ORDER:
        for c in BONES[n].get('cubes', []):
            o, s = np.array(c['origin'], float), np.array(c['size'], float)
            infl = c.get('inflate', 0)
            lo = np.array([-(o[0] + s[0]), o[1], o[2]]) - infl
            hi = np.array([-o[0], o[1] + s[1], o[2] + s[2]]) + infl
            corners = np.array([[x, y, z] for z in (lo[2], hi[2]) for y in (lo[1], hi[1]) for x in (lo[0], hi[0])])
            if 'rotation' in c:
                piv = np.array(c.get('pivot', [0, 0, 0]), float) * [-1, 1, 1]
                r = matrix(c['rotation'])
                corners = (corners - piv) @ r.T + piv
            out.append((n, corners, c.get('uv', {})))
    return out


CUBES = cubes()
# corner index = x + 2y + 4z (0 = low). Faces as seen from outside, in Blockbench's naming (geo x mirrored).
FACE = {'north': (3, 2, 0, 1), 'south': (6, 7, 5, 4), 'east': (2, 6, 4, 0), 'west': (7, 3, 1, 5),
        'up': (7, 6, 2, 3), 'down': (1, 0, 4, 5)}
FACE_GEO = {'north': 'north', 'south': 'south', 'east': 'west', 'west': 'east', 'up': 'up', 'down': 'down'}


def lowest(mats, bones):
    """Lowest y reached by the cubes of the given bones."""
    y = math.inf
    for n, corners, _ in CUBES:
        if n in bones:
            m = mats[n]
            y = min(y, float((corners @ m[:3, :3].T + m[:3, 3])[:, 1].min()))
    return y


def extent(mats, bones):
    """Lowest corner, in geo coordinates, of the given bones' cubes."""
    best = None
    for n, corners, _ in CUBES:
        if n in bones:
            m = mats[n]
            w = corners @ m[:3, :3].T + m[:3, 3]
            i = w[:, 1].argmin()
            if best is None or w[i, 1] < best[1]:
                best = w[i] * [-1, 1, 1]
    return best


# ------------------------------------------------------------------------------------------- render

_atlas = None


def render(pose, yaw=-35, pitch=14, size=(480, 360), scale=6.0, center=(0, 14, 6), ground_shift=(0, 0)):
    """Orthographic textured preview. yaw 0 looks at the creature's face; -90 its left flank."""
    global _atlas
    if _atlas is None:
        _atlas = np.array(Image.open(TEXTURE).convert('RGBA'))
    tw, th = _geo['description']['texture_width'], _geo['description']['texture_height']
    ah, aw = _atlas.shape[:2]
    W, H = size
    img = np.zeros((H, W, 3), np.uint8)
    img[:] = (104, 112, 120)
    zbuf = np.full((H, W), -1e9)
    a, b = math.radians(yaw), math.radians(pitch)
    # Camera looks from the front (-z, geo) rotated by yaw about y, raised by pitch.
    view = rx(-b) @ ry(-a)
    mats = world(pose)
    cen = np.array(center, float) * [-1, 1, 1]

    def project(v):
        q = (v - cen) @ view.T
        return np.column_stack([W / 2 + q[:, 0] * scale, H * .62 - q[:, 1] * scale, -q[:, 2]])

    # Ground grid.
    from PIL import ImageDraw
    canvas = Image.fromarray(img)
    d = ImageDraw.Draw(canvas)
    gx, gz = ground_shift
    for i in range(-48, 49, 8):
        for p0, p1 in (((i + gx, 0, -48), (i + gx, 0, 64)), ((-48, 0, i + gz), (48, 0, i + gz))):
            pp = project(np.array([p0, p1], float) * [-1, 1, 1])
            d.line([tuple(pp[0, :2]), tuple(pp[1, :2])], fill=(92, 100, 108))
    img = np.array(canvas)
    light = np.array([.4, .8, -.45])
    light /= np.linalg.norm(light)
    toward = view.T @ np.array([0, 0, -1.0])
    for n, corners, uv in CUBES:
        m = mats[n]
        w = corners @ m[:3, :3].T + m[:3, 3]
        pts = project(w)
        for face, ids in FACE.items():
            f = uv.get(FACE_GEO[face])
            if not f:
                continue
            q = w[list(ids)]
            normal = np.cross(q[1] - q[0], q[3] - q[0])
            ln = np.linalg.norm(normal)
            if ln < 1e-9:
                continue
            normal /= ln
            if normal @ toward > 0:
                continue
            u0, v0 = f['uv']
            us, vs = f['uv_size']
            tex = np.array([[u0, v0], [u0 + us, v0], [u0 + us, v0 + vs], [u0, v0 + vs]], float)
            shade = .55 + .45 * max(0., float(normal @ light))
            p = pts[list(ids)]
            for tri in ((0, 1, 2), (0, 2, 3)):
                P, T = p[list(tri)], tex[list(tri)]
                x0, x1 = max(0, int(P[:, 0].min())), min(W - 1, int(P[:, 0].max()) + 1)
                y0, y1 = max(0, int(P[:, 1].min())), min(H - 1, int(P[:, 1].max()) + 1)
                if x1 < x0 or y1 < y0:
                    continue
                det = (P[1, 1] - P[2, 1]) * (P[0, 0] - P[2, 0]) + (P[2, 0] - P[1, 0]) * (P[0, 1] - P[2, 1])
                if abs(det) < 1e-9:
                    continue
                ys, xs = np.mgrid[y0:y1 + 1, x0:x1 + 1]
                xs, ys = xs + .5, ys + .5
                l0 = ((P[1, 1] - P[2, 1]) * (xs - P[2, 0]) + (P[2, 0] - P[1, 0]) * (ys - P[2, 1])) / det
                l1 = ((P[2, 1] - P[0, 1]) * (xs - P[2, 0]) + (P[0, 0] - P[2, 0]) * (ys - P[2, 1])) / det
                l2 = 1 - l0 - l1
                inside = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
                if not inside.any():
                    continue
                z = l0 * P[0, 2] + l1 * P[1, 2] + l2 * P[2, 2]
                tu = l0 * T[0, 0] + l1 * T[1, 0] + l2 * T[2, 0]
                tv = l0 * T[0, 1] + l1 * T[1, 1] + l2 * T[2, 1]
                iu = np.clip((tu / tw * aw).astype(int), 0, aw - 1)
                iv = np.clip((tv / th * ah).astype(int), 0, ah - 1)
                col = _atlas[iv, iu]
                yy, xx = (ys - .5).astype(int), (xs - .5).astype(int)
                ok = inside & (col[..., 3] > 8) & (z > zbuf[yy, xx])
                zbuf[yy[ok], xx[ok]] = z[ok]
                img[yy[ok], xx[ok]] = np.clip(col[..., :3][ok] * shade + 18, 0, 255)
    return Image.fromarray(img)
