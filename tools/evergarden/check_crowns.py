"""Audits the Emerald Grove's tree templates: stray leaves, floating foliage, pits inside the crowns.

  python tools/evergarden/check_crowns.py

Exit code 1 if any template has a leaf hanging on one face or less, foliage not joined to its tree, or more than
2% of its crown volume in enclosed pits."""
import glob, os, sys
import numpy as np
from scipy import ndimage

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import grove_templates as G


def load(path):
    r = G.read_nbt(path)
    W, H, L = G.val(r, 'size').v
    names = [G.val(t, 'Name') for t in G.val(r, 'palette').v]
    g = np.zeros((H, L, W), np.int16)
    for b in G.val(r, 'blocks').v:
        x, y, z = G.val(b, 'pos').v
        g[y, z, x] = G.val(b, 'state') + 1
    leaf_ids = [i + 1 for i, n in enumerate(names) if 'leaves' in n]
    return g, np.isin(g, leaf_ids)


bad = False
root = os.path.join(G.OUT, '*', '*.nbt')
for path in sorted(p for p in glob.glob(root) if os.sep + 'ruins' + os.sep not in p):
    g, leaf = load(path)
    solid = g != 0
    stray = int((leaf & (G._neighbours(solid) <= 1)).sum())
    labels, _ = ndimage.label(solid, structure=np.ones((3, 3, 3)))
    wood = solid & ~leaf
    floating = int((leaf & ~np.isin(labels, np.unique(labels[wood]))).sum())
    filled = ndimage.binary_fill_holes(solid)
    pits = int((filled & ~solid).sum())
    share = pits / max(1, int(leaf.sum()))
    ok = stray == 0 and floating == 0 and share <= 0.02
    bad |= not ok
    print('%-14s leaves %6d  stray %4d  floating %4d  pits %5d (%.1f%%)  %s'
          % (os.path.relpath(path, G.OUT)[:-4], int(leaf.sum()), stray, floating, pits, 100 * share, 'ok' if ok else 'FAIL'))
sys.exit(1 if bad else 0)
