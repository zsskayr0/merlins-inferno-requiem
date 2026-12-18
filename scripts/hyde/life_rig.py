"""Stances, keys and follow-through for Hyde's life animations, solved by the approved rig's own limb IK.

A stance is a small set of numbers (torso, head, ears, tail, where each paw is). Clips are keys between stances, so
two clips that share a stance meet exactly, paws stay where they are put, and one gesture can be played standing,
sitting or lying. Run from the repository root, like the older motion scripts.

Signs, as in the animation file: pitch + nose down, yaw + towards the _L limbs, roll + raises them, ears + forward,
tail + up, jaw + open. The rig's _L is the side that is on the animal's right once it stands in the world. Paws are [forward(-)/back(+), lift, outwards, toe curl, shoulder slide, heel].
"""
import math

import numpy as np

import basalt_motion as rig
from basalt_motion import ground, pos, pose, rot, tail
from life_review import extent
from motion_04 import plant

FEET = {'fl': ('_L', 1, True), 'fr': ('_R', -1, True), 'hl': ('_L', 1, False), 'hr': ('_R', -1, False)}
SIZES = {'body': 3, 'at': 3, 'hips': 3, 'hip_at': 2, 'neck': 3, 'head': 3, 'jaw': 1, 'ear_l': 3, 'ear_r': 3,
         'tx': 4, 'ty': 4, 'fl': 6, 'fr': 6, 'hl': 6, 'hr': 6,
         # Free limbs: [upper pitch, upper roll, middle, heel (hind), paw, weight]. Weight 0 is planted by IK.
         'kfl': 6, 'kfr': 6, 'khl': 6, 'khr': 6}
LEADS = {'body': .02, 'at': .02, 'hips': 0, 'hip_at': 0, 'neck': .03, 'head': 0, 'jaw': 0, 'tx': -.07, 'ty': -.09}


def stance(base=None, **over):
    """A stance from another, with the given groups added to it."""
    s = {k: v.copy() for k, v in base.items()} if base else {k: np.zeros(n) for k, n in SIZES.items()}
    for key, value in over.items():
        value = np.atleast_1d(np.asarray(value, float))
        s[key][:len(value)] += value
    return s


def exact(base, **over):
    """As stance, but the given groups replace the base's."""
    s = stance(base)
    for key, value in over.items():
        value = np.atleast_1d(np.asarray(value, float))
        s[key][:len(value)] = value
    return s


def mirror(s):
    """The same stance seen in a mirror."""
    m = {k: v.copy() for k, v in s.items()}
    for key in ('body', 'hips', 'neck', 'head'):
        m[key][1:] *= -1
    m['at'][2] *= -1
    m['ty'] *= -1
    for a, b in (('fl', 'fr'), ('hl', 'hr'), ('kfl', 'kfr'), ('khl', 'khr'), ('ear_l', 'ear_r')):
        m[a], m[b] = s[b].copy(), s[a].copy()
    for key in ('kfl', 'kfr', 'khl', 'khr'):
        m[key][1] *= -1
    for key in ('ear_l', 'ear_r'):
        m[key][1:] *= -1
    return m


def solve(s):
    p = pose()
    rot(p, 'body', *s['body'])
    pos(p, 'body', *s['at'])
    rot(p, 'pelvis', *s['hips'])
    pos(p, 'pelvis', *s['hip_at'])
    rot(p, 'neck', *s['neck'])
    rot(p, 'head', *s['head'])
    rot(p, 'jaw', max(0, s['jaw'][0]))
    rot(p, 'ear_L', *s['ear_l'])
    rot(p, 'ear_R', *s['ear_r'])
    tail(p, s['tx'], s['ty'])
    for foot, (k, side, fore) in FEET.items():
        z, lift, out, toe, blade, heel = s[foot]
        free = s['k' + foot]
        w = min(1, max(0, free[5]))
        if w < 1:
            ground(p, k, fore, z, max(0, lift), offset=side * out, blade=blade, ankle=None if fore else heel)
            plant(p, k, fore, toe)
        if w > 0:
            chain = [('front', (free[0], 0, free[1])), ('forearm', (free[2], 0, 0)), ('hand', (free[4], 0, 0))] if fore \
                else [('hind', (free[0], 0, free[1])), ('shin', (free[2], 0, 0)), ('hock', (free[3], 0, 0)),
                      ('foot', (free[4], 0, 0))]
            for bone, angles in chain:
                held = np.array(p[bone + k]['rotation'], float)
                rot(p, bone + k, *(held + w * (np.array(angles) - held)))
            root = chain[0][0] + k
            p[root]['position'] = (np.array(p[root]['position'], float) * (1 - w)).tolist()
    return p


def read(p):
    """The torso, head, ears and tail of a posed rig, as a stance with every paw at its place."""
    s = stance()
    s['body'][:] = p['body']['rotation']
    x, y, z = p['body']['position']
    s['at'][:] = y, z, -x
    s['hips'][:] = p['pelvis']['rotation']
    s['hip_at'][:] = p['pelvis']['position'][1:]
    for key, bone in (('neck', 'neck'), ('head', 'head'), ('ear_l', 'ear_L'), ('ear_r', 'ear_R')):
        s[key][:] = p[bone]['rotation']
    s['jaw'][0] = p['jaw']['rotation'][0]
    for i, bone in enumerate(('tail', 'tail_2', 'tail_3', 'tail_4')):
        s['tx'][i], s['ty'][i] = p[bone]['rotation'][:2]
    return s


def spline(times, values, t):
    """Monotone cubic through the keys: it passes moving keys without stopping and never overshoots a held one."""
    times = np.asarray(times, float)
    values = np.asarray(values, float)
    # Copies: what is layered over a frame must never reach back into the keys.
    if t <= times[0]:
        return values[0].copy()
    if t >= times[-1]:
        return values[-1].copy()
    h = np.diff(times)
    d = np.diff(values, axis=0) / h[:, None]
    m = np.zeros_like(values)
    for i in range(1, len(times) - 1):
        a, b = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
        with np.errstate(divide='ignore', invalid='ignore'):
            slope = (a + b) / (a / d[i - 1] + b / d[i])
        m[i] = np.where(d[i - 1] * d[i] > 0, slope, 0)
    i = int(np.searchsorted(times, t, side='right')) - 1
    s = (t - times[i]) / h[i]
    s2, s3 = s * s, s * s * s
    return ((2 * s3 - 3 * s2 + 1) * values[i] + (s3 - 2 * s2 + s) * h[i] * m[i]
            + (-2 * s3 + 3 * s2) * values[i + 1] + (s3 - s2) * h[i] * m[i + 1])


def bump(t, start, end, edge=.22):
    """0 outside, 1 inside, with soft shoulders. For tremors, chewing, sniffing."""
    if t <= start or t >= end:
        return 0.
    u = (t - start) / (end - start)
    v = min(1, u / edge, (1 - u) / edge)
    return v * v * (3 - 2 * v)


def osc(t, hertz, phase=0):
    return math.sin(2 * math.pi * (hertz * t + phase))


def breath(t, seconds, count):
    """0 to 1 and back, `count` times over the clip; the way in is quicker than the way out."""
    u = (t * count / seconds) % 1
    return .5 - .5 * math.cos(2 * math.pi * u ** .82)


def inhale(s, amount):
    """Ribs lift, the head keeps its place."""
    s['body'][0] -= 1.05 * amount
    s['at'][0] += .26 * amount
    s['hips'][0] += .8 * amount
    s['neck'][0] += .5 * amount
    s['head'][0] += .6 * amount


def follow(frames, dt, loop, strength):
    """Ears and tail trail what carries them: a damped spring on the head and on the hips, added over the keys."""
    every = frames
    if loop:
        frames = frames[:-1]
    n = len(frames)
    head = np.array([[f['body'][0] + f['neck'][0] + f['head'][0] - 2.2 * f['at'][0],
                      f['body'][1] + f['neck'][1] + f['head'][1],
                      f['neck'][2] + f['head'][2]] for f in frames])
    hip = np.array([[f['body'][0] + f['hips'][0] - 2.6 * f['at'][0], f['body'][1] + f['hips'][1] + 1.5 * f['at'][2]]
                    for f in frames])

    def trail(target, hertz, damping):
        w = 2 * math.pi * hertz
        x, v = target[0].copy(), np.zeros(target.shape[1])
        out = np.zeros_like(target)
        laps = 4 if loop else 1
        sub = max(1, math.ceil(dt * w * 3))
        for _ in range(laps):
            for i in range(n):
                for _ in range(sub):
                    a = w * w * (target[i] - x) - 2 * damping * w * v
                    v = v + a * dt / sub
                    x = x + v * dt / sub
                out[i] = x - target[i]
        return out

    ears = trail(head, 3.1, .38)
    tails = [trail(hip, f, .5) for f in (2.6, 2.1, 1.7, 1.4)]
    for i, f in enumerate(frames):
        fade = 1 if loop else min(1, (n - 1 - i) * dt / .22, i * dt / .06)
        e = np.clip(ears[i] * .55, -16, 16) * strength * fade
        for key, side in (('ear_l', 1), ('ear_r', -1)):
            f[key] += [e[0], .5 * e[1], .45 * e[2] + side * .12 * e[0]]
        for j in range(4):
            g = np.clip(tails[j][i] * (.16, .24, .32, .42)[j], -14, 14) * strength * fade
            f['tx'][j] += g[0]
            f['ty'][j] += g[1]
    if loop:
        every[-1] = {k: v.copy() for k, v in every[0].items()}


def settle(s):
    """Keeps the tail on the floor instead of under it, and a body with loose limbs lying on top of them."""
    for _ in range(5):
        low, _ = extent(solve(s))
        sunk = -.5 - min(low['tail'], low['tail_2'], low['tail_3'], low['tail_4'])
        upright = max(0, 1 - abs(s['body'][2]) / 45)
        free = min(1, 2 * max(s[k][5] for k in ('kfl', 'kfr', 'khl', 'khr')))
        trunk = -1.2 - min(low['body'], low['neck'], low['head'], low['jaw'], low['pelvis'])
        limbs = [-3. - low[b + k] for key, b, k in (('kfl', 'front', '_L'), ('kfr', 'front', '_R'), ('khl', 'hind', '_L'), ('khr', 'hind', '_R'))
                 for b in ((b, 'forearm', 'hand') if b == 'front' else (b, 'shin', 'hock', 'foot')) if s[key][5] > 0]
        rise = free * max(0, trunk, *limbs) if free else 0
        if sunk < .05 and rise < .05:
            break
        if sunk > 0:
            s['tx'][0] += 1.3 * sunk * upright
            s['tx'][1] += 1.3 * sunk * upright
            # Lying on its flank, up is sideways.
            s['ty'][:2] -= 1.3 * sunk * (1 - upright) * np.sign(s['body'][2])
        s['at'][0] += rise
    return s


CLIPS = {}
# While trying things out: author only these.
ONLY = set()


def act(name, seconds, keys, base, loop=False, breaths=0, deep=1., over=None, trail=1., flip=False, note=''):
    """keys: (seconds, {group: added}[, stance]). The first and last keys are the stances the clip joins."""
    if ONLY and name not in ONLY:
        return
    times = [k[0] for k in keys]
    assert times[0] == 0 and abs(times[-1] - seconds) < 1e-9 and times == sorted(set(times)), name
    stances = [stance(k[2] if len(k) > 2 else base, **k[1]) for k in keys]
    if loop:
        stances[-1] = stances[0]
    tracks = {g: np.array([s[g] for s in stances]) for g in SIZES}
    count = round(seconds * 30)
    frames = []
    for i in range(count + 1):
        t = i * seconds / count
        edge = math.sin(math.pi * t / seconds)
        s = {g: spline(times, tracks[g], t if loop else t + LEADS.get(g, 0) * edge) for g in SIZES}
        if over:
            over(t, s)
        if breaths:
            inhale(s, deep * breath(t, seconds, breaths))
        frames.append(s)
    if loop:
        for g in SIZES:
            assert np.allclose(frames[0][g], frames[-1][g], atol=1e-6), (name, g, 'does not close')
    if trail:
        follow(frames, seconds / count, loop, trail)
    for f in frames:
        settle(f)
    if loop:
        frames[-1] = {k: v.copy() for k, v in frames[0].items()}
    if flip:
        frames = [mirror(f) for f in frames]
    rig.bake(name, seconds, [(i / count, solve(f)) for i, f in enumerate(frames)], loop)
    CLIPS[name] = dict(ticks=round(seconds * 20), loop=loop, note=note)
    return frames
