# Generic orthographic reference renderer. No authored Hyde geometry or texture.

import math

import numpy as np

from PIL import Image

def matrix_rotation(deg):
    x, y, z = np.radians(deg)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])

def transform(pivot, rotation, position=(0, 0, 0), scale=(1, 1, 1)):
    m = np.eye(4)
    m[:3, :3] = matrix_rotation(rotation) @ np.diag(scale)
    m[:3, 3] = np.array(pivot) + position - m[:3, :3] @ np.array(pivot)
    return m

def render(geometry, texture_image, yaw=-34, pitch=17, pose=None, size=(700, 520), fixed_scale=None, fixed_center=None):
    """Orthographic textured rasterizer for offline geometry review, not a game renderer."""
    width, height = size
    canvas = np.zeros((height, width, 3), dtype=np.uint8)
    # Quiet blue-gray studio background.
    for y in range(height):
        canvas[y, :] = (28 + y * 9 // height, 32 + y * 10 // height, 39 + y * 11 // height)
    zbuffer = np.full((height, width), -1e9)
    pose = pose or {}
    bones = geometry["minecraft:geometry"][0]["bones"]
    mats, faces = {}, []
    # Camera pitch is applied after model yaw, so positive pitch always shows the back.
    view = matrix_rotation((pitch, 0, 0)) @ matrix_rotation((0, yaw, 0))
    idx = {"north": (0, 1, 2, 3), "south": (5, 4, 7, 6), "west": (4, 0, 3, 7), "east": (1, 5, 6, 2), "up": (3, 2, 6, 7), "down": (4, 5, 1, 0)}
    for b in bones:
        pp = pose.get(b["name"], {})
        rot = np.array(b.get("rotation", [0, 0, 0])) + pp.get("rotation", [0, 0, 0])
        m = transform(b.get("pivot", (0, 0, 0)), rot, pp.get("position", [0, 0, 0]), pp.get("scale", [1, 1, 1]))
        m = mats.get(b.get("parent"), np.eye(4)) @ m
        mats[b["name"]] = m
        for c in b.get("cubes", []):
            x, y, z = c["origin"]
            dx, dy, dz = c["size"]
            points = np.array([(x, y, z, 1), (x + dx, y, z, 1), (x + dx, y + dy, z, 1), (x, y + dy, z, 1), (x, y, z + dz, 1), (x + dx, y, z + dz, 1), (x + dx, y + dy, z + dz, 1), (x, y + dy, z + dz, 1)])
            cm = transform(c.get("pivot", [0, 0, 0]), c.get("rotation", [0, 0, 0]))
            points = ((m @ cm @ points.T).T[:, :3]) @ view.T
            for face, indices in idx.items():
                uv = c.get("uv", {})
                if not isinstance(uv, dict) or face not in uv:
                    continue
                verts = points[list(indices)]
                normal = np.cross(verts[1] - verts[0], verts[2] - verts[0])
                norm = np.linalg.norm(normal)
                if norm == 0:
                    continue
                normal /= norm
                light = .78 + .22 * abs(float(normal @ np.array([-.3, .7, .64])))
                faces.append((verts, uv[face], light))
    allverts = np.concatenate([f[0] for f in faces])
    lo, hi = allverts.min(axis=0), allverts.max(axis=0)
    scale = fixed_scale or min((width - 75) / max(1, hi[0] - lo[0]), (height - 80) / max(1, hi[1] - lo[1]))
    center = (lo + hi) * .5 if fixed_center is None else np.array(fixed_center) @ view.T
    tex = np.array(texture_image.convert("RGBA"))
    for verts, uv, light in faces:
        screen = np.empty_like(verts)
        screen[:, 0] = (verts[:, 0] - center[0]) * scale + width / 2
        screen[:, 1] = -(verts[:, 1] - center[1]) * scale + height / 2
        screen[:, 2] = verts[:, 2]
        u, v = uv["uv"]
        du, dv = uv["uv_size"]
        uvs = np.array([[u, v + dv], [u + du, v + dv], [u + du, v], [u, v]])
        for tri in [(0, 1, 2), (0, 2, 3)]:
            pts, tuv = screen[list(tri)], uvs[list(tri)]
            x0, x1 = max(0, int(pts[:, 0].min())), min(width - 1, math.ceil(pts[:, 0].max()))
            y0, y1 = max(0, int(pts[:, 1].min())), min(height - 1, math.ceil(pts[:, 1].max()))
            if x1 < x0 or y1 < y0:
                continue
            yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1]
            denom = (pts[1, 1] - pts[2, 1]) * (pts[0, 0] - pts[2, 0]) + (pts[2, 0] - pts[1, 0]) * (pts[0, 1] - pts[2, 1])
            if abs(denom) < 1e-7:
                continue
            a = ((pts[1, 1] - pts[2, 1]) * (xx - pts[2, 0]) + (pts[2, 0] - pts[1, 0]) * (yy - pts[2, 1])) / denom
            b = ((pts[2, 1] - pts[0, 1]) * (xx - pts[2, 0]) + (pts[0, 0] - pts[2, 0]) * (yy - pts[2, 1])) / denom
            cc = 1 - a - b
            depth = a * pts[0, 2] + b * pts[1, 2] + cc * pts[2, 2]
            mask = (a >= -.001) & (b >= -.001) & (cc >= -.001) & (depth > zbuffer[y0:y1 + 1, x0:x1 + 1])
            uu = np.clip((a * tuv[0, 0] + b * tuv[1, 0] + cc * tuv[2, 0]).astype(int), 0, tex.shape[1] - 1)
            vv = np.clip((a * tuv[0, 1] + b * tuv[1, 1] + cc * tuv[2, 1]).astype(int), 0, tex.shape[0] - 1)
            pixels = tex[vv, uu]
            mask &= pixels[:, :, 3] > 128
            canvas[y0:y1 + 1, x0:x1 + 1][mask] = np.clip(pixels[:, :, :3][mask] * light, 0, 255).astype(np.uint8)
            zbuffer[y0:y1 + 1, x0:x1 + 1][mask] = depth[mask]
    return Image.fromarray(canvas)
