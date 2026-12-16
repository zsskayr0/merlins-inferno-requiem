"""One self-contained HTML page that plays every Hyde clip on the real model. Run from the repository root.

    python scripts/hyde/life_viewer.py            # docs/hyde/model/14_life/viewer.html
"""
import base64
import json
from pathlib import Path

import numpy as np

import basalt_motion as rig
import preview_saddle as view
from preview_saddle import cube_faces

FOLDER = Path('docs/hyde/model/14_life')
PAGE = Path(__file__).with_name('life_viewer.html')
COATS = {'Basalto': 'hyde', 'Quartzo': 'quartz', 'Carmita': 'carmite'}


def model():
    names = [b['name'] for b in view.GEOMETRY['bones']]
    bones, points, uvs, owner = [], [], [], []
    size = view.GEOMETRY['description']
    size = np.array([size['texture_width'], size['texture_height']], float)
    for i, bone in enumerate(view.GEOMETRY['bones']):
        bones.append([bone['name'], names.index(bone['parent']) if 'parent' in bone else -1,
                      (np.array(bone['pivot']) * view.SHIFT).tolist(), bone.get('rotation', [0, 0, 0])])
        for cube in bone.get('cubes', []):
            for _, verts, uv in cube_faces(cube, np.eye(4)):
                points += np.round(verts, 4).ravel().tolist()
                uvs += np.round(uv / size, 6).ravel().tolist()
                owner.append(i)
    return dict(bones=bones, points=points, uvs=uvs, owner=owner)


def tracks(clip):
    """bone -> channel -> [times, values]; numbers trimmed to what the eye can tell."""
    out = {}
    for bone, channels in clip['bones'].items():
        for channel, track in channels.items():
            keys = track if isinstance(track, dict) else {'0': track}
            times = sorted(keys, key=float)
            values = [round(v, 2) for t in times for v in keys[t]]
            if any(values) or channel == 'rotation':
                out.setdefault(bone, {})[channel[0]] = [[round(float(t), 3) for t in times], values]
    return out


def speeds(clips):
    """How fast the floor runs under each gait, in pixels a second."""
    out = {}
    for name in clips:
        gait = name.split('_')[0] if name.split('_')[-1] in ('fluid', 'heavy', 'loose', 'prowl', 'sniff', 'limp') else name
        if gait in rig.gaits:
            out[name] = round(rig.gaits[gait][2] / rig.gaits[gait][0], 2)
    return out


def picture(path):
    return 'data:image/png;base64,' + base64.b64encode(path.read_bytes()).decode()


if __name__ == '__main__':
    library = json.loads((FOLDER / 'hyde.animation.json').read_bytes())['animations']
    info = json.loads((FOLDER / 'clips.json').read_bytes())
    data = dict(model=model(), info=info, speeds=speeds(info),
                clips={n[15:]: dict(s=c['animation_length'], l=c['loop'] is True, b=tracks(c)) for n, c in library.items()},
                coats={label: [picture(view.COATS / f'{f}.png'), picture(view.COATS / f'{f}_glowmask.png')] for label, f in COATS.items()})
    page = PAGE.read_text(encoding='utf8').replace('/*DATA*/null', json.dumps(data, separators=(',', ':'), ensure_ascii=False))
    (FOLDER / 'viewer.html').write_text(page, encoding='utf8', newline='\n')
    print(f'{len(page) / 1e6:.1f} MB, {len(data["clips"])} clips')
