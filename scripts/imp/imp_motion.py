"""The Imp's whole repertoire, authored as curves on its 11-bone rig. Run from the repository root.

    python scripts/imp/imp_motion.py                    # validate only
    python scripts/imp/imp_motion.py --publish          # write the mod's imp.animation.json and the V2 .bbmodel
    python scripts/imp/imp_motion.py --viewer PAGE.html # a self-contained page that plays every clip on the model

Conventions, all in the animation file's own terms (GeckoLib negates X and Y when it loads them):
  front is -Z. corpo/cabeca X+ pitches the front down, Y+ turns it towards geo -X, Z+ rolls the top towards geo +X.
  Geo -X ("esquerda") is the imp's right in the world, as on the Hyde. A limb's X- swings it forward, a wing's Z
  (signed per side) lifts it, its Y (signed per side) sweeps it back. Positions are plain model pixels.
Every clip is written as named parameters (see BONES below), so a mirrored variant is a swap of sides.
"""
import argparse
import base64
import json
import math
import shutil
import sys
import uuid
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'hyde'))
from preview_saddle import cube_faces as CUBE_FACES  # noqa: E402  GeckoLib's face order and mirroring

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/merlins_inferno'
ANIMATION_FILE = ASSETS / 'animations/imp.animation.json'
GEOMETRY = json.loads((ASSETS / 'geo/imp.geo.json').read_text(encoding='utf8'))['minecraft:geometry'][0]
TEXTURE = ASSETS / 'textures/entity/imp/imp.png'
MODELS = ROOT.parent / 'src/Models/imp'
FPS = 60

# ---------------------------------------------------------------- parameters -> bones

PARAMS = ('bx by bz px py pz sx sy sz rx ry rz rpx rpy rpz hx hy hz tx ty tz cx '
          'wlu wlb wlt wru wrb wrt alf alo alr arf aro arr llf llo lly lrf lro lry').split()
SWAP = {'wlu': 'wru', 'wlb': 'wrb', 'wlt': 'wrt', 'alf': 'arf', 'alo': 'aro', 'alr': 'arr',
        'llf': 'lrf', 'llo': 'lro', 'lly': 'lry'}
SWAP.update({v: k for k, v in SWAP.items()})
NEGATE = {'by', 'bz', 'px', 'ry', 'rz', 'rpx', 'hy', 'hz', 'ty', 'tz'}


def bones_of(p):
    """Parameter arrays -> {bone: {channel: (N, 3) array}} in the animation file's convention."""
    z = np.zeros_like(p['bx'])
    s = lambda *a: np.stack(a, axis=-1)
    return {
        'root': {'rotation': s(p['rx'], p['ry'], p['rz']), 'position': s(p['rpx'], p['rpy'], p['rpz'])},
        'corpo': {'rotation': s(p['bx'], p['by'], p['bz']), 'position': s(p['px'], p['py'], p['pz']),
                  'scale': s(1 + p['sx'], 1 + p['sy'], 1 + p['sz'])},
        'cabeca': {'rotation': s(p['hx'], p['hy'], p['hz'])},
        'cauda': {'rotation': s(p['tx'], p['ty'], p['tz'])},
        'tronco': {'rotation': s(p['cx'], z, z)},
        'asa_esquerda': {'rotation': s(p['wlt'], p['wlb'], p['wlu'])},
        'asa_direita': {'rotation': s(p['wrt'], -p['wrb'], -p['wru'])},
        'braco_esquerdo': {'rotation': s(-p['alf'], p['alr'], p['alo'])},
        'braco_direito': {'rotation': s(-p['arf'], -p['arr'], -p['aro'])},
        'perna_esquerda': {'rotation': s(-p['llf'], z, p['llo']), 'position': s(z, p['lly'], z)},
        'perna_direita': {'rotation': s(-p['lrf'], z, -p['lro']), 'position': s(z, p['lry'], z)},
    }


# ---------------------------------------------------------------- curves

def ease(kind, u):
    u = np.clip(u, 0, 1)
    if kind in ('out', 'snap', 'back', 'whip'):
        # Fast-finishing curves still leave from rest: without this they jump to full speed on their first frame,
        # which reads as the bone teleporting.
        u = u * u * (2 - u)
    if kind == 'lin':
        return u
    if kind == 'io':        # sine in-out: weight shifts, slow turns
        return .5 - .5 * np.cos(np.pi * u)
    if kind == 'out':       # cubic out: reactive starts
        return 1 - (1 - u) ** 3
    if kind == 'carry':     # cubic out at full speed: follow-through that keeps the momentum of a blow
        return 1 - (1 - u) ** 3
    if kind == 'snap':      # quintic out: the imp's darting changes of mind
        return 1 - (1 - u) ** 5
    if kind == 'in':        # cubic in: winding up, falling
        return u ** 3
    if kind == 'back':      # overshoot by ~10% and settle
        c = 1.9
        return 1 + (c + 1) * (u - 1) ** 3 + c * (u - 1) ** 2
    if kind == 'whip':      # fast in, strong overshoot: strikes
        c = 3.2
        return 1 + (c + 1) * (u - 1) ** 3 + c * (u - 1) ** 2
    if kind == 'hold':
        return (u >= 1).astype(float)
    raise ValueError(kind)


class Clip:
    def __init__(self, name, length, loop, base=None, group=''):
        self.name, self.length, self.loop, self.group = name, length, loop, group
        self.n = int(round(length * FPS)) + 1
        self.t = np.linspace(0, length, self.n)
        self.p = {k: np.zeros(self.n) for k in PARAMS}
        self.note = ''
        for k, v in (base or {}).items():
            self.p[k] = self.p[k] + v

    def keys(self, param, frames, add=True):
        """frames: (time, value[, ease into this key]). Values hold before the first and after the last key."""
        out = np.full(self.n, float(frames[0][1]))
        for a, b in zip(frames, frames[1:]):
            t0, v0 = a[0], a[1]
            t1, v1 = b[0], b[1]
            kind = b[2] if len(b) > 2 else 'io'
            m = self.t >= t0
            out[m] = v0 + (v1 - v0) * ease(kind, (self.t[m] - t0) / max(1e-9, t1 - t0))
        if add:
            self.p[param] += out
        else:
            self.p[param] = out
        return out

    def curve(self, frames):
        """A scratch curve over the clip (same keys as keys()); touches no parameter."""
        saved = self.p['cx']
        out = self.keys('cx', frames, add=False)
        self.p['cx'] = saved
        return out

    def add(self, param, values):
        self.p[param] = self.p[param] + values

    def lag(self, values, seconds):
        """The same motion arriving later: how a tail, a dangling leg or a wing tip follows the body."""
        shifted = self.t - seconds
        if self.loop:
            return np.interp(shifted % self.length, self.t, values)
        return np.interp(shifted, self.t, values, left=values[0])

    def wave(self, cycles, phase=0.0):
        """sin over whole cycles of the loop, so it closes seamlessly."""
        return np.sin(2 * np.pi * cycles * self.t / self.length + phase)

    def spring(self, at, size, hertz=6.0, decay=9.0):
        """A jolt at a moment that rings out: follow-through after a snap."""
        d = self.t - at
        return np.where(d > 0, size * np.exp(-decay * d) * np.sin(2 * np.pi * hertz * d), 0.0)

    def blend_to(self, pose, start, end, kind='io', params=None):
        """Ease every parameter into a fixed pose (a loop's first frame) between two times."""
        w = ease(kind, (self.t - start) / max(1e-9, end - start))
        for k in params or PARAMS:
            self.p[k] = self.p[k] + w * (pose[k] - self.p[k])

    def blend_from(self, pose, start, end, kind='io', params=None):
        w = 1 - ease(kind, (self.t - start) / max(1e-9, end - start))
        for k in params or PARAMS:
            self.p[k] = self.p[k] + w * (pose[k] - self.p[k])

    def first(self):
        return {k: float(v[0]) for k, v in self.p.items()}

    def at(self, seconds):
        return {k: float(np.interp(seconds, self.t, v)) for k, v in self.p.items()}

    def mirrored(self, name):
        m = Clip(name, self.length, self.loop, group=self.group)
        m.note = self.note
        for k, v in self.p.items():
            m.p[SWAP.get(k, k)] = -v if k in NEGATE else v.copy()
        return m


def crouch(c, depth, legs_only=False):
    """Lower the body by depth pixels and bend the single-bone legs so the feet stay on the ground."""
    depth = np.asarray(depth, float)
    bend = np.degrees(np.arccos(np.clip(1 - np.maximum(depth, 0) / 6.2, -1, 1)))
    if not legs_only:
        c.add('py', -depth)
    for side in 'lr':
        c.add(f'l{side}y', -depth)
        c.add(f'l{side}f', bend * .75)
        c.add(f'l{side}o', bend * .55)


def plant(c):
    """Keep the lowest point (the feet) on the ground every frame by moving the root: the body rides the legs."""
    for k in range(c.n):
        c.p['rpy'][k] -= lowest(c, k)


def flap(c, period, top=52.0, bottom=-30.0, down=.42, sweep=8.0, twist=10.0, amp=1.0, offset=0.0, lift=.7,
         left=1.0, right=1.0):
    """Wing beats: a fast downstroke from the top, a slower recovery with the wings swept back.
    Returns the lift (body motion) so the caller can make the rest of the body answer it."""
    phase = ((c.t + offset) / period) % 1.0
    theta = np.where(phase < down, np.pi * phase / down, np.pi + np.pi * (phase - down) / (1 - down))
    mid, half = (top + bottom) / 2, (top - bottom) / 2
    amp = np.broadcast_to(amp, c.t.shape)
    up = mid + half * amp * np.cos(theta)
    back = -sweep * amp * np.sin(theta)
    feather = twist * amp * np.sin(theta + .7)
    for side, k in (('l', left), ('r', right)):
        c.add(f'w{side}u', up * k + mid * (1 - k))
        c.add(f'w{side}b', back * k)
        c.add(f'w{side}t', feather * k)
    # The body is pushed up by the downstroke, a little after it.
    return lift * amp * np.sin(theta - np.pi / 2 - .5)


# ---------------------------------------------------------------- stances

GROUND = dict(bx=10, py=-.3, hx=-8, tx=-18, cx=0, wlu=26, wru=26, wlb=62, wrb=62, wlt=-18, wrt=-18,
              alf=14, arf=14, alo=-6, aro=-6, alr=6, arr=6)
HOVER = dict(bx=8, hx=-6, rpy=1.6, tx=-10, alf=24, arf=24, alo=4, aro=4, alr=8, arr=8,
             llf=-10, lrf=-10, llo=5, lro=5)
FLY = dict(bx=30, hx=-26, rpy=1.8, tx=-30, alf=38, arf=38, alo=12, aro=12, alr=10, arr=10,
           llf=-42, lrf=-42, llo=6, lro=6)
DIVE = dict(bx=56, hx=-48, rpy=2.0, tx=-52, alf=96, arf=96, alo=-2, aro=-2, alr=-10, arr=-10,
            llf=-60, lrf=-60, llo=4, lro=4, wlu=8, wru=8, wlb=74, wrb=74, wlt=-24, wrt=-24)


# ---------------------------------------------------------------- base loops

def idle():
    c = Clip('idle', 3.0, True, GROUND, 'Chão')
    c.note = 'Nunca parado: respira, balança nos joelhos, troca o peso, a cabeça vagueia e dá olhadas rápidas'
    # Two uneven breaths per lap; the chest, shoulders and folded wings all ride on them.
    breath = c.curve([(0, 0), (.85, 1), (1.45, .1), (2.2, .9), (2.75, .05), (3.0, 0)])
    c.add('cx', 4 * breath)
    c.add('bx', -3.5 * breath)
    c.add('py', .45 * breath)
    c.add('hx', 2 * breath)
    for s in 'lr':
        c.add(f'w{s}u', 6 * breath)
        c.add(f'w{s}b', -4 * breath)
        c.add(f'a{s}o', 4 * breath)
        c.add(f'a{s}f', 3 * breath)
    # Restless on its feet: a small bounce in the knees and the weight going from one foot to the other.
    crouch(c, .35 + .25 * c.wave(2, 1.0))
    sway = c.wave(1, .4)
    c.add('bz', 5 * sway)
    c.add('px', .6 * sway)
    c.add('by', 3 * c.wave(1, 1.2))
    c.add('llo', 2.5 * sway)
    c.add('lro', -2.5 * sway)
    # The head never stops: a slow wander, with two quick glances laid over it.
    c.add('hy', 10 * c.wave(1, 2.0) + 4 * c.wave(3, .7))
    c.add('hz', 6 * c.wave(1, .9) + 3 * c.wave(2, 2.5))
    c.add('hx', 3 * c.wave(2, 1.7))
    glance = c.curve([(0, 0), (.55, 0), (.72, 16, 'out'), (1.3, 13), (1.48, -12, 'out'), (2.1, -9),
                           (2.6, 0), (3.0, 0)])
    c.add('hy', glance)
    c.add('hz', .3 * c.lag(glance, .05))
    c.add('by', .22 * c.lag(glance, .18))
    # Tail: a lazy S that never quite repeats, and a flick after the second glance.
    c.add('ty', 16 * c.lag(c.wave(1, .3), .2) + 7 * c.wave(3, 1.4) + c.spring(1.55, 8, 5, 7))
    c.add('tx', 5 * c.wave(2, 2.2) + 3 * c.wave(3, .2) + c.spring(1.55, 4, 5, 7))
    # Claws working on their own, out of step with each other.
    c.add('alr', 9 * c.wave(2, .3) + 5 * c.wave(5, 1.0))
    c.add('arr', 9 * c.wave(2, 2.4) + 5 * c.wave(5, 2.9))
    c.add('alf', 5 * c.wave(1, 1.0) + 3 * c.wave(3, .5))
    c.add('arf', 5 * c.wave(1, 2.6) + 3 * c.wave(3, 2.0))
    c.add('alo', 3 * c.wave(2, 1.9))
    c.add('aro', 3 * c.wave(2, .6))
    # The folded wings shift, and a shiver runs over them once a lap.
    c.add('wlb', 5 * c.wave(1, .8))
    c.add('wrb', 5 * c.wave(1, 1.3))
    c.add('wlt', 3 * c.wave(2, .4))
    c.add('wrt', 3 * c.wave(2, 1.6))
    for side, at in (('l', 2.2), ('r', 2.25)):
        c.add(f'w{side}u', c.spring(at, 3, 9, 12))
    return c


def walk():
    c = Clip('walk', .5, True, GROUND, 'Chão')
    c.note = 'Passos curtos e rápidos com impulso no corpo'
    w = 2 * np.pi * c.t / c.length
    for side, ph in (('l', 0), ('r', np.pi)):
        stride = np.sin(w + ph)
        swing = np.cos(w + ph)
        c.add(f'l{side}f', 26 * stride)
        c.add(f'l{side}y', 1.5 * np.maximum(0, swing) ** 1.4)
    # A push at each step: the body drops fast and springs up (skewed bob).
    step = (w * 2) % (2 * np.pi)
    bob = np.where(step < 1.4, -np.sin(step / 1.4 * np.pi / 2), -np.cos((step - 1.4) / (2 * np.pi - 1.4) * np.pi / 2))
    bob = c.lag(bob, 0)
    c.add('py', .55 * bob + .2)
    c.add('bx', 6 + 2.5 * np.cos(2 * w - .6))
    c.add('by', -7 * np.sin(w))
    c.add('bz', 4.5 * np.sin(w - .5))
    c.add('hy', 5.5 * np.sin(w))
    c.add('hz', -3.5 * np.sin(w - .5))
    c.add('hx', -5 - 2 * np.cos(2 * w - 1.1))
    c.add('alf', 8 + 9 * np.sin(w + np.pi - .4))
    c.add('arf', 8 + 9 * np.sin(w - .4))
    c.add('alo', 6)
    c.add('aro', 6)
    c.add('wlu', 8 + 7 * c.lag(-bob, .06))
    c.add('wru', 8 + 7 * c.lag(-bob, .06))
    c.add('wlb', -10 + 5 * np.sin(w))
    c.add('wrb', -10 - 5 * np.sin(w))
    c.add('ty', 14 * c.lag(np.sin(w), .09))
    c.add('tx', 6 + 5 * c.lag(bob, .07))
    return c


def hover():
    c = Clip('hover', 2.2, True, HOVER, 'Ar')
    c.note = 'Batidas irregulares, deriva lateral, pernas e cauda em atraso'
    amp = 1 + .12 * c.wave(1, .5) + .06 * c.wave(3, 1.7)
    lift = flap(c, .55, top=58, bottom=-34, sweep=17, twist=12, amp=amp, lift=.75)
    c.add('py', lift)
    c.add('bx', -1.8 * lift + 2.5 * c.wave(1, 2))
    drift = c.wave(1, 0)
    c.add('rpx', .7 * drift)
    c.add('bz', -5 * c.lag(drift, .25) + 1.5 * c.wave(4, .9))
    c.add('rpy', .25 * c.wave(1, 1.3))
    c.add('hx', 1.5 * lift - 2.5 * c.wave(1, 2))
    c.add('hz', 3.5 * c.lag(drift, .25))
    c.add('hy', 9 * c.wave(1, 2.8))
    for side, ph in (('l', 0), ('r', 1.9)):
        c.add(f'l{side}f', -6 * c.lag(lift, .12) + 5 * c.wave(2, ph))
        c.add(f'l{side}o', 2 * c.wave(1, ph))
        c.add(f'a{side}f', -5 * c.lag(lift, .08) + 3 * c.wave(2, ph + 1))
        c.add(f'a{side}r', 6 * c.wave(4, ph))
    c.add('tx', -8 * c.lag(lift, .14))
    c.add('ty', 16 * c.lag(c.wave(2, .3), .1) + 6 * c.wave(3, 1.2))
    return c


def fly():
    c = Clip('fly', .9, True, FLY, 'Ar')
    c.note = 'Duas batidas desiguais por ciclo; cabeça estável, membros em atraso'
    amp = 1 + .1 * c.wave(1, 0)
    lift = flap(c, .45, top=56, bottom=-38, sweep=7, twist=9, amp=amp, lift=.95)
    c.add('py', lift)
    c.add('bx', -2.5 * lift)
    c.add('bz', 3 * c.wave(1, .8))
    c.add('by', 2 * c.wave(1, 2.2))
    c.add('hx', 2.5 * lift)
    c.add('hz', -2.5 * c.wave(1, .8))
    c.add('hy', -1.5 * c.wave(1, 2.2))
    for side, ph in (('l', 0), ('r', .9)):
        c.add(f'l{side}f', -6 * c.lag(lift, .1) + 4 * c.wave(2, ph))
        c.add(f'a{side}f', -4 * c.lag(lift, .07))
        c.add(f'a{side}r', 4 * c.wave(2, ph + 1))
    c.add('tx', -7 * c.lag(lift, .12))
    c.add('ty', 10 * c.lag(c.wave(1, .2), .12))
    c.add('tz', 6 * c.lag(c.wave(1, .8), .1))
    return c


def covet():
    c = Clip('covet', 1.1, True, HOVER, 'Roubo')
    c.note = 'Estado AGARRANDO: curvado, olhos no ouro, garras se abrindo e fechando'
    lift = flap(c, .275, top=44, bottom=-26, sweep=10, twist=9, amp=.9 + .1 * c.wave(1, 0), lift=.4)
    c.add('py', lift - .4)
    c.add('bx', 14 - 1.2 * lift)
    c.add('hx', -14 + lift)
    c.add('hy', 3 * c.wave(1, 1.0))
    c.add('hz', 6 * c.wave(1, 2.0))
    # Hands creeping forward, fingers working.
    for side, ph in (('l', 0), ('r', np.pi)):
        c.add(f'a{side}f', 24 + 7 * c.wave(2, ph))
        c.add(f'a{side}o', -6 + 6 * c.wave(4, ph))
        c.add(f'a{side}r', 14 * c.wave(4, ph + .8))
        c.add(f'l{side}f', 10 + 3 * c.wave(2, ph))
    c.add('tx', 14 + 4 * c.wave(2, 1))
    c.add('ty', 10 * c.wave(3, 0) + 5 * c.wave(5, 1.4))
    return c


def dive():
    c = Clip('dive', .6, True, DIVE, 'Ataque')
    c.note = 'Estado MERGULHANDO: corpo em lança, asas recolhidas tremendo, garras à frente'
    flutter = c.wave(4, 0)
    c.add('wlu', 4 * flutter)
    c.add('wru', 4 * c.wave(4, .6))
    c.add('wlb', 2 * c.wave(4, 1.4))
    c.add('wrb', 2 * c.wave(4, 2.0))
    c.add('bz', 3.5 * c.wave(1, 0))
    c.add('hz', -3 * c.wave(1, 0))
    c.add('by', 1.5 * c.wave(2, .5))
    c.add('ty', 7 * c.lag(c.wave(1, 0), .12))
    c.add('tx', 2 * c.wave(2, 1))
    for side, ph in (('l', 0), ('r', 1.2)):
        c.add(f'a{side}r', 10 * c.wave(2, ph))
        c.add(f'a{side}o', 3 * c.wave(2, ph + .6))
        c.add(f'l{side}f', 3 * c.wave(2, ph))
    c.add('py', .2 * c.wave(2, 0))
    return c


# ---------------------------------------------------------------- fidgets (start and end on their loop's first frame)

def fidget(name, base, length, group, note):
    c = Clip(name, length, False, group=group)
    c.note = note
    # The loop runs on underneath; its phase slides so the clip ends exactly where the loop starts again.
    u = ease('io', (c.t - .2 * length) / (.6 * length))
    for k in PARAMS:
        early = np.interp(c.t % base.length, base.t, base.p[k])
        late = np.interp((c.t - length) % base.length, base.t, base.p[k])
        c.p[k] = early + u * (late - early)
    return c


def idle_look(base):
    c = fidget('idle_look', base, 2.0, 'Chão', 'Desconfiado: estica o pescoço, espia dos dois lados')
    c.keys('hy', [(0, 0), (.15, 0), (.35, 32, 'snap'), (.68, 28, 'io'), (.98, -28, 'snap'), (1.3, -24, 'io'),
                  (1.48, 4, 'snap'), (1.8, 0, 'io')])
    c.keys('hx', [(0, 0), (.3, -9, 'out'), (.68, -7), (.95, 3, 'out'), (1.3, -6), (1.8, 0, 'io')])
    c.keys('hz', [(0, 0), (.38, -8, 'back'), (.68, -6), (1.02, 10, 'back'), (1.3, 8), (1.8, 0, 'io')])
    c.keys('pz', [(0, 0), (.2, -.8, 'out'), (1.3, -.6), (1.75, 0, 'io')])
    c.keys('by', [(0, 0), (.42, 8, 'out'), (1.05, -8, 'out'), (1.55, 0, 'io')])
    c.add('ty', c.spring(.4, 12, 4, 5) - c.spring(1.02, 14, 4, 5))
    return c


def idle_greed(base):
    c = fidget('idle_greed', base, 2.4, 'Chão', 'Esfrega as garras, cauda enrolando: pensa em ouro')
    rub = np.where((c.t > .3) & (c.t < 1.9), np.sin(2 * np.pi * (c.t - .3) / .32), 0)
    env = c.curve([(0, 0), (.3, 1, 'out'), (1.9, 1), (2.3, 0, 'io')])
    c.add('alf', 22 * env)
    c.add('arf', 22 * env)
    c.add('alo', -24 * env + 5 * rub * env)
    c.add('aro', -24 * env - 5 * rub * env)
    c.add('alr', -10 * env + 14 * rub * env)
    c.add('arr', -10 * env - 14 * rub * env)
    c.add('bx', 8 * env + 1.2 * rub * env)
    crouch(c, .5 * env)
    c.add('hx', -10 * env)
    c.add('hz', 8 * env * np.sin(np.pi * np.clip((c.t - .3) / 1.6, 0, 1)))
    c.add('tx', 18 * env)
    c.add('ty', 20 * env * np.sin(2 * np.pi * c.t / 1.2))
    c.add('wlu', 6 * env)
    c.add('wru', 6 * env)
    return c


def idle_wings(base):
    c = fidget('idle_wings', base, 1.7, 'Chão', 'Estica as asas, sacode e fecha de golpe')
    open_ = c.curve([(0, 0), (.12, -.15, 'out'), (.45, 1, 'back'), (1.0, 1), (1.18, -.08, 'snap'), (1.5, 0, 'io')])
    for side in 'lr':
        c.add(f'w{side}u', 22 * open_)
        c.add(f'w{side}b', -64 * open_)
        c.add(f'w{side}t', 16 * open_)
    shake = np.where((c.t > .55) & (c.t < .95), np.sin(2 * np.pi * (c.t - .55) / .1), 0)
    c.add('wlu', 9 * shake)
    c.add('wru', 9 * shake)
    c.add('bx', -10 * open_)
    c.add('hx', -8 * open_ + 2 * shake)
    c.add('py', .3 * open_)
    c.add('alo', 10 * open_)
    c.add('aro', 10 * open_)
    c.add('tx', 10 * open_ + c.spring(1.18, 6, 6, 8))
    c.add('bz', 1.5 * shake)
    return c


def idle_hiss(base):
    c = fidget('idle_hiss', base, 1.6, 'Chão', 'Ameaça: abaixa, avança a cabeça, asas meio abertas, cauda chicoteando')
    threat = c.curve([(0, 0), (.12, 1, 'snap'), (1.05, 1), (1.45, 0, 'io')])
    crouch(c, 1.1 * threat)
    c.add('bx', 16 * threat)
    c.add('hx', -16 * threat)
    c.add('pz', -1.0 * threat)
    c.add('hy', 6 * threat * np.sin(2 * np.pi * c.t / .8))
    c.add('hz', -9 * threat)
    for side in 'lr':
        c.add(f'w{side}u', 30 * threat)
        c.add(f'w{side}b', -32 * threat)
        c.add(f'w{side}t', 10 * threat)
        c.add(f'a{side}o', 18 * threat)
        c.add(f'a{side}f', 16 * threat)
    tremble = np.sin(2 * np.pi * c.t / .07) * threat
    c.add('bx', .8 * tremble)
    c.add('wlu', 1.5 * tremble)
    c.add('wru', -1.5 * tremble)
    c.add('ty', 26 * threat * np.sin(2 * np.pi * (c.t - .1) / .45))
    c.add('tx', 10 * threat)
    return c


def hover_look(base):
    c = fidget('hover_look', base, 2.2, 'Ar', 'No ar: vira o corpo inteiro para espiar ao redor')
    c.keys('ry', [(0, 0), (.2, 0), (.48, 36, 'back'), (.92, 32, 'io'), (1.32, -28, 'back'), (1.62, -24, 'io'),
                  (2.0, 0, 'io')])
    c.keys('hy', [(0, 0), (.2, 0), (.38, 16, 'snap'), (.92, 12, 'io'), (1.18, -18, 'snap'), (1.62, -12, 'io'),
                  (2.0, 0, 'io')])
    c.keys('hz', [(0, 0), (.48, -9, 'back'), (.92, -6, 'io'), (1.32, 11, 'back'), (1.62, 8, 'io'), (2.0, 0, 'io')])
    c.add('bz', -.25 * np.gradient(c.p['ry'], c.t) / 10)
    c.add('ty', -.5 * c.lag(c.p['ry'], .12))
    c.add('llo', .1 * c.lag(c.p['ry'], .15))
    c.add('lro', -.1 * c.lag(c.p['ry'], .15))
    return c


def hover_greed(base):
    c = fidget('hover_greed', base, 1.65, 'Ar', 'No ar: esfrega as garras e se encolhe de cobiça')
    rub = np.where((c.t > .2) & (c.t < 1.3), np.sin(2 * np.pi * (c.t - .2) / .28), 0)
    env = c.curve([(0, 0), (.22, 1, 'out'), (1.3, 1), (1.6, 0, 'io')])
    c.add('alo', -26 * env + 5 * rub * env)
    c.add('aro', -26 * env - 5 * rub * env)
    c.add('alr', -12 * env + 14 * rub * env)
    c.add('arr', -12 * env - 14 * rub * env)
    c.add('alf', 8 * env)
    c.add('arf', 8 * env)
    c.add('bx', 10 * env)
    c.add('hx', -10 * env)
    c.add('hz', 8 * env * np.sin(np.pi * np.clip((c.t - .2) / 1.1, 0, 1)))
    c.add('tx', 16 * env)
    c.add('llf', 16 * env)
    c.add('lrf', 16 * env)
    return c


def hover_dart(base):
    c = fidget('hover_dart', base, 1.1, 'Ar', 'Imprevisível: um tranco para o lado e volta')
    c.keys('rpx', [(0, 0), (.1, .4, 'out'), (.24, -3.2, 'snap'), (.6, -2.6, 'io'), (1.0, 0, 'io')])
    c.keys('rpy', [(0, 0), (.24, .8, 'snap'), (.6, .5), (1.0, 0, 'io')])
    c.keys('rz', [(0, 0), (.1, -6, 'out'), (.24, 22, 'snap'), (.42, -6, 'io'), (.7, 3, 'io'), (1.0, 0, 'io')])
    c.keys('hz', [(0, 0), (.24, -15, 'snap'), (.42, 5, 'io'), (1.0, 0, 'io')])
    c.keys('hy', [(0, 0), (.2, -10, 'snap'), (.7, -6), (1.0, 0, 'io')])
    c.add('wlu', c.curve([(0, 0), (.12, 18, 'out'), (.24, -28, 'snap'), (.5, 0, 'io')]))
    c.add('wru', c.curve([(0, 0), (.12, -8, 'out'), (.24, 12, 'snap'), (.5, 0, 'io')]))
    c.add('ty', -.9 * c.lag(c.p['rz'], .08))
    c.add('llo', .4 * c.lag(c.p['rz'], .1))
    c.add('lro', -.4 * c.lag(c.p['rz'], .1))
    c.add('alo', .3 * c.lag(c.p['rz'], .06))
    c.add('aro', -.3 * c.lag(c.p['rz'], .06))
    return c


# ---------------------------------------------------------------- transitions

def takeoff(ground, air):
    c = Clip('takeoff', .45, False, ground.first(), 'Transição')
    c.note = 'Do chão para o ar: agacha curto, chute e uma batida forte'
    dip = c.curve([(0, 0), (.06, 1, 'out'), (.14, 0, 'snap')])
    crouch(c, 1.3 * dip)
    c.add('bx', 10 * dip)
    c.keys('rpy', [(0, 0), (.06, 0), (.2, 2.6, 'snap'), (.32, 1.4, 'io')])
    c.keys('sy', [(0, 0), (.06, -.04, 'out'), (.16, .05, 'snap'), (.28, 0, 'io')])
    c.keys('sz', [(0, 0), (.06, .03, 'out'), (.16, -.03, 'snap'), (.28, 0, 'io')])
    for side in 'lr':
        c.keys(f'w{side}u', [(0, 0), (.07, 42, 'out'), (.17, -64, 'in'), (.3, 0, 'io')])
        c.keys(f'w{side}b', [(0, 0), (.07, -58, 'out'), (.17, -48, 'lin'), (.3, -30, 'io')])
        c.keys(f'l{side}f', [(0, 0), (.08, 0), (.18, -26, 'snap'), (.32, -10, 'io')])
        c.keys(f'a{side}f', [(0, 0), (.06, -10, 'out'), (.18, 14, 'snap')])
    c.add('tx', c.lag(-14 * dip, .05))
    c.add('hx', -6 * dip)
    c.blend_to(air.first(), .22, .45, 'io')
    return c


def land(air, ground):
    c = Clip('land', .5, False, air.first(), 'Transição')
    c.note = 'Do ar para o chão: pernas à frente, asas freando, impacto que afunda e quica'
    c.keys('rpy', [(0, 0), (.07, -air.first()['rpy'], 'in')])
    c.keys('bx', [(0, 0), (.07, -14, 'out'), (.14, 0, 'io')])
    for side in 'lr':
        c.keys(f'w{side}u', [(0, 0), (.07, 22, 'out'), (.16, -18, 'snap'), (.3, 0, 'io')])
        c.keys(f'w{side}b', [(0, 0), (.07, -40, 'out'), (.22, 0, 'io')])
        c.keys(f'l{side}f', [(0, 0), (.07, 22, 'out'), (.16, 0, 'io')])
    c.blend_to(ground.first(), .08, .2, 'out')
    impact = c.curve([(0, 0), (.07, 0), (.14, 1, 'snap'), (.3, -.25, 'io'), (.42, 0, 'io')])
    crouch(c, 1.4 * np.maximum(impact, 0))
    c.add('py', -.3 * np.minimum(impact, 0))
    c.add('bx', 14 * impact)
    c.add('hx', -8 * impact)
    c.add('sy', -.045 * np.maximum(impact, 0))
    c.add('sx', .03 * np.maximum(impact, 0))
    c.add('alf', 16 * impact)
    c.add('tx', c.lag(16 * impact, .05))
    for side in 'lr':
        c.add(f'w{side}u', c.spring(.3, 6, 9, 9))
    c.blend_to(ground.first(), .38, .5, 'io')
    # From touchdown on, the feet stay on the ground through the squash and the rebound.
    for k in range(c.n):
        if c.t[k] >= .07:
            c.p['rpy'][k] -= lowest(c, k)
    return c


def dive_start(air, dive_loop):
    c = Clip('dive_start', .5, False, air.first(), 'Ataque')
    c.note = 'Antecipação do mergulho: empina, abre as asas no alto e se lança'
    c.keys('bx', [(0, 0), (.14, -22, 'out'), (.2, -24)])
    c.keys('hx', [(0, 0), (.14, 4, 'out'), (.2, 8, 'io')])
    c.keys('hz', [(0, 0), (.14, 6, 'out')])
    for side in 'lr':
        c.keys(f'w{side}u', [(0, 0), (.14, 72, 'out')], add=False)
        c.keys(f'w{side}b', [(0, 0), (.14, -16, 'out')], add=False)
        c.keys(f'w{side}t', [(0, 0), (.14, 6, 'out')], add=False)
        c.keys(f'a{side}f', [(0, 0), (.14, -14, 'out')])
        c.keys(f'a{side}o', [(0, 0), (.14, 26, 'out')])
        c.keys(f'l{side}f', [(0, 0), (.14, 16, 'out')])
    c.keys('tx', [(0, 0), (.16, 22, 'out')])
    c.keys('pz', [(0, 0), (.14, 1.0, 'out')])
    c.keys('sy', [(0, 0), (.14, .04, 'out'), (.3, -.03, 'snap'), (.5, 0, 'io')])
    c.blend_to(dive_loop.first(), .18, .4, 'back')
    c.blend_to(dive_loop.first(), .4, .5, 'io')
    return c


# ---------------------------------------------------------------- strikes: contact at HIT seconds

HIT = .1


def strike(name, air, base, kind, note):
    """kind: claw (one arm, braco_direito), rake (both arms down), sword (overhead chop with the birth sword)."""
    c = Clip(name, .55 if air else .5, False, base.first(), 'Ataque')
    c.note = note + f' (contato em {HIT:.3f} s)'
    w = HIT  # wind-up ends just before contact: the anticipation is two frames long
    cock, hit, over, back = w * .5, w, w + .1, .34
    if kind == 'claw':
        c.keys('arf', [(0, 0), (cock, -30, 'out'), (hit, 70, 'in'), (over, 96, 'carry'), (back, 20, 'io')])
        c.keys('aro', [(0, 0), (cock, 34, 'out'), (hit, -6, 'in'), (over, -26, 'carry'), (back, 0, 'io')])
        c.keys('arr', [(0, 0), (cock, -20, 'out'), (hit, 24, 'in'), (back, 0, 'io')])
        c.keys('by', [(0, 0), (cock, -17, 'out'), (hit, 14, 'lin'), (over, 24, 'carry'), (back, 0, 'back')])
        c.keys('bz', [(0, 0), (cock, 5, 'out'), (hit, -7, 'lin'), (back, 0, 'io')])
        c.keys('alf', [(0, 0), (cock, 16, 'out'), (hit, -12, 'in'), (back, 0, 'io')])
        c.keys('alo', [(0, 0), (cock, -10, 'out'), (hit, 14, 'in'), (back, 0, 'io')])
    elif kind == 'rake':
        for side in 'lr':
            c.keys(f'a{side}f', [(0, 0), (cock, 120, 'out'), (hit, 62, 'in'), (over, 20, 'carry'), (back, 0, 'io')])
            c.keys(f'a{side}o', [(0, 0), (cock, 22, 'out'), (hit, -4, 'in'), (over, -14, 'carry'), (back, 0, 'io')])
            c.keys(f'a{side}r', [(0, 0), (cock, 18, 'out'), (hit, -12, 'in'), (back, 0, 'io')])
        c.keys('bx', [(0, 0), (cock, -16, 'out'), (hit, 14, 'lin'), (over, 24, 'carry'), (back, 0, 'back')])
    elif kind == 'sword':
        c.keys('arf', [(0, 0), (cock, 150, 'out'), (hit, 70, 'in'), (over, 22, 'carry'), (back, 0, 'io')])
        c.keys('aro', [(0, 0), (cock, 12, 'out'), (hit, -10, 'in'), (over, -18, 'carry'), (back, 0, 'io')])
        c.keys('arr', [(0, 0), (cock, 30, 'out'), (hit, 0, 'in'), (back, 0, 'io')])
        c.keys('alf', [(0, 0), (cock, -8, 'out'), (hit, 22, 'in'), (back, 0, 'io')])
        c.keys('alo', [(0, 0), (cock, 18, 'out'), (hit, -6, 'in'), (back, 0, 'io')])
        c.keys('bx', [(0, 0), (cock, -18, 'out'), (hit, 12, 'lin'), (over, 22, 'carry'), (back, 0, 'back')])
        c.keys('by', [(0, 0), (cock, -8, 'out'), (hit, 6, 'lin'), (back, 0, 'io')])
    # The whole body goes in with the blow and squashes slightly on contact.
    c.keys('pz', [(0, 0), (cock, .6, 'out'), (hit, -1.3, 'lin'), (over, -1.1), (back, 0, 'io')])
    c.keys('sz', [(0, 0), (cock, -.03, 'out'), (hit, .05, 'lin'), (over, 0, 'carry')])
    c.keys('sy', [(0, 0), (hit, -.02, 'lin'), (over + .04, .015, 'carry'), (back, 0, 'io')])
    lean = -c.p['by'] + base.first()['by']
    c.add('hy', .75 * lean)                       # the eyes stay on the target
    c.add('hx', c.curve([(0, 0), (cock, -6, 'out'), (hit, 5, 'in'), (back, 0, 'io')]))
    c.add('ty', 1.1 * c.lag(lean, .06))           # the tail whips after the body
    c.add('tx', c.curve([(0, 0), (cock, 10, 'out'), (hit, -12, 'in'), (back + .06, 0, 'io')]))
    if air:
        for side in 'lr':
            c.keys(f'w{side}u', [(0, 0), (cock, 46, 'out'), (hit, -40, 'in'), (over + .06, -10, 'carry'),
                                 (back + .08, 0, 'io')])
            c.keys(f'w{side}b', [(0, 0), (cock, -26, 'out'), (hit, -8, 'in'), (back + .08, 0, 'io')])
            c.keys(f'l{side}f', [(0, 0), (cock, -14, 'out'), (hit, 22, 'in'), (back, 0, 'io')])
        c.keys('rpy', [(0, 0), (hit, -.5, 'in'), (over + .08, .5, 'carry'), (back + .1, 0, 'io')])
    else:
        dip = c.curve([(0, 0), (cock, 1, 'out'), (hit, -.2, 'in'), (over, .3, 'carry'), (back, 0, 'io')])
        crouch(c, np.maximum(dip, 0) * 1.0)
        c.add('py', .4 * np.maximum(-dip, 0))
        for side in 'lr':
            c.keys(f'w{side}u', [(0, 0), (cock, 22, 'out'), (hit, -6, 'in'), (back + .05, 0, 'io')])
            c.keys(f'w{side}b', [(0, 0), (cock, -30, 'out'), (hit, -6, 'in'), (back + .05, 0, 'io')])
    c.blend_to(base.first(), back + .05, c.length, 'io')
    return c


def snatch(base):
    c = Clip('snatch', .5, False, base.first(), 'Roubo')
    c.note = 'O bote do roubo: as duas mãos disparam, fecham e puxam o prêmio'
    c.keys('bx', [(0, 0), (.04, -8, 'out'), (.16, 26, 'whip'), (.28, 20), (.34, 4, 'io')])
    c.keys('pz', [(0, 0), (.04, .5, 'out'), (.16, -1.8, 'whip'), (.28, -1.2), (.34, .6, 'io'), (.46, 0, 'io')])
    c.keys('sz', [(0, 0), (.04, -.03, 'out'), (.16, .06, 'whip'), (.28, 0, 'io')])
    c.keys('sy', [(0, 0), (.16, -.03, 'whip'), (.28, 0, 'io')])
    c.keys('hx', [(0, 0), (.04, -6, 'out'), (.16, -14, 'whip'), (.34, -8, 'io')])
    for side in 'lr':
        c.keys(f'a{side}f', [(0, 0), (.04, -14, 'out'), (.16, 70, 'whip'), (.24, 62), (.32, 4, 'io')])
        c.keys(f'a{side}o', [(0, 0), (.04, 14, 'out'), (.16, 8, 'whip'), (.23, -26, 'snap'), (.36, -14, 'io')])
        c.keys(f'a{side}r', [(0, 0), (.16, 16, 'whip'), (.23, -22, 'snap'), (.36, -6, 'io')])
        c.keys(f'w{side}u', [(0, 0), (.04, 34, 'out'), (.17, -42, 'in'), (.3, 0, 'io')])
        c.keys(f'l{side}f', [(0, 0), (.04, 8, 'out'), (.16, -18, 'whip'), (.3, 0, 'io')])
    c.add('tx', c.lag(c.curve([(0, 0), (.04, 8, 'out'), (.16, -14, 'whip'), (.3, 0, 'io')]), .04))
    c.blend_to(base.first(), .36, .5, 'io')
    return c


def cackle(base):
    c = fidget('cackle', base, 1.65, 'Roubo', 'Depois de um roubo bem-sucedido: cabeça para trás, ombros sacudindo de riso')
    env = c.curve([(0, 0), (.12, 1, 'out'), (1.0, 1), (1.3, 0, 'io')])
    laugh = np.sin(2 * np.pi * c.t / .15) * env * np.exp(-.6 * c.t)
    c.add('hx', -20 * env + 7 * laugh)
    c.add('hz', 7 * env * np.sin(2 * np.pi * c.t / 1.1))
    c.add('bx', -9 * env + 3 * laugh)
    c.add('py', .35 * np.abs(laugh))
    c.add('arf', 20 * env)
    c.add('aro', -18 * env + 6 * laugh)
    c.add('tx', 14 * env)
    c.add('ty', 18 * env * np.sin(2 * np.pi * c.t / .55))
    return c


# ---------------------------------------------------------------- hurt and death

def hurt(name, base, side, note):
    """side 0: from ahead. side 1: from geo -X (its right in the world); the mirror covers the other side."""
    c = Clip(name, .5, False, base.first(), 'Dano')
    c.note = note
    jolt = c.curve([(0, 0), (.05, 1, 'snap'), (.14, .7, 'io'), (.3, -.18, 'io'), (.42, 0, 'io')])
    if side == 0:
        c.add('bx', -26 * jolt)
        c.add('pz', 1.4 * jolt)
        c.add('hx', -14 * jolt)
        c.add('hz', c.spring(.05, 7, 7, 8))
    else:
        c.add('bz', 24 * jolt)
        c.add('by', 14 * jolt)
        c.add('px', 1.3 * jolt)
        c.add('bx', -8 * jolt)
        c.add('hz', -12 * jolt + c.spring(.05, 6, 7, 8))
        c.add('hy', -16 * jolt)
        c.add('wlu', 18 * jolt)
        c.add('wru', -16 * jolt)
    c.add('sy', -.05 * np.maximum(c.curve([(0, 0), (.04, 1, 'snap'), (.14, 0, 'io')]), 0))
    for s in 'lr':
        c.add(f'w{s}u', 26 * jolt + c.spring(.1, 6, 8, 8))
        c.add(f'w{s}b', -30 * jolt)
        c.add(f'a{s}f', 30 * jolt)
        c.add(f'a{s}o', -22 * jolt)
        c.add(f'l{s}f', 22 * c.lag(jolt, .03))
    c.add('tx', 18 * c.lag(jolt, .05))
    c.add('ty', c.spring(.06, 16 if side else 8, 5, 7))
    c.blend_to(base.first(), .36, .5, 'io')
    return c


def lowest(c, k):
    """Lowest point of the whole model at frame k, in model pixels above the feet's ground."""
    pose = bones_of({n: v[k:k + 1] for n, v in c.p.items()})
    mats, low = {}, 1e9
    for bone in GEOMETRY['bones']:
        name = bone['name']
        ch = pose[name]
        r = ch['rotation'][0]
        t = ch.get('position', np.zeros((1, 3)))[0]
        sc = ch.get('scale', np.ones((1, 3)))[0]
        piv = np.array(bone['pivot'], float) * [-1, 1, 1]
        a, b, g = np.radians([-r[0], -r[1], r[2]])
        rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
        ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
        rz = np.array([[np.cos(g), -np.sin(g), 0], [np.sin(g), np.cos(g), 0], [0, 0, 1]])
        m3 = rz @ ry @ rx @ np.diag(sc)
        m = np.eye(4)
        m[:3, :3] = m3
        m[:3, 3] = np.array([piv[0] - t[0], piv[1] + t[1], piv[2] + t[2]]) - m3 @ piv
        mats[name] = (mats[bone['parent']] if 'parent' in bone else np.eye(4)) @ m
        for cube in bone.get('cubes', []):
            for _, verts, _uv in CUBE_FACES(cube, np.eye(4)):
                pts = np.c_[verts, np.ones(len(verts))] @ mats[name].T
                low = min(low, pts[:, 1].min())
    return low


def death():
    c = Clip('death', 1.1, 'hold_on_last_frame', HOVER, 'Dano')
    c.note = 'Espasmo, convulsão, as asas cedem e ele desaba para a frente, de bruços, a cabeça no chão; um último tremor'
    t = c.t
    arch = c.curve([(0, 0), (.06, 1, 'snap'), (.28, .7, 'io'), (.44, 0, 'in')])
    shudder = np.sin(2 * np.pi * 13 * t) * np.exp(-6 * np.clip(t - .06, 0, None)) * (t > .06)
    c.add('bx', -30 * arch + 5 * shudder)
    c.add('hx', -26 * arch + 7 * shudder)
    for s in 'lr':
        c.add(f'w{s}u', 26 * arch + 6 * shudder)
        c.add(f'w{s}b', -24 * arch)
        c.add(f'a{s}o', 34 * arch + 4 * shudder)
        c.add(f'a{s}f', -16 * arch)
        c.add(f'l{s}f', 14 * arch)
    c.add('tx', 22 * arch + 6 * shudder)
    # A last weak wingbeat that fails.
    c.add('wlu', c.curve([(0, 0), (.2, 0), (.27, 14, 'out'), (.36, -12, 'in'), (.5, 0, 'io')]))
    c.add('wru', c.curve([(0, 0), (.21, 0), (.28, 12, 'out'), (.37, -14, 'in'), (.5, 0, 'io')]))
    # The knees go, then it pitches forward onto its belly; the head hits the ground last and lies there.
    fall = c.curve([(0, 0), (.3, 0), (.7, 1, 'in'), (.77, .93, 'out'), (.86, 1, 'io')])
    c.add('rx', 34 * fall)
    c.add('bx', 4 * fall)
    c.add('hx', c.curve([(0, 0), (.34, 0), (.66, -14, 'io'), (.76, 30, 'in'), (.82, 22, 'out'), (.92, 26, 'io')]))
    c.add('hz', 10 * fall)
    c.add('hy', -8 * fall)
    c.add('tx', -14 * fall + c.lag(c.spring(.7, 10, 5, 9), .05))
    c.add('ty', 18 * fall)
    # Wings slump down and out and drape on the ground beside it.
    for s, k in (('l', 1), ('r', .9)):
        c.add(f'w{s}u', -48 * k * fall + c.spring(.72, 7 * k, 4, 7))
        c.add(f'w{s}b', 22 * k * fall)
        c.add(f'w{s}t', 14 * fall)
        c.add(f'a{s}f', 54 * fall)
        c.add(f'a{s}o', 14 * fall)
        c.add(f'l{s}f', -36 * fall)
        c.add(f'l{s}o', 8 * fall)
    # The last twitch: a wingtip and a foot.
    c.add('wlu', c.spring(.95, 6, 7, 14))
    c.add('lrf', c.spring(.92, 10, 7, 14))
    c.add('alr', c.spring(.9, 10, 8, 14))
    # Whatever the pose, it comes to rest on the ground: lift or lower the root so the lowest point touches it.
    c.add('rpy', -HOVER['rpy'] * c.curve([(0, 0), (.3, 0), (.6, 1, 'in')]))
    end = c.n - 1
    c.add('rpy', -lowest(c, end) * fall)
    k = int(.72 * FPS)
    low = lowest(c, k)
    if low < 0:
        c.add('rpy', -low * np.clip(c.curve([(0, 0), (.55, 0), (.72, 1, 'io'), (.9, 0, 'io')]), 0, 1))
    return c


# ---------------------------------------------------------------- library

def library():
    i, w, h, f, d, cv = idle(), walk(), hover(), fly(), dive(), covet()
    plant(i)
    plant(w)
    ground_fidgets = [idle_look(i), idle_greed(i), idle_wings(i), idle_hiss(i)]
    for c in ground_fidgets:
        plant(c)
    clips = [i, w, h, f, cv, d, *ground_fidgets,
             hover_look(h), hover_greed(h), hover_dart(h),
             takeoff(i, h), land(h, i), dive_start(h, d),
             snatch(cv), cackle(h)]
    # Whatever ringing is left is eased out over the last frames, so each fidget hands back the loop's first frame.
    for c in clips[6:13] + [clips[17]]:
        c.blend_to((i if c.group == 'Chão' else h).first(), c.length - .25, c.length, 'io')
    air_base = Clip('air_base', f.length, True)
    for k in PARAMS:
        air_base.p[k] = .55 * f.p[k] + .45 * np.interp(f.t, h.t, h.p[k])
    for air, base, suffix in ((True, air_base, 'air'), (False, i, 'ground')):
        claw = strike(f'strike_claw_{suffix}', air, base, 'claw', 'Golpe de garra, varrendo')
        rake = strike(f'strike_rake_{suffix}', air, base, 'rake', 'As duas garras de cima para baixo')
        sword = strike(f'strike_sword_{suffix}', air, base, 'sword', 'Golpe com a espada de nascença')
        if not air:
            for c in (claw, rake, sword):
                plant(c)
        clips += [claw, claw.mirrored(f'strike_claw_left_{suffix}'), rake, sword]
    hf = hurt('hurt_front', h, 0, 'Golpe pela frente: jogado para trás, asas em sobressalto')
    hs = hurt('hurt_right', h, 1, 'Golpe pela direita: torce para longe do impacto')
    hg = hurt('hurt_ground', i, 0, 'Golpe no chão: tranco para trás com as pernas firmes')
    plant(hg)
    clips += [hf, hs, hs.mirrored('hurt_left'), hg, death()]
    return clips


# ---------------------------------------------------------------- export

TOLERANCE = {'rotation': .06, 'position': .008, 'scale': .0015}


def reduce(times, values, tol):
    """Ramer-Douglas-Peucker over a 3-vector track: keep only the keys linear interpolation cannot reproduce."""
    keep = {0, len(times) - 1}
    stack = [(0, len(times) - 1)]
    while stack:
        a, b = stack.pop()
        if b - a < 2:
            continue
        u = (times[a + 1:b] - times[a]) / (times[b] - times[a])
        line = values[a] + u[:, None] * (values[b] - values[a])
        err = np.abs(values[a + 1:b] - line).max(axis=1)
        k = int(np.argmax(err))
        if err[k] > tol:
            m = a + 1 + k
            keep.add(m)
            stack += [(a, m), (m, b)]
    return sorted(keep)


def number(v):
    r = round(float(v), 3)
    return 0 if r == 0 else (int(r) if r == int(r) else r)


def to_json(clip):
    tracks = {}
    neutral = {'rotation': 0, 'position': 0, 'scale': 1}
    for bone, channels in bones_of(clip.p).items():
        out = {}
        for channel, values in channels.items():
            if np.ptp(values, axis=0).max() < 1e-6:
                out[channel] = [number(v) for v in values[0]]
                continue
            keep = reduce(clip.t, values, TOLERANCE[channel])
            out[channel] = {f'{number(clip.t[k])}': [number(v) for v in values[k]] for k in keep}
        # Every bone keys every channel in every clip: nothing is left over from the clip before.
        out.setdefault('position', [0, 0, 0])
        out.setdefault('scale', [1, 1, 1])
        tracks[bone] = out
    return {'loop': clip.loop, 'animation_length': number(clip.length), 'bones': tracks}


def validate(clips):
    names = {c.name for c in clips}
    assert len(names) == len(clips), 'duplicate clip names'
    for c in clips:
        for k, v in c.p.items():
            assert np.isfinite(v).all(), (c.name, k)
        if c.loop is True:
            for k, v in c.p.items():
                assert abs(v[0] - v[-1]) < 1e-3, f'{c.name}: {k} does not close its loop ({v[0]:.4f} vs {v[-1]:.4f})'
    by = {c.name: c for c in clips}

    def same(a, b, label):
        for k in PARAMS:
            assert abs(a[k] - b[k]) < 2e-3, f'{label}: {k} {a[k]:.4f} vs {b[k]:.4f}'
    # Fidgets and transitions hand over on the exact frame their neighbour loop starts on.
    for name, base in (('idle_look', 'idle'), ('idle_greed', 'idle'), ('idle_wings', 'idle'), ('idle_hiss', 'idle'),
                       ('hover_look', 'hover'), ('hover_greed', 'hover'), ('hover_dart', 'hover')):
        same(by[name].first(), by[base].first(), name + ' start')
        same(by[name].at(by[name].length), by[base].first(), name + ' end')
    same(by['takeoff'].first(), by['idle'].first(), 'takeoff start')
    same(by['takeoff'].at(.45), by['hover'].first(), 'takeoff end')
    same(by['land'].first(), by['hover'].first(), 'land start')
    same(by['land'].at(.5), by['idle'].first(), 'land end')
    same(by['dive_start'].at(.5), by['dive'].first(), 'dive_start end')
    same(by['snatch'].at(.5), by['covet'].first(), 'snatch end')
    # Nothing may turn faster than the eye can follow, or it reads as a teleport: calm clips under 500 deg/s on the
    # head, body and tail; blows, strikes, the dive launch and landing under 1100.
    fast = ('strike', 'hurt', 'death', 'snatch', 'dive_start', 'land', 'takeoff')
    for c in clips:
        limit = 1100 if c.name.startswith(fast) else 500
        for k in ('hx', 'hy', 'hz', 'bx', 'by', 'bz', 'rx', 'ry', 'rz', 'tx', 'ty'):
            top = np.abs(np.diff(c.p[k]) / np.diff(c.t)).max()
            assert top <= limit, f'{c.name}: {k} turns at {top:.0f} deg/s (limit {limit})'
    # Strikes: the blow lands on the contact frame - the arm is moving fastest there, not still winding up.
    for c in clips:
        if c.name.startswith('strike_'):
            arm = 'alf' if '_left_' in c.name else 'arf'
            window = (c.t >= HIT / 2) & (c.t <= .3)
            speed = np.abs(np.gradient(c.p[arm], c.t))[window]
            peak = c.t[window][int(np.argmax(speed))]
            assert abs(peak - HIT) < .04, f'{c.name}: fastest swing at {peak:.3f}s, contact is at {HIT}s'


def write_bbmodel(document, path):
    """The repertoire on the real model for Blockbench (GeckoLib plugin); inverse of its exporter."""
    texture = TEXTURE.read_bytes()
    uid = lambda: str(uuid.uuid4())
    inv_rot = lambda r: [-r[0], -r[1], r[2]]
    inv_pivot = lambda p: [-p[0], p[1], p[2]]
    groups, elements, entries, ids = [], [], {}, {}
    for bone in GEOMETRY['bones']:
        gid = uid()
        ids[bone['name']] = gid
        groups.append({'uuid': gid, 'name': bone['name'], 'origin': inv_pivot(bone['pivot']),
                       'rotation': inv_rot(bone.get('rotation', [0, 0, 0])), 'export': True, 'children': []})
        entries[bone['name']] = {'uuid': gid, 'children': []}
        for i, cube in enumerate(bone.get('cubes', [])):
            x, y, z = cube['origin']
            sx, sy, sz = cube['size']
            element = {'uuid': uid(), 'type': 'cube', 'name': f"{bone['name']}_{i + 1}",
                       'from': [-x - sx, y, z], 'to': [-x, y + sy, z + sz],
                       'origin': inv_pivot(cube.get('pivot', bone['pivot'])),
                       'rotation': inv_rot(cube.get('rotation', [0, 0, 0])),
                       'inflate': cube.get('inflate', 0), 'autouv': 0, 'box_uv': False, 'faces': {}}
            for direction, face in cube['uv'].items():
                u, v = face['uv']
                du, dv = face['uv_size']
                if direction in ('up', 'down'):
                    u, v, du, dv = u + du, v + dv, -du, -dv
                element['faces'][direction] = {'uv': [u, v, u + du, v + dv], 'texture': 0,
                                               'rotation': face.get('uv_rotation', 0)}
            elements.append(element)
            entries[bone['name']]['children'].append(element['uuid'])
    outline = []
    for bone in GEOMETRY['bones']:
        (entries[bone['parent']]['children'] if 'parent' in bone else outline).append(entries[bone['name']])
    animations = []
    for name, clip in document['animations'].items():
        loop = {True: 'loop', False: 'once', 'hold_on_last_frame': 'hold'}[clip['loop']]
        anim = {'uuid': uid(), 'name': name, 'length': clip['animation_length'], 'loop': loop, 'snapping': FPS,
                'animators': {}}
        for bone, channels in clip['bones'].items():
            animator = {'name': bone, 'type': 'bone', 'keyframes': []}
            for channel, frames in channels.items():
                if isinstance(frames, list):
                    frames = {'0': frames}
                for t, value in frames.items():
                    v = list(value)
                    if channel in ('rotation', 'position'):
                        v[0] = -v[0]
                    if channel == 'rotation':
                        v[1] = -v[1]
                    animator['keyframes'].append({'uuid': uid(), 'channel': channel, 'time': float(t),
                                                  'interpolation': 'linear',
                                                  'data_points': [dict(zip('xyz', map(str, v)))]})
            anim['animators'][ids[bone]] = animator
        animations.append(anim)
    model = {'meta': {'format_version': '4.10', 'model_format': 'animated_entity_model', 'box_uv': False},
             'name': 'imp', 'model_identifier': 'imp', 'geckolib_model_type': 'Entity',
             'resolution': {'width': 64, 'height': 64}, 'elements': elements, 'groups': groups, 'outliner': outline,
             'animations': animations,
             'textures': [{'uuid': uid(), 'name': 'imp.png', 'id': '0', 'width': 64, 'height': 64, 'uv_width': 64,
                           'uv_height': 64, 'mode': 'bitmap',
                           'source': 'data:image/png;base64,' + base64.b64encode(texture).decode()}]}
    path.write_text(json.dumps(model, ensure_ascii=False), encoding='utf8')


def write_viewer(document, clips, page):
    sys.path.insert(0, str(ROOT / 'scripts/hyde'))
    from preview_saddle import cube_faces  # GeckoLib's own face order and mirroring
    names = [b['name'] for b in GEOMETRY['bones']]
    bones, points, uvs, owner = [], [], [], []
    size = np.array([GEOMETRY['description']['texture_width'], GEOMETRY['description']['texture_height']], float)
    for i, bone in enumerate(GEOMETRY['bones']):
        bones.append([bone['name'], names.index(bone['parent']) if 'parent' in bone else -1,
                      (np.array(bone['pivot']) * [-1, 1, 1]).tolist(), bone.get('rotation', [0, 0, 0])])
        for cube in bone.get('cubes', []):
            for _, verts, uv in cube_faces(cube, np.eye(4)):
                points += np.round(verts, 4).ravel().tolist()
                uvs += np.round(uv / size, 6).ravel().tolist()
                owner.append(i)

    def tracks(clip):
        out = {}
        for bone, channels in clip['bones'].items():
            for channel, track in channels.items():
                keys = track if isinstance(track, dict) else {'0': track}
                times = sorted(keys, key=float)
                out.setdefault(bone, {})[channel[0]] = [[float(t) for t in times], [v for t in times for v in keys[t]]]
        return out

    info = {c.name: dict(group=c.group, note=c.note, loop=c.loop is True, ticks=round(c.length * 20)) for c in clips}
    data = dict(model=dict(bones=bones, points=points, uvs=uvs, owner=owner), info=info,
                clips={n[len('animation.imp.'):]: dict(s=c['animation_length'], l=c['loop'] is True, b=tracks(c))
                       for n, c in document['animations'].items()},
                texture='data:image/png;base64,' + base64.b64encode(TEXTURE.read_bytes()).decode())
    html = Path(__file__).with_name('imp_viewer.html').read_text(encoding='utf8')
    page.write_text(html.replace('/*DATA*/null', json.dumps(data, separators=(',', ':'), ensure_ascii=False)),
                    encoding='utf8', newline='\n')


def build():
    clips = library()
    validate(clips)
    document = {'format_version': '1.8.0',
                'animations': {f'animation.imp.{c.name}': to_json(c) for c in clips}}
    return clips, document


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--publish', action='store_true')
    parser.add_argument('--viewer', type=Path)
    args = parser.parse_args()
    clips, document = build()
    text = json.dumps(document, separators=(',', ':'))
    print(f'{len(clips)} clips validated, {len(text) / 1e3:.0f} kB')
    if args.publish:
        backup = MODELS / 'Backup_2026-12-18_antes_Animations_V2'
        if not backup.exists():
            backup.mkdir(parents=True)
            shutil.copy2(ANIMATION_FILE, backup / 'imp.animation.json')
            for f in ('imp_geckolib.bbmodel', 'imp.animation.json'):
                if (MODELS / 'geckolib' / f).exists():
                    shutil.copy2(MODELS / 'geckolib' / f, backup / f'geckolib_{f}')
        ANIMATION_FILE.write_text(json.dumps(document, indent=1) + '\n', encoding='utf8', newline='\n')
        write_bbmodel(document, MODELS / 'Imp_Animations_V2.bbmodel')
        print('published to', ANIMATION_FILE.relative_to(ROOT), 'and', MODELS / 'Imp_Animations_V2.bbmodel')
    if args.viewer:
        write_viewer(document, clips, args.viewer)
        print('viewer:', args.viewer)
