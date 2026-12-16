"""Closed eyes for each coat: the eye, red rim included, covered with the skin of the brow above it."""
from pathlib import Path
import numpy as np
from PIL import Image

COATS = Path(__file__).parents[2] / 'src/main/resources/assets/merlins_inferno/textures/entity/hyde'


def read(name):
    return np.array(Image.open(COATS / f'{name}.png').convert('RGBA')).astype(float)


# The three coats share the layout, and only on basalt is the eye the one red thing on the head.
basalt, glow = read('hyde'), read('hyde_glowmask')[..., 3] > 0
ys, xs = np.nonzero(glow)
eye = np.zeros(glow.shape, bool)
box = np.s_[ys.min() - 3:ys.max() + 4, xs.min() - 3:xs.max() + 4]
eye[box] = ((basalt[..., 0] - basalt[..., 1] > 40) & (basalt[..., 3] > 0))[box]
eye |= glow

for coat in ('hyde', 'quartz', 'carmite'):
    skin = read(coat)
    lid = np.zeros(skin.shape, np.uint8)
    for x in np.unique(np.nonzero(eye)[1]):
        rows = np.nonzero(eye[:, x])[0]
        over = skin[rows[0] - 6:rows[0], x]
        over = over[over[:, 3] > 0][:, :3]
        brow = over[np.argmax(over.sum(1))]
        for i, y in enumerate(rows):
            # Rounded over the eyeball, closing on a dark line.
            lid[y, x, :3] = brow * (.3 if y == rows[-1] else (.68, .8, .66, .56)[min(i, 3)])
            lid[y, x, 3] = 255
    Image.fromarray(lid).save(COATS / f'{coat}_lids.png', optimize=True)
