"""The Starved's animation library, generated. Run from the repository root:

    python scripts/starved/starved_motion.py                 # check every clip, write nothing
    python scripts/starved/starved_motion.py --preview DIR   # and contact sheets of each clip into DIR
    python scripts/starved/starved_motion.py --publish       # write the mod's starved.animation.json

Clips are keys between stances (starved_pose), solved by IK so every planted hand and foot stays put, then given
follow-through: tail, chains, shackles, manes and fur trail what carries them. Strides are authored at a known ground
speed (SPEED, model pixels per second); StarvedMotion plays them at the rate the entity actually moves.
"""
import argparse
import json
import math
import random
from pathlib import Path

import numpy as np

import starved_pose as P
import starved_rig as rig
from starved_pose import exact, mirror, stance

OUT = rig.ASSETS / 'animations/starved.animation.json'
FPS = 30

# ------------------------------------------------------------------------------------------- curves


def smooth(u):
    u = min(1., max(0., u))
    return u * u * (3 - 2 * u)


def bump(t, start, end, edge=.25):
    if t <= start or t >= end:
        return 0.
    u = (t - start) / (end - start)
    v = min(1, u / edge, (1 - u) / edge)
    return v * v * (3 - 2 * v)


def osc(t, hertz, phase=0.):
    return math.sin(2 * math.pi * (hertz * t + phase))


def jolt(t, at, size=1., hertz=6., decay=9., period=None):
    """A spasm at a moment that rings out; with period, it also arrives from the previous lap."""
    total = 0.
    for shift in ((0, period) if period else (0,)):
        d = t - at + shift
        if d > 0:
            total += size * math.exp(-decay * d) * math.sin(2 * math.pi * hertz * d)
    return total


def snap(t, at, size=1., rise=.06, hold=.0, fall=.35, period=None):
    """A sudden move that is held, then let go of slowly: a twitch rather than a wave."""
    total = 0.
    for shift in ((0, -period, period) if period else (0,)):
        d = t - at + shift
        if d <= 0:
            continue
        if d < rise:
            total += size * smooth(d / rise)
        elif d < rise + hold:
            total += size
        else:
            total += size * (1 - smooth((d - rise - hold) / fall))
    return total


def spline(times, values, t):
    """Monotone cubic through the keys (passes moving keys without stopping, never overshoots a held one)."""
    times = np.asarray(times, float)
    values = np.asarray(values, float)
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


def limb(out=0., lift=0., back=0., peel=0., free=0., ex=0., ey=0., ez=0., carried=0.):
    return np.array([out, lift, back, peel, free, ex, ey, ez, carried], float)


# ------------------------------------------------------------------------------------------- stances

# On all fours: low, hunched, the head hung forward and a little cocked; weight unevenly on the right fore.
QUAD = stance(hip_at=(0, -2.2, .6), hip=(5, 0, -1.5), spine=(9, 2, 1), neck=(-6, 3, 0), head=(-9, 4, 7), jaw=(5,),
              tail=(-14, 6, 2), lf=limb(.6, 0, 1.5), rf=limb(-.3, 0, -.8), lh=limb(0, 0, -1), rh=limb(.5, 0, .4),
              claw_l=(-6,), claw_r=(-2,), scap=(.6, -.4))
# Lower still, coiled to spring: what it hunts in.
LOW = stance(QUAD, hip_at=(0, -2.4, -.5), hip=(4, 0, 1), spine=(6, -2, -1), neck=(-12, -3, 0), head=(-12, -4, -7),
             jaw=(6,), tail=(4, -6, 0), lf=limb(.2, 0, 1), rf=limb(.2, 0, 1), lh=limb(0, 0, -2), rh=limb(0, 0, -2),
             claw_l=(14,), claw_r=(14,))
# Up on the hind legs: hunched over, arms hanging to the knees, the tail laid back as a counterweight.
HANG_L = limb(-2.5, 4.5, 13, 0, 1, 25, 0, 0)
HANG_R = limb(-2.5, 4.5, 13, 0, 1, 25, 0, 0)
UP = stance(hip=(-50, 0, 0), spine=(6, 0, 0), neck=(22, 0, 0), head=(26, 0, 6), jaw=(3,), tail=(38, 0, -14),
            lh=limb(0, 0, -1), rh=limb(.5, 0, .4), lf=HANG_L, rf=HANG_R, claw_l=(22,), claw_r=(18,))
UP = stance(UP, hip=(0, 0, 2), spine=(0, 3, -2), neck=(0, -2, 0), head=(0, 6, 4), rf=limb(.4, -.6, 1.2), lf=limb(-.3, .3, -.5))


# ------------------------------------------------------------------------------------------- strides

def stride(u, duty, length, height, center=0., reach=.12, peel=24., curl=1.6, touch=0.):
    """One limb over its cycle, phase 0 = touchdown. Planted for `duty`: it moves back with the ground by exactly
    `length`. Then it peels, folds high, reaches past its next footfall and is pulled back onto it."""
    u %= 1.
    if u < duty:
        k = u / duty
        back = center - length / 2 + length * k
        pl = peel * smooth((k - .7) / .3) ** 1.3 + touch * (1 - smooth(k / .18))
        return back, 0., pl
    v = (u - duty) / (1 - duty)
    back = center + length / 2 - length * (1 + reach) * smooth(v / .82) + reach * length * smooth((v - .7) / .3)
    lift = height * math.sin(math.pi * min(1., v) ** .72)
    pl = peel * (1 + (curl - 1) * smooth(v / .3)) * (1 - smooth((v - .3) / .55)) + touch * smooth((v - .8) / .2)
    return back, lift, pl


def gait_limbs(s, t, T, schedule):
    """Adds strides to a frame: schedule {limb: (phase, duty, length, height, extra kwargs)}."""
    for key, (phase, duty, length, height, kw) in schedule.items():
        back, lift, pl = stride(t / T - phase, duty, length, height, **kw)
        s[key][2] += back
        s[key][1] += lift
        s[key][3] += pl


def touchdowns(t, T, phases, width=.09):
    """Sum of a short dip after each footfall of the given phases (for weight landing on a limb)."""
    total = 0.
    for ph in phases:
        u = (t / T - ph) % 1.
        total += math.exp(-((u - width) / width) ** 2) if u < .5 else 0.
    return total


# ------------------------------------------------------------------------------------------- authoring

CLIPS = {}
NOTES = {}
SECONDARY_GAIN = {}


def act(name, seconds, keys, base, loop=False, over=None, note='', flip=False, fps=FPS, wiggle=1.):
    """keys: (seconds, {group: added}[, stance]). The first and last keys are the stances the clip joins."""
    times = [k[0] for k in keys]
    assert times[0] == 0 and abs(times[-1] - seconds) < 1e-9 and times == sorted(set(times)), name
    stances = [stance(k[2] if len(k) > 2 else base, **k[1]) for k in keys]
    if loop:
        stances[-1] = stances[0]
    tracks = {g: np.array([s[g] for s in stances]) for g in P.SIZES}
    count = max(2, round(seconds * fps))
    frames = []
    for i in range(count + 1):
        t = i * seconds / count
        s = {g: spline(times, tracks[g], t) for g in P.SIZES}
        if over:
            over(t, s)
        frames.append(s)
    if loop:
        # Whatever is still ringing at the end is faded out over the clip so the loop closes exactly.
        for g in P.SIZES:
            drift = frames[-1][g] - frames[0][g]
            assert np.abs(drift).max() < 1.5, (name, g, 'does not close', drift)
            for i, f in enumerate(frames):
                f[g] = f[g] - drift * (i / count)
    if flip:
        frames = [mirror(f) for f in frames]
    memory = {}
    if loop:
        P.solve(frames[-1], memory)
    poses = [P.solve(f, memory) for f in frames]
    secondary(poses, seconds / count, loop, wiggle)
    CLIPS[name] = dict(seconds=seconds, loop=loop, poses=poses, frames=frames, count=count)
    NOTES[name] = note
    return frames


# ------------------------------------------------------------------------------------------- follow-through

def _log(r):
    """Rotation vector of a 3x3 rotation."""
    c = max(-1., min(1., (np.trace(r) - 1) / 2))
    a = math.acos(c)
    if a < 1e-6:
        return np.zeros(3)
    return a / (2 * math.sin(a)) * np.array([r[2, 1] - r[1, 2], r[0, 2] - r[2, 0], r[1, 0] - r[0, 1]])


def _spring(target, dt, hertz, damping, loop):
    """Damped spring chasing target (frames x n). Looping clips are run to their periodic steady state."""
    w = 2 * math.pi * hertz
    n = len(target) - 1 if loop else len(target)
    x, v = target[0].copy(), np.zeros(target.shape[1])
    out = np.zeros_like(target)
    sub = max(1, math.ceil(dt * w * 4))
    for _ in range(5 if loop else 1):
        for i in range(n):
            for _ in range(sub):
                a = w * w * (target[i] - x) - 2 * damping * w * v
                v = v + a * dt / sub
                x = x + v * dt / sub
            out[i] = x
    if loop:
        out[-1] = out[0]
    else:
        out[n - 1:] = out[n - 1]
    return out


FUR = {  # bone: (stiffness hertz, damping, gain, limit)
    'left_neck_mane_joint': (3.2, .35, .9, 14), 'right_neck_mane_joint': (3.2, .35, .9, 14),
    'left_shoulder_mane_joint': (3.0, .35, 1., 14), 'right_shoulder_mane_joint': (3.0, .35, 1., 14),
    'back_mane_high_joint': (2.8, .3, 1.1, 16), 'back_mane_mid_joint': (2.6, .3, 1.2, 16),
    'back_mane_low_joint': (2.6, .3, 1.2, 16), 'chest_strands_joint': (2.4, .3, 1.3, 18),
    'left_upperarm_fur_joint': (3.4, .4, .8, 12), 'right_upperarm_fur_joint': (3.4, .4, .8, 12),
    'left_elbow_tuft_joint': (3.0, .3, 1.1, 16), 'right_elbow_tuft_joint': (3.0, .3, 1.1, 16),
    'left_hip_fur_joint': (3.2, .35, .9, 12), 'right_hip_fur_joint': (3.2, .35, .9, 12),
    'left_thigh_fur_joint': (3.0, .35, 1., 14), 'right_thigh_fur_joint': (3.0, .35, 1., 14),
    'tail_root_fur_joint': (2.8, .3, 1., 14),
    'left_broken_shackle': (4.5, .25, .5, 10), 'right_broken_shackle': (4.5, .25, .5, 10),
}
CHAINS = {'left': ['left_chain_0', 'left_chain_1', 'left_chain_2'], 'right': ['right_chain_0', 'right_chain_1', 'right_chain_2']}


def secondary(poses, dt, loop, gain):
    """Tail inertia, hanging chains and fur/mane jiggle, from how the primary pose moves."""
    mats = [rig.world(p) for p in poses]
    n = len(poses)
    # Tail: each segment lags behind the pelvis' swing a little more than the one before it.
    pel = np.array([np.degrees(_log(m['pelvis'][:3, :3])) for m in mats])
    tip_drag = np.array([m['pelvis'][:3, 3] for m in mats])
    for i, bone in enumerate(P.TAIL):
        lag = _spring(pel, dt, 3.2 - .28 * i, .42, loop) - pel
        k = (.10 + .055 * i) * gain
        for j in range(n):
            # bb rotation vector -> anim degrees: x and y flip.
            extra = np.clip(lag[j] * [-1, -1, 1] * k, -12, 12)
            r = poses[j][bone]['rotation']
            poses[j][bone]['rotation'] = r + [extra[0], extra[1], 0]
    mats = [rig.world(p) for p in poses]
    # Fur: rotation lag against the parent's angular velocity, plus droop from its vertical acceleration.
    for bone, (hz, damp, g, limit) in FUR.items():
        parent = rig.PARENT[bone]
        R = [m[parent][:3, :3] for m in mats]
        pos = np.array([(m[bone] @ np.append(rig.PIVOT[bone], 1))[:3] for m in mats])
        omega = np.zeros((n, 3))
        acc = np.zeros((n, 3))
        for j in range(n):
            if loop:
                a, b, span = (j - 1) % (n - 1), (j + 1) % (n - 1), 2 * dt
            else:
                a, b = max(0, j - 1), min(n - 1, j + 1)
                span = (b - a) * dt
            omega[j] = R[j].T @ (_log(R[b] @ R[a].T) / span)
            if loop or 0 < j < n - 1:
                acc[j] = R[j].T @ ((pos[b] - 2 * pos[j] + pos[a]) / dt ** 2)
        target = np.degrees(-omega) * .045 * g * gain
        target[:, 0] += np.clip(-acc[:, 1] * .012, -6, 6) * g * gain
        out = np.clip(_spring(target, dt, hz, damp, loop), -limit, limit)
        for j in range(n):
            r = poses[j].setdefault(bone, {}).get('rotation', np.zeros(3))
            poses[j][bone]['rotation'] = np.asarray(r) + out[j] * [-1, -1, 1]
    mats = [rig.world(p) for p in poses]
    # Chains hang: aim each link at the ground, then let it swing behind.
    for side, links in CHAINS.items():
        carrier = rig.PARENT[links[0]]
        aims = np.zeros((n, len(links), 3))
        for j in range(n):
            Rp = mats[j][carrier][:3, :3]
            for i, bone in enumerate(links):
                down = Rp.T @ np.array([0, -1., 0])
                rest = np.array([0, -1., 0])
                axis = np.cross(rest, down)
                s, c = np.linalg.norm(axis), float(rest @ down)
                ang = math.atan2(s, c)
                rv = axis / s * ang if s > 1e-8 else np.zeros(3)
                rv *= .85 if i == 0 else 1.
                aims[j, i] = np.degrees(rv)
                Rl = _exp(rv)
                Rp = Rp @ Rl
        for i, bone in enumerate(links):
            out = _spring(aims[:, i], dt, 2.4 - .3 * i, .22, loop)
            for j in range(n):
                rv = np.radians(out[j])
                e = rig.euler(_exp(rv))
                poses[j].setdefault(bone, {})['rotation'] = np.clip(e, -80, 80)
    return poses


def _exp(rv):
    a = np.linalg.norm(rv)
    if a < 1e-9:
        return np.eye(3)
    k = rv / a
    K = np.array([[0, -k[2], k[1]], [k[2], 0, -k[0]], [-k[1], k[0], 0]])
    return np.eye(3) + math.sin(a) * K + (1 - math.cos(a)) * K @ K


# ------------------------------------------------------------------------------------------- baking

KEYED_POSITION = {'pelvis', 'left_arm', 'right_arm'}


def keyed_bones():
    out = ['pelvis', 'torso', 'neck', 'head', 'jaw'] + P.TAIL
    for key, (root, mid, end, _, _) in P.LIMBS.items():
        out += [root, mid, end]
    out += P.FINGERS['claw_l'] + P.FINGERS['claw_r'] + list(FUR) + CHAINS['left'] + CHAINS['right']
    return out


def bake(name):
    clip = CLIPS[name]
    seconds, count, poses, loop = clip['seconds'], clip['count'], clip['poses'], clip['loop']
    times = np.arange(count + 1) * seconds / count
    tracks = {}
    for bone in keyed_bones():
        channels = {'rotation': np.array([p.get(bone, {}).get('rotation', np.zeros(3)) for p in poses], float)}
        if bone in KEYED_POSITION:
            channels['position'] = np.array([p.get(bone, {}).get('position', np.zeros(3)) for p in poses], float)
        out = {}
        for channel, arr in channels.items():
            tol = .12 if channel == 'rotation' else .012
            if loop:
                assert np.allclose(arr[0], arr[-1], atol=.05), (name, bone, channel, arr[0], arr[-1])
                arr[-1] = arr[0]

            def reduce(i, j):
                if j <= i + 1:
                    return [i]
                expect = arr[i] + ((times[i + 1:j] - times[i]) / (times[j] - times[i]))[:, None] * (arr[j] - arr[i])
                err = np.abs(expect - arr[i + 1:j]).max(1)
                if err.max() < tol:
                    return [i]
                k = i + 1 + int(err.argmax())
                return reduce(i, k) + reduce(k, j)

            if np.abs(arr - arr[0]).max() < tol / 2:
                out[channel] = [round(float(v), 4) + 0. for v in arr[0]]
                continue
            idx = reduce(0, len(arr) - 1) + [len(arr) - 1]
            out[channel] = {f'{times[i]:.4f}'.rstrip('0').rstrip('.') if times[i] else '0.0':
                            [round(float(v), 4) + 0. for v in arr[i]] for i in idx}
        tracks[bone] = out
    entry = {'loop': True if loop == True else loop, 'animation_length': round(seconds, 4), 'bones': tracks}
    if loop is False:
        entry['loop'] = False
    return entry


# ------------------------------------------------------------------------------------------- checks

FEET_BONES = {
    'lf': ['left_hand', 'left_finger_0', 'left_finger_1', 'left_finger_2'],
    'rf': ['right_hand', 'right_finger_0', 'right_finger_1', 'right_finger_2'],
    'lh': ['left_foot'], 'rh': ['right_foot'],
}


def check(name, speed=0.):
    """Worst IK miss, lowest point under the ground, and how far planted contacts drift in the world."""
    clip = CLIPS[name]
    poses, frames, seconds, count = clip['poses'], clip['frames'], clip['seconds'], clip['count']
    miss = max(max(p['_miss'].values()) for p in poses)
    low = 0.
    slide = 0.
    prev = None
    for i, p in enumerate(poses):
        m = rig.world(p)
        for key, bones in FEET_BONES.items():
            low = min(low, rig.lowest(m, bones))
        if prev is not None:
            for key in ('lf', 'rf', 'lh', 'rh'):
                f0, f1 = frames[i - 1][key], frames[i][key]
                if f0[1] < 1e-3 and f1[1] < 1e-3 and f0[4] < .01 and f1[4] < .01:
                    world_move = (f1[2] - f0[2]) - speed * seconds / count
                    slide = max(slide, abs(world_move) + abs(f1[0] - f0[0]))
        prev = p
    return miss, low, slide


# ------------------------------------------------------------------------------------------- the clips

SPEED = {}  # clip: authored ground speed, px/s


def idles():
    T = 6.0

    def life(t, s):
        # Ragged breath: a quick catch in, a long shaky let-go.
        u = (t / T * 4) % 1
        br = .5 - .5 * math.cos(2 * math.pi * u ** .7)
        s['spine'][0] -= 2.2 * br
        s['hip_at'][1] += .35 * br
        s['neck'][0] += 1.4 * br
        s['jaw'][0] += 3 * br + 1.2 * osc(t, 7 / T * 4) * br
        # Weight wanders between the forelimbs, never settling.
        sway = osc(t, 1 / T) + .4 * osc(t, 3 / T, .2)
        s['hip_at'][0] += .5 * sway
        s['spine'][2] += 2.2 * sway
        s['spine'][1] += 1.5 * osc(t, 2 / T, .1)
        s['scap'] += [.5 * sway, -.5 * sway]
        # Spasms: the head snaps aside and is let back slowly; the shoulders shudder.
        s['head'][1] += 16 * snap(t, 1.3, 1, .07, .25, .6) - 11 * snap(t, 4.4, 1, .05, .1, .5)
        s['head'][2] += 14 * snap(t, 1.3, 1, .07, .25, .6) - 9 * snap(t, 4.4, 1, .05, .1, .5)
        s['neck'][0] += 5 * jolt(t, 2.9, 1, 9, 7) + 3 * jolt(t, 5.2, 1, 11, 8, T)
        s['spine'][0] += 2.5 * jolt(t, 2.9, 1, 13, 8)
        s['claw_r'][0] += 22 * bump(t, 2.2, 3.4, .2) + 6 * osc(t, 5) * bump(t, 2.2, 3.4)
        s['claw_l'][0] += 14 * bump(t, 4.9, 5.6, .3)
        s['tail'][1] += 7 * osc(t, 1 / T, .3) + 5 * osc(t, 2 / T, .6)
        s['tail'][2] += 6 * osc(t, 3 / T)
    act('idle', T, [(0, {}), (2.0, dict(neck=(2, -4, 0), head=(0, -6, -3))), (3.6, dict(neck=(-2, 5, 0), head=(2, 6, 4))),
                    (T, {})], QUAD, True, life, 'hunched, ragged breath, spasms, weight never settles')

    T2 = 4.5

    def twitch(t, s):
        u = (t / T2 * 3) % 1
        br = .5 - .5 * math.cos(2 * math.pi * u ** .6)
        s['spine'][0] -= 2.6 * br
        s['jaw'][0] += 4 * br
        # Neck cracking: three violent jerks to one side, each answered by a shudder.
        for at, size in ((.9, 1.), (1.25, -.7), (1.45, .9)):
            s['head'][2] += 22 * size * snap(t, at, 1, .04, .05, .28)
            s['neck'][1] += 9 * size * snap(t, at, 1, .05, .05, .3)
            s['spine'][2] += 3 * size * jolt(t, at + .03, 1, 12, 10)
        s['jaw'][0] += 12 * snap(t, 1.5, 1, .05, .35, .4) + 3 * osc(t, 14) * bump(t, 1.5, 2.3)
        # Then the whole frame shivers.
        shiver = bump(t, 2.6, 3.6, .2)
        s['spine'][2] += 1.4 * shiver * osc(t, 13)
        s['scap'] += .5 * shiver * np.array([osc(t, 11), osc(t, 11, .5)])
        s['claw_l'][0] += 20 * shiver
        s['claw_r'][0] += 26 * shiver
        s['tail'][2] += 10 * jolt(t, 2.6, 1, 4, 4)
    act('idle_twitch', T2, [(0, {}), (.7, dict(neck=(-4, 3, 0), head=(-6, 4, 0))), (2.0, dict(neck=(4, -3, 0), head=(5, -8, -6))),
                            (3.2, dict(neck=(2, 0, 0), head=(2, 2, 0))), (T2, {})], QUAD, True, twitch,
        'neck cracking, jaw snapping shut, full-body shiver')

    T3 = 5.2

    def sniff(t, s):
        s['jaw'][0] += 2.5 * osc(t, 7) * bump(t, .9, 2.4, .15) + 9 * snap(t, 2.5, 1, .05, .05, .2)
        s['jaw'][0] += 7 * snap(t, 2.85, 1, .05, .02, .2)
        s['head'][1] += 4 * osc(t, 2.2) * bump(t, .9, 2.4)
        s['spine'][0] -= 1.5 * (.5 - .5 * math.cos(2 * math.pi * t / T3 * 3))
        # Scratching the ground with the right claws, as if something were under it.
        rake = bump(t, 3.0, 4.3, .15)
        for k, at in enumerate((3.15, 3.5, 3.85)):
            r = math.exp(-((t - at) / .09) ** 2)
            s['rf'][2] += 4.5 * r
            s['rf'][1] += 1.4 * math.exp(-((t - at + .12) / .08) ** 2)
            s['claw_r'][0] += 30 * r
        s['rf'][3] += 8 * rake
        # The hand is lifted, not dragged, whenever it moves to a new place.
        s['rf'][1] += 2.2 * bump(t, 0, .8, .4) + 2.2 * bump(t, 2.4, 3.0, .4) + 2.2 * bump(t, 4.3, T3, .4)
        s['tail'][1] += 6 * osc(t, 1 / T3 * 2)
    act('idle_sniff', T3, [
        (0, {}), (.8, dict(hip_at=(0, -1, -.6), spine=(8, 0, 0), neck=(20, 2, 0), head=(6, 4, 3), rf=limb(.4, 0, -1.5))),
        (2.4, dict(hip_at=(0, -1.2, -.8), spine=(9, 0, 0), neck=(24, -3, 0), head=(8, -4, -2), rf=limb(.4, 0, -1.5))),
        (3.0, dict(hip_at=(0, -1, -.4), spine=(7, -3, 0), neck=(18, -8, 0), head=(4, -10, -6), rf=limb(.4, 0, -3))),
        (4.3, dict(hip_at=(0, -.8, -.4), spine=(6, -3, 0), neck=(16, -8, 0), head=(4, -9, -5), rf=limb(.4, 0, -3))),
        (T3, {})], QUAD, True, sniff, 'nose to the ground, jaws working, then rakes at the earth')

    T4 = 3.2

    def starving(t, s):
        # Hunger past bearing: fast shallow panting, jaws chattering, weight rocking side to side.
        beat = osc(t, 2.5)
        s['jaw'][0] += 6 + 5 * beat + 2.5 * osc(t, 15)
        s['spine'][0] -= 1.6 * beat
        s['neck'][0] += 1.2 * beat
        rock = osc(t, 1 / T4 * 2)
        s['hip_at'][0] += .9 * rock
        s['spine'][2] += 3.5 * rock
        s['spine'][1] += 2 * osc(t, 1 / T4 * 2, .25)
        s['neck'][1] += 6 * osc(t, 1 / T4 * 2, .1)
        s['head'][1] += 8 * osc(t, 1 / T4 * 2, .05) + 12 * snap(t, 1.1, 1, .05, .1, .3, T4)
        s['head'][2] += 6 * osc(t, 1 / T4 * 2, .15)
        # Shifting its hands: claws flex in and out of the ground.
        s['claw_l'][0] += 12 + 14 * osc(t, 1 / T4 * 2, .4)
        s['claw_r'][0] += 12 + 14 * osc(t, 1 / T4 * 2, .9)
        s['lf'][1] += 1.6 * bump(t, .2, .55)
        s['rf'][1] += 1.6 * bump(t, 1.8, 2.15)
        s['tail'][1] += 10 * osc(t, 1 / T4 * 2, .4)
        s['tail'][2] += 8 * osc(t, 1 / T4 * 4)
    act('idle_hungry', T4, [(0, {}), (T4, {})], LOW, True, starving, 'starving: chattering jaws, rocking, claws working')

    # On its hind legs.
    T5 = 5.0

    def upright(t, s):
        u = (t / T5 * 3) % 1
        br = .5 - .5 * math.cos(2 * math.pi * u ** .7)
        s['spine'][0] -= 3 * br
        s['neck'][0] += 2 * br
        s['jaw'][0] += 3 * br
        sway = osc(t, 1 / T5) + .3 * osc(t, 2 / T5, .3)
        s['hip'][2] += 3 * sway
        s['hip_at'][0] += .6 * sway
        s['spine'][2] -= 4 * sway
        s['spine'][1] += 3 * osc(t, 1 / T5, .25)
        # Arms hang dead and swing with the sway, a beat late; one hand never stops twitching.
        s['lf'][2] += 1.5 * osc(t, 1 / T5, -.1)
        s['rf'][2] += 1.2 * osc(t, 1 / T5, -.15)
        s['lf'][0] -= 1.2 * sway
        s['rf'][0] += 1.2 * sway
        s['claw_l'][0] += 8 * osc(t, 1 / T5 * 3) + 15 * snap(t, 2.2, 1, .05, .1, .3) + 10 * snap(t, 3.9, 1, .04, 0, .25)
        # The head tilts slowly, too far, the way a dog's does, then snaps upright.
        s['head'][2] += 26 * bump(t, .8, 2.6, .45) - 30 * snap(t, 2.6, 0, .01) + 14 * snap(t, 3.4, 1, .06, .1, .4)
        s['head'][1] += 6 * osc(t, 1 / T5, .4)
        s['tail'][1] += 10 * osc(t, 1 / T5, .35)
        s['tail'][2] += 5 * osc(t, 2 / T5)
    act('idle_biped', T5, [(0, {}), (1.7, dict(neck=(-4, 4, 0), head=(-6, 6, 0))), (3.0, dict(neck=(2, -5, 0), head=(4, -6, 0))),
                           (T5, {})], UP, True, upright, 'risen on its hind legs, swaying; the head tilts too far')

    T6 = 4.0

    def watch(t, s):
        u = (t / T6 * 2) % 1
        br = .5 - .5 * math.cos(2 * math.pi * u ** .7)
        s['spine'][0] -= 3 * br
        s['jaw'][0] += 2 * br
        # Tasting the air: muzzle up, rapid jaw tremor, a sharp look over the shoulder.
        s['jaw'][0] += 4 * bump(t, .6, 1.8) * (1 + osc(t, 9))
        s['head'][1] += 28 * snap(t, 2.1, 1, .06, .7, .5)
        s['neck'][1] += 12 * snap(t, 2.15, 1, .1, .6, .5)
        s['spine'][1] += 5 * snap(t, 2.2, 1, .15, .5, .5)
        s['claw_l'][0] += 18 * bump(t, 2.1, 3.3)
        s['claw_r'][0] += 14 * bump(t, 2.15, 3.3)
        sway = osc(t, 1 / T6)
        s['hip'][2] += 2 * sway
        s['spine'][2] -= 3 * sway
        s['tail'][1] += 8 * osc(t, 1 / T6, .3) - 10 * snap(t, 2.2, 1, .2, .5, .5)
    act('idle_biped_watch', T6, [(0, {}), (.6, dict(spine=(-6, 0, 0), neck=(-12, 0, 0), head=(-14, 0, 0))),
                                 (1.8, dict(spine=(-7, 0, 0), neck=(-14, 0, 0), head=(-16, 0, 0))), (2.4, dict(neck=(-2, 0, 0))),
                                 (T6, {})], UP, True, watch, 'muzzle raised to taste the air, then a sharp look aside')


def walks():
    # Lateral-sequence walk: LH, LF, RH, RF. The left hind is a little lame: it lands short and is lifted late.
    T, v = 1.0, 28.
    S = v * T
    SPEED['walk'] = v
    duty = .62
    sched = {
        'lh': (0., duty + .03, S * (duty + .03), 4.2, dict(center=-.5, peel=30, curl=.5, reach=.06)),
        'lf': (.24, duty, S * duty, 6.5, dict(center=1.5, peel=34, curl=1.9, touch=10)),
        'rh': (.5, duty, S * duty, 5.0, dict(center=0, peel=28, curl=.5, reach=.12)),
        'rf': (.76, duty, S * duty, 7.5, dict(center=.5, peel=38, curl=2.0, reach=.2, touch=12)),
    }

    def walk(t, s):
        gait_limbs(s, t, T, sched)
        ph = t / T
        # Weight drops onto each hind limb as it lands, harder onto the sound one.
        s['hip_at'][1] -= .7 * touchdowns(t, T, [0.]) + 1.0 * touchdowns(t, T, [.5])
        s['hip_at'][1] -= .4 * touchdowns(t, T, [.24, .76])
        s['hip'][2] += 3.5 * osc(ph, 1, .1) + 1.0 * osc(ph, 2, .3)
        s['hip'][1] += 4 * osc(ph, 1, -.05)
        s['hip_at'][0] += .6 * osc(ph, 1, .15)
        # Spine bends towards the planted forelimb; shoulders roll like a stalking cat's.
        s['spine'][1] += 6 * osc(ph, 1, .3)
        s['spine'][2] -= 4 * osc(ph, 1, .35)
        s['spine'][0] += 1.5 * osc(ph, 2, .1)
        s['scap'] += [1.4 * osc(ph, 1, .5), 1.4 * osc(ph, 1, 0)]
        # The head is carried low and steady, then jerks — not every stride the same.
        s['neck'][1] -= 4 * osc(ph, 1, .25)
        s['neck'][0] += 2.5 * osc(ph, 2, .05)
        s['head'][0] -= 2.0 * osc(ph, 2, .1)
        s['head'][2] += 4 * osc(ph, 1, .4) + 9 * snap(t, .62, 1, .05, .05, .25, T)
        s['jaw'][0] += 4 * (.5 + .5 * osc(ph, 2, .3))
        s['tail'][1] += 9 * osc(ph, 1, .55)
        s['tail'][0] += 3 * osc(ph, 2, .3)
        s['claw_l'][0] += 10 * smooth((((ph - .24) % 1) - .62) / .1) * (1 - smooth((((ph - .24) % 1) - .85) / .1))
        s['claw_r'][0] += 12 * smooth((((ph - .76) % 1) - .62) / .1) * (1 - smooth((((ph - .76) % 1) - .85) / .1))
    act('walk', T, [(0, {}), (T, {})], stance(QUAD, hip_at=(0, -.4, 0), neck=(-4, 0, 0), head=(-4, 0, -4)), True, walk,
        'lateral-sequence stalk, left hind a little lame, shoulders rolling, head jerks')

    # Rotary gallop: hind pair, suspension, fore pair, suspension. Spine gathers and stretches with it.
    T, v = .6, 72.
    S = v * T
    SPEED['run'] = v
    sched = {
        'lh': (0., .36, S * .36, 5, dict(center=1.5, peel=26, curl=.5, reach=.05)),
        'rh': (.08, .36, S * .36, 4.8, dict(center=2., peel=26, curl=.5, reach=.05)),
        'rf': (.47, .33, S * .33, 10, dict(center=-.5, peel=40, curl=1.5, reach=.18, touch=16)),
        'lf': (.57, .33, S * .33, 9.5, dict(center=0., peel=38, curl=1.5, reach=.14, touch=16)),
    }

    def run(t, s):
        gait_limbs(s, t, T, sched)
        ph = t / T
        # Gathered (hind under, back arched) during the fore stance; stretched out at hind contact.
        gather = osc(ph, 1, .12)
        s['spine'][0] -= 9 * gather
        s['hip'][0] += 7 * gather
        s['hip_at'][2] -= 1.8 * gather
        s['hip_at'][1] += 1.6 * osc(ph, 1, -.1) - 1.2 * touchdowns(t, T, [0., .08], .07) - 1.4 * touchdowns(t, T, [.47, .57], .07)
        s['scap'] += [2.2 * osc(ph, 1, .55), 2.2 * osc(ph, 1, .45)]
        s['spine'][1] += 3 * osc(ph, 1, .2)
        s['hip'][2] += 2.5 * osc(ph, 1, .3)
        # Head reaching, driven forward with each fore strike; jaws open and gnashing.
        s['neck'][0] += 6 * gather - 2
        s['head'][0] -= 7 * gather
        s['head'][2] += 3 * osc(ph, 1, .4)
        s['jaw'][0] += 12 + 8 * osc(ph, 1, .35) + 6 * snap(t, .43, 1, .04, 0, .12, T)
        s['tail'][0] += 7 * osc(ph, 1, .45)
        s['tail'][1] += 5 * osc(ph, 1, .7)
        s['claw_l'][0] += 8
        s['claw_r'][0] += 8
    act('run', T, [(0, {}), (T, {})], stance(LOW, hip_at=(0, 2.6, 0), neck=(-8, 0, 0), head=(-6, 4, 0), tail=(-6, 6, 0)), True, run,
        'rotary gallop, back arching and stretching, jaws gnashing', fps=40)

    # The charge: a bounding sprint, hinds together, forelimbs thrown far ahead.
    T, v = .46, 200.
    S = v * T
    SPEED['charge'] = v
    sched = {
        'lh': (0., .2, S * .2, 5, dict(center=1.2, peel=28, curl=.5, reach=.04)),
        'rh': (.04, .2, S * .2, 5, dict(center=1.0, peel=28, curl=.5, reach=.04)),
        'lf': (.5, .19, S * .19, 10, dict(center=-1., peel=44, curl=1.4, reach=.1, touch=20)),
        'rf': (.55, .19, S * .19, 10, dict(center=-1., peel=44, curl=1.4, reach=.1, touch=20)),
    }

    def charge(t, s):
        gait_limbs(s, t, T, sched)
        ph = t / T
        gather = osc(ph, 1, .1)
        s['spine'][0] -= 14 * gather
        s['hip'][0] += 10 * gather
        s['hip_at'][2] -= 3 * gather
        s['hip_at'][1] += 3 * osc(ph, 1, -.12)
        s['scap'] += [3 * osc(ph, 1, .55), 3 * osc(ph, 1, .5)]
        s['neck'][0] += 4 * gather
        s['head'][0] -= 6 * gather
        s['jaw'][0] += 20 + 6 * osc(ph, 1, .3)
        s['tail'][0] += 10 * osc(ph, 1, .5)
        s['claw_l'][0] += 16
        s['claw_r'][0] += 16
    act('charge', T, [(0, {}), (T, {})], stance(LOW, hip_at=(0, 3.6, -1), neck=(-14, 0, 0), head=(-4, 0, 0), tail=(-14, 0, 0)), True,
        charge, 'bounding sprint, both hinds together, head thrust out, jaws wide', fps=40)

    # Upright: short strides on the hind legs, arms swinging dead, the tail swinging against them.
    T, v = 1.0, 25.
    S = v * T
    SPEED['walk_biped'] = v
    duty = .62
    bsched = {'lh': (0., duty, S * duty, 5.0, dict(center=-1, peel=26, curl=.5, reach=.08)),
              'rh': (.5, duty, S * duty, 5.6, dict(center=-1, peel=26, curl=.5, reach=.1))}

    def biped(t, s):
        gait_limbs(s, t, T, bsched)
        ph = t / T
        s['hip_at'][1] -= 1.1 * touchdowns(t, T, [0., .5], .1)
        s['hip_at'][1] += .6 * osc(ph, 2, -.15)
        s['hip'][2] -= 5 * osc(ph, 1, .05)
        s['hip_at'][0] += 1.0 * osc(ph, 1, .05)
        s['hip'][1] += 6 * osc(ph, 1, .0)
        s['spine'][1] -= 8 * osc(ph, 1, .03)
        s['spine'][2] += 6 * osc(ph, 1, .1)
        s['neck'][1] += 2 * osc(ph, 1, .1)
        s['head'][1] += 3 * osc(ph, 1, .2)
        s['head'][2] += 3 * osc(ph, 1, .3) + 10 * snap(t, .8, 1, .05, .05, .3, T)
        # Pendulum arms, late on the twist, the right swinging wider; claws loose.
        s['lf'][2] += 6 * osc(ph, 1, .65)
        s['rf'][2] += 6.5 * osc(ph, 1, .15)
        s['lf'][1] += 1.5 * osc(ph, 2, .4)
        s['rf'][1] += 1.5 * osc(ph, 2, .9)
        s['lf'][5] += 18 * osc(ph, 1, .55)
        s['rf'][5] += 22 * osc(ph, 1, .05)
        s['claw_l'][0] += 6 * osc(ph, 2, .2)
        s['claw_r'][0] += 6 * osc(ph, 2, .7)
        s['jaw'][0] += 3 * (.5 + .5 * osc(ph, 2, .1))
        s['tail'][1] += 14 * osc(ph, 1, .5)
        s['tail'][2] += 4 * osc(ph, 2, .2)
    act('walk_biped', T, [(0, {}), (T, {})], UP, True, biped, 'upright stride, arms hanging dead and swinging late')
    return sched, bsched


def transitions(quad_sched, biped_sched):
    """Rising onto the hind legs and dropping back to all fours: in place, and over one stride while walking."""
    # In place.
    act('rise', 1.1, [
        (0, {}, QUAD),
        (.22, dict(hip_at=(0, -1.6, 1.2), hip=(5, 0, 0), spine=(4, 0, 0), neck=(6, 0, 0), head=(4, 0, 0),
                   lf=limb(0, 0, 0, 18), rf=limb(0, 0, 0, 22)), QUAD),  # sinks, pushes off the hands
        (.42, dict(hip=(-24, 0, 0), spine=(-8, 0, 0), neck=(4, 0, 0), head=(14, 0, 0), tail=(16, 0, 0),
                   lf=limb(-1, 7, 6, 30, .5, 20), rf=limb(-1, 8, 6, 34, .5, 20), claw_l=(14,), claw_r=(14,)), QUAD),
        (.7, dict(hip=(4, 0, -3), spine=(-6, 0, 0), neck=(-6, 0, 0), head=(-8, 4, 0), lf=limb(0, -1, -2), rf=limb(0, .5, -3)), UP),
        (.88, dict(hip=(-1.5, 0, 1), spine=(2, 0, 0), neck=(3, 0, 0), head=(4, -2, 0)), UP),
        (1.1, {}, UP)], QUAD, over=lambda t, s: s['jaw'].__iadd__(6 * bump(t, .3, .8)), note='pushes off its hands and rears up')
    act('drop', .8, [
        (0, {}, UP),
        (.12, dict(hip=(-4, 0, 0), spine=(-3, 0, 0), lf=limb(0, 2, -2), rf=limb(0, 2, -2)), UP),
        (.34, dict(hip=(22, 0, 0), spine=(10, 0, 0), neck=(-8, 0, 0), head=(-12, 0, 0),
                   lf=limb(0, 10, -8, -10, .6, -10), rf=limb(0, 11, -9, -12, .6, -10)), UP),
        (.44, dict(hip_at=(0, -2.4, 0), spine=(6, 0, 0), neck=(6, 0, 0), head=(5, 0, 0), lf=limb(0, 0, 0, 6), rf=limb(0, 0, 0, 8),
                   claw_l=(20,), claw_r=(22,)), QUAD),  # hands slam down
        (.6, dict(hip_at=(0, .4, 0), spine=(-2, 0, 0), neck=(-2, 0, 0), head=(-3, 2, 0)), QUAD),
        (.8, {}, QUAD)], UP, note='falls forward onto its hands, absorbs, settles')

    # Over one walking stride. The hinds keep the shared phase of walk and walk_biped (LH at 0, RH at .5).
    T, v = 1.0, 26.5
    SPEED['rise_walk'] = SPEED['drop_walk'] = v

    def morph(t, s, up):
        u = smooth(t / T * 1.25 - .1) if up else 1 - smooth(t / T * 1.25 - .1)
        ph = t / T
        for key in ('lh', 'rh'):
            q, b = quad_sched[key], biped_sched[key]
            duty = q[1] + u * (b[1] - q[1])
            length = v * T * duty
            back, lift, pl = stride(ph - q[0], duty, length, q[3] + u * (b[3] - q[3]), center=-.5 * (1 - u) - u, peel=28)
            s[key][2] += back
            s[key][1] += lift
            s[key][3] += pl
        # Forelimbs: on the way up each finishes the stance it is in and is then let go; on the way down each
        # reaches out and lands onto its next footfall.
        for key in ('lf', 'rf'):
            q = quad_sched[key]
            back, lift, pl = stride(ph - q[0], q[1], v * T * q[1], q[3], **q[4])
            k = (ph - q[0]) % 1
            if up:
                held = 1 - smooth((k - q[1]) / .2) if k >= q[1] else 1.
                if ph < q[0]:
                    held = 1.
            else:
                held = smooth((k - .7 * q[1]) / .25) if ph >= q[0] else 0.
                if ph >= q[0] and k >= q[1]:
                    held = 1.
            w = held
            s[key][2] += w * back
            s[key][1] += w * lift
            s[key][3] += w * pl
        s['hip_at'][1] -= .8 * touchdowns(t, T, [0., .5])
        s['tail'][1] += 10 * osc(ph, 1, .55)
        s['jaw'][0] += 5 * bump(t, .2, .8)

    walk_q = stance(QUAD, hip_at=(0, -.4, 0), neck=(-4, 0, 0), head=(-4, 0, -4))
    rise_keys = [(0, {}, walk_q),
                 (.25, dict(hip_at=(0, -.8, .5), hip=(2, 0, 0)), walk_q),
                 (.55, dict(hip=(-22, 0, 0), spine=(-6, 0, 0), head=(8, 0, 0), tail=(14, 0, 0)), walk_q),
                 (.82, dict(hip=(2, 0, -2), spine=(-3, 0, 0), head=(-4, 0, 0)), UP),
                 (T, {}, UP)]
    act('rise_walk', T, rise_keys, walk_q, over=lambda t, s: morph(t, s, True), note='rears up mid-stride')
    drop_keys = [(0, {}, UP),
                 (.2, dict(hip=(-3, 0, 0)), UP),
                 (.45, dict(hip=(20, 0, 0), spine=(8, 0, 0), neck=(-6, 0, 0), head=(-10, 0, 0)), UP),
                 (.62, dict(hip_at=(0, -1.6, 0), spine=(4, 0, 0), head=(4, 0, 0)), walk_q),
                 (T, {}, walk_q)]
    act('drop_walk', T, drop_keys, UP, over=lambda t, s: morph(t, s, False), note='falls onto its hands mid-stride')


def strikes():
    # Claw: anticipation (weight back, arm cocked high), strike (rake across and down), follow-through, recover.
    # Impact at 0.30 s: StarvedEntity applies the damage on that frame.
    def claw(t, s):
        s['jaw'][0] += 14 * bump(t, .05, .5, .3) + 8 * snap(t, .3, 1, .03, .05, .2)
        s['head'][1] += 8 * jolt(t, .31, 1, 6, 8)
        s['spine'][2] += 3 * jolt(t, .31, 1, 5, 7)
        s['claw_r'][0] += -20 * bump(t, .05, .28, .4) + 40 * snap(t, .28, 1, .04, .12, .3)
    act('attack', .9, [
        (0, {}, QUAD),
        (.18, dict(hip_at=(-.6, -.6, 2.2), hip=(-4, 4, -3), spine=(-6, 8, -6), neck=(-6, 8, 0), head=(-6, 6, -8),
                   rf=limb(2, 13, -2, -20, .7, -60, -10, -25, .6), lf=limb(0, 0, 0, 8), tail=(8, -14, 0))),
        (.26, dict(hip_at=(-.4, -.4, 1.8), hip=(-3, 6, -3), spine=(-8, 12, -8), neck=(-6, 10, 0), head=(-6, 8, -10),
                   rf=limb(3, 15, -4, -20, .8, -70, -10, -30, .6), lf=limb(0, 0, 0, 10), tail=(10, -16, 0))),
        (.31, dict(hip_at=(.6, -.6, -1.6), hip=(6, -6, 3), spine=(8, -14, 8), neck=(-2, -8, 0), head=(-6, -10, 10),
                   rf=limb(-3, 2, -10, 0, .6, 30, 10, 20, .3), lf=limb(0, 0, 0, 14), tail=(-4, 14, 0))),
        (.42, dict(hip_at=(.6, -.8, -1.2), hip=(7, -7, 3), spine=(9, -16, 8), neck=(0, -8, 0), head=(-4, -8, 8),
                   rf=limb(-5, 1, -4, 8, .3, 40, 10, 20, .2), tail=(-6, 18, 0))),
        (.62, dict(hip_at=(.2, -.6, -.4), hip=(2, -2, 1), spine=(3, -5, 2), rf=limb(-1, 2, -1, 10)), QUAD),
        (.9, {}, QUAD)], QUAD, over=claw, note='right claw: cocks back, rakes across and down, impact 0.30 s')

    def claw_l(t, s):
        s['jaw'][0] += 10 * bump(t, .05, .5, .3) + 10 * snap(t, .3, 1, .03, .05, .2)
        s['head'][1] -= 8 * jolt(t, .31, 1, 6, 8)
        s['claw_l'][0] += -20 * bump(t, .05, .28, .4) + 40 * snap(t, .28, 1, .04, .12, .3)
    act('attack_left', .85, [
        (0, {}, QUAD),
        (.16, dict(hip_at=(.5, -.4, 2), hip=(-5, -4, 3), spine=(-7, -10, 5), neck=(-8, -6, 0), head=(-8, -6, 6),
                   lf=limb(2, 14, -1, -20, .7, -65, 10, 25, .6), tail=(8, 12, 0))),
        (.25, dict(hip_at=(.4, -.3, 1.6), hip=(-4, -5, 3), spine=(-9, -12, 6), neck=(-8, -8, 0), head=(-8, -8, 8),
                   lf=limb(3, 16, -3, -20, .8, -72, 10, 28, .6), tail=(10, 14, 0))),
        (.30, dict(hip_at=(-.6, -.6, -1.6), hip=(6, 6, -3), spine=(8, 14, -8), neck=(-2, 8, 0), head=(-6, 10, -10),
                   lf=limb(-3, 2, -9, 0, .6, 30, -10, -20, .3), rf=limb(0, 0, 0, 12), tail=(-4, -14, 0))),
        (.4, dict(hip_at=(-.6, -.8, -1.2), hip=(7, 7, -3), spine=(9, 15, -8), neck=(0, 8, 0), head=(-4, 8, -8),
                   lf=limb(-5, 1, -4, 8, .3, 40, -10, -20, .2), tail=(-6, -16, 0))),
        (.6, dict(hip_at=(-.2, -.6, -.4), hip=(2, 2, -1), spine=(3, 5, -2), lf=limb(-1, 2, -1, 10)), QUAD),
        (.85, {}, QUAD)], QUAD, over=claw_l, note='left claw backhand, impact 0.30 s')

    # Bite: sinks back, throws the whole body forward, jaws slam shut at 0.30 s, then tears side to side.
    def bite(t, s):
        # Wide, then slammed fully shut on the impact: the only time the jaws close all the way.
        s['jaw'][0] += 30 * smooth((t - .06) / .2) * (1 - smooth((t - .27) / .04)) - 14 * smooth((t - .27) / .04) * (1 - smooth((t - .5) / .2))
        s['jaw'][0] += 10 * bump(t, .62, .8)
        tear = bump(t, .34, .66, .2)
        s['neck'][1] += 14 * tear * osc(t - .34, 4.2)
        s['head'][1] += 10 * tear * osc(t - .36, 4.2)
        s['head'][2] += 16 * tear * osc(t - .34, 4.2, .1)
        s['spine'][1] += 5 * tear * osc(t - .38, 4.2)
        s['claw_l'][0] += 26 * bump(t, .25, .7)
        s['claw_r'][0] += 26 * bump(t, .25, .7)
    act('bite', .85, [
        (0, {}, QUAD),
        (.2, dict(hip_at=(0, -1.6, 3), hip=(-2, 0, 0), spine=(-8, 0, 0), neck=(-18, 0, 0), head=(-14, 0, 0),
                  lf=limb(0, 0, 0, 14), rf=limb(0, 0, 0, 14), tail=(12, 0, 0))),
        (.3, dict(hip_at=(0, -1.2, -3.2), hip=(6, 0, 0), spine=(12, 0, 0), neck=(16, 0, 0), head=(10, 0, 0),
                  lf=limb(0, 0, 0, 22), rf=limb(0, 0, 0, 22), tail=(-6, 0, 0))),
        (.5, dict(hip_at=(0, -1.4, -2.2), hip=(5, 0, 0), spine=(10, 0, 0), neck=(12, 0, 0), head=(8, 0, 0),
                  lf=limb(0, 0, 0, 16), rf=limb(0, 0, 0, 16))),
        (.66, dict(hip_at=(0, -.6, 1.2), spine=(-4, 0, 0), neck=(-8, 0, 0), head=(-6, 0, 0))),
        (.85, {}, QUAD)], QUAD, over=bite, note='lunging bite: jaws shut at 0.30 s, then tears side to side')

    # From upright: falls on the prey with both claws and lands on all fours. Impact at 0.34 s.
    def pounce(t, s):
        s['jaw'][0] += 26 * bump(t, .05, .4, .3) + 6 * snap(t, .4, 1, .03, .1, .2)
        s['claw_l'][0] += -18 * bump(t, .02, .3, .4) + 36 * snap(t, .32, 1, .04, .1, .3)
        s['claw_r'][0] += -18 * bump(t, .02, .3, .4) + 36 * snap(t, .32, 1, .04, .1, .3)
    act('attack_biped', 1.0, [
        (0, {}, UP),
        (.2, dict(hip=(-10, 0, 0), spine=(-10, 0, 0), neck=(6, 0, 0), head=(4, 0, 0),
                  lf=limb(2, 14, -6, 0, 1, -80, 0, 10, 0), rf=limb(2, 15, -6, 0, 1, -80, 0, -10, 0), tail=(10, 0, 0)), UP),
        (.34, dict(hip_at=(0, -1, -2.5), hip=(14, 0, 0), spine=(8, 0, 0), neck=(-6, 0, 0), head=(-8, 0, 0),
                   lf=limb(0, 2.5, -1, 10, .5, 20), rf=limb(0, 2.5, -1, 12, .5, 20), claw_l=(10,), claw_r=(10,)), QUAD),
        (.46, dict(hip_at=(0, -2.4, -1.2), spine=(6, 0, 0), neck=(4, 0, 0), head=(6, 0, 0), lf=limb(0, 0, 0, 6), rf=limb(0, 0, 0, 6),
                   claw_l=(26,), claw_r=(26,)), QUAD),
        (.7, dict(hip_at=(0, -.6, -.4), spine=(2, 0, 0)), QUAD),
        (1.0, {}, QUAD)], UP, over=pounce, note='from upright: crashes down on the prey with both claws, impact 0.34 s')

    # What a charge that lands looks like: shoulders slam, jaws shut, the body skids and gathers itself.
    act('charge_hit', .7, [
        (0, dict(hip_at=(0, 1, -1), neck=(-14, 0, 0), jaw=(20,)), LOW),
        (.06, dict(hip_at=(0, -1, -3), hip=(8, 0, 0), spine=(14, 0, 0), neck=(10, 0, 0), head=(4, 0, 0), jaw=(-26,),
                   lf=limb(0, 0, 0, 20), rf=limb(0, 0, 0, 20), claw_l=(26,), claw_r=(26,)), LOW),
        (.2, dict(hip_at=(0, -1.6, 1), hip=(-3, 4, 2), spine=(-6, 6, 3), neck=(-6, 6, 0), head=(-4, 8, 6), jaw=(10,)), QUAD),
        (.42, dict(hip_at=(0, -.6, .5), spine=(-2, -2, 0), head=(0, -4, -2)), QUAD),
        (.7, {}, QUAD)], LOW, note='a charge that lands: slam, then gathers itself')

    # Charge windup: digs in, coils back, roars; held at the end until the dash.
    def windup(t, s):
        s['jaw'][0] += 6 * bump(t, .1, .5) + 26 * smooth((t - .55) / .2) + 3 * osc(t, 13) * bump(t, .6, 1.25, .1)
        s['head'][1] += 4 * osc(t, 9) * bump(t, .6, 1.25, .1)
        s['spine'][2] += 1.5 * osc(t, 11) * bump(t, .5, 1.25, .1)
        s['claw_l'][0] += 30 * smooth((t - .15) / .3)
        s['claw_r'][0] += 30 * smooth((t - .2) / .3)
        s['tail'][1] += 14 * osc(t, 3) * bump(t, .3, 1.25, .1)
    act('charge_windup', 1.25, [
        (0, {}, QUAD),
        (.3, dict(hip_at=(0, -1.5, 1), spine=(4, 0, 0), neck=(6, 0, 0), head=(4, 0, 0), lf=limb(0, 0, -2), rf=limb(0, 0, -2))),
        (.6, dict(hip_at=(0, -3.4, 3.2), hip=(-6, 0, 0), spine=(-10, 0, 0), neck=(-22, 0, 0), head=(-22, 0, 0),
                  lf=limb(.6, 0, -3), rf=limb(.6, 0, -3), lh=limb(0, 0, -2), rh=limb(0, 0, -2), tail=(20, 0, 0))),
        (1.25, dict(hip_at=(0, -3.8, 3.6), hip=(-7, 0, 0), spine=(-8, 0, 0), neck=(-14, 0, 0), head=(-14, 0, 0),
                    lf=limb(.6, 0, -3), rf=limb(.6, 0, -3), lh=limb(0, 0, -2), rh=limb(0, 0, -2), tail=(14, 0, 0)))],
        QUAD, over=windup, note='claws dig in, haunches coil, roars; holds until it launches')


def endings():
    # Death, face down: the blow rocks it back, the forelegs buckle, the chest and then the chin hit the ground,
    # the haunches give last. A rattling breath, one kick, and the jaw tries a last time to close and cannot.
    PRONE = stance(QUAD, hip_at=(0, -8.8, -1), hip=(-4, 0, 2), spine=(9, 4, 3), neck=(22, 6, 0), head=(-12, 10, 12), jaw=(4,),
                   lf=limb(1, 4, -1, 0, .9, 40, -10, 15), rf=limb(4, 4, 3, 0, .9, 30, 10, -10),
                   lh=limb(1.5, 0, -2), rh=limb(2, 0, -1), tail=(2, 14, -10), claw_l=(30,), claw_r=(14,))

    def die(t, s):
        s['jaw'][0] += 16 * bump(t, .05, .5, .3) - 9 * bump(t, 1.62, 1.98, .35) + 1.2 * osc(t, 17) * bump(t, 1.62, 1.98)
        breath = bump(t, 1.1, 1.55, .45)
        s['spine'][0] -= 2.5 * breath
        s['hip_at'][1] += .5 * breath
        s['rh'][1] += 3.2 * bump(t, 1.36, 1.6, .3)
        s['rh'][2] += 2.2 * bump(t, 1.38, 1.62, .3)
        s['claw_l'][0] += 22 * jolt(t, 1.42, 1, 7, 5)
        s['claw_r'][0] += 26 * jolt(t, 1.45, 1, 8, 5)
        s['head'][2] += 4 * jolt(t, 1.4, 1, 6, 6)
        s['tail'][1] += 12 * jolt(t, 1.3, 1, 2.5, 3.5)
    keys = [
        (0, {}, QUAD),
        (.15, dict(hip_at=(0, -.4, 2), hip=(-3, 2, -2), spine=(-10, 4, -3), neck=(-16, 6, 0), head=(-18, 8, -8),
                   lf=limb(0, 0, 0, 10), rf=limb(0, 0, 0, 12), claw_l=(-10,), claw_r=(-10,))),
        (.4, dict(hip_at=(0, -4, 0), hip=(2, -2, 3), spine=(10, -4, 4), neck=(0, 4, 0), head=(-10, 6, 6),
                  lf=limb(0, 0, 0, 30), rf=limb(0, 0, 0, 40), tail=(6, -6, 0))),
        (.62, dict(hip_at=(0, -6.5, -.5), hip=(4, 0, 3), spine=(12, 2, 4), neck=(4, 6, 0), head=(-16, 8, 8),
                   lf=limb(.5, 4.5, -1, 10, .6, 30, -6, 10), rf=limb(2.5, 3.5, 2, 10, .6, 20, 6, -6), tail=(10, 6, -4))),
        (.8, dict(head=(-6, 0, 0), neck=(-4, 0, 0), hip_at=(0, .6, 0)), PRONE),
        (.96, {}, PRONE), (2.2, {}, PRONE)]
    act('death', 2.2, keys, QUAD, over=die, note='face down: forelegs buckle, chest and chin hit the ground; a last breath, a kick, the jaw cannot close')


def build():
    idles()
    quad, biped = walks()
    transitions(quad, biped)
    strikes()
    endings()


def publish(path):
    data = {'format_version': '1.8.0', 'animations': {}}
    for name in CLIPS:
        data['animations'][f'animation.starved.{name}'] = bake(name)
    path.write_text(json.dumps(data, separators=(',', ':')))
    return path.stat().st_size


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--preview')
    ap.add_argument('--publish', action='store_true')
    ap.add_argument('--only', nargs='*')
    a = ap.parse_args()
    build()
    for name, clip in CLIPS.items():
        miss, low, slide = check(name, SPEED.get(name, 0.))
        flag = '  <-- check' if miss > .35 or low < -.6 or slide > .35 else ''
        print(f'{name:18s} {clip["seconds"]:5.2f}s loop={str(clip["loop"]):5s} ik-miss={miss:5.2f} ground={low:6.2f} slide={slide:5.2f}{flag}')
    if a.preview:
        import preview
        out = Path(a.preview)
        out.mkdir(parents=True, exist_ok=True)
        for name, clip in CLIPS.items():
            if a.only and name not in a.only:
                continue
            n = 8
            idx = [round(i * clip['count'] / n) for i in range(n)] if clip['loop'] else [round(i * clip['count'] / (n - 1)) for i in range(n)]
            preview.sheet([clip['poses'][i] for i in idx], out / f'{name}.png',
                          [f'{name} {i * clip["seconds"] / clip["count"]:.2f}s' for i in idx], views=(-90, -35), size=(300, 250), scale=3.8)
    if a.publish:
        print('wrote', publish(OUT), 'bytes')
